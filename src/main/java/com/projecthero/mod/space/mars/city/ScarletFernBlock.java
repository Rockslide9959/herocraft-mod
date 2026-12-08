package com.projecthero.mod.space.mars.city;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.2: a red fern of the Martian gardens. Stands on anything solid. */
public class ScarletFernBlock extends BushBlock {
	public ScarletFernBlock(Properties p) {
		super(p);
	}

	@Override
	protected MapCodec<? extends BushBlock> codec() {
		return simpleCodec(ScarletFernBlock::new);
	}

	@Override
	protected boolean mayPlaceOn(BlockState s, BlockGetter l, BlockPos p) {
		return s.isFaceSturdy(l, p, Direction.UP);
	}
}
