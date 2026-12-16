package com.projecthero.mod.hellgate.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Hell Gate: the {@link SoulChainAnchorBlock}'s watch. Every {@link #SCAN_EVERY} ticks it looks along its facing (to the
 * first block with a collision shape, at most {@link #RANGE}) at body height; the first survival player there is lashed --
 * {@link #DAMAGE} magic, Slowness III for {@link #SLOW_TICKS}, pulled {@link #PULL} toward the anchor -- and the anchor rests
 * {@link #REST_TICKS}. No saved state.
 */
public class SoulChainAnchorBlockEntity extends BlockEntity {
	public static final int RANGE = 9;
	public static final int SCAN_EVERY = 4;
	public static final int REST_TICKS = 50;
	public static final float DAMAGE = 4f;
	public static final int SLOW_TICKS = 40;
	public static final double PULL = 0.75;

	private int rest;

	public SoulChainAnchorBlockEntity(BlockPos pos, BlockState state) {
		super(HellGateBlocks.ANCHOR_BE, pos, state);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, SoulChainAnchorBlockEntity be) {
		if (!(level instanceof ServerLevel server)) {
			return;
		}
		if (be.rest > 0) {
			be.rest--;
			return;
		}
		if ((server.getGameTime() + pos.asLong()) % SCAN_EVERY != 0) {
			return;
		}
		if (server.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, RANGE + 4, false) == null) {
			return;
		}
		ServerPlayer hit = lash(server, pos, state);
		if (hit != null) {
			be.rest = REST_TICKS;
		}
	}

	/** How far the anchor sees (to the first solid block). */
	public static int reach(ServerLevel level, BlockPos pos, Direction facing) {
		int n = 0;
		BlockPos.MutableBlockPos m = pos.mutable();
		for (int i = 1; i <= RANGE; i++) {
			m.move(facing);
			if (!level.getBlockState(m).getCollisionShape(level, m).isEmpty()) {
				break;
			}
			n = i;
		}
		return n;
	}

	/** The watched box (at the anchor's own height and the block below: an anchor at head height still catches a crouch). */
	public static AABB watch(ServerLevel level, BlockPos pos, Direction facing) {
		int n = reach(level, pos, facing);
		if (n == 0) {
			return null;
		}
		Vec3 a = Vec3.atCenterOf(pos.relative(facing));
		Vec3 b = Vec3.atCenterOf(pos.relative(facing, n));
		return new AABB(a, b).inflate(0.45, 0.0, 0.45).expandTowards(0, -0.5, 0).inflate(0, 0.3, 0);
	}

	/** Lashes the first survival player crossing the line. Returns the player, or null. */
	public static ServerPlayer lash(ServerLevel level, BlockPos pos, BlockState state) {
		Direction facing = state.getValue(SoulChainAnchorBlock.FACING);
		AABB box = watch(level, pos, facing);
		if (box == null) {
			return null;
		}
		for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box, p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
			Vec3 from = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(facing.getNormal()).scale(0.55));
			Vec3 to = p.position().add(0, p.getBbHeight() * 0.55, 0);
			double len = from.distanceTo(to);
			for (double d = 0; d <= len; d += 0.35) {
				Vec3 at = from.add(to.subtract(from).normalize().scale(d));
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
				if (((int) (d / 0.35)) % 3 == 0) {
					level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
				}
			}
			level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.5f, 0.6f);
			level.playSound(null, p.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 1.2f, 0.7f);
			p.hurt(level.damageSources().magic(), DAMAGE);
			p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOW_TICKS, 2));
			Vec3 pull = from.subtract(p.position()).multiply(1, 0, 1).normalize().scale(PULL);
			p.setDeltaMovement(p.getDeltaMovement().add(pull.x, 0.25, pull.z));
			p.hurtMarked = true;
			return p;
		}
		return null;
	}
}
