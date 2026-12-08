package com.projecthero.mod.wolverine.chamber;

import com.mojang.serialization.MapCodec;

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
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.2: the Adamantium Chamber, a glass tank two blocks wide, two deep and three tall. {@code PART} = x + 2 z + 4 y in the tank's own
 * frame (front toward -z); part {@link #MASTER} holds the block entity and the whole model. The front is open until a run shuts it
 * ({@code CLOSED}), and while one is running nobody in survival can break it. See {@link AdamantiumChamber}.
 */
public class AdamantiumChamberBlock extends BaseEntityBlock {
	public static final MapCodec<AdamantiumChamberBlock> CODEC = simpleCodec(AdamantiumChamberBlock::new);
	public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, 11);
	public static final BooleanProperty CLOSED = BooleanProperty.create("closed");
	public static final int PARTS = 12;
	public static final int MASTER = 4;

	/** The tank's solid boxes in pixels (32 x 48 x 32); the last one is the front, only there while it is shut. */
	private static final int[][] BOXES = {
			{0, 0, 0, 32, 6, 32}, {0, 40, 0, 32, 48, 32}, {0, 6, 3, 4, 40, 29}, {28, 6, 3, 32, 40, 29}, {3, 6, 28, 29, 40, 32},
			{2, 6, 1, 7, 40, 5}, {25, 6, 1, 30, 40, 5}, {7, 6, 0, 25, 40, 4}};
	private static final VoxelShape[] SHAPES = new VoxelShape[PARTS * 8];

	static {
		for (Direction d : Direction.Plane.HORIZONTAL) {
			for (int part = 0; part < PARTS; part++) {
				for (int closed = 0; closed < 2; closed++) {
					VoxelShape shape = Shapes.empty();
					for (int i = 0; i < BOXES.length - 1 + closed; i++) {
						int[] b = BOXES[i];
						int ox = (part & 1) * 16, oz = (part >> 1 & 1) * 16, oy = (part >> 2) * 16;
						double x0 = Math.max(0, b[0] - ox), y0 = Math.max(0, b[1] - oy), z0 = Math.max(0, b[2] - oz);
						double x1 = Math.min(16, b[3] - ox), y1 = Math.min(16, b[4] - oy), z1 = Math.min(16, b[5] - oz);
						if (x0 < x1 && y0 < y1 && z0 < z1) {
							shape = Shapes.or(shape, switch (d) {
								case EAST -> box(16 - z1, y0, x0, 16 - z0, y1, x1);
								case SOUTH -> box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
								case WEST -> box(z0, y0, 16 - x1, z1, y1, 16 - x0);
								default -> box(x0, y0, z0, x1, y1, z1);
							});
						}
					}
					SHAPES[shapeIndex(d, part, closed == 1)] = shape.optimize();
				}
			}
		}
	}

	/** True while the rest of a broken tank is being cleared away. */
	private static final ThreadLocal<Boolean> CLEARING = ThreadLocal.withInitial(() -> false);
	private static final ThreadLocal<Boolean> NO_DROP = ThreadLocal.withInitial(() -> false);

	public AdamantiumChamberBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, MASTER).setValue(CLOSED, false));
	}

	private static int shapeIndex(Direction d, int part, boolean closed) {
		return (d.get2DDataValue() * PARTS + part) * 2 + (closed ? 1 : 0);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PART, CLOSED);
	}

	// ---------------- geometry ----------------

	/** The tank's frame turned to its facing: x to the right of the front-left corner, z to the back. */
	private static BlockPos turned(Direction facing, int x, int y, int z) {
		return switch (facing) {
			case EAST -> new BlockPos(-z, y, x);
			case SOUTH -> new BlockPos(-x, y, -z);
			case WEST -> new BlockPos(z, y, -x);
			default -> new BlockPos(x, y, z);
		};
	}

	/** Part 0 (front left, bottom) of the tank {@code state} at {@code pos} belongs to. */
	private static BlockPos origin(BlockState state, BlockPos pos) {
		int part = state.getValue(PART);
		return pos.subtract(turned(state.getValue(FACING), part & 1, part >> 2, part >> 1 & 1));
	}

	private static BlockPos partPos(BlockPos origin, Direction facing, int part) {
		return origin.offset(turned(facing, part & 1, part >> 2, part >> 1 & 1));
	}

	public static BlockPos master(BlockState state, BlockPos pos) {
		return partPos(origin(state, pos), state.getValue(FACING), MASTER);
	}

	/** Where he stands: the middle of the tank, on its floor. */
	public static Vec3 centre(BlockPos master, Direction facing) {
		BlockPos d = turned(facing, 1, 0, 1);
		return new Vec3(master.getX() + 0.5 + d.getX() * 0.5, master.getY() - 1 + 6.0 / 16.0, master.getZ() + 0.5 + d.getZ() * 0.5);
	}

	public static void setClosed(Level level, BlockPos master, boolean closed) {
		BlockState m = level.getBlockState(master);
		if (!(m.getBlock() instanceof AdamantiumChamberBlock) || m.getValue(CLOSED) == closed) {
			return;
		}
		BlockPos origin = origin(m, master);
		for (int part = 0; part < PARTS; part++) {
			BlockPos p = partPos(origin, m.getValue(FACING), part);
			BlockState s = level.getBlockState(p);
			if (s.is(m.getBlock())) {
				level.setBlock(p, s.setValue(CLOSED, closed), UPDATE_CLIENTS);
			}
		}
	}

	// ---------------- placing and breaking ----------------

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction facing = context.getHorizontalDirection().getOpposite();
		Level level = context.getLevel();
		for (int part = 0; part < PARTS; part++) {
			BlockPos p = partPos(context.getClickedPos(), facing, part);
			if (!level.isInWorldBounds(p) || !level.getWorldBorder().isWithinBounds(p) || !level.getBlockState(p).canBeReplaced(context)
					|| !level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(p)).isEmpty()) {
				return null;
			}
		}
		return defaultBlockState().setValue(FACING, facing).setValue(PART, 0);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		if (!level.isClientSide) {
			build(level, pos, state.getValue(FACING));
		}
	}

	/** A whole tank with its front-left bottom block at {@code origin}; returns the master's position. */
	public BlockPos build(Level level, BlockPos origin, Direction facing) {
		for (int part = 0; part < PARTS; part++) {
			level.setBlock(partPos(origin, facing, part), defaultBlockState().setValue(FACING, facing).setValue(PART, part), UPDATE_ALL);
		}
		return partPos(origin, facing, MASTER);
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide) {
			NO_DROP.set(player.isCreative());
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
		if (!next.is(this) && !CLEARING.get() && !level.isClientSide) {
			CLEARING.set(true);
			try {
				BlockPos origin = origin(state, pos);
				for (int part = 0; part < PARTS; part++) {
					BlockPos p = partPos(origin, state.getValue(FACING), part);
					BlockState s = level.getBlockState(p);
					if (!p.equals(pos) && s.is(this) && s.getValue(PART) == part && s.getValue(FACING) == state.getValue(FACING)) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), UPDATE_ALL);
					}
				}
				if (!NO_DROP.get()) {
					popResource(level, pos, new ItemStack(this));
				}
			} finally {
				CLEARING.set(false);
				NO_DROP.set(false);
			}
		}
		super.onRemove(state, level, pos, next, moved);
	}

	/** Nobody breaks into a run (creative still can, and that ends it). */
	@Override
	protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
		return state.getValue(CLOSED) ? 0.0f : super.getDestroyProgress(state, player, level, pos);
	}

	// ---------------- shape ----------------

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES[shapeIndex(state.getValue(FACING), state.getValue(PART), state.getValue(CLOSED))];
	}

	/** The camera looks straight through the glass. */
	@Override
	protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
		return true;
	}

	@Override
	protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
		return 1.0f;
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	// ---------------- using it ----------------

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer sp) {
			AdamantiumChamber.offer(sp, master(state, pos));
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(PART) == MASTER ? new AdamantiumChamberBlockEntity(pos, state) : null;
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return createTickerHelper(type, AdamantiumChamber.BLOCK_ENTITY, level.isClientSide ? AdamantiumChamberBlockEntity::clientTick
				: AdamantiumChamberBlockEntity::serverTick);
	}
}
