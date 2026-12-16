package com.projecthero.mod.hellgate.block;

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
 * v0.18.7 Hell Gate: a <b>Hellfire Vent</b> -- a cracked magma grate set in the floor. Every {@link HellfireVentBlockEntity#CYCLE}
 * ticks it smokes, then roars a 3-block column of hellfire straight up (burns anyone standing in it). Each vent's phase comes from
 * its position, so a field of them fires in waves you can read and time. Idle unless a player is within 24 blocks.
 */
public class HellfireVentBlock extends BaseEntityBlock {
	public static final MapCodec<HellfireVentBlock> CODEC = simpleCodec(HellfireVentBlock::new);

	public HellfireVentBlock(BlockBehaviour.Properties props) {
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
		return new HellfireVentBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, HellGateBlocks.VENT_BE, HellfireVentBlockEntity::serverTick);
	}
}
