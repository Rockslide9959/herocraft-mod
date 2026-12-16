package com.projecthero.mod.atlantis.block;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.atlantis.AtlantisMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7: a <b>Tide Carving</b> at the foot of a Sunken City watchtower: the same arrow and notches as a {@link TideValveBlock}
 * ({@code index} 0-2 = one to three notches), frozen at the setting that valve needs. Unbreakable; reading it (right-click)
 * says it in words too.
 */
public class TideCarvingBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<TideCarvingBlock> CODEC = simpleCodec(TideCarvingBlock::new);

	public TideCarvingBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TideValveBlock.INDEX, 0).setValue(TideValveBlock.SETTING, 0));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, TideValveBlock.INDEX, TideValveBlock.SETTING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel) {
			player.displayClientMessage(Component.translatable("block.projecthero.tide_carving.read", state.getValue(TideValveBlock.INDEX) + 1,
					Component.translatable("projecthero.atlantis.arrow." + state.getValue(TideValveBlock.SETTING)))
					.withStyle(c -> c.withColor(AtlantisMod.COLOUR)), true);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}
}
