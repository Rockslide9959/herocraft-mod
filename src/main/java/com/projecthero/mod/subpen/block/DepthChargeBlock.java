package com.projecthero.mod.subpen.block;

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
 * v0.18.7: a <b>depth-charge rack</b> hung in a ceiling. A player passing underneath arms it (ticking, a red mark on
 * the floor); {@link DepthChargeBlockEntity#FUSE_TICKS} later a charge drops and bursts on the floor. Keep moving.
 * Mine it (pickaxe) to disarm. Logic: {@link DepthChargeBlockEntity}.
 */
public class DepthChargeBlock extends BaseEntityBlock {
	public static final MapCodec<DepthChargeBlock> CODEC = simpleCodec(DepthChargeBlock::new);

	public DepthChargeBlock(BlockBehaviour.Properties props) {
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
		return new DepthChargeBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, SubPenBlocks.CHARGE_BE, DepthChargeBlockEntity::serverTick);
	}
}
