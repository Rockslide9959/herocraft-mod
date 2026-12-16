package com.projecthero.mod.kree.block;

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
 * v0.18.7: a Kree <b>plasma turret</b> bolted to a deck or ceiling. It watches every direction for a survival player in
 * sight within {@link PlasmaTurretBlockEntity#RANGE}, hums while it locks on, then spits a green-gold plasma bolt. Mine it
 * out (a pickaxe, a few seconds) to silence it. Drops nothing.
 */
public class PlasmaTurretBlock extends BaseEntityBlock {
	public static final MapCodec<PlasmaTurretBlock> CODEC = simpleCodec(PlasmaTurretBlock::new);

	public PlasmaTurretBlock(BlockBehaviour.Properties props) {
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
		return new PlasmaTurretBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide ? null : createTickerHelper(type, KreeBlocks.TURRET_BE, PlasmaTurretBlockEntity::serverTick);
	}
}
