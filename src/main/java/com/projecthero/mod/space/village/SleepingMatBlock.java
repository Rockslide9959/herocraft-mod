package com.projecthero.mod.space.village;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** v0.18.2: half of a woven sleeping mat ({@link #HEAD} has the pillow; FACING points from foot to head). Lay two in a row. */
public class SleepingMatBlock extends HorizontalDirectionalBlock {
	public static final BooleanProperty HEAD = BooleanProperty.create("head");
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 2, 16);

	public SleepingMatBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH).setValue(HEAD, false));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return simpleCodec(SleepingMatBlock::new);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING, HEAD);
	}

	/** The second mat laid on from the foot end becomes the head. */
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		var dir = ctx.getHorizontalDirection();
		BlockState behind = ctx.getLevel().getBlockState(ctx.getClickedPos().relative(dir.getOpposite()));
		return defaultBlockState().setValue(FACING, dir).setValue(HEAD, behind.is(this) && behind.getValue(FACING) == dir && !behind.getValue(HEAD));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}
}
