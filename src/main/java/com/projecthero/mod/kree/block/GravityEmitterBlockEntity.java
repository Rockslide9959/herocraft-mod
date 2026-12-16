package com.projecthero.mod.kree.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.7: only there so the gravity plate pulses; it stores nothing. */
public class GravityEmitterBlockEntity extends BlockEntity {
	public GravityEmitterBlockEntity(BlockPos pos, BlockState state) {
		super(KreeBlocks.GRAVITY_BE, pos, state);
	}
}
