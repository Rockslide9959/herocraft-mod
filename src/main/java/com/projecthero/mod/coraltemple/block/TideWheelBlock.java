package com.projecthero.mod.coraltemple.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.ChatFormatting;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7: a <b>Tide Wheel</b> -- one in each side shrine of the Coral Temple. Turning it (use) locks it for good and tells
 * every Tide Engine within two chunks; with both turned the engine holds the tide back ({@link TideEngineBlockEntity#held()}).
 */
public class TideWheelBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<TideWheelBlock> CODEC = simpleCodec(TideWheelBlock::new);
	public static final BooleanProperty TURNED = BooleanProperty.create("turned");

	public TideWheelBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TURNED, false));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, TURNED);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			if (state.getValue(TURNED)) {
				player.displayClientMessage(Component.translatable("block.projecthero.tide_wheel.already").withStyle(ChatFormatting.GRAY), true);
			} else {
				int wheels = turn(server, pos, state);
				player.displayClientMessage(Component.translatable(wheels >= 2 ? "block.projecthero.tide_wheel.held" : "block.projecthero.tide_wheel.turned",
						wheels).withStyle(ChatFormatting.AQUA), true);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	/** Turns the wheel; returns the highest wheel count of the engines it told (0 if none). */
	public static int turn(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state.setValue(TURNED, true), 3);
		level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 1.4f, 0.6f);
		level.playSound(null, pos, SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 1.0f, 1.4f);
		level.sendParticles(ParticleTypes.NAUTILUS, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 30, 0.6, 0.6, 0.6, 0.4);
		int best = 0;
		int cx = pos.getX() >> 4;
		int cz = pos.getZ() >> 4;
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (!level.hasChunk(cx + dx, cz + dz)) {
					continue;
				}
				LevelChunk chunk = level.getChunk(cx + dx, cz + dz);
				for (BlockEntity be : chunk.getBlockEntities().values()) {
					if (be instanceof TideEngineBlockEntity engine) {
						engine.addWheel();
						best = Math.max(best, engine.wheels());
					}
				}
			}
		}
		return best;
	}
}
