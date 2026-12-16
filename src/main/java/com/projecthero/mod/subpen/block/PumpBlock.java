package com.projecthero.mod.subpen.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7: a <b>bilge pump</b>. Unbreakable. Right-click: if every valve on its line nearby is open it starts
 * ({@link #PHASE} 1) and drains the water touching its line's intakes one layer every {@link SubPenPumps#STEP_TICKS}
 * (scheduled ticks, nothing saved but the block state); when nothing is left it stops ({@link #PHASE} 2) and -- on the
 * pen line -- opens the command bunker's bulkheads. See {@link SubPenPumps}.
 */
public class PumpBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<PumpBlock> CODEC = simpleCodec(PumpBlock::new);
	/** 0 = idle, 1 = pumping, 2 = done. */
	public static final IntegerProperty PHASE = IntegerProperty.create("phase", 0, 2);

	public PumpBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PHASE, 0).setValue(PumpLine.PROPERTY, PumpLine.PEN));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PHASE, PumpLine.PROPERTY);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			Component msg = SubPenPumps.tryStart(server, pos, state);
			if (msg != null) {
				player.displayClientMessage(msg.copy().withStyle(ChatFormatting.AQUA), true);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(PHASE) == 1) {
			SubPenPumps.step(level, pos, state);
		}
	}
}
