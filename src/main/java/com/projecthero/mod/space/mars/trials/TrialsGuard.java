package com.projecthero.mod.space.mars.trials;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.allmight.AllMight;
import com.projecthero.mod.hulk.Hulk;
import com.projecthero.mod.titanshifter.TitanShifter;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.space.mars.trials.place.TrialsPlan;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorStandItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ChorusFruitItem;
import net.minecraft.world.item.EndCrystalItem;
import net.minecraft.world.item.EnderpearlItem;
import net.minecraft.world.item.HangingEntityItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.level.Level;

/**
 * v0.18.2 Trials of Ares: no way to cheat out, no way to get stuck, nothing lost.
 * <ul>
 *   <li><b>The collar</b>: until a fighter stands in the arena their powers and machines are off ({@link PowerSuppression} plus a
 *       filter on this mod's key packets). Nothing is taken from the power itself.</li>
 *   <li><b>Leaving</b>: a captive can't change dimension ({@code TrialsDimensionMixin}); anything that moves them out of the rooms they
 *       belong in puts them back ({@link Trials#contain}).</li>
 *   <li><b>Death</b> never happens to a captive ({@code TrialsDeathMixin}): {@code /kill}, the void, a lost fight all end in
 *       {@link Trials#beaten}. No items drop, no respawn, hardcore worlds are safe.</li>
 *   <li><b>Damage</b> only counts while being hunted or fighting.</li>
 * </ul>
 */
public final class TrialsGuard {
	public static final int NONE = 0, HUNTED = 1, OUT_COLD = 2, PRISONER = 3, FIGHTER = 4, FALLEN = 5;

	/** What the player is to the Trials (the constants above), for everybody's client. Not saved: the truth is {@link TrialsData}. */
	public static final AttachmentType<Integer> STATE = AttachmentRegistry.create(ProjectHeroMod.id("mars_trials_state"),
			b -> b.syncWith(ByteBufCodecs.VAR_INT.cast(), AttachmentSyncPredicate.all()));
	/** Game time until which a net hangs on the player. */
	public static final AttachmentType<Long> NETTED = AttachmentRegistry.create(ProjectHeroMod.id("mars_trials_net"),
			b -> b.syncWith(ByteBufCodecs.VAR_LONG.cast(), AttachmentSyncPredicate.all()));

	/** The tag on every mob the Trials made. One without a place in {@link #LIVE} is left over from a crash and goes. */
	public static final String OURS = "projecthero_trials";
	private static final Set<UUID> LIVE = ConcurrentHashMap.newKeySet();
	/** Read by the packet filter on the network thread. */
	private static final Map<UUID, Integer> STATES = new ConcurrentHashMap<>();

	private TrialsGuard() {
	}

	static void clearSessionState() {
		LIVE.clear();
		STATES.clear();
	}

	static void adopt(Entity e) {
		LIVE.add(e.getUUID());
	}

	static void net(ServerPlayer p, int ticks) {
		p.setAttached(NETTED, p.level().getGameTime() + ticks);
	}

	public static boolean netted(Player p) {
		Long until = p.getAttached(NETTED);
		return until != null && until > p.level().getGameTime() && p.level().dimension() != TrialsPlan.TRIALS; // it's off when you wake
	}

	public static int state(Player p) {
		if (p.level().isClientSide()) {
			Integer s = p.getAttached(STATE);
			return s == null ? NONE : s;
		}
		return STATES.getOrDefault(p.getUUID(), NONE);
	}

	static void state(ServerPlayer p, int s) {
		Integer old = s == NONE ? STATES.remove(p.getUUID()) : STATES.put(p.getUUID(), s);
		Integer shown = p.getAttached(STATE);
		if ((shown == null ? NONE : shown) != s) {
			if (s == NONE) {
				p.removeAttached(STATE);
			} else {
				p.setAttached(STATE, s);
			}
		}
		if ((old != null && collar(old)) && !collar(s)) {
			PowerSuppression.release(p);
		}
		if ((old == null || !collar(old)) && collar(s) && here(p.level())) {
			standDown(p);
		}
	}

	/** Beaten, or back from a match: no dimension change comes to switch the powers off, so each one's own handler for that runs here. */
	private static void standDown(ServerPlayer p) {
		try {
			ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.invoker().afterChangeWorld(p, p.serverLevel(), p.serverLevel());
		} catch (RuntimeException e) {
			ProjectHeroMod.LOGGER.warn("[trials] a power didn't stand down for {}", p.getGameProfile().getName(), e);
		}
	}

