package com.projecthero.mod.city;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.city.big.CityOffice;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.11 City v2 part 4: the mayor's City Table (2 x 2 blocks) and the police's Crime Board (5 wide, 3 high, on a
 * wall). Every block of it is on its own, with a number for its place, so that a blast can take a corner off and a builder can put
 * it back. Only somebody breaking it by hand takes the whole thing. Using any part opens the screen.
 *
 * <p>Part numbers: {@code column + row * columns}, columns from the left as somebody in front of it sees them; rows away
 * from them (table) or upwards (board).
 */
public abstract class CityFurnitureBlock extends CityFacingBlock {
	protected CityFurnitureBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(part(), 0));
	}

	public abstract IntegerProperty part();

	public abstract int columns();

	public abstract int rows();

	protected abstract boolean upright();

	/** Where this part stands, seen from part 0. */
	public BlockPos offset(Direction facing, int part) {
		Direction right = facing.getCounterClockWise();
		int row = part / columns();
		BlockPos p = BlockPos.ZERO.relative(right, part % columns());
		return upright() ? p.above(row) : p.relative(facing.getOpposite(), row);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(part());
	}

	private BlockPos corner(BlockState s, BlockPos pos) {
		BlockPos o = offset(s.getValue(FACING), s.getValue(part()));
		return pos.offset(-o.getX(), -o.getY(), -o.getZ());
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction f = context.getHorizontalDirection().getOpposite();
		BlockPos at = context.getClickedPos();
		for (int i = 0; i < columns() * rows(); i++) {
			BlockPos p = at.offset(offset(f, i));
			if (!context.getLevel().getBlockState(p).canBeReplaced(context) || !context.getLevel().getWorldBorder().isWithinBounds(p) || context.getLevel().isOutsideBuildHeight(p)) {
				if (context.getPlayer() instanceof ServerPlayer sp) {
					sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("block.projecthero.city_furniture.no_room", columns(), rows()), true);
				}
				return null;
			}
		}
		return defaultBlockState().setValue(FACING, f);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		if (!level.isClientSide()) {
			for (int i = 1; i < columns() * rows(); i++) {
				level.setBlock(pos.offset(offset(state.getValue(FACING), i)), state.setValue(part(), i), 3);
			}
		}
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide()) {
			BlockPos corner = corner(state, pos);
			for (int i = 0; i < columns() * rows(); i++) {
				BlockPos p = corner.offset(offset(state.getValue(FACING), i));
				BlockState s = level.getBlockState(p);
				if (!p.equals(pos) && s.is(this) && s.getValue(FACING) == state.getValue(FACING) && s.getValue(part()) == i) {
					level.destroyBlock(p, i == 0 && !player.isCreative(), player); // (the item belongs to part 0)
				}
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer sp) {
			CityOffice.open(sp, pos, upright());
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	/** The mayor's table with a small model of the City on it. */
	public static final class Table extends CityFurnitureBlock {
		public static final MapCodec<Table> CODEC = simpleCodec(Table::new);
		public static final IntegerProperty PART = IntegerProperty.create("part", 0, 3);
		private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 14, 16);

		public Table(Properties properties) {
			super(properties);
		}

		@Override
		protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
			return CODEC;
		}

		@Override
		public IntegerProperty part() {
			return PART;
		}

		@Override
		public int columns() {
			return 2;
		}

		@Override
		public int rows() {
			return 2;
		}

		@Override
		protected boolean upright() {
			return false;
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return SHAPE;
		}
	}

	/** v0.18.11 City v2 part 5: the Job Board, where a player starts a shift. */
	public static final class Jobs extends CityFurnitureBlock {
		public static final MapCodec<Jobs> CODEC = simpleCodec(Jobs::new);
		public static final IntegerProperty PART = IntegerProperty.create("part", 0, 5);

		public Jobs(Properties properties) {
			super(properties);
		}

		@Override
		protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
			return CODEC;
		}

		@Override
		public IntegerProperty part() {
			return PART;
		}

		@Override
		public int columns() {
			return 3;
		}

		@Override
		public int rows() {
			return 2;
		}

		@Override
		protected boolean upright() {
			return true;
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (player instanceof ServerPlayer sp) {
				com.projecthero.mod.city.jobs.CityJobs.open(sp, pos);
			}
			return InteractionResult.sidedSuccess(level.isClientSide());
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return Board.flat(state.getValue(FACING));
		}
	}

	/** The police's cork board, flat against the wall behind it. */
	public static final class Board extends CityFurnitureBlock {
		public static final MapCodec<Board> CODEC = simpleCodec(Board::new);
		public static final IntegerProperty PART = IntegerProperty.create("part", 0, 14);
		private static final VoxelShape N = Block.box(0, 0, 14, 16, 16, 16), S = Block.box(0, 0, 0, 16, 16, 2), E = Block.box(0, 0, 0, 2, 16, 16),
				W = Block.box(14, 0, 0, 16, 16, 16);

		public Board(Properties properties) {
			super(properties);
		}

		@Override
		protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
			return CODEC;
		}

		@Override
		public IntegerProperty part() {
			return PART;
		}

		@Override
		public int columns() {
			return 5;
		}

		@Override
		public int rows() {
			return 3;
		}

		@Override
		protected boolean upright() {
			return true;
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return flat(state.getValue(FACING));
		}

		static VoxelShape flat(Direction facing) {
			return switch (facing) {
				case SOUTH -> S;
				case EAST -> E;
				case WEST -> W;
				default -> N;
			};
		}
	}
}
