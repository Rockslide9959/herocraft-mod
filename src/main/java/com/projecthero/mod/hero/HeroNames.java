package com.projecthero.mod.hero;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.cosmetic.HeroTitles;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.scores.PlayerTeam;

/**
 * v0.18.11 (user: "make it so that wearing any super suit changes your name to that hero"): the one place that answers "which hero
 * is this player dressed as right now". The name tag, chat, death messages and mod messages ({@code MiraculousIdentityMixin}), the
 * tab list ({@code MiraculousTabListMixin}) and the squad screen all ask here. See {@code docs/HERO_NAMES_REFERENCE.md}.
 *
 * <p>It goes by the suit WORN or the form that is OUT, never by owning a power. {@link #SUITS} lists them, first match wins: whole
 * other bodies, then worn suits (whole sets only), then looks painted on the player's own body. The account name
 * ({@code getName}, {@code getScoreboardName}, the profile) is never touched, so commands, whispers and {@code /squad} are unchanged.
 *
 * <p><b>Cost.</b> The server works it out once a tick per player ({@link #tick}) and sends it, only when it changes, as the synced
 * attachment {@link #SHOWN}; clients only read that, so the server's switch ({@link HeroConfig#heroNames}) and its
 * {@link ReleaseGate} decide for everybody. On the server a direct question is answered fresh, so a name is right in the same tick
 * the suit goes on. {@link #displayName} is asked every frame on a client: the mixin keeps the finished text for the tick.
 */
public final class HeroNames {
	/**
	 * A name to show. {@code bare}: shown exactly as it is, with no title, team colour or click (the secret identities from before
	 * v0.18.11: Miraculous holders, Ben 10 aliens, Potara fusions).
	 */
	public record Shown(Component name, boolean bare) {
		static final StreamCodec<RegistryFriendlyByteBuf, Shown> CODEC = StreamCodec.composite(
				ComponentSerialization.STREAM_CODEC, Shown::name, ByteBufCodecs.BOOL, Shown::bare, Shown::new);
	}

	/** What everyone sees this player as (absent: their own name). Synced to every client; never saved, never kept through death. */
	public static final AttachmentType<Shown> SHOWN = AttachmentRegistry.create(ProjectHeroMod.id("hero_name"),
			b -> b.syncWith(Shown.CODEC, AttachmentSyncPredicate.all()));

	/** One suit or form: {@code worn} answers with the name while it is on, or null. */
	private record Suit(String id, Function<Player, Shown> worn) {
	}

