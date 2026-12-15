package com.projecthero.mod.abyssalrig.block;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.abyssalrig.RigPressure;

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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7 Abyssal Research Rig: the <b>Pressure Gauge</b> beside a pressure door. Its needle ({@code level}) shows the
 * pressure the far chamber is held at; set every {@link BallastValveBlock} on the same line ({@code channel}) to it.
 * Right-click reads it out with how many valves already match. Unbreakable inside the rig.
 */
public class PressureGaugeBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<PressureGaugeBlock> CODEC = simpleCodec(PressureGaugeBlock::new);
	public static final IntegerProperty CHANNEL = BallastValveBlock.CHANNEL;
	public static final IntegerProperty LEVEL = BallastValveBlock.LEVEL;

	public PressureGaugeBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(CHANNEL, 0).setValue(LEVEL, 2));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, CHANNEL, LEVEL);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			RigPressure.Status s = RigPressure.status(server, pos, state.getValue(CHANNEL));
			player.displayClientMessage(Component.translatable("block.projecthero.rig_pressure_gauge.read", state.getValue(LEVEL), s.matching(), s.valves())
					.withStyle(c -> c.withColor(RigPressure.COLOUR)), true);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}
}
