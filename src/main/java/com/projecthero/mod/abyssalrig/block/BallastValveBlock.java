package com.projecthero.mod.abyssalrig.block;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.abyssalrig.RigPressure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * v0.18.7 Abyssal Research Rig: a <b>Ballast Valve</b> -- a red hand-wheel set in a bulkhead with a little pressure dial.
 * Right-click turns it one notch ({@code level} 0..3 bar, wrapping round). When every valve on a pressure line
 * ({@code channel}) reads what that line's {@link PressureGaugeBlock} asks for, the line's {@link PressureDoorBlock}s
 * equalise and open ({@link RigPressure#check}). Unbreakable inside the rig.
 */
public class BallastValveBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<BallastValveBlock> CODEC = simpleCodec(BallastValveBlock::new);
	public static final IntegerProperty CHANNEL = IntegerProperty.create("channel", 0, RigPressure.CHANNELS - 1);
	public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, RigPressure.MAX_LEVEL);

	public BallastValveBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(CHANNEL, 0).setValue(LEVEL, 0));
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
			int next = (state.getValue(LEVEL) + 1) % (RigPressure.MAX_LEVEL + 1);
			server.setBlock(pos, state.setValue(LEVEL, next), 3);
			server.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8f, 0.6f + next * 0.12f);
			server.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.6f, 1.2f);
			RigPressure.valveTurned(server, pos, state.getValue(CHANNEL), next, player);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}
}
