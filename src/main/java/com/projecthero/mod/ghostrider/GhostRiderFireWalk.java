package com.projecthero.mod.ghostrider;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ghostrider.data.GhostRiderState;
import com.projecthero.mod.ghostrider.network.GhostRiderFxPayload;
import com.projecthero.mod.hero.power.SafeTeleport;
import com.projecthero.mod.space.mars.trials.TrialsGuard;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shift+V: <b>Fire Walk</b>. He steps into a fire beside him and out of another one he can see, the one nearest his crosshair. A
 * burning creature is a fire too: he steps out next to it. Same dimension only, only onto solid ground with room for him, never through a
 * wall, and never into one of this mod's buildings from outside it (a dungeon's door stays shut).
 */
public final class GhostRiderFireWalk {
	private record Walk(Vec3 to, long start) {
	}

	private record Way(BlockPos at, double off) {
	}

	private static final Map<UUID, Walk> WALKS = new ConcurrentHashMap<>();

	private GhostRiderFireWalk() {
	}

	static void clearSessionState() {
		WALKS.clear();
	}

	static void clear(ServerPlayer p) {
		WALKS.remove(p.getUUID());
	}

	public static boolean walking(ServerPlayer p) {
		return WALKS.containsKey(p.getUUID());
	}

	private static boolean fire(BlockState s) {
		return s.is(BlockTags.FIRE) || s.is(BlockTags.CAMPFIRES) && s.hasProperty(CampfireBlock.LIT) && s.getValue(CampfireBlock.LIT);
	}

	public static void walk(ServerPlayer p) {
		if (walking(p) || !GhostRider.canAct(p) || GhostRiderJudgement.busy(p) || GhostRiderChain.busy(p)) {
			return;
		}
		if (p.isPassenger()) {
			GhostRider.say(p, "message.projecthero.ghost_rider.cycle_busy", ChatFormatting.GRAY);
			return;
		}
		if (p.level().getBlockStates(p.getBoundingBox().inflate(1.0, 0.5, 1.0)).noneMatch(GhostRiderFireWalk::fire)) {
			GhostRider.say(p, "message.projecthero.ghost_rider.no_fire_here", ChatFormatting.GRAY);
			return;
		}
		if (TrialsGuard.blocksTravel(p)) {
			return;
		}
		Vec3 to = wayOut(p);
		if (to == null) {
			GhostRider.say(p, "message.projecthero.ghost_rider.no_fire_there", ChatFormatting.GRAY);
			return;
		}
		if (!GhostRiderAbilities.begin(p, GhostRiderAbilities.FIRE_WALK, GhostRiderConfig.FIRE_WALK_COST)) {
			return;
		}
		GhostRiderAbilities.cooldown(p, GhostRiderAbilities.FIRE_WALK, GhostRiderConfig.FIRE_WALK_COOLDOWN);
		GhostRider.setAnim(p, GhostRiderState.ANIM_FIRE_WALK);
		WALKS.put(p.getUUID(), new Walk(to, p.level().getGameTime()));
		blaze(p, p.position());
		GhostRiderAbilities.sound(p, SoundEvents.FIRECHARGE_USE, 1.0f, 0.6f);
	}

