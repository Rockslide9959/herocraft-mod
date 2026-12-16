package com.projecthero.mod.hideout.puzzle;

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
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * v0.18.7 pit trap: cracked tiles laid over a pit. A player who walks onto one (not sneaking) sets it crumbling: it
 * gives way a moment later and takes the cracked tiles touching it with it. It never grows back.
 */
public class CrumblingFloorBlock extends Block {
	public static final BooleanProperty CRUMBLING = BooleanProperty.create("crumbling");
	/** Ticks between the step and the fall. */
	public static final int DELAY = 7;

	public CrumblingFloorBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(CRUMBLING, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(CRUMBLING);
	}

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
		if (!level.isClientSide() && entity instanceof Player p && !p.isShiftKeyDown() && !p.isSpectator() && !state.getValue(CRUMBLING)) {
			crumble(level, pos, state, DELAY);
		}
		super.stepOn(level, pos, state, entity);
	}

	/** Starts this tile crumbling (it falls {@code delay} ticks later). */
	public static void crumble(Level level, BlockPos pos, BlockState state, int delay) {
		level.setBlock(pos, state.setValue(CRUMBLING, true), 2);
		level.scheduleTick(pos, state.getBlock(), delay);
		level.playSound(null, pos, SoundEvents.DEEPSLATE_TILES_HIT, SoundSource.BLOCKS, 1.0f, 0.6f);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!state.getValue(CRUMBLING)) {
			return;
		}
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
				18, 0.3, 0.2, 0.3, 0.05);
		level.playSound(null, pos, SoundEvents.DEEPSLATE_TILES_BREAK, SoundSource.BLOCKS, 1.0f, 0.7f);
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos n = pos.relative(d);
			BlockState ns = level.getBlockState(n);
			if (ns.getBlock() instanceof CrumblingFloorBlock && !ns.getValue(CRUMBLING)) {
				crumble(level, n, ns, 3);
			}
		}
	}

	/** True if this state is a still-standing crumbling tile. */
	public static boolean intact(BlockState s) {
		return s.getBlock() instanceof CrumblingFloorBlock && !s.getValue(CRUMBLING);
	}

}
