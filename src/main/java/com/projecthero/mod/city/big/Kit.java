package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.block.state.properties.WallSide;

/**
 * The drawing board for one {@link Model}. {@code y = 0} is the ground's surface (the floor one walks on is at y 0, feet at
 * y 1), the street is at the highest z. {@link #build} joins fences, panes, walls and stairs up the way the game does.
 */
public class Kit {
	public static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final Direction[] FLAT = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

	public final int w;
	public final int d;
	public final int below;
	public final int above;
	public final Rng rng;
	private final BlockState[] cells;
	private final List<Model.Spot> spots = new ArrayList<>();
	private final Map<Integer, CompoundTag> data = new HashMap<>();

	public Kit(int w, int d, int below, int above, Rng rng) {
		this.w = w;
		this.d = d;
		this.below = below;
		this.above = above;
		this.rng = rng;
		this.cells = new BlockState[w * d * (below + above + 1)];
	}

	private int idx(int x, int y, int z) {
		int row = y + below;
		return x < 0 || z < 0 || row < 0 || x >= w || z >= d || row > below + above ? -1 : Model.index(x, row, z, w, d);
	}

	// ---------------------------------------------------------------- single blocks

	public BlockState get(int x, int y, int z) {
		int i = idx(x, y, z);
		return i < 0 ? null : cells[i];
	}

	public boolean free(int x, int y, int z) {
		int i = idx(x, y, z);
		return i >= 0 && (cells[i] == null || cells[i].isAir());
	}

	public void set(int x, int y, int z, BlockState s) {
		int i = idx(x, y, z);
		if (i >= 0) {
			cells[i] = s;
			if (!data.isEmpty()) {
				data.remove(i);
			}
		}
	}

	public void set(int x, int y, int z, Block b) {
		set(x, y, z, b.defaultBlockState());
	}

	/** Only where nothing (or air) is yet. */
	public void add(int x, int y, int z, BlockState s) {
		if (free(x, y, z)) {
			set(x, y, z, s);
		}
	}

	public void add(int x, int y, int z, Block b) {
		add(x, y, z, b.defaultBlockState());
	}

	public void data(int x, int y, int z, CompoundTag tag) {
		int i = idx(x, y, z);
		if (i >= 0) {
			data.put(i, tag);
		}
	}

