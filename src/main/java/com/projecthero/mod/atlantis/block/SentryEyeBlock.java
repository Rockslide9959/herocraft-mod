package com.projecthero.mod.atlantis.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * v0.18.7: a <b>Sentry Eye</b> -- an Atlantean watch-stone with one great amber eye, the Sunken City's guardian-style beam
 * trap ({@link SentryEyeBlockEntity}): it locks on to a survival player in sight within {@link SentryEyeBlockEntity#RANGE},
 * draws a thin beam for two seconds while its eye glows ({@code lit}), then burns them. Break line of sight to make it
 * miss; mine it (pickaxe) to shut it for good. Not a combat beam (no beam clashes: nobody fires it).
 */
public class SentryEyeBlock extends BaseEntityBlock {
	public static final MapCodec<SentryEyeBlock> CODEC = simpleCodec(SentryEyeBlock::new);
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	public SentryEyeBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(LIT, false));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SentryEyeBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, AtlantisBlocks.SENTRY_EYE_BE, SentryEyeBlockEntity::serverTick);
	}
}
