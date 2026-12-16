package com.projecthero.mod.atlantis.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.7: a <b>Flood Sluice</b> -- the grated bronze outlet in a flooding chamber's ceiling. Unbreakable; drives the trap
 * ({@link FloodSluiceBlockEntity}). Its tiles ({@link FloodTriggerBlock}) set it off.
 */
public class FloodSluiceBlock extends BaseEntityBlock {
	public static final MapCodec<FloodSluiceBlock> CODEC = simpleCodec(FloodSluiceBlock::new);

	public FloodSluiceBlock(BlockBehaviour.Properties props) {
		super(props);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new FloodSluiceBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, AtlantisBlocks.FLOOD_SLUICE_BE, FloodSluiceBlockEntity::serverTick);
	}
}
