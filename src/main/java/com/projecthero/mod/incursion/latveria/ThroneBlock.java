package com.projecthero.mod.incursion.latveria;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.incursion.IncursionItems;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.11: the middle of Doom's throne in his castle. What one sees (throne, steps, coloured glass) is all drawn from here. */
public class ThroneBlock extends BaseEntityBlock {
	private static final MapCodec<ThroneBlock> CODEC = simpleCodec(ThroneBlock::new);

	public ThroneBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new Entity(pos, state);
	}

	public static class Entity extends BlockEntity {
		public Entity(BlockPos pos, BlockState state) {
			super(IncursionItems.THRONE_ENTITY, pos, state);
		}
	}
}
