package com.projecthero.mod.space.village;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.2: the film across a Moon village's entrance that keeps the air in. People walk through it; monsters can't (it is solid to
 * every {@link Enemy}). It can't be broken or built over.
 */
public class AirVeilBlock extends HalfTransparentBlock {
	/** A thin skin in the middle of the block, drawn lying flat. */
	private static final VoxelShape FILM = Block.box(0, 7, 0, 16, 9, 16);

	public AirVeilBlock(Properties props) {
		super(props);
	}

	@Override
	protected MapCodec<? extends HalfTransparentBlock> codec() {
		return simpleCodec(AirVeilBlock::new);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return Shapes.empty(); // nothing to aim at: you click what is behind it
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return ctx instanceof EntityCollisionContext e && e.getEntity() instanceof Enemy ? FILM : Shapes.empty();
	}

	@Override
	protected boolean canBeReplaced(BlockState state, net.minecraft.world.item.context.BlockPlaceContext ctx) {
		return false;
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	@Override
	protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
		return 1f;
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
		return true;
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity e) {
		if (level.isClientSide && e.tickCount % 3 == 0) {
			level.addParticle(ParticleTypes.END_ROD, e.getRandomX(0.8), pos.getY() + 0.5, e.getRandomZ(0.8), 0, 0.01, 0);
		}
		if (!level.isClientSide && e instanceof net.minecraft.world.entity.player.Player && e.tickCount % 12 == 0) {
			level.playSound(null, e.getX(), pos.getY(), e.getZ(), MoonVillageSounds.VEIL, SoundSource.BLOCKS, 0.5f, 0.9f + level.random.nextFloat() * 0.2f);
		}
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(10) == 0) {
			level.addParticle(ParticleTypes.END_ROD, pos.getX() + random.nextDouble(), pos.getY() + 0.6, pos.getZ() + random.nextDouble(), 0,
					0.04 + random.nextDouble() * 0.05, 0);
		}
	}

	@Override
	protected boolean skipRendering(BlockState state, BlockState other, Direction dir) {
		return other.is(this) || super.skipRendering(state, other, dir);
	}
}
