package com.projecthero.mod.incursion.latveria;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** v0.18.11: unseen, but one can stand on it: under the steps and the throne that {@link ThroneBlock} draws. Up to sixteen sixteenths high. */
public class FormBlock extends Block {
	public static final IntegerProperty LAYERS = IntegerProperty.create("layers", 1, 16);
	private static final VoxelShape[] SHAPES = new VoxelShape[17];

	static {
		for (int i = 1; i <= 16; i++) {
			SHAPES[i] = Block.box(0, 0, 0, 16, i, 16);
		}
	}

	public FormBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(LAYERS, 16));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LAYERS);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES[state.getValue(LAYERS)];
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
		return true;
	}
}
