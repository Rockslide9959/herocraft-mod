package com.projecthero.mod.abyssalrig.block;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.abyssalrig.RigPressure;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7 Abyssal Research Rig: a <b>Pressure Door</b> panel (a riveted yellow-and-black bulkhead with a porthole). A door
 * is a 3 x 3 of these. Unbreakable; it opens (the panels vanish in a hiss of bubbles) once its line is equalised
 * ({@link RigPressure#check}). Right-click says how many valves still disagree with the gauge.
 */
public class PressureDoorBlock extends Block {
	public static final MapCodec<PressureDoorBlock> CODEC = simpleCodec(PressureDoorBlock::new);
	public static final IntegerProperty CHANNEL = BallastValveBlock.CHANNEL;

	public PressureDoorBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(CHANNEL, 0));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(CHANNEL);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			int channel = state.getValue(CHANNEL);
			RigPressure.Status s = RigPressure.status(server, pos, channel);
			if (s.gauge() < 0 || s.valves() == 0 || s.matching() >= s.valves()) {
				RigPressure.check(server, pos, channel); // nothing left to equalise (or no puzzle here at all): never stuck
				return InteractionResult.SUCCESS;
			}
			player.displayClientMessage(Component.translatable("block.projecthero.rig_pressure_door.locked", s.valves() - s.matching(), s.valves())
					.withStyle(c -> c.withColor(RigPressure.COLOUR)), true);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}
}