	public void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState s) {
		for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
			for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
				for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
					set(x, y, z, s);
				}
			}
		}
	}

	public void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block b) {
		fill(x1, y1, z1, x2, y2, z2, b.defaultBlockState());
	}

	/** The four upright sides of a box. */
	public void walls(int x1, int y1, int z1, int x2, int y2, int z2, BlockState s) {
		fill(x1, y1, z1, x2, y2, z1, s);
		fill(x1, y1, z2, x2, y2, z2, s);
		fill(x1, y1, z1, x1, y2, z2, s);
		fill(x2, y1, z1, x2, y2, z2, s);
	}

	public void walls(int x1, int y1, int z1, int x2, int y2, int z2, Block b) {
		walls(x1, y1, z1, x2, y2, z2, b.defaultBlockState());
	}

	/** A floor of mixed blocks: each cell one of {@code mix}, the first ones more often. */
	public void mix(int x1, int y, int z1, int x2, int z2, Block... mix) {
		for (int z = z1; z <= z2; z++) {
			for (int x = x1; x <= x2; x++) {
				set(x, y, z, mix[Math.min(rng.below(mix.length), rng.below(mix.length))]);
			}
		}
	}

	public void checker(int x1, int y, int z1, int x2, int z2, Block a, Block b) {
		for (int z = z1; z <= z2; z++) {
			for (int x = x1; x <= x2; x++) {
				set(x, y, z, (x + z & 1) == 0 ? a : b);
			}
		}
	}

	// ---------------------------------------------------------------- block shapes

	public static BlockState stair(Block b, Direction f, boolean top) {
		return b.defaultBlockState().setValue(StairBlock.FACING, f).setValue(StairBlock.HALF, top ? Half.TOP : Half.BOTTOM);
	}

	public static BlockState slab(Block b, boolean top) {
		return b.defaultBlockState().setValue(SlabBlock.TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
	}

	public static BlockState axis(Block b, Direction.Axis a) {
		return b.defaultBlockState().setValue(RotatedPillarBlock.AXIS, a);
	}

	public static BlockState facing(Block b, Direction f) {
		BlockState s = b.defaultBlockState();
		if (s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) && f.getAxis().isHorizontal()) {
			return s.setValue(BlockStateProperties.HORIZONTAL_FACING, f);
		}
		return s.hasProperty(BlockStateProperties.FACING) ? s.setValue(BlockStateProperties.FACING, f) : s;
	}

	public static BlockState hanging(Block lantern) {
		return lantern.defaultBlockState().setValue(LanternBlock.HANGING, true);
	}

	public static BlockState leaves(Block b) {
		return b.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
	}

	public static BlockState trap(Block b, Direction f, boolean top, boolean open) {
		return b.defaultBlockState().setValue(TrapDoorBlock.FACING, f).setValue(TrapDoorBlock.HALF, top ? Half.TOP : Half.BOTTOM).setValue(TrapDoorBlock.OPEN, open);
	}

	public static BlockState lit(Block b, boolean on) {
		BlockState s = b.defaultBlockState();
		return s.hasProperty(BlockStateProperties.LIT) ? s.setValue(BlockStateProperties.LIT, on) : s;
	}

	/** One of the mod's own blocks by name; a crafting table if it isn't there (the preview tool). */
	public static BlockState hero(String path, Direction f) {
		Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("projecthero", path));
		return b == Blocks.AIR ? Blocks.CRAFTING_TABLE.defaultBlockState() : facing(b, f);
	}

	/** The City Table or the Crime Board, every block of it; {@code x, y, z} is its front (or lower) left. */
	public void furniture(String path, int x, int y, int z, Direction f) {
		if (BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("projecthero", path)) instanceof com.projecthero.mod.city.CityFurnitureBlock b) {
			for (int i = 0; i < b.columns() * b.rows(); i++) {
				net.minecraft.core.BlockPos p = b.offset(f, i);
				set(x + p.getX(), y + p.getY(), z + p.getZ(), facing(b, f).setValue(b.part(), i));
			}
		}
	}

	/** A door whose outside is towards {@code out}, on the floor at {@code y - 1}. */
	public void door(int x, int y, int z, Block b, Direction out, boolean rightHinge) {
		BlockState s = b.defaultBlockState().setValue(DoorBlock.FACING, out.getOpposite())
				.setValue(DoorBlock.HINGE, rightHinge ? net.minecraft.world.level.block.state.properties.DoorHingeSide.RIGHT : net.minecraft.world.level.block.state.properties.DoorHingeSide.LEFT);
		set(x, y, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		set(x, y + 1, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
	}

	/** A bed with its foot at (x, z) and its pillow one further towards {@code f}. */
	public boolean bed(int x, int y, int z, Block b, Direction f) {
		int hx = x + f.getStepX();
		int hz = z + f.getStepZ();
		if (!free(x, y, z) || !free(hx, y, hz)) {
			return false;
		}
		BlockState s = b.defaultBlockState().setValue(BedBlock.FACING, f);
		set(x, y, z, s.setValue(BedBlock.PART, BedPart.FOOT));
		set(hx, y, hz, s.setValue(BedBlock.PART, BedPart.HEAD));
		return true;
	}

	public void ladder(int x, int y1, int y2, int z, Direction out) {
		for (int y = y1; y <= y2; y++) {
			set(x, y, z, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, out));
		}
	}

	// ---------------------------------------------------------------- marks

	List<Model.Spot> marks(Model.Mark m) {
		List<Model.Spot> out = new ArrayList<>();
		for (Model.Spot s : spots) {
			if (s.mark() == m) {
				out.add(s);
			}
		}
		return out;
	}

	void unmark(Model.Spot s) {
		spots.remove(s);
	}

	public void mark(Model.Mark m, int x, int y, int z) {
		mark(m, x, y, z, 0, 0, 0);
	}

	public void mark(Model.Mark m, int x, int y, int z, int sx, int sy, int sz) {
		spots.add(new Model.Spot(m, x, y, z, sx, sy, sz));
	}

	public void villager(int x, int y, int z) {
		mark(Model.Mark.VILLAGER, x, y, z);
	}

	// ---------------------------------------------------------------- done

	/** The last touches before the model is made. */
	void finish() {
	}

	private final java.util.LinkedHashMap<Integer, BlockState> borrowed = new java.util.LinkedHashMap<>();

	/** What stands in this cell now comes back when the drawing is done. */
	void borrow(int x, int y, int z) {
		if (x >= 0 && z >= 0 && x < w && z < d && y >= -below && y <= above) {
			int i = Model.index(x, y + below, z, w, d);
			borrowed.putIfAbsent(i, cells[i]);
		}
	}

	public Model build() {
		finish();
		borrowed.forEach((i, s) -> cells[i] = s);
		int top = below + above;
		int layer = w * d;
		boolean empty = true;
		while (top > below && empty) {
			for (int i = top * layer; i < (top + 1) * layer; i++) {
				if (cells[i] != null) {
					empty = false;
					break;
				}
			}
			if (empty) {
				top--;
			}
		}
		int h = top + 1;
		short[] out = new short[layer * h];
		IdentityHashMap<BlockState, Integer> ids = new IdentityHashMap<>();
		List<BlockState> states = new ArrayList<>();
		for (int row = 0; row < h; row++) {
			for (int z = 0; z < d; z++) {
				for (int x = 0; x < w; x++) {
					int i = Model.index(x, row, z, w, d);
					BlockState s = cells[i];
					if (s == null) {
						continue;
					}
					s = joined(s, x, row - below, z);
					Integer id = ids.get(s);
					if (id == null) {
						states.add(s);
						id = states.size();
						ids.put(s, id);
					}
					out[i] = id.shortValue();
				}
			}
		}
		return new Model(w, h, d, below, out, states, spots, data.isEmpty() ? Map.of() : data);
	}

	private boolean sturdy(BlockState s, Direction side) {
		return s != null && !s.isAir() && !(s.getBlock() instanceof LeavesBlock) && s.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, side);
	}

	private BlockState joined(BlockState s, int x, int y, int z) {
		Block b = s.getBlock();
		if (b instanceof StairBlock) {
			return s.setValue(StairBlock.SHAPE, stairShape(s, x, y, z));
		}
		if (b instanceof FenceBlock || b instanceof IronBarsBlock) {
			for (Direction f : FLAT) {
				BlockState o = get(x + f.getStepX(), y, z + f.getStepZ());
				boolean on = o != null && (b instanceof FenceBlock fence ? fence.connectsTo(o, sturdy(o, f.getOpposite()), f.getOpposite())
						: ((IronBarsBlock) b).attachsTo(o, sturdy(o, f.getOpposite())));
				s = s.setValue(side(f), on);
			}
			return s;
		}
		if (b instanceof WallBlock) {
			BlockState up = get(x, y + 1, z);
			boolean covered = up != null && !up.isAir();
			boolean[] on = new boolean[4];
			for (int i = 0; i < 4; i++) {
				Direction f = FLAT[i];
				BlockState o = get(x + f.getStepX(), y, z + f.getStepZ());
				on[i] = o != null && (o.getBlock() instanceof WallBlock || o.getBlock() instanceof IronBarsBlock || sturdy(o, f.getOpposite())
						|| o.getBlock() instanceof FenceGateBlock && o.getValue(FenceGateBlock.FACING).getAxis() != f.getAxis());
			}
			WallSide side = covered && sturdy(up, Direction.DOWN) ? WallSide.TALL : WallSide.LOW;
			s = s.setValue(WallBlock.NORTH_WALL, on[0] ? side : WallSide.NONE).setValue(WallBlock.EAST_WALL, on[1] ? side : WallSide.NONE)
					.setValue(WallBlock.SOUTH_WALL, on[2] ? side : WallSide.NONE).setValue(WallBlock.WEST_WALL, on[3] ? side : WallSide.NONE);
			boolean straight = on[0] && on[2] && !on[1] && !on[3] || on[1] && on[3] && !on[0] && !on[2];
			return s.setValue(WallBlock.UP, !straight || covered && !(up.getBlock() instanceof WallBlock && !sturdy(up, Direction.DOWN)));
		}
		return s;
	}

	private static BooleanProperty side(Direction f) {
		return switch (f) {
			case NORTH -> BlockStateProperties.NORTH;
			case EAST -> BlockStateProperties.EAST;
			case SOUTH -> BlockStateProperties.SOUTH;
			default -> BlockStateProperties.WEST;
		};
	}

	/** The game's own rule for corner stairs. */
	private StairsShape stairShape(BlockState s, int x, int y, int z) {
		Direction f = s.getValue(StairBlock.FACING);
		BlockState behind = get(x + f.getStepX(), y, z + f.getStepZ());
		if (behind != null && StairBlock.isStairs(behind) && s.getValue(StairBlock.HALF) == behind.getValue(StairBlock.HALF)) {
			Direction o = behind.getValue(StairBlock.FACING);
			if (o.getAxis() != f.getAxis() && turns(s, x, y, z, o.getOpposite())) {
				return o == f.getCounterClockWise() ? StairsShape.OUTER_LEFT : StairsShape.OUTER_RIGHT;
			}
		}
		BlockState front = get(x - f.getStepX(), y, z - f.getStepZ());
		if (front != null && StairBlock.isStairs(front) && s.getValue(StairBlock.HALF) == front.getValue(StairBlock.HALF)) {
			Direction o = front.getValue(StairBlock.FACING);
			if (o.getAxis() != f.getAxis() && turns(s, x, y, z, o)) {
				return o == f.getCounterClockWise() ? StairsShape.INNER_LEFT : StairsShape.INNER_RIGHT;
			}
		}
		return StairsShape.STRAIGHT;
	}

	private boolean turns(BlockState s, int x, int y, int z, Direction to) {
		BlockState o = get(x + to.getStepX(), y, z + to.getStepZ());
		return o == null || !StairBlock.isStairs(o) || o.getValue(StairBlock.FACING) != s.getValue(StairBlock.FACING) || o.getValue(StairBlock.HALF) != s.getValue(StairBlock.HALF);
	}
}
