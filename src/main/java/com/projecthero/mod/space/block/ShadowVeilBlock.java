package com.projecthero.mod.space.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.2 Moon update: the invisible, untouchable layer high over the Shadow Craters (one block thick, at
 * {@code PlanetTerrain.VEIL_Y}) that stops sky light, so they really are dark in the lunar day: real light level 0, no sky for solar
 * powers, black from the air. You fly, shoot and build straight through it.
 */
public final class ShadowVeilBlock extends Block {
	public ShadowVeilBlock(Properties props) {
		super(props);
	}

	@Override
	protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
		return 15;
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
		return false;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return Shapes.empty();
	}
}
