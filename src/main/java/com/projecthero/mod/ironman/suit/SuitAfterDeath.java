package com.projecthero.mod.ironman.suit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.HulkbusterHealth;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSuitTicker;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.EraOneAttache;
import com.projecthero.mod.ironman.ability.era1.EraOneEject;
import com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves;
import com.projecthero.mod.ironman.ability.era1.SentryShiftC;
import com.projecthero.mod.ironman.crate.StandingSuitEntity;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.LeftSuitEntity;
import com.projecthero.mod.ironman.gear.KeptOnDeath;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.waypoint.WaypointMod;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.11 (user: "when the player dies the armour goes into sentry mode or its suitcase form or whatever and loses like 25% integrity ... so
 * the armour stays by where you died but it also takes damage and also doesnt get destroyed completely"): the suit somebody dies in comes
 * off there, with keepInventory or without. {@link #LOSS} of its integrity goes (the hit that killed them is not counted on top), and at
 * least {@link #FLOOR} is always left, so it can be worn again at once.
 *
 * <p>A suit with a Sentry Mode stands there in Stay, the Mk I, II and IV stand as after their eject, the Mk III and V lie there as their case,
 * a nanotech suit as its chest unit, and odd pieces in a heap ({@link LeftSuitEntity}: nothing destroys it, only its owner takes it). In the
 * air it comes down; over lava, the void or in a wall it goes to the nearest safe ground. With none near, or in a place that does not last (an
 * arena, the orbit), it comes back with the player ({@link KeptOnDeath}). Everything happens in the one tick of the death, before anything
 * drops, so the suit is only ever in one place. A Hulkbuster's pilot does not die ({@code HulkbusterShield#refusesDeath}).
 */
public final class SuitAfterDeath {
	public static final float LOSS = 0.25f, FLOOR = 0.10f;
	/** How far round the place safe ground is looked for, and how far up and down there. Straight down there is no limit. */
	private static final int ROUND = 12, UP = 8, DOWN = 48;
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	/** The hit being worked out: what the worn suit had before it. */
	private record Hit(long tick, String suit, float before) {
	}

	private static final Map<UUID, Hit> HITS = new ConcurrentHashMap<>();

	private SuitAfterDeath() {
	}

	public static void initialize() {
		ServerPlayerEvents.AFTER_RESPAWN.register(KeptOnDeath.RESPAWNED, (old, now, alive) -> tell(now));
	}

	public static void clearSessionState() {
		HITS.clear();
	}

	/** Every hit on a player in a suit, before the suit loses anything to it ({@code LivingEntityIronManHullMixin}). */
	public static void hit(ServerPlayer p) {
		String suit = IronManArmor.wornSuitId(p);
		if (suit != null) {
			HITS.put(p.getUUID(), new Hit(p.level().getGameTime(), suit, IronManEnergy.integrity(p, suit)));
		}
	}

	/** What is left of a suit that had {@code before}. */
	public static float left(float before, float max) {
		return Math.max(FLOOR * max, before - LOSS * max);
	}

	/** They really died (nothing can stop it any more), and nothing has dropped yet. */
	public static void died(ServerPlayer p) {
		EmergencyExit.forget(p.getUUID());
		Hit hit = HITS.remove(p.getUUID());
		Map<String, NonNullList<ItemStack>> worn = new LinkedHashMap<>();
		for (int i = 0; i < 4; i++) {
			if (p.getItemBySlot(SLOTS[i]).getItem() instanceof IronManArmorItem a) {
				worn.computeIfAbsent(a.suitId(), k -> NonNullList.withSize(4, ItemStack.EMPTY)).set(i, p.getItemBySlot(SLOTS[i]).copy());
			}
		}
		if (worn.isEmpty()) {
			return;
		}
		ServerLevel level = p.serverLevel();
		Vec3 spot = spot(p);
		worn.forEach((suitId, pieces) -> {
			float max = IronManEnergy.maxIntegrity(suitId), energy = IronManEnergy.energy(p, suitId), now = IronManEnergy.integrity(p, suitId);
			boolean killedInIt = hit != null && hit.suit().equals(suitId) && hit.tick() == level.getGameTime();
			float before = killedInIt ? Math.max(now, hit.before()) : now, left = left(before, max);
			IronManSuit suit = IronManSuits.byId(suitId);
			if (suit != null) {
				IronManSuitTicker.onDisabled(p, suit);
			}
			for (int i = 0; i < 4; i++) {
				if (!pieces.get(i).isEmpty()) {
					p.setItemSlot(SLOTS[i], ItemStack.EMPTY);
					IronManEnergy.stampStack(pieces.get(i), energy, left);
				}
			}
			if (HulkbusterHealth.has(suitId) && !pieces.get(1).isEmpty()) {
				HulkbusterHealth.struck(pieces.get(1), before, left, null, p.getRandom());
			}
			IronManEnergy.setIntegrity(p, suitId, left);
			int percent = Math.round(100f * left / Math.max(1f, max));
			Component name = suit == null ? Component.literal(suitId) : Component.translatable(suit.nameKey());
			if (com.projecthero.mod.ironman.endosym.EndoSymSuit.left(p, suitId, pieces, spot)) { // the living Mk XVIII lets go of them and stands guard there
				Vec3 at = spot == null ? p.position() : spot;
				note(p, Component.translatable("message.projecthero.ironman.death.left", name, floor(at.x), floor(at.y), floor(at.z), percent));
			} else if (spot != null && leave(p, level, suitId, pieces, spot, left)) {
				note(p, Component.translatable("message.projecthero.ironman.death.left", name, floor(spot.x), floor(spot.y), floor(spot.z), percent));
			} else {
				giveBack(p, suitId, pieces);
				note(p, Component.translatable("message.projecthero.ironman.death.back", name, percent));
			}
		});
		p.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		TonyStark.setActiveSuit(p, "");
	}

	private static int floor(double v) {
		return net.minecraft.util.Mth.floor(v);
	}

	private static boolean whole(List<ItemStack> pieces) {
		return pieces.stream().noneMatch(ItemStack::isEmpty);
	}

	/** Leave the suit at {@code spot} in its own form. False if nothing could be put there. */
	private static boolean leave(ServerPlayer p, ServerLevel level, String suitId, NonNullList<ItemStack> pieces, Vec3 spot, float left) {
		float yaw = p.getYRot();
		if (whole(pieces)) {
			if (EraOneMk7Moves.MODE_SENTRY_SUITS.contains(suitId) || SentryShiftC.owns(suitId)) {
				if (IronManSentryEntity.standAgain(p, suitId, pieces, spot.add(0, 0.9, 0), yaw, left) != null) {
					return true;
				}
			} else if (EraOneEject.standsAfterEject(suitId)) {
				StandingSuitEntity stand = StandingSuitEntity.spawn(level, spot, yaw, p.getUUID(), pieces);
				if (level.getEntity(stand.getUUID()) == stand) {
					stand.adoptFallenDome(p);
					return true;
				}
			} else if (EraOneAttache.folds(suitId)) {
				return LeftSuitEntity.leave(level, spot, yaw, p.getUUID(), List.of(EraOneAttache.makeCase(pieces, p.getUUID(), suitId)));
			}
		}
		return LeftSuitEntity.leave(level, spot, yaw, p.getUUID(), pieces.stream().filter(s -> !s.isEmpty()).toList());
	}

	private static void giveBack(ServerPlayer p, String suitId, NonNullList<ItemStack> pieces) {
		if (whole(pieces) && EraOneAttache.folds(suitId) && !EraOneMk7Moves.MODE_SENTRY_SUITS.contains(suitId)) {
			KeptOnDeath.keep(p, EraOneAttache.makeCase(pieces, p.getUUID(), suitId));
			return;
		}
		pieces.forEach(s -> KeptOnDeath.keep(p, s));
	}

	// ------------------------------------------------------------------ where

	/** Is this a world that stays? The game's own, other mods', and space. Not the mod's arenas and dream places. */
	public static boolean lasting(ResourceKey<Level> dim) {
		return !ProjectHeroMod.MOD_ID.equals(dim.location().getNamespace()) || SpaceDimensions.isSpace(dim) || SpaceDimensions.isPlanet(dim);
	}

	/** Where the suit goes: by the place they died, or where they last stood on firm ground if that place is lost. Null = it comes back with them. */
	private static Vec3 spot(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		if (!lasting(level.dimension())) {
			return null;
		}
		Vec3 spot = p.getY() < level.getMinBuildHeight() ? null : spot(level, p.position());
		return spot != null ? spot : spot(level, Vec3.atBottomCenterOf(WaypointMod.grave(p)));
	}

	/** The nearest safe place to stand: straight down from {@code at} if that is safe, else round about. Null if there is none. */
	public static Vec3 spot(ServerLevel level, Vec3 at) {
		BlockPos from = BlockPos.containing(at);
		if (!level.isLoaded(from)) {
			return null;
		}
		for (int y = Math.min(from.getY() + 1, level.getMaxBuildHeight() - 1); y > level.getMinBuildHeight(); y--) { // (+1: on a slab, the block they are in is the slab)
			BlockPos b = new BlockPos(from.getX(), y, from.getZ());
			Vec3 feet = stands(level, b, at.x, at.z);
			if (feet == null) {
				feet = stands(level, b, from.getX() + 0.5, from.getZ() + 0.5);
			}
			if (feet != null) {
				return feet;
			}
			BlockPos under = b.below();
			if (!level.getBlockState(under).getCollisionShape(level, under).isEmpty() || level.getFluidState(under).is(FluidTags.LAVA)) {
				break; // it would come down on something that won't do
			}
		}
		Vec3 best = null;
		double near = Double.MAX_VALUE;
		int top = Math.min(from.getY() + UP, level.getMaxBuildHeight() - 2), low = Math.max(from.getY() - DOWN, level.getMinBuildHeight() + 1);
		for (int dx = -ROUND; dx <= ROUND; dx++) {
			for (int dz = -ROUND; dz <= ROUND; dz++) {
				for (int y = top; y >= low; y--) {
					BlockPos b = new BlockPos(from.getX() + dx, y, from.getZ() + dz);
					double d = b.distSqr(from);
					Vec3 feet = d < near && level.isLoaded(b) ? stands(level, b, b.getX() + 0.5, b.getZ() + 0.5) : null;
					if (feet != null) {
						near = d;
						best = feet;
					}
				}
			}
		}
		return best;
	}

	/** Standing in {@code b}, on the block under it: where the feet are, or null. Firm ground (slabs and farmland too), room, and nothing that burns. */
	private static Vec3 stands(ServerLevel level, BlockPos b, double x, double z) {
		BlockPos under = b.below();
		BlockState ground = level.getBlockState(under);
		VoxelShape shape = ground.getCollisionShape(level, under);
		if (shape.isEmpty() || ground.is(Blocks.MAGMA_BLOCK) || ground.is(BlockTags.CAMPFIRES)) {
			return null;
		}
		AABB box = shape.bounds();
		if (box.maxY > 1.0 || box.getXsize() < 0.9 || box.getZsize() < 0.9) {
			return null; // fences, walls, cactus, chains
		}
		for (BlockPos in : new BlockPos[] { under, b, b.above() }) {
			if (level.getFluidState(in).is(FluidTags.LAVA) || level.getBlockState(in).is(BlockTags.FIRE)) {
				return null;
			}
		}
		double y = under.getY() + box.maxY;
		return level.noCollision(new AABB(x - 0.3, y, z - 0.3, x + 0.3, y + 1.9, z + 0.3).deflate(0.01)) ? new Vec3(x, y, z) : null;
	}

	// ------------------------------------------------------------------ after the respawn

	private static void note(ServerPlayer p, Component line) {
		List<Component> all = new ArrayList<>(p.getAttachedOrElse(ModAttachments.LEFT_SUIT_NOTE, List.of()));
		all.add(line);
		p.setAttached(ModAttachments.LEFT_SUIT_NOTE, List.copyOf(all));
	}

	/** Where the suit is and what is left of it, in chat, so it can be read again. */
	private static void tell(ServerPlayer p) {
		List<Component> all = p.getAttachedOrElse(ModAttachments.LEFT_SUIT_NOTE, List.of());
		p.removeAttached(ModAttachments.LEFT_SUIT_NOTE);
		all.forEach(line -> p.sendSystemMessage(line.copy().withStyle(ChatFormatting.AQUA)));
	}
}
