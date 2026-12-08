package com.projecthero.mod.space.filler;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.space.suit.SpaceSuit;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.2: the Oxygen Filler. It pumps air into its own store, and from there into up to four Oxygen Tanks
 * ({@link OxygenFillerBlockEntity}). Right-click opens it; wearing a Space Helmet or the suit's chestpiece, right-click first fills
 * everything you carry from the store.
 */
public class OxygenFillerBlock extends BaseEntityBlock {
	public static final MapCodec<OxygenFillerBlock> CODEC = simpleCodec(OxygenFillerBlock::new);
	public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	private static final VoxelShape SHAPE = box(0, 0, 0, 16, 15, 16);

	public OxygenFillerBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LIT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new OxygenFillerBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return createTickerHelper(type, OxygenFiller.BLOCK_ENTITY, level.isClientSide ? OxygenFillerBlockEntity::clientTick : OxygenFillerBlockEntity::serverTick);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof OxygenFillerBlockEntity be && (sp.isSecondaryUseActive() || !fillWearer(sp, be))) {
			sp.openMenu(be);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	/** Fills what a suited player carries. False if there was nothing to do (the screen opens instead). */
	public static boolean fillWearer(ServerPlayer p, OxygenFillerBlockEntity be) {
		if (!SpaceSuit.chest(p) && !SpaceSuit.helmet(p) || be.store() <= 0 || SpaceSuit.room(p) <= 0) {
			return false;
		}
		be.take(SpaceSuit.fill(p, be.store()));
		p.level().playSound(null, be.getBlockPos(), OxygenFiller.HISS, SoundSource.BLOCKS, 0.8f, 1f);
		p.displayClientMessage(Component.translatable(SpaceSuit.room(p) <= 0 ? "block.projecthero.oxygen_filler.filled"
				: "block.projecthero.oxygen_filler.part_filled"), true);
		return true;
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
		Containers.dropContentsOnDestroy(state, next, level, pos);
		super.onRemove(state, level, pos, next, moved);
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return true;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof OxygenFillerBlockEntity be ? be.signal() : 0;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(LIT) && random.nextInt(3) == 0) {
			// the vent at the back breathes out
			Direction d = state.getValue(FACING).getOpposite();
			level.addParticle(ParticleTypes.WHITE_SMOKE, pos.getX() + 0.5 + d.getStepX() * 0.52 + (random.nextDouble() - 0.5) * 0.3, pos.getY() + 0.45,
					pos.getZ() + 0.5 + d.getStepZ() * 0.52 + (random.nextDouble() - 0.5) * 0.3, d.getStepX() * 0.03, 0.01, d.getStepZ() * 0.03);
		}
	}
}
