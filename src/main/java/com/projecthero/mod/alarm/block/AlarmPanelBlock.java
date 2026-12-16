package com.projecthero.mod.alarm.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

import org.joml.Vector3f;

/**
 * The old <b>Alarm Panel</b>, now a dead console (v0.18.7: the alarm is gone). It smokes and sparks now and then and
 * does nothing else; breakable. {@link #SABOTAGED} / {@link #ALERT} are kept only so old worlds load the same block
 * states (every state draws the dead screen).
 */
public class AlarmPanelBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<AlarmPanelBlock> CODEC = simpleCodec(AlarmPanelBlock::new);
	public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
	public static final EnumProperty<AlarmStyle> STYLE = AlarmBlocks.STYLE;
	public static final BooleanProperty SABOTAGED = BooleanProperty.create("sabotaged");
	public static final BooleanProperty ALERT = BooleanProperty.create("alert");

	public AlarmPanelBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STYLE, AlarmStyle.TECH)
				.setValue(SABOTAGED, false).setValue(ALERT, false));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, STYLE, SABOTAGED, ALERT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		Direction f = state.getValue(FACING);
		double x = pos.getX() + 0.5 + f.getStepX() * 0.52;
		double z = pos.getZ() + 0.5 + f.getStepZ() * 0.52;
		double y = pos.getY() + 0.6;
		{ // v0.18.7: always a dead console
			if (random.nextInt(5) == 0) {
				level.addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0.02, 0);
			}
			if (random.nextInt(12) == 0) {
				level.addParticle(ParticleTypes.ELECTRIC_SPARK, x + (random.nextDouble() - 0.5) * 0.4, y, z + (random.nextDouble() - 0.5) * 0.4,
						f.getStepX() * 0.1, 0.05, f.getStepZ() * 0.1);
			}
		}
	}
}
