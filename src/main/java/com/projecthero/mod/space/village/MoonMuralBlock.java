package com.projecthero.mod.space.village;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.2: one tile of a Moonfolk wall painting: paint straight on the rock ({@link #TILE} counts left to right, then down, as you
 * look at it). FACING is the way it looks; it needs the wall behind it.
 */
public class MoonMuralBlock extends HorizontalDirectionalBlock {
	public static final IntegerProperty TILE = IntegerProperty.create("tile", 0, 27);
	private static final VoxelShape N = Block.box(0, 0, 15.5, 16, 16, 16), S = Block.box(0, 0, 0, 16, 16, 0.5), W = Block.box(15.5, 0, 0, 16, 16, 16),
			E = Block.box(0, 0, 0, 0.5, 16, 16);

	public MoonMuralBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TILE, 0));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return simpleCodec(MoonMuralBlock::new);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING, TILE);
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		Direction f = state.getValue(FACING);
		BlockPos wall = pos.relative(f.getOpposite());
		return level.getBlockState(wall).isFaceSturdy(level, wall, f);
	}

	@Override
	protected BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
		return dir == state.getValue(FACING).getOpposite() && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return switch (state.getValue(FACING)) {
			case SOUTH -> S;
			case WEST -> W;
			case EAST -> E;
			default -> N;
		};
	}
}
