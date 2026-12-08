package com.projecthero.mod.space.mars.city;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** v0.18.2: the Martians' hanging cloth, flat against the wall behind it. Part 0 is the rod, 1 the cloth with the mark of the games, 2 the hem. */
public class AresBannerBlock extends HorizontalDirectionalBlock {
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, 2);
	private static final VoxelShape N = Block.box(0, 0, 14.5, 16, 16, 16), S = Block.box(0, 0, 0, 16, 16, 1.5), W = Block.box(14.5, 0, 0, 16, 16, 16),
			E = Block.box(0, 0, 0, 1.5, 16, 16);

	public AresBannerBlock(Properties p) {
		super(p);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 1));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return simpleCodec(AresBannerBlock::new);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING, PART);
	}

	/** The first one is the rod; hung under another, the mark; sneaking, the hem. */
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		Direction f = ctx.getClickedFace().getAxis().isHorizontal() ? ctx.getClickedFace() : ctx.getHorizontalDirection().getOpposite();
		boolean under = ctx.getLevel().getBlockState(ctx.getClickedPos().above()).is(this);
		return defaultBlockState().setValue(FACING, f).setValue(PART, ctx.isSecondaryUseActive() ? 2 : under ? 1 : 0);
	}

	@Override
	protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
		return switch (s.getValue(FACING)) {
			case SOUTH -> S;
			case WEST -> W;
			case EAST -> E;
			default -> N;
		};
	}
}
