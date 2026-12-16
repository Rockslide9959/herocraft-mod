package com.projecthero.mod.ghostgalleon.block;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

/**
 * v0.18.7 Ghost Galleon: <b>Rotted Deck</b>, the collapsing-deck trap. Darker, split planks (the texture gives it away to a careful
 * eye). A survival player standing on it hears it creak; half a second later the whole connected patch (up to {@link #MAX_PATCH}
 * blocks) gives way and every hung {@link LooseCannonBlock} within {@link #CANNON_REACH} blocks drops on whoever is underneath.
 * Never drops itself. No static state.
 */
public class RottedDeckBlock extends Block {
	public static final int MAX_PATCH = 16;
	public static final int CANNON_REACH = 5;
	public static final int DELAY_TICKS = 10;

	public RottedDeckBlock(Properties props) {
		super(props);
	}

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
		super.stepOn(level, pos, state, entity);
		if (level instanceof ServerLevel server && entity instanceof Player p && !p.isCreative() && !p.isSpectator()) {
			trip(server, pos);
		}
	}

	/** Starts the collapse (creak now, give way after {@link #DELAY_TICKS}). Idempotent while it is pending. */
	public static void trip(ServerLevel level, BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		if (!(s.getBlock() instanceof RottedDeckBlock b) || level.getBlockTicks().hasScheduledTick(pos, b)) {
			return;
		}
		level.scheduleTick(pos, b, DELAY_TICKS);
		level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.2f, 0.5f);
		level.playSound(null, pos, SoundEvents.SCAFFOLDING_BREAK, SoundSource.BLOCKS, 1.0f, 0.6f);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 12, 0.4, 0.05, 0.4, 0.0);
	}

	@Override
	public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		collapse(level, pos);
	}

	/** The connected patch gives way and the hung cannons above drop. Returns how many deck blocks fell. */
	public static int collapse(ServerLevel level, BlockPos start) {
		Set<BlockPos> patch = new HashSet<>();
		ArrayDeque<BlockPos> open = new ArrayDeque<>();
		open.add(start.immutable());
		while (!open.isEmpty() && patch.size() < MAX_PATCH) {
			BlockPos p = open.poll();
			if (patch.contains(p) || !(level.getBlockState(p).getBlock() instanceof RottedDeckBlock)) {
				continue;
			}
			patch.add(p);
			for (Direction d : Direction.Plane.HORIZONTAL) {
				open.add(p.relative(d));
			}
		}
		for (BlockPos p : patch) {
			BlockState old = level.getBlockState(p);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, old), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 16, 0.3, 0.3, 0.3, 0.05);
			level.setBlock(p, wet(level, p) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
		}
		if (!patch.isEmpty()) {
			level.playSound(null, start, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.BLOCKS, 1.0f, 0.6f);
		}
		for (BlockPos p : patch) {
			for (BlockPos c : BlockPos.betweenClosed(p.offset(-CANNON_REACH, -1, -CANNON_REACH), p.offset(CANNON_REACH, CANNON_REACH, CANNON_REACH))) {
				BlockState cs = level.getBlockState(c);
				if (cs.getBlock() instanceof LooseCannonBlock && cs.getValue(LooseCannonBlock.HUNG)) {
					LooseCannonBlock.release(level, c.immutable());
				}
			}
		}
		return patch.size();
	}

	/** Water next to (or above) this spot: the hole fills with water, not air. */
	static boolean wet(Level level, BlockPos p) {
		if (level.getFluidState(p.above()).is(Fluids.WATER)) {
			return true;
		}
		for (Direction d : Direction.Plane.HORIZONTAL) {
			if (level.getFluidState(p.relative(d)).is(Fluids.WATER)) {
				return true;
			}
		}
		return false;
	}
}
