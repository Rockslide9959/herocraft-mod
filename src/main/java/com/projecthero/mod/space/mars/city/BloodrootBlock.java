package com.projecthero.mod.space.mars.city;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.space.SpaceBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.2: the Martians' red crop. Grows in Red Soil and Martian Sand (and in farmland at home). */
public class BloodrootBlock extends CropBlock {
	public BloodrootBlock(Properties p) {
		super(p);
	}

	@Override
	public MapCodec<? extends CropBlock> codec() {
		return simpleCodec(BloodrootBlock::new);
	}

	@Override
	protected boolean mayPlaceOn(BlockState s, BlockGetter l, BlockPos p) {
		return s.is(MarsCityBlocks.RED_SOIL) || s.is(SpaceBlocks.MARTIAN_SAND) || s.is(Blocks.FARMLAND);
	}

	@Override
	protected ItemLike getBaseSeedId() {
		return MarsCityBlocks.BLOODROOT_ITEM;
	}
}
