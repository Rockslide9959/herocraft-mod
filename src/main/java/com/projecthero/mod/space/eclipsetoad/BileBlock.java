package com.projecthero.mod.space.eclipsetoad;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** v0.18.2: the pool in the Eclipse Toad's stomach ({@link ToadStomach} hurts whoever wades in it). */
public class BileBlock extends Block {
	private static final VoxelShape SHAPE = box(0, 0, 0, 16, 14, 16);

	public BileBlock(Properties props) {
		super(props);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}
}