	private static final List<Suit> SUITS = new ArrayList<>();
	private static final EquipmentSlot[] FOUR = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final EquipmentSlot[] NO_HEAD = { EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	/** Server: the name each player was last seen under (kept while they lie dead), and the tab list entry last sent. UUID keys only. */
	private static final Map<UUID, Shown> LAST = new ConcurrentHashMap<>();
	private static final Map<UUID, Component> TAB = new ConcurrentHashMap<>();
	/** Killed in a cloaked Iron Man suit: the cloak goes out with them, but they lie there as nobody until they respawn. */
	private static final java.util.Set<UUID> DIED_CLOAKED = ConcurrentHashMap.newKeySet();

	private HeroNames() {
	}

	// ---------------------------------------------------------------- the list

	private static void suit(String id, Predicate<Player> worn) {
		Shown name = named("projecthero.hero_name." + id);
		SUITS.add(new Suit(id, p -> worn.test(p) ? name : null));
	}

	/** A suit whose name depends on which one it is: {@code key} answers with a lang key, or null while it is off. */
	private static void suits(String id, Function<Player, String> key) {
		Map<String, Shown> names = new ConcurrentHashMap<>();
		SUITS.add(new Suit(id, p -> {
			String k = key.apply(p);
			return k == null ? null : names.computeIfAbsent(k, HeroNames::named);
		}));
	}

	private static Shown named(String key) {
		return new Shown(Component.translatable(key), false);
	}

	private static boolean set(Player p, Class<? extends Item> piece, EquipmentSlot... slots) {
		for (EquipmentSlot slot : slots) {
			if (!piece.isInstance(p.getItemBySlot(slot).getItem())) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Mid change back: taken off or turned back at {@code since} (0: never), and the look needs {@code ticks} to go. The same clock each
	 * power's renderer draws the change from, so the name leaves together with the last of the look.
	 */
	private static boolean leaving(Player p, long since, int ticks) {
		long age = p.level().getGameTime() - since;
		return since > 0L && age >= 0L && age < ticks;
	}

	/** Out, or still shrinking and losing the green (the slow way when he was downed). */
	private static boolean hulkBody(Player p) {
		var s = p.getAttachedOrElse(ModAttachments.HULK_STATE, null);
		return s != null && s.hasPower && (s.hulk || leaving(p, s.formChangedAt,
				s.dying() ? com.projecthero.mod.hulk.HulkConfig.DEATH_REVERT_TICKS : com.projecthero.mod.hulk.HulkConfig.GROWTH_TICKS));
	}

	/** An animal, or still morphing out of one. */
	private static boolean animalBody(Player p) {
		var from = com.projecthero.mod.beastboy.BeastBoy.morphFrom(p);
		float age = com.projecthero.mod.beastboy.BeastBoy.morphAge(p, 0f);
		return com.projecthero.mod.beastboy.BeastBoy.morphed(p) || from != null && from != com.projecthero.mod.beastboy.BeastForm.HUMAN
				&& age >= 0f && age < com.projecthero.mod.beastboy.BeastBoyConfig.MORPH_TICKS;
	}

	/** Taken over or merged, or the Void suit still fading back into the Sentry's. */
	private static boolean voidBody(Player p) {
		var s = com.projecthero.mod.sentry.Sentry.peek(p);
		return com.projecthero.mod.sentry.Sentry.voidForm(p) || s != null && s.hasPower && com.projecthero.mod.sentry.Sentry.suitWorn(p)
				&& leaving(p, s.formChangedAt, com.projecthero.mod.sentry.SentryConfig.FORM_FADE_TICKS);
	}

	/** The Spirit is out, or its fire and leather are still going. */
	private static boolean riderBody(Player p) {
		var s = p.getAttachedOrElse(ModAttachments.GHOST_RIDER_STATE, null);
		return s != null && s.hasPower && (s.transformed || leaving(p, s.formChangeAt, com.projecthero.mod.ghostrider.GhostRiderConfig.REVERT_TICKS));
	}

	/** The Power Form, or still shrinking out of it (his size comes down a step a tick and the modifier goes with the last one). */
	private static boolean allMightBody(Player p) {
		var size = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
		return com.projecthero.mod.allmight.AllMight.isFullPower(p) || com.projecthero.mod.allmight.AllMight.hasPower(p)
				&& size != null && size.hasModifier(com.projecthero.mod.allmight.AllMight.SCALE_ID);
	}

	private static boolean pantherSuit(Player p) {
		var s = com.projecthero.mod.blackpanther.BlackPanther.peek(p);
		return s != null && s.hasPower && (s.suited || leaving(p, s.suitChangeAt, com.projecthero.mod.blackpanther.BlackPantherConfig.SUIT_DOWN_TICKS));
	}

	private static boolean beetleSuit(Player p) {
		var s = p.getAttachedOrElse(ModAttachments.BLUE_BEETLE_STATE, null);
		return s != null && s.hasPower && (s.suited || leaving(p, s.suitChangeAt, com.projecthero.mod.bluebeetle.BlueBeetleConfig.SUIT_DOWN_TICKS));
	}

	private static boolean novaSuit(Player p) {
		var s = p.getAttachedOrElse(ModAttachments.NOVA_STATE, null);
		return s != null && s.hasPower && (s.suited || leaving(p, s.suitChangeAt, com.projecthero.mod.nova.NovaConfig.SUIT_DOWN_TICKS));
	}

	static {
		// A form or suit that takes time to go keeps its name until the last of it has gone, and has it from the moment the change starts.
		// ---- a whole other body
		suits("titan", p -> com.projecthero.mod.titanshifter.TitanShifter.phase(p).insideForm() // (until he is out of the nape)
				? "projecthero.titan_shifter.type." + com.projecthero.mod.titanshifter.TitanShifter.selectedType(p).id : null);
		suit("hulk", HeroNames::hulkBody); // World Breaker and Gladiator too
		suit("beast_boy", HeroNames::animalBody);
		suit("the_void", HeroNames::voidBody);
		suit("ghost_rider", HeroNames::riderBody); // the Half Spirit too
		suit("shazam", com.projecthero.mod.shazam.Shazam::transformed); // the bolt changes him in one tick, both ways
		suits("ranger", p -> {
			var s = com.projecthero.mod.dinocharge.Rangers.peek(p);
			var e = s != null && s.hasPower && (s.transformed || leaving(p, s.formChangeAt, com.projecthero.mod.dinocharge.Rangers.MORPH_TICKS))
					? com.projecthero.mod.dinocharge.Rangers.energem(p) : null;
			return e == null || ReleaseGate.hidesHero(e.heroKey) ? null : "projecthero.hero_tier." + e.heroKey;
		});
		suit("all_might", HeroNames::allMightBody);
		suit("doctor_fate", p -> com.projecthero.mod.doctorfate.DoctorFate.possessed(p)
				|| com.projecthero.mod.doctorfate.DoctorFate.helmetShown(p, 0f) > 0f);

		// ---- suits worn (every piece of the set)
		suit("iron_man", p -> { // every Mark and both Hulkbusters, whoever wears it
			String mark = com.projecthero.mod.ironman.IronManArmor.wornSuitId(p);
			return mark != null && com.projecthero.mod.ironman.IronManArmor.wearingFullSuit(p, mark) && !com.projecthero.mod.ironman.SuitCloak.hides(p) // (user) not while it is cloaked
					// a lent suit closes around the friend as itself: nothing of it is in their armour slots
					|| p instanceof ServerPlayer sp && com.projecthero.mod.ironman.entity.SentryLend.wornBy(sp) != null;
		});
		suit("agent_venom", p -> set(p, com.projecthero.mod.symbiote.item.AgentVenomArmorItem.class, FOUR));
		suit("venom", p -> set(p, com.projecthero.mod.symbiote.item.SymbioteHostArmorItem.class, FOUR)
				|| com.projecthero.mod.symbiote.monster.SymbioteMonster.inForm(p));
		suit("spider_man", p -> set(p, com.projecthero.mod.spider.item.SpiderManArmorItem.class, FOUR)); // every suit, the black one too
		suit("max_steel", com.projecthero.mod.maxsteel.MaxSteel::isTransformed);
		suit("green_lantern", com.projecthero.mod.greenlantern.GreenLantern::isSuited);
		suits("moon_knight", p -> !com.projecthero.mod.moonknight.MoonKnight.isTransformed(p) && !com.projecthero.mod.moonknight.MoonKnightAnim.flag(p,
				com.projecthero.mod.moonknight.data.MoonKnightAction.FLAG_UNTRANSFORMING) ? null
				: com.projecthero.mod.moonknight.MoonKnight.alter(p) == com.projecthero.mod.moonknight.MoonKnightAlter.STEVEN
						? "projecthero.hero_name.mr_knight" : "projecthero.hero_name.moon_knight");
		suit("black_panther", HeroNames::pantherSuit);
		suit("doctor_doom", p -> com.projecthero.mod.doomarmour.DoomArmour.worn(p) || com.projecthero.mod.doomarmour.DoomArmour.progress(p, 0f) > 0f); // v0.18.11
		suit("blue_beetle", HeroNames::beetleSuit);
		suit("nova", HeroNames::novaSuit);
		suit("thor", com.projecthero.mod.thorarmor.ThorArmor::fullSetWorn);
		suit("superman", com.projecthero.mod.kryptonian.SupermanSuit::fullSuitWorn);
		suit("flash", com.projecthero.mod.flash.FlashSuit::wearsFull);
		suit("captain_america", p -> set(p, com.projecthero.mod.supersoldier.item.SuperSoldierArmorItem.class, FOUR)
				|| set(p, com.projecthero.mod.supersoldier.item.CapBattleSuitItem.class, FOUR));
		suit("ant_man", p -> com.projecthero.mod.antman.AntManItems.suitWorn(p) != com.projecthero.mod.antman.data.AntManState.SUIT_NONE);
		suit("wolverine", p -> set(p, com.projecthero.mod.wolverine.item.WolverineArmorItem.class, FOUR));
		suit("falcon", com.projecthero.mod.falcon.item.FalconItems::fullSet);
		suit("punisher", com.projecthero.mod.punisher.PunisherArmorSet::fullSet);
		suit("sentry", p -> com.projecthero.mod.sentry.Sentry.suitWorn(p) || com.projecthero.mod.sentry.SentrySuit.own(p));
		suit("adam_warlock", p -> !ReleaseGate.hidesHero("adam_warlock") && com.projecthero.mod.adamwarlock.item.AdamWarlockSuitItem.fullSet(p));
		suit("gambit", p -> !ReleaseGate.hidesHero("gambit") && com.projecthero.mod.gambit.item.GambitSuitItem.fullSet(p));
		suit("rogue", p -> !ReleaseGate.hidesHero("rogue") && com.projecthero.mod.rogue.RogueItems.fullSet(p));
		suits("quirk", p -> { // the costumes (Endeavor, Overhaul, Ingenium...), Quirk or not
			var q = com.projecthero.mod.quirk.item.QuirkSuits.wornIn(p, EquipmentSlot.CHEST);
			return q != null && com.projecthero.mod.quirk.item.QuirkSuits.fullSetWorn(p, com.projecthero.mod.quirk.item.QuirkSuits.Suit.of(q))
					? "projecthero.quirk." + q.id + ".hero" : null;
		});
		suit("undead", p -> set(p, com.projecthero.mod.undead.item.UndeadSuitItem.class, NO_HEAD));
		suit("gyro", p -> set(p, com.projecthero.mod.spin.GyroSuitItem.class, FOUR));
		suits("saiyan", p -> { // Goku's gi or Vegeta's armour, not a mix of the two
			var o = com.projecthero.mod.saiyan.item.SaiyanOutfitItem.wornIn(p, EquipmentSlot.CHEST);
			return o != null && com.projecthero.mod.saiyan.item.SaiyanOutfitItem.wornIn(p, EquipmentSlot.LEGS) == o
					&& com.projecthero.mod.saiyan.item.SaiyanOutfitItem.wornIn(p, EquipmentSlot.FEET) == o ? "projecthero.hero_name." + o.key : null;
		});

		// ---- a look on the player's own body
		suit("shang_chi", p -> com.projecthero.mod.shangchi.ShangChi.hasPower(p) && com.projecthero.mod.shangchi.item.ShangOutfitItem.dressed(p)); // v0.18.11
		suit("arthur", p -> !ReleaseGate.hidesHero("arthur") && com.projecthero.mod.arthur.Arthur.uniformShows(p));
		suit("asta", p -> !ReleaseGate.hidesHero("asta") && com.projecthero.mod.asta.Asta.form(p) != com.projecthero.mod.asta.AstaForm.BASE);
		suit("luffy", p -> !ReleaseGate.hidesHero("luffy") && com.projecthero.mod.luffy.Luffy.gear(p) != com.projecthero.mod.luffy.LuffyGear.BASE);
		suit("raven", p -> com.projecthero.mod.raven.Raven.inWrath(p) || com.projecthero.mod.raven.Raven.ascended(p));
		suit("starfire", com.projecthero.mod.starfire.Starfire::radiant);
		// these three always look the part; a hologram of their own skin is their own name
		suit("silver_surfer", com.projecthero.mod.silversurfer.SilverSurfer::hasPower);
		suit("cyborg", p -> com.projecthero.mod.cyborg.Cyborg.hasPower(p) && !com.projecthero.mod.cyborg.Cyborg.hologram(p));
		suit("vision", p -> com.projecthero.mod.vision.Vision.hasPower(p) && !com.projecthero.mod.vision.Vision.hologram(p));
	}

	// ---------------------------------------------------------------- asking

	/** The hero {@code p} is dressed as right now (just the name), or null for nobody. Both sides. */
	public static @Nullable Component heroName(Player p) {
		Shown s = shown(p);
		return s == null ? null : s.name();
	}

	/** Both sides: a client reads what the server sent; the server works it out now. */
	public static @Nullable Shown shown(Player p) {
		if (p.level().isClientSide) {
			return p.getAttached(SHOWN);
		}
		if (p.isDeadOrDying() && DIED_CLOAKED.contains(p.getUUID())) {
			return null;
		}
		Shown now = workOut(p);
		// killed: whatever the death does to the suit, he died as (and stays, until he respawns) who he was
		return now == null && p.isDeadOrDying() && HeroConfig.get().heroNames ? LAST.get(p.getUUID()) : now;
	}

	private static @Nullable Shown workOut(Player p) {
		if (!HeroConfig.get().heroNames) {
			return null;
		}
		Component secret = com.projecthero.mod.miraculous.MiraculousShowExtras.heroName(p); // v0.16.7: a transformed Miraculous holder
		if (secret == null) {
			secret = com.projecthero.mod.omnitrix.Omnitrix.alienName(p); // v0.17.2: a Ben 10 alien
		}
		if (secret == null) {
			secret = com.projecthero.mod.saiyan.potara.Potara.fusedName(p); // v0.18.2: a Potara fusion (Goku + Vegeta = Gogeta)
		}
		if (secret != null) {
			return new Shown(secret, true);
		}
		for (Suit s : SUITS) {
			Shown name = s.worn().apply(p);
			if (name != null) {
				return name;
			}
		}
		return null;
	}

	/**
	 * What {@code getDisplayName} answers. {@code own} is vanilla's answer: a suit takes its place under the same team colours and
	 * keeps its click, hover (the account name) and shift-click; a worn title goes in front.
	 */
	public static Component displayName(Player p, Component own) {
		Shown s = shown(p);
		if (s != null && s.bare()) {
			return s.name();
		}
		Component base = s == null ? own : PlayerTeam.formatNameForTeam(p.getTeam(), s.name()).withStyle(style -> style.applyTo(own.getStyle()));
		return HeroTitles.titled(p, base).orElse(base);
	}

	/** What the tab list shows, or {@code own} (null: the client writes the account name itself). */
	public static @Nullable Component tabName(ServerPlayer p, @Nullable Component own) {
		Shown s = shown(p);
		if (s != null && s.bare()) {
			return s.name();
		}
		Component base = s == null ? own : PlayerTeam.formatNameForTeam(p.getTeam(), s.name());
		return HeroTitles.titled(p, base == null ? p.getName() : base).orElse(base);
	}

	// ---------------------------------------------------------------- telling everybody

	public static void initialize() {
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p && com.projecthero.mod.ironman.SuitCloak.hides(p)) {
				DIED_CLOAKED.add(p.getUUID());
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(HeroNames::tick));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			LAST.remove(handler.player.getUUID());
			DIED_CLOAKED.remove(handler.player.getUUID());
			TAB.remove(handler.player.getUUID());
		});
	}

