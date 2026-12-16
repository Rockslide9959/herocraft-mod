package com.projecthero.mod.leviathan.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: a Riptide Vent's breath. A {@link #CYCLE}-tick loop (offset by the vent's position so neighbours take turns):
 * {@link #WARN} ticks of a thin bubble stream, then {@link #SURGE} ticks shoving every living thing in the strip in
 * front of it ({@link #RANGE} long, 3 wide, 3 high) along its facing ({@link #PUSH} a tick, at most {@link #MAX_SPEED}),
 * then rest. Only runs with a player within 24. Nothing is saved.
 */
public class RiptideVentBlockEntity extends BlockEntity {
	public static final int CYCLE = 90;
	public static final int WARN = 20;
	public static final int SURGE = 24;
	public static final int RANGE = 6;
	public static final double PUSH = 0.16;
	public static final double MAX_SPEED = 0.9;
	public int surges;

	public RiptideVentBlockEntity(BlockPos pos, BlockState state) {
		super(LeviathanBlocks.RIPTIDE_VENT_BE, pos, state);
	}

	/** Where in its cycle a vent at {@code pos} is at game time {@code t}. */
	public static int phase(BlockPos pos, long t) {
		return (int) Math.floorMod(t + (pos.getX() * 7L + pos.getZ() * 13L) * 5L, (long) CYCLE);
	}

	public static boolean surging(BlockPos pos, long t) {
		int p = phase(pos, t);
		return p >= WARN && p < WARN + SURGE;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, RiptideVentBlockEntity be) {
		if (!(level instanceof ServerLevel server) || !server.hasNearbyAlivePlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 24)) {
			return;
		}
		Direction f = state.getValue(RiptideVentBlock.FACING);
		int p = phase(pos, server.getGameTime());
		Vec3 mouth = Vec3.atCenterOf(pos).add(f.getStepX() * 0.6, 0, f.getStepZ() * 0.6);
		if (p < WARN) {
			if (p % 4 == 0) {
				server.sendParticles(ParticleTypes.BUBBLE, mouth.x, mouth.y, mouth.z, 3, 0.1, 0.1, 0.1, 0.05);
			}
			return;
		}
		if (p >= WARN + SURGE) {
			return;
		}
		if (p == WARN) {
			be.surges++;
			server.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, SoundSource.BLOCKS, 1.8f, 0.6f);
		}
		if (p % 2 == 0) {
			for (int s = 1; s <= RANGE; s++) {
				server.sendParticles(ParticleTypes.BUBBLE, mouth.x + f.getStepX() * s, mouth.y, mouth.z + f.getStepZ() * s, 3, 0.4, 0.4, 0.4, 0.1);
				server.sendParticles(ParticleTypes.CURRENT_DOWN, mouth.x + f.getStepX() * s, mouth.y + 0.3, mouth.z + f.getStepZ() * s, 1, 0.3, 0.3, 0.3, 0.0);
			}
		}
		for (Entity e : server.getEntitiesOfClass(LivingEntity.class, strip(pos, f), e -> e.isAlive() && !e.isSpectator()
				&& !(e instanceof Player pl && pl.isCreative() && pl.getAbilities().flying))) {
			push(e, f);
		}
	}

	/** The strip a vent at {@code pos} facing {@code f} sweeps. */
	public static AABB strip(BlockPos pos, Direction f) {
		BlockPos a = pos.relative(f).relative(f.getClockWise()).below();
		BlockPos b = pos.relative(f, RANGE).relative(f.getCounterClockWise()).above();
		return new AABB(Vec3.atLowerCornerOf(a), Vec3.atLowerCornerOf(b).add(1, 1, 1));
	}

	/** One tick of surge on {@code e}. */
	public static void push(Entity e, Direction f) {
		Vec3 v = e.getDeltaMovement();
		double along = v.x * f.getStepX() + v.z * f.getStepZ();
		if (along < MAX_SPEED) {
			double add = Math.min(PUSH, MAX_SPEED - along);
			e.setDeltaMovement(v.add(f.getStepX() * add, 0.01, f.getStepZ() * add));
			e.hurtMarked = true;
		}
	}
}
