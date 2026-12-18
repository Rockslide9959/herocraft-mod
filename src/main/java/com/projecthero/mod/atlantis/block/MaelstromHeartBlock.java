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
 * v0.18.7 Charybdis rework: the <b>Maelstrom Heart</b>, sunk in the bottom of the Maw's pit. Unbreakable; it runs the Ritual of the Maw
 * and the beast it calls up ({@link MaelstromHeartBlockEntity}). In {@code #projecthero:dungeon_reset}, so a dungeon reset puts back a
 * fresh one (the ritual starts over).
 */
public class MaelstromHeartBlock extends BaseEntityBlock {
	public static final MapCodec<MaelstromHeartBlock> CODEC = simpleCodec(MaelstromHeartBlock::new);

	public MaelstromHeartBlock(BlockBehaviour.Properties props) {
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
		return new MaelstromHeartBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, AtlantisBlocks.MAELSTROM_HEART_BE, MaelstromHeartBlockEntity::serverTick);
	}
}
