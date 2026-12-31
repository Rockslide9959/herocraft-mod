package com.projecthero.mod.city.metro;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.city.CityFacingBlock;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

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
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The platform gates, the ticket machine and the boards of the metro. */
public final class MetroBlocks {
	private MetroBlocks() {
	}

	private static VoxelShape turned(Direction f, double x0, double y0, double z0, double x1, double y1, double z1) {
		return switch (f) { // (given for a block that faces north)
			case SOUTH -> Block.box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
			case WEST -> Block.box(z0, y0, 16 - x1, z1, y1, 16 - x0);
			case EAST -> Block.box(16 - z1, y0, x0, 16 - z0, y1, x1);
			default -> Block.box(x0, y0, z0, x1, y1, z1);
		};
	}

	/** A glass screen along the edge of the platform. It faces the track; where a train's doors stop it slides open. */
	public static final class Gate extends CityFacingBlock {
		public static final MapCodec<Gate> CODEC = simpleCodec(Gate::new);
		public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

		public Gate(Properties p) {
			super(p);
			registerDefaultState(defaultBlockState().setValue(OPEN, false));
		}

		@Override
		protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
			return CODEC;
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
			super.createBlockStateDefinition(b);
			b.add(OPEN);
		}

		@Override
		protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
			return s.getValue(OPEN) ? turned(s.getValue(FACING), 0, 0, 0, 16, 1, 3) : turned(s.getValue(FACING), 0, 0, 0, 16, 16, 3);
		}

		@Override
		protected VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
			return s.getValue(OPEN) ? Shapes.empty() : turned(s.getValue(FACING), 0, 0, 0, 16, 24, 3);
		}

		@Override
		protected boolean isPathfindable(BlockState s, PathComputationType t) {
			return s.getValue(OPEN);
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext c) {
			return defaultBlockState().setValue(FACING, c.getHorizontalDirection());
		}
	}

	/** Two blocks high. Sells tickets and shows the lines. */
	public static final class Machine extends CityFacingBlock {
		public static final MapCodec<Machine> CODEC = simpleCodec(Machine::new);
		public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

		public Machine(Properties p) {
			super(p);
			registerDefaultState(defaultBlockState().setValue(HALF, DoubleBlockHalf.LOWER));
		}

		@Override
		protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
			return CODEC;
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
			super.createBlockStateDefinition(b);
			b.add(HALF);
		}

		@Override
		protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
			return turned(s.getValue(FACING), 1, 0, 5, 15, s.getValue(HALF) == DoubleBlockHalf.UPPER ? 14 : 16, 16);
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext c) {
			BlockPos up = c.getClickedPos().above();
			return up.getY() < c.getLevel().getMaxBuildHeight() && c.getLevel().getBlockState(up).canBeReplaced(c) ? defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()) : null;
		}

		@Override
		public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity by, ItemStack stack) {
			l.setBlock(p.above(), s.setValue(HALF, DoubleBlockHalf.UPPER), 3);
		}

		@Override
		protected BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor l, BlockPos p, BlockPos np) {
			boolean lower = s.getValue(HALF) == DoubleBlockHalf.LOWER;
			return d == (lower ? Direction.UP : Direction.DOWN) && !(n.is(this) && n.getValue(HALF) != s.getValue(HALF)) ? Blocks.AIR.defaultBlockState() : super.updateShape(s, d, n, l, p, np);
		}

		@Override
		public BlockState playerWillDestroy(Level l, BlockPos p, BlockState s, Player by) {
			if (!l.isClientSide() && s.getValue(HALF) == DoubleBlockHalf.UPPER && l.getBlockState(p.below()).is(this)) {
				l.destroyBlock(p.below(), !by.isCreative(), by); // (the item belongs to the lower half)
			}
			return super.playerWillDestroy(l, p, s, by);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player by, BlockHitResult hit) {
			if (by instanceof ServerPlayer sp) {
				ServerPlayNetworking.send(sp, new MetroPayloads.Machine(p));
			}
			return InteractionResult.sidedSuccess(l.isClientSide());
		}
	}

	/** The next-train board and the line map: what they show is drawn by the client from {@link MetroPayloads.Info}. */
	public static final class Board extends CityFacingBlock implements EntityBlock {
		public static final MapCodec<Board> CODEC = simpleCodec(Board::new);

		public Board(Properties p) {
			super(p);
		}

		@Override
		protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
			return CODEC;
		}

		@Override
		protected RenderShape getRenderShape(BlockState s) {
			return RenderShape.ENTITYBLOCK_ANIMATED;
		}

		@Override
		protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
			return this == MetroContent.MAP ? turned(s.getValue(FACING), 0, 0, 14, 16, 16, 16) : turned(s.getValue(FACING), 0, 3, 6, 16, 16, 10);
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext c) {
			return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
			return new BoardEntity(p, s);
		}
	}

	public static final class BoardEntity extends BlockEntity {
		public BoardEntity(BlockPos p, BlockState s) {
			super(MetroContent.BOARD_ENTITY, p, s);
		}
	}
}
