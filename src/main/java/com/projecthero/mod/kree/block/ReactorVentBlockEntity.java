package com.projecthero.mod.kree.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.7: only there so the reactor vent ticks; its cycle comes from the world clock, so nothing is stored. */
public class ReactorVentBlockEntity extends BlockEntity {
	public ReactorVentBlockEntity(BlockPos pos, BlockState state) {
		super(KreeBlocks.VENT_BE, pos, state);
	}
}
