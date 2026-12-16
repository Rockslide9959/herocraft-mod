package com.projecthero.mod.subpen.block;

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
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7: a <b>pressure valve</b> -- a pipe junction with a red hand-wheel. Unbreakable. Right-click turns it open for
 * good. A pump only starts once every valve on its line within {@link SubPenPumps#VALVE_RADIUS} is open
 * ({@link SubPenPumps#valves}).
 */
public class ValveBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<ValveBlock> CODEC = simpleCodec(ValveBlock::new);
	public static final BooleanProperty OPEN = BooleanProperty.create("open");

	public ValveBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false).setValue(PumpLine.PROPERTY, PumpLine.PEN));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, OPEN, PumpLine.PROPERTY);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			if (state.getValue(OPEN)) {
				player.displayClientMessage(Component.translatable("block.projecthero.sub_pen_valve.already").withStyle(ChatFormatting.GRAY), true);
			} else {
				open(server, pos, state);
				int[] n = SubPenPumps.valveCount(server, pos, state.getValue(PumpLine.PROPERTY));
				player.displayClientMessage(Component.translatable("block.projecthero.sub_pen_valve.opened",
						Component.translatable("projecthero.sub_pen.line." + state.getValue(PumpLine.PROPERTY).getSerializedName()), n[0], n[1])
						.withStyle(ChatFormatting.AQUA), true);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	/** Opens the valve at {@code pos} (sound + bubbles). */
	public static void open(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state.setValue(OPEN, true), 3);
		level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1.2f, 0.5f);
		level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, SoundSource.BLOCKS, 1.5f, 0.8f);
		level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 20, 0.3, 0.3, 0.3, 0.1);
		level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.02);
	}
}
