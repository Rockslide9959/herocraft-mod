package com.projecthero.mod.dinocharge.temple;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.dinocharge.trial.EnergemTrial;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.2: the Energem Altar at the heart of a Dino Charge Temple. {@link #COLOR}: which Energem it holds (Energem order: red,
 * black, blue, green, pink); {@link #PHASE}: 0 ready (the Energem floats and glows above it), 1 dark (three failed trials,
 * 5 minutes), 2 empty (taken: the temple is spent). Right-click: {@link EnergemTrial#tryStart}.
 */
public class EnergemAltarBlock extends BaseEntityBlock {
	public static final MapCodec<EnergemAltarBlock> CODEC = simpleCodec(EnergemAltarBlock::new);
	public static final IntegerProperty COLOR = IntegerProperty.create("color", 0, 4);
	public static final IntegerProperty PHASE = IntegerProperty.create("phase", 0, 2);
	public static final int READY = 0;
	public static final int DARK = 1;
	public static final int EMPTY = 2;

	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);

	public EnergemAltarBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(COLOR, 0).setValue(PHASE, READY));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(COLOR, PHASE);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(COLOR, ctx.getLevel().getRandom().nextInt(5));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new EnergemAltarBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, DinoTempleWorldgen.ALTAR_BE, EnergemAltarBlockEntity::serverTick);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (player instanceof ServerPlayer sp) {
			EnergemTrial.tryStart(sp, pos);
		}
		return InteractionResult.CONSUME;
	}

	@Override
	protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
		return 0;
	}
}
