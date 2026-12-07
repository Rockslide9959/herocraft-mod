package com.projecthero.mod.space.village;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** v0.18.2: Moonfolk pottery: one tall jar, or a jar with two small pots beside it. */
public class MoonJarBlock extends Block {
	public static final IntegerProperty KIND = IntegerProperty.create("kind", 0, 2);
	private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 13, 13);

	public MoonJarBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(KIND, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(KIND);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(KIND, ctx.getLevel().random.nextInt(3));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}
}
