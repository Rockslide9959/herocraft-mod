package com.projecthero.mod.atlantis.block;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.atlantis.AtlantisClearing;
import com.projecthero.mod.atlantis.AtlantisMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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
 * v0.18.7: a <b>Tide Valve</b> in the Hall of Tides -- a bronze wheel set in prismarine with an arrow and one to three notches
 * ({@code index} 0-2). Right-click turns it a quarter ({@code setting} 0-3: up, right, down, left as you face it). Each valve
 * has a hidden {@code target}: the setting carved at the foot of its watchtower ({@link TideCarvingBlock} with the same
 * index). When all three valves in the hall match, the hall's {@link AtlanteanGateBlock.Group#TIDES} floodgate opens.
 * Unbreakable. The puzzle is the sea's flooded-gate lock: read the towers, set the valves.
 */
public class TideValveBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<TideValveBlock> CODEC = simpleCodec(TideValveBlock::new);
	public static final IntegerProperty INDEX = IntegerProperty.create("index", 0, 2);
	public static final IntegerProperty SETTING = IntegerProperty.create("setting", 0, 3);
	public static final IntegerProperty TARGET = IntegerProperty.create("target", 0, 3);
	/** How far a valve looks for its two partners and the gate. */
	public static final int SEARCH = 20;

	public TideValveBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(INDEX, 0).setValue(SETTING, 0).setValue(TARGET, 0));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, INDEX, SETTING, TARGET);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			turn(server, pos, player);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	/** Turns the valve at {@code pos} one quarter and checks the lock. Returns whether that opened the gate. */
	public static boolean turn(ServerLevel level, BlockPos pos, Player player) {
		BlockState s = level.getBlockState(pos);
		if (!s.is(AtlantisBlocks.TIDE_VALVE)) {
			return false;
		}
		int next = (s.getValue(SETTING) + 1) % 4;
		level.setBlock(pos, s.setValue(SETTING, next), 3);
		level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.8f, 0.6f + next * 0.1f);
		level.sendParticles(ParticleTypes.BUBBLE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.4, 0.4, 0.4, 0.05);
		if (player != null) {
			player.displayClientMessage(Component.translatable("block.projecthero.tide_valve.turned", s.getValue(INDEX) + 1,
					Component.translatable("projecthero.atlantis.arrow." + next)).withStyle(c -> c.withColor(AtlantisMod.COLOUR)), true);
		}
		return check(level, pos);
	}

	/** True (and the gate opens) when every valve near {@code pos} sits on its target. */
	public static boolean check(ServerLevel level, BlockPos pos) {
		List<BlockState> valves = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-SEARCH, -4, -SEARCH), pos.offset(SEARCH, 4, SEARCH))) {
			BlockState v = level.getBlockState(p);
			if (v.is(AtlantisBlocks.TIDE_VALVE)) {
				valves.add(v);
			}
		}
		if (valves.size() < 3) {
			return false;
		}
		for (BlockState v : valves) {
			if (v.getValue(SETTING) != v.getValue(TARGET)) {
				return false;
			}
		}
		return AtlantisClearing.tidesTurned(level, pos);
	}
}
