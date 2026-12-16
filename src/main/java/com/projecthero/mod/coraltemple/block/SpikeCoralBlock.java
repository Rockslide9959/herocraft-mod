package com.projecthero.mod.coraltemple.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.7: <b>Spike Coral</b> -- the Coral Temple's pit trap. No collision: walking through it slows you and pricks for 2
 * every half second (the usual hurt cooldown). The tide chamber's refill current sweeps people across it.
 */
public class SpikeCoralBlock extends Block {
	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 12, 15);
	public static final float DAMAGE = 2.0f;

	public SpikeCoralBlock(Properties props) {
		super(props);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
		if (!(entity instanceof LivingEntity living)) {
			return;
		}
		entity.makeStuckInBlock(state, new Vec3(0.7, 0.75, 0.7));
		if (!level.isClientSide() && !(entity instanceof com.projecthero.mod.coraltemple.entity.CoralTempleFoe)) {
			living.hurt(level.damageSources().cactus(), DAMAGE);
		}
	}
}