	/**
	 * Taken, between matches and on the way out: back to their base form, each power through its own turn-back (so stowed armour comes back). The dimension-change handlers
	 * cover Max Steel, Symbiote, Green Lantern, Beast Boy, Raven, Starfire, the Great Ape, the Sentry's takeover and more; the rest are here.
	 * Worn suits that are only armour (Iron Man, Superman, Flash, Thor) stay on.
	 */
	public static void toBase(ServerPlayer p) {
		standDown(p);
		for (Step s : BASE) {
			try {
				s.back().accept(p);
			} catch (RuntimeException ex) {
				ProjectHeroMod.LOGGER.warn("[trials] {} didn't go back to base for {}", s.power(), p.getGameProfile().getName(), ex);
			}
		}
	}

	/** One power's turn-back. Add a line to {@link #BASE} for a new transformation. */
	private record Step(String power, java.util.function.Consumer<ServerPlayer> back) {
	}

	private static Step step(String power, java.util.function.Consumer<ServerPlayer> back) {
		return new Step(power, back);
	}

	private static final List<Step> BASE = List.of(
			step("Saiyan", p -> {
				com.projecthero.mod.saiyan.Saiyan.clearTransient(p); // a Great Ape first: powerDown refuses one
				com.projecthero.mod.saiyan.SaiyanForms.freshStart(p); // v0.18.7 (user): no Exhausted or staged recovery carried into a match
			}),
			step("Shazam", p -> com.projecthero.mod.shazam.Shazam.forceUntransform(p)),
			step("Sentry", p -> {
				if (com.projecthero.mod.sentry.Sentry.inTakeover(p)) {
					com.projecthero.mod.sentry.VoidTakeover.end(p, com.projecthero.mod.sentry.VoidTakeover.End.FORCED);
				}
				com.projecthero.mod.sentry.Sentry.leaveVoid(p);
			}),
			step("Omnitrix", p -> {
				if (com.projecthero.mod.omnitrix.Omnitrix.transformed(p)) {
					com.projecthero.mod.omnitrix.Omnitrix.revert(p, com.projecthero.mod.omnitrix.Omnitrix.Reason.SUPPRESSED);
				}
			}),
			step("Max Steel", p -> {
				if (com.projecthero.mod.maxsteel.MaxSteel.isTransformed(p)) {
					com.projecthero.mod.maxsteel.MaxSteel.clearTransient(p);
				}
			}),
			step("Miraculous", p -> {
				if (com.projecthero.mod.miraculous.Miraculous.transformed(p)) {
					com.projecthero.mod.miraculous.Miraculous.detransform(p, false);
				}
			}),
			step("Dino Charge", p -> {
				if (com.projecthero.mod.dinocharge.Rangers.transformed(p)) {
					com.projecthero.mod.dinocharge.Rangers.detransform(p); // v0.18.7
				}
			}),
			step("Stand", p -> {
				if (com.projecthero.mod.stand.Stands.summoned(p)) {
					com.projecthero.mod.stand.Stands.dismiss(p);
				}
			}),
			step("Symbiote", p -> {
				if (com.projecthero.mod.symbiote.Symbiote.isActive(p)) {
					com.projecthero.mod.symbiote.Symbiote.clearTransient(p);
				}
			}),
			step("Moon Knight", p -> {
				if (com.projecthero.mod.moonknight.MoonKnight.isTransformed(p)) {
					com.projecthero.mod.moonknight.MoonKnightTransform.suitDown(p, false);
				}
			}),
			step("Doom's Armour", com.projecthero.mod.doomarmour.DoomArmour::suitDown), // v0.18.11
			step("Black Panther", p -> {
				if (com.projecthero.mod.blackpanther.BlackPanther.suited(p)) {
					com.projecthero.mod.blackpanther.BlackPanther.suitDown(p);
				}
			}),
			step("Ghost Rider", p -> {
				if (com.projecthero.mod.ghostrider.GhostRider.transformed(p)) {
					com.projecthero.mod.ghostrider.GhostRider.revert(p);
				}
			}),
			step("Green Lantern", p -> {
				if (com.projecthero.mod.greenlantern.GreenLantern.isSuited(p)) {
					com.projecthero.mod.greenlantern.GreenLantern.clearTransient(p);
				}
			}),
			step("Beast Boy", p -> {
				if (com.projecthero.mod.beastboy.BeastBoy.morphed(p)) {
					com.projecthero.mod.beastboy.BeastBoy.toHuman(p);
				}
			}),
			step("Blue Beetle", p -> {
				if (com.projecthero.mod.bluebeetle.BlueBeetle.suited(p)) {
					com.projecthero.mod.bluebeetle.BlueBeetle.suitDown(p);
				}
			}),
			step("Nova", p -> {
				if (com.projecthero.mod.nova.Nova.suited(p)) {
					com.projecthero.mod.nova.Nova.suitDown(p);
				}
			}),
			step("Quirk", p -> com.projecthero.mod.quirk.Quirks.clearTransient(p)),
			step("giants", p -> smallAgain(p)));