	/** Where he would come out, or null: the fires (and burning creatures) he can see, the nearest to his crosshair first. */
	public static Vec3 wayOut(ServerPlayer p) {
		ServerLevel level = GhostRiderAbilities.level(p);
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		double range = GhostRiderConfig.FIRE_WALK_RANGE;
		List<Way> ways = new ArrayList<>();
		BlockPos from = BlockPos.containing(eye);
		int r = (int) range;
		for (int cx = SectionPos.blockToSectionCoord(from.getX() - r); cx <= SectionPos.blockToSectionCoord(from.getX() + r); cx++) {
			for (int cz = SectionPos.blockToSectionCoord(from.getZ() - r); cz <= SectionPos.blockToSectionCoord(from.getZ() + r); cz++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
				if (chunk == null) {
					continue;
				}
				for (int i = 0; i < chunk.getSectionsCount(); i++) {
					int sy = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
					LevelChunkSection section = chunk.getSection(i);
					if (sy + 15 < from.getY() - r || sy > from.getY() + r || section.hasOnlyAir() || !section.maybeHas(GhostRiderFireWalk::fire)) {
						continue;
					}
					for (int k = 0; k < 4096; k++) {
						int x = k & 15, y = k >> 8, z = k >> 4 & 15;
						if (fire(section.getBlockState(x, y, z))) {
							add(ways, new BlockPos(SectionPos.sectionToBlockCoord(cx, x), sy + y, SectionPos.sectionToBlockCoord(cz, z)), eye, look, range);
						}
					}
				}
			}
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range), e -> e != p && e.isAlive() && e.isOnFire())) {
			add(ways, e.blockPosition(), eye, look, range);
		}
		ways.sort(Comparator.comparingDouble(Way::off));
		for (int i = 0; i < Math.min(ways.size(), GhostRiderConfig.FIRE_WALK_TRIES); i++) {
			BlockPos at = ways.get(i).at();
			if (seen(p, level, eye, at) && !closed(level, p, at)) {
				Vec3 out = landing(p, level, at);
				if (out != null) {
					return out;
				}
			}
		}
		return null;
	}

	private static void add(List<Way> ways, BlockPos at, Vec3 eye, Vec3 look, double range) {
		Vec3 d = Vec3.atCenterOf(at).subtract(eye);
		double len = d.length();
		if (len >= GhostRiderConfig.FIRE_WALK_NEAREST && len <= range) {
			double dot = d.scale(1 / len).dot(look);
			if (dot >= GhostRiderConfig.FIRE_WALK_AIM) {
				ways.add(new Way(at, 1 - dot + len * 1.0e-4));
			}
		}
	}

	private static boolean seen(ServerPlayer p, ServerLevel level, Vec3 eye, BlockPos at) {
		BlockHitResult hit = level.clip(new ClipContext(eye, Vec3.atCenterOf(at), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(at);
	}

	/** Room to stand in the fire itself or right beside it, on something solid. */
	private static Vec3 landing(ServerPlayer p, ServerLevel level, BlockPos fire) {
		Vec3 best = null;
		for (BlockPos q : BlockPos.betweenClosed(fire.offset(-1, -1, -1), fire.offset(1, 1, 1))) {
			Vec3 feet = Vec3.atBottomCenterOf(q);
			if ((best == null || feet.distanceToSqr(Vec3.atBottomCenterOf(fire)) < best.distanceToSqr(Vec3.atBottomCenterOf(fire)))
					&& level.getBlockState(q.below()).isFaceSturdy(level, q.below(), net.minecraft.core.Direction.UP) && SafeTeleport.isSafe(level, p, feet)
					&& !closed(level, p, q)) {
				best = feet;
			}
		}
		return best;
	}

	/** Inside one of this mod's structures that he is not in himself. */
	private static boolean closed(ServerLevel level, ServerPlayer p, BlockPos to) {
		StructureStart s = level.structureManager().getStructureWithPieceAt(to,
				h -> h.unwrapKey().map(k -> ProjectHeroMod.MOD_ID.equals(k.location().getNamespace())).orElse(false));
		return s.isValid() && !s.getBoundingBox().isInside(p.blockPosition());
	}

	private static void blaze(ServerPlayer p, Vec3 at) {
		ServerLevel level = GhostRiderAbilities.level(p);
		for (ServerPlayer who : level.players()) {
			for (int i = 0; i < (who == p ? 2 : 5); i++) { // (his own eyes stay clear of it)
				level.sendParticles(who, GhostRider.flame(p), false, at.x, at.y + 0.2 + i * 0.45, at.z, 14, 0.35 - i * 0.04, 0.2, 0.35 - i * 0.04, 0.04);
			}
			if (who != p) {
				level.sendParticles(who, ParticleTypes.LARGE_SMOKE, false, at.x, at.y + 1.0, at.z, 8, 0.3, 0.5, 0.3, 0.02);
			}
		}
	}

	static void tick(ServerPlayer p, long now) {
		Walk w = WALKS.get(p.getUUID());
		if (w == null) {
			return;
		}
		if (!GhostRider.canAct(p) || p.isPassenger() || now < w.start) {
			WALKS.remove(p.getUUID());
			return;
		}
		if (now - w.start < GhostRiderConfig.FIRE_WALK_TICKS) {
			return;
		}
		WALKS.remove(p.getUUID());
		Vec3 from = p.position();
		if (!SafeTeleport.tryTeleport(p, w.to)) {
			return; // (somebody walled it up in the meantime)
		}
		ServerLevel level = GhostRiderAbilities.level(p);
		blaze(p, from);
		blaze(p, w.to);
		GhostRiderFxPayload.send(level, GhostRiderFxPayload.ring(p), w.to, p.getYRot(), GhostRiderConfig.FIRE_WALK_RADIUS);
		level.playSound(null, from.x, from.y, from.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.7f, 0.7f);
		level.playSound(null, w.to.x, w.to.y, w.to.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.2f, 0.5f);
		for (LivingEntity e : GhostRiderCombat.within(p, w.to.add(0, 0.8, 0), GhostRiderConfig.FIRE_WALK_RADIUS, e -> GhostRiderCombat.isHostile(p, e))) {
			GhostRiderCombat.strike(p, e, w.to, GhostRiderConfig.FIRE_WALK_DAMAGE, 0.6, 0.25, 4);
		}
	}
}