	/** Once a tick per player: sends the name and the tab list entry when (and only when) they changed. Public for the gametests. */
	public static void tick(ServerPlayer p) {
		if (!p.isDeadOrDying()) {
			DIED_CLOAKED.remove(p.getUUID());
		}
		Shown now = shown(p);
		if (now == null) {
			LAST.remove(p.getUUID());
		} else {
			LAST.put(p.getUUID(), now);
		}
		if (!java.util.Objects.equals(now, p.getAttached(SHOWN))) {
			p.setAttached(SHOWN, now);
		}
		Component tab = now == null ? null : tabName(p, null);
		Component was = tab == null ? TAB.remove(p.getUUID()) : TAB.put(p.getUUID(), tab);
		if (!java.util.Objects.equals(tab, was)) {
			refreshTabList(p.server, p);
		}
	}

	private static void refreshTabList(MinecraftServer server, ServerPlayer p) {
		server.getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(
				EnumSet.of(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME), List.of(p)));
	}

	/** Every suit's id, in the order they are asked (the tests check none is listed twice). */
	public static List<String> suitIds() {
		return SUITS.stream().map(Suit::id).toList();
	}

	public static void clearSessionState() {
		LAST.clear();
		DIED_CLOAKED.clear();
		TAB.clear();
	}
}