	/** The giants that a new dimension doesn't change back. */
	private static void smallAgain(ServerPlayer p) {
		if (Hulk.isHulk(p)) {
			Hulk.revert(p, false);
		}
		if (TitanShifter.phase(p).insideForm()) {
			TitanShifter.forceEnd(p, false);
		}
		if (AllMight.isFullPower(p) && p.tickCount % 20 == 0) {
			AllMight.toggleForm(p);
		}
	}

	private static boolean collar(int s) {
		return s == OUT_COLD || s == PRISONER || s == FALLEN;
	}

	/** Powers off right now. */
	public static boolean collared(Player p) {
		return collar(state(p));
	}

	/** Every tick while collared. */
	static void collar(ServerPlayer p) {
		PowerSuppression.suppress(p, 5);
		smallAgain(p);
		if (!p.isCreative() && !p.isSpectator() && (p.getAbilities().mayfly || p.getAbilities().flying)) {
			p.getAbilities().mayfly = false;
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
		}
		if (p.isFallFlying()) {
			p.stopFallFlying();
		}
	}

	/** The packet filter (network thread): this mod's key and ability packets do nothing with a collar on. */
	public static boolean blocksPayload(ServerPlayer player, ResourceLocation id) {
		return player != null && id != null && ProjectHeroMod.MOD_ID.equals(id.getNamespace()) && collar(STATES.getOrDefault(player.getUUID(), NONE))
				&& !id.getPath().startsWith("squad_") && !id.getPath().startsWith("mars_trials_");
	}

	/** {@code TrialsDimensionMixin}: a captive stays. */
	public static boolean blocksTravel(ServerPlayer p) {
		if (Trials.moving() || state(p) == NONE || p.isCreative() || p.isSpectator()) {
			return false;
		}
		p.displayClientMessage(Component.translatable("projecthero.trials.no_escape").withStyle(ChatFormatting.DARK_RED), true);
		return true;
	}

	private static boolean here(Level level) {
		return level.dimension() == TrialsPlan.TRIALS;
	}

	static void initialize() {
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> !here(level) || player.isCreative());
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (!here(level) || player.isCreative()) {
				return InteractionResult.PASS;
			}
			if (level.getBlockState(hit.getBlockPos()).is(com.projecthero.mod.space.mars.trials.place.MarsTrialsBlocks.STEW_POT) && player.getFoodData().needsFood()) {
				return InteractionResult.PASS; // the stew comes before whatever they hold
			}
			Item item = player.getItemInHand(hand).getItem();
			// the chunks aren't saved: whatever went into a barrel, onto a campfire or into an item frame would be gone
			if (level.getBlockState(hit.getBlockPos()).hasBlockEntity()) {
				return InteractionResult.FAIL;
			}
			boolean puts = item instanceof BlockItem && !player.getItemInHand(hand).has(DataComponents.FOOD) || item instanceof BucketItem
					|| item instanceof HangingEntityItem || item instanceof ArmorStandItem || item instanceof MinecartItem || item instanceof EndCrystalItem;
			return puts ? InteractionResult.FAIL : InteractionResult.PASS;
		});
		UseItemCallback.EVENT.register((player, level, hand) -> {
			Item item = player.getItemInHand(hand).getItem();
			boolean stays = state(player) != NONE && state(player) != FIGHTER && (item instanceof ChorusFruitItem || item instanceof EnderpearlItem)
					|| here(level) && !player.isCreative() && (item instanceof BucketItem || item instanceof BoatItem);
			return stays ? InteractionResultHolder.fail(player.getItemInHand(hand)) : InteractionResultHolder.pass(player.getItemInHand(hand));
		});
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> collared(player) && entity instanceof Player ? InteractionResult.FAIL : InteractionResult.PASS);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayer p) {
				int s = state(p);
				if (s == NONE && Trials.justFreed(p)) {
					return source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
				}
				if (collar(s)) {
					return source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY); // /kill and the void end in beaten()
				}
				// a collared player's leftovers (a pet, a trap) hurt nobody
				return !(source.getEntity() instanceof ServerPlayer o && o != p && s != NONE && collared(o));
			}
			return !(source.getEntity() instanceof ServerPlayer o && here(o.level()) && state(o) == FALLEN);
		});
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (e instanceof Mob && e.getTags().contains(OURS) && !LIVE.contains(e.getUUID())) {
				Trials.later(level.getServer(), e::discard); // left behind by a crash or a stop
			}
		});
	}
}
