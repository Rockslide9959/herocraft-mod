package com.projecthero.mod.ghostgalleon.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.7 Ghost Galleon: a <b>Loose Cannon</b> -- a bronze-and-iron deck gun on a wooden carriage. Decor on the gun deck, a trap
 * elsewhere: an unsupported cannon falls like an anvil (hurting what it lands on), and a <b>hung</b> one (lashed under the deck beams)
 * stays put until a {@link RottedDeckBlock} collapse nearby cuts it loose ({@link #release}). Waterlogs.
 */
public class LooseCannonBlock extends FallingBlock implements SimpleWaterloggedBlock {
	public static final MapCodec<LooseCannonBlock> CODEC = simpleCodec(LooseCannonBlock::new);
	public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final BooleanProperty HUNG = BooleanProperty.create("hung");
	public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
	/** Fall damage per block fallen, and the cap (an anvil is 2 / 40). */
	public static final float DAMAGE_PER_BLOCK = 2.0f;
	public static final int DAMAGE_CAP = 30;

	private static final VoxelShape X_SHAPE = Shapes.or(Block.box(3, 0, 2, 13, 5, 14), Block.box(0, 4, 5, 16, 10, 11));
	private static final VoxelShape Z_SHAPE = Shapes.or(Block.box(2, 0, 3, 14, 5, 13), Block.box(5, 4, 0, 11, 10, 16));

	public LooseCannonBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HUNG, false).setValue(WATERLOGGED, false));
	}

	@Override
	protected MapCodec<? extends FallingBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, HUNG, WATERLOGGED);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection())
				.setValue(WATERLOGGED, ctx.getLevel().getFluidState(ctx.getClickedPos()).is(Fluids.WATER));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return state.getValue(FACING).getAxis() == Direction.Axis.X ? X_SHAPE : Z_SHAPE;
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
	}

	@Override
	protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
		if (state.getValue(WATERLOGGED)) {
			level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		}
		return super.updateShape(state, dir, neighbour, level, pos, neighbourPos);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(HUNG)) {
			return; // lashed to the beams until a collapse cuts it loose
		}
		super.tick(state, level, pos, random);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		// no falling-dust particles (hung cannons sit over open water on purpose)
	}

	@Override
	protected void falling(FallingBlockEntity entity) {
		entity.setHurtsEntities(DAMAGE_PER_BLOCK, DAMAGE_CAP);
	}

	/** Cuts a hung cannon loose: it drops now. Returns the falling entity (null when nothing was there). */
	public static FallingBlockEntity release(ServerLevel level, BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		if (!(s.getBlock() instanceof LooseCannonBlock)) {
			return null;
		}
		level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.2f, 0.7f);
		FallingBlockEntity e = FallingBlockEntity.fall(level, pos, s.setValue(HUNG, false));
		e.setHurtsEntities(DAMAGE_PER_BLOCK, DAMAGE_CAP);
		return e;
	}
}
