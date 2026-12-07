package com.projecthero.mod.space.moonfolk;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.village.MoonVillageSounds;
import com.projecthero.mod.space.village.MoonVillages;

import it.unimi.dsi.fastutil.ints.IntList;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.LodestoneTracker;

/**
 * v0.18.2: the Elder's quest. It belongs to the player, not to a village or an Elder: any village's Elder knows how far you are, and
 * nobody else's progress touches yours.
 *
 * <pre>
 *   trade {@link #TRUST_NEEDED} times    each trade +1 trust; hitting a Moonfolk -2, killing one -5
 *   bring the three {@link #ITEMS}       together or one by one; the Elder keeps count
 *   get the Bone Horn and a Maw Compass  both replaced free for as long as you like
 *   bossBeaten                           prices drop for good, and the next village you enter throws a party
 * </pre>
 */
public final class MoonfolkQuest {
	public static final int TRUST_NEEDED = 9, HIT_COST = 2, KILL_COST = 5;
	/** What the Elder asks for (registered by the Moon's mob code). */
	public static final List<String> ITEMS = List.of("lurker_claw", "astronaut_log", "hollow_mask");
	public static final int ALL_GIVEN = (1 << ITEMS.size()) - 1;

	/**
	 * @param given the quest items handed over, one bit each
	 * @param party the next village owes this player a party
	 */
	public record State(int trust, int given, boolean horn, boolean beaten, boolean party) {
		public static final State NEW = new State(0, 0, false, false, false);
		public static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.optionalFieldOf("trust", 0).forGetter(State::trust),
				Codec.INT.optionalFieldOf("given", 0).forGetter(State::given),
				Codec.BOOL.optionalFieldOf("horn", false).forGetter(State::horn),
				Codec.BOOL.optionalFieldOf("beaten", false).forGetter(State::beaten),
				Codec.BOOL.optionalFieldOf("party", false).forGetter(State::party)).apply(i, State::new));

		public State trusted(int change) {
			return new State(Math.max(0, Math.min(TRUST_NEEDED, trust + change)), given, horn, beaten, party);
		}

		/** With these items handed over too; the third one earns the horn. */
		public State handed(int bits) {
			int g = (given | bits) & ALL_GIVEN;
			return new State(trust, g, horn || g == ALL_GIVEN, beaten, party);
		}

		/** Will the Elder talk about the thing below? Once they gave you the horn, always. */
		public boolean welcome() {
			return horn || beaten || trust >= TRUST_NEEDED;
		}
	}

	private static final AttachmentType<State> STATE = AttachmentRegistry.create(ProjectHeroMod.id("moonfolk_quest"),
			b -> b.persistent(State.CODEC).copyOnDeath());

	/** What each player's tracker last showed (cleared in ServerStateReset). */
	private static final Map<UUID, MoonfolkNet.Info> SHOWN = new HashMap<>();

	private MoonfolkQuest() {
	}

	static void initialize() {
		MoonfolkNet.initialize();
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> SHOWN.remove(h.player.getUUID()));
	}

	static void clearSessionState() {
		SHOWN.clear();
	}

	public static State state(ServerPlayer p) {
		return p.getAttachedOrElse(STATE, State.NEW);
	}

	public static void set(ServerPlayer p, State s) {
		p.setAttached(STATE, s);
	}

	// ------------------------------------------------------------------ trust

	static void traded(ServerPlayer p) {
		State old = state(p), now = old.trusted(1);
		if (now.trust() == old.trust()) {
			return;
		}
		set(p, now);
		if (now.trust() == TRUST_NEEDED && !now.horn()) {
			p.sendSystemMessage(Component.translatable("message.projecthero.moonfolk.trusted").withStyle(ChatFormatting.AQUA));
			p.playNotifySound(MoonVillageSounds.FOLK_CHEER, SoundSource.NEUTRAL, 0.8f, 1f);
		} else if (!now.horn()) {
			p.displayClientMessage(Component.translatable("message.projecthero.moonfolk.trust", now.trust(), TRUST_NEEDED).withStyle(ChatFormatting.AQUA), true);
		}
	}

	static void wronged(ServerPlayer p, boolean killed) {
		State old = state(p), now = old.trusted(killed ? -KILL_COST : -HIT_COST);
		if (now.trust() != old.trust()) {
			set(p, now);
			p.displayClientMessage(Component.translatable("message.projecthero.moonfolk.trust_lost", now.trust(), TRUST_NEEDED).withStyle(ChatFormatting.RED), true);
		}
	}

	// ------------------------------------------------------------------ the Elder

	private static Item item(int i) {
		return BuiltInRegistries.ITEM.getOptional(ProjectHeroMod.id(ITEMS.get(i))).orElse(Items.AIR);
	}

	private static boolean has(Container c, Item item) {
		return item != Items.AIR && c.hasAnyMatching(s -> s.is(item));
	}

	/** The quest items in a player's pockets, one bit each. */
	static int carried(ServerPlayer p) {
		int bits = 0;
		for (int i = 0; i < ITEMS.size(); i++) {
			bits |= has(p.getInventory(), item(i)) ? 1 << i : 0;
		}
		return bits;
	}

	private static boolean lostHorn(ServerPlayer p) {
		return state(p).horn() && !has(p.getInventory(), MoonfolkItems.BONE_HORN) && !has(p.getEnderChestInventory(), MoonfolkItems.BONE_HORN);
	}

	private static MoonfolkNet.Info info(ServerPlayer p, int elder) {
		State s = state(p);
		return new MoonfolkNet.Info(elder, true, s.trust(), s.given(), carried(p), (s.horn() ? MoonfolkNet.Info.HORN : 0)
				| (s.beaten() ? MoonfolkNet.Info.BEATEN : 0) | (lostHorn(p) ? MoonfolkNet.Info.LOST_HORN : 0));
	}

	/** Opens (or refreshes) the Elder's screen. */
	static void talk(ServerPlayer p, MoonfolkEntity elder) {
		MoonfolkNet.send(p, info(p, elder.getId()));
	}

	/** A button on the Elder's screen: checked again here, whatever the client says. */
	static void act(ServerPlayer p, int id, int action) {
		if (!(p.level().getEntity(id) instanceof MoonfolkEntity e) || e.job() != MoonfolkJob.ELDER || !e.isAlive() || p.isSpectator() || e.distanceToSqr(p) > 100
				|| !state(p).welcome() || e.refuses(p)) {
			return;
		}
		boolean horn = state(p).horn();
		if (action == MoonfolkNet.Action.HAND_OVER && !horn) {
			handOver(p, e);
		} else if (action == MoonfolkNet.Action.MAP && horn) {
			compass(p);
		} else if (action == MoonfolkNet.Action.HORN && lostHorn(p)) {
			give(p, new ItemStack(MoonfolkItems.BONE_HORN));
		}
		talk(p, e);
	}

	static void handOver(ServerPlayer p, MoonfolkEntity e) {
		int bits = carried(p) & ~state(p).given();
		if (bits == 0) {
			return;
		}
		for (int i = 0; i < ITEMS.size(); i++) {
			if ((bits >> i & 1) != 0) {
				Item it = item(i);
				p.getInventory().clearOrCountMatchingItems(s -> s.is(it), 1, p.inventoryMenu.getCraftSlots());
			}
		}
		State now = state(p).handed(bits);
		set(p, now);
		e.playSound(MoonVillageSounds.FOLK_YES, 1f, 0.8f);
		if (now.horn()) {
			give(p, new ItemStack(MoonfolkItems.BONE_HORN));
			p.sendSystemMessage(Component.translatable("message.projecthero.moonfolk.horn").withStyle(ChatFormatting.AQUA));
			compass(p);
		}
	}

	private static void give(ServerPlayer p, ItemStack s) {
		p.getInventory().placeItemBackInInventory(s);
	}

	/** A compass to the nearest Maw. Where the Maws are is worked out from the seed, so this is instant. */
	private static void compass(ServerPlayer p) {
		BlockPos at = MoonMaw.nearest(p.serverLevel(), p.blockPosition());
		if (at == null) {
			p.sendSystemMessage(Component.translatable("message.projecthero.moonfolk.no_maw").withStyle(ChatFormatting.GRAY));
			return;
		}
		p.getInventory().clearOrCountMatchingItems(MoonfolkQuest::isMawCompass, -1, p.inventoryMenu.getCraftSlots()); // one each
		give(p, mawCompass(at));
		double dx = at.getX() - p.getX(), dz = at.getZ() - p.getZ();
		p.sendSystemMessage(Component.translatable("message.projecthero.moonfolk.compass", Math.round(Math.sqrt(dx * dx + dz * dz) / 10) * 10)
				.withStyle(ChatFormatting.AQUA));
	}

	public static ItemStack mawCompass(BlockPos at) {
		ItemStack s = new ItemStack(Items.COMPASS);
		s.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(GlobalPos.of(SpaceDimensions.MOON, at)), false));
		s.set(DataComponents.CUSTOM_NAME, Component.translatable("item.projecthero.maw_compass").withStyle(x -> x.withItalic(false).withColor(ChatFormatting.AQUA)));
		s.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable("item.projecthero.maw_compass.desc").withStyle(ChatFormatting.GRAY))));
		return s;
	}

	public static boolean isMawCompass(ItemStack s) {
		Component n = s.get(DataComponents.CUSTOM_NAME);
		return s.is(Items.COMPASS) && n != null && n.getContents() instanceof TranslatableContents c && c.getKey().equals("item.projecthero.maw_compass");
	}

	// ------------------------------------------------------------------ the boss is dead

	/** See {@link MoonVillages#bossBeaten}. */
	public static void bossBeaten(ServerPlayer p) {
		State s = state(p);
		set(p, new State(TRUST_NEEDED, s.given(), s.horn(), true, true));
		p.sendSystemMessage(Component.translatable("message.projecthero.moonfolk.beaten").withStyle(ChatFormatting.GOLD));
	}

	private static void party(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		List<MoonfolkEntity> folk = level.getEntitiesOfClass(MoonfolkEntity.class, p.getBoundingBox().inflate(60, 40, 60));
		if (folk.isEmpty()) {
			return; // nobody about yet: next time round
		}
		State s = state(p);
		set(p, new State(s.trust(), s.given(), s.horn(), s.beaten(), false));
		p.sendSystemMessage(Component.translatable("message.projecthero.moonfolk.party").withStyle(ChatFormatting.GOLD));
		p.playNotifySound(MoonVillageSounds.FOLK_CHEER, SoundSource.NEUTRAL, 1f, 1f);
		for (int i = 0; i < folk.size(); i++) {
			MoonfolkEntity e = folk.get(i);
			e.cheer(900);
			if (i < 8) {
				rocket(level, e, i);
			}
		}
	}

	/** A harmless little rocket from someone's hand, if there is a high roof over them. */
	static void rocket(ServerLevel level, MoonfolkEntity e, int i) {
		for (int y = 3; y < 15; y++) {
			if (!level.getBlockState(e.blockPosition().above(y)).isAir()) {
				return;
			}
		}
		ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
		rocket.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(new FireworkExplosion(i % 2 == 0 ? FireworkExplosion.Shape.LARGE_BALL
				: FireworkExplosion.Shape.BURST, IntList.of(0x7CF0FF, 0xFFD27A), IntList.of(0xF2F6FF), true, true))));
		level.addFreshEntity(new FireworkRocketEntity(level, e.getX(), e.getY() + 2.4, e.getZ(), rocket));
	}

	// ------------------------------------------------------------------ the tracker

	static void tick(ServerPlayer p) {
		MoonfolkNet.Info old = SHOWN.getOrDefault(p.getUUID(), MoonfolkNet.Info.NONE);
		boolean inside = MoonVillages.hasAir(p.serverLevel(), p.getX(), p.getY(), p.getZ());
		if (!inside && !old.inside()) {
			return;
		}
		MoonfolkNet.Info now = inside ? info(p, 0) : MoonfolkNet.Info.NONE;
		if (!now.equals(old)) {
			SHOWN.put(p.getUUID(), now);
			MoonfolkNet.send(p, now);
		}
		if (inside && state(p).party()) {
			party(p);
		}
	}
}
