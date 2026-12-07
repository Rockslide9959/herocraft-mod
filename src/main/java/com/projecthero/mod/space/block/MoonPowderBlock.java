package com.projecthero.mod.space.block;

import com.projecthero.mod.space.mob.DustGrip;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.2 Moon update: the Silver Dunes' powder. Solid ground for everyone except someone a Dust Lurker is dragging down
 * ({@link DustGrip}), who sinks into it. It never suffocates and never blocks the view, so being in it can't hurt.
 */
public final class MoonPowderBlock extends Block {
	public MoonPowderBlock(Properties props) {
		super(props);
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		if (ctx instanceof EntityCollisionContext e && e.getEntity() != null && DustGrip.sinking(e.getEntity())) {
			return Shapes.empty();
		}
		return Shapes.block();
	}

	@Override
	protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
		return Shapes.block();
	}
}
