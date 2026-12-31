package com.projecthero.mod.city.big;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Walks through a building the way a player does (0.6 wide, 1.8 high, at most one block up at a time, doors open) and says which doors can't be
 * walked through and which places can't be reached from the street. It only reads a drawing, so every type and variant can be
 * checked without a world.
 */
public final class DoorCheck {
	/** The drawing being walked; null is ground below y 1 and air above. */
	@FunctionalInterface
	public interface Cells {
		BlockState at(int x, int y, int z);
	}

	/** Something wrong at a cell of the box. */
	public record Problem(int x, int y, int z, String what) {
		@Override
		public String toString() {
			return what + " at " + x + " " + y + " " + z;
		}
	}

	private static final AABB[] NOTHING = {};
	private static final Map<BlockState, AABB[]> SHAPES = new IdentityHashMap<>();
	private static final double HALF = 0.3;
	private static final double TALL = 1.8;

	private final Cells cells;
	private final int x0, y0, z0, w, h, d;
	/** The height one stands at in a cell, in 1/16 above its bottom, or -1. */
	private final byte[] floor;
	private final boolean[] seen;

	/** The box is inclusive. */
	public DoorCheck(Cells cells, int x1, int y1, int z1, int x2, int y2, int z2) {
		this.cells = cells;
		this.x0 = x1;
		this.y0 = y1;
		this.z0 = z1;
		this.w = x2 - x1 + 1;
		this.h = y2 - y1 + 1;
		this.d = z2 - z1 + 1;
		this.floor = new byte[w * h * d];
		this.seen = new boolean[floor.length];
		for (int y = y1; y <= y2; y++) {
			for (int z = z1; z <= z2; z++) {
				for (int x = x1; x <= x2; x++) {
					floor[i(x, y, z)] = (byte) floorAt(x, y, z);
				}
			}
		}
	}

	private int i(int x, int y, int z) {
		return ((y - y0) * d + z - z0) * w + x - x0;
	}

	private boolean in(int x, int y, int z) {
		return x >= x0 && y >= y0 && z >= z0 && x < x0 + w && y < y0 + h && z < z0 + d;
	}

	// ---------------------------------------------------------------- blocks

	private static final AABB[] FULL = {new AABB(0, 0, 0, 1, 1, 1)};

	private AABB[] shape(int x, int y, int z) {
		BlockState s = cells.at(x, y, z);
		if (s == null) {
			return y <= 0 ? FULL : NOTHING;
		}
		synchronized (SHAPES) {
			return SHAPES.computeIfAbsent(s, DoorCheck::shapeOf);
		}
	}

	private static AABB[] shapeOf(BlockState s) {
		Block b = s.getBlock();
		if (b instanceof DoorBlock || b instanceof FenceGateBlock || b instanceof ScaffoldingBlock || climbs(s)) {
			return NOTHING; // (doors and gates open)
		}
		if (!s.getFluidState().isEmpty() && s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty()) {
			return NOTHING;
		}
		VoxelShape v = s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
		return v.toAabbs().toArray(NOTHING);
	}

	private static boolean climbs(BlockState s) {
		return s != null && (s.getBlock() instanceof LadderBlock || s.getBlock() instanceof VineBlock || s.getBlock() instanceof ScaffoldingBlock);
	}

	private boolean climbable(int x, int y, int z) {
		BlockState s = cells.at(x, y, z);
		return climbs(s) || s != null && s.getBlock() instanceof TrapDoorBlock && climbs(cells.at(x, y - 1, z));
	}

	private static boolean bad(BlockState s) {
		return s != null && (!s.getFluidState().isEmpty() || s.getBlock() instanceof BaseFireBlock || s.is(BlockTags.CAMPFIRES));
	}

	/** Is the space free of anything one bumps into? In the cell's own coordinates, reaching into its neighbours. */
	private boolean clear(double ax, double ay, double az, double bx, double by, double bz) {
		double e = 1e-4;
		for (int y = (int) Math.floor(ay - 0.51); y <= (int) Math.floor(by - e); y++) { // (a fence stands up into the cell above)
			for (int z = (int) Math.floor(az + e); z <= (int) Math.floor(bz - e); z++) {
				for (int x = (int) Math.floor(ax + e); x <= (int) Math.floor(bx - e); x++) {
					for (AABB a : shape(x, y, z)) {
						if (x + a.maxX > ax + e && x + a.minX < bx - e && y + a.maxY > ay + e && y + a.minY < by - e && z + a.maxZ > az + e && z + a.minZ < bz - e
								&& !(cells.at(x, y, z) != null && climbable(x, y, z))) {
							return false;
						}
					}
				}
			}
		}
		return true;
	}

	/** How high one stands with the feet in this cell: on the block below (0) or on something low inside it. */
	private int floorAt(int x, int y, int z) {
		BlockState here = cells.at(x, y, z);
		if (bad(here)) {
			return -1;
		}
		double top = -1;
		for (AABB a : shape(x, y, z)) {
			if (a.maxX > 0.5 - HALF && a.minX < 0.5 + HALF && a.maxZ > 0.5 - HALF && a.minZ < 0.5 + HALF) {
				top = Math.max(top, a.maxY);
			}
		}
		if (top < 0) {
			for (AABB a : shape(x, y - 1, z)) {
				if (a.maxY >= 0.93 && a.maxY <= 1 && a.maxX > 0.5 - HALF && a.minX < 0.5 + HALF && a.maxZ > 0.5 - HALF && a.minZ < 0.5 + HALF) {
					top = 0;
				}
			}
			if (top < 0 && !climbable(x, y, z)) {
				return -1;
			}
			top = 0;
		}
		if (top >= 1 || !clear(x + 0.5 - HALF, y + top, z + 0.5 - HALF, x + 0.5 + HALF, y + top + TALL, z + 0.5 + HALF)) {
			return -1;
		}
		return (int) Math.round(top * 16);
	}

	/** Where one ends up walking from a cell to the next column ({@code f}), or MIN_VALUE. */
	private int step(int x, int y, int z, Direction f) {
		int nx = x + f.getStepX();
		int nz = z + f.getStepZ();
		double from = y + floor[i(x, y, z)] / 16.0;
		for (int dy = 1; dy >= -1; dy--) {
			if (!in(nx, y + dy, nz) || floor[i(nx, y + dy, nz)] < 0) {
				continue;
			}
			double to = y + dy + floor[i(nx, y + dy, nz)] / 16.0;
			if (Math.abs(to - from) > 1.01) {
				continue;
			}
			double feet = Math.max(from, to);
			if (clear(Math.min(x, nx) + 0.5 - HALF, feet, Math.min(z, nz) + 0.5 - HALF, Math.max(x, nx) + 0.5 + HALF, feet + TALL, Math.max(z, nz) + 0.5 + HALF)) {
				return y + dy;
			}
		}
		return Integer.MIN_VALUE;
	}

	// ---------------------------------------------------------------- walking

	/** Everything that can be walked to from here is reached from now on. */
	public boolean walkFrom(int x, int y, int z) {
		if (!in(x, y, z) || floor[i(x, y, z)] < 0) {
			return false;
		}
		ArrayDeque<int[]> todo = new ArrayDeque<>();
		if (!seen[i(x, y, z)]) {
			seen[i(x, y, z)] = true;
			todo.add(new int[] {x, y, z});
		}
		while (!todo.isEmpty()) {
			int[] c = todo.poll();
			for (Direction f : Direction.Plane.HORIZONTAL) {
				int ny = step(c[0], c[1], c[2], f);
				if (ny != Integer.MIN_VALUE) {
					visit(c[0] + f.getStepX(), ny, c[2] + f.getStepZ(), todo);
				}
			}
			for (int up = -1; up <= 1; up += 2) {
				if (climbable(c[0], c[1], c[2]) || climbable(c[0], c[1] + up, c[2])) {
					visit(c[0], c[1] + up, c[2], todo);
				}
			}
		}
		return true;
	}

	private void visit(int x, int y, int z, ArrayDeque<int[]> todo) {
		if (in(x, y, z) && floor[i(x, y, z)] >= 0 && !seen[i(x, y, z)]) {
			seen[i(x, y, z)] = true;
			todo.add(new int[] {x, y, z});
		}
	}

	public boolean reached(int x, int y, int z) {
		return in(x, y, z) && seen[i(x, y, z)];
	}

	public boolean standable(int x, int y, int z) {
		return in(x, y, z) && floor[i(x, y, z)] >= 0;
	}

	/** Is there a reached cell within this many blocks (and one up or down)? */
	public boolean reachedNear(int x, int y, int z, int far) {
		for (int dy = -1; dy <= 1; dy++) {
			for (int b = -far; b <= far; b++) {
				for (int a = -far; a <= far; a++) {
					if (reached(x + a, y + dy, z + b)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	// ---------------------------------------------------------------- the doors

	/** Every door in the part of the box that is asked about: can one walk up to it, through it and on, on both sides? */
	public List<Problem> doors(int x1, int y1, int z1, int x2, int y2, int z2) {
		List<Problem> out = new ArrayList<>();
		for (int y = y1; y <= y2; y++) {
			for (int z = z1; z <= z2; z++) {
				for (int x = x1; x <= x2; x++) {
					BlockState s = cells.at(x, y, z);
					if (s != null && s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
						door(x, y, z, s, out);
					}
				}
			}
		}
		return out;
	}

	private void door(int x, int y, int z, BlockState s, List<Problem> out) {
		BlockState top = cells.at(x, y + 1, z);
		if (top == null || !(top.getBlock() instanceof DoorBlock)) {
			out.add(new Problem(x, y, z, "half a door"));
			return;
		}
		if (!((DoorBlock) s.getBlock()).type().canOpenByHand() && !switched(x, y, z)) {
			out.add(new Problem(x, y, z, "an iron door without a button"));
		}
		if (floor[i(x, y, z)] < 0) {
			out.add(new Problem(x, y, z, "no room in the door"));
			return;
		}
		Direction f = s.getValue(DoorBlock.FACING);
		boolean way = false;
		for (Direction side : new Direction[] {f, f.getOpposite()}) {
			int ny = step(x, y, z, side);
			if (ny == Integer.MIN_VALUE || height(x + side.getStepX(), ny, z + side.getStepZ()) - height(x, y, z) > 0.6) { // (nobody should have to climb over something to get through a door)
				out.add(new Problem(x, y, z, "blocked to the " + side.getName() + " by " + what(x, y, z, side)));
			} else {
				way |= seen[i(x + side.getStepX(), ny, z + side.getStepZ())];
				int n = beyond(x + side.getStepX(), ny, z + side.getStepZ(), x, z);
				int bx = x + side.getStepX() * 2;
				int bz = z + side.getStepZ() * 2;
				if (n < 4 && shape(bx, ny + 2, bz).length == 0 && step(x + side.getStepX(), ny, z + side.getStepZ(), side) == Integer.MIN_VALUE) { // (furniture, not a small room's wall)
					out.add(new Problem(x, y, z, "boxed in to the " + side.getName() + " with " + n));
				}
			}
		}
		if (!seen[i(x, y, z)]) {
			out.add(new Problem(x, y, z, way ? "not reached though its side is" : "no way to this door"));
		}
	}

	private String what(int x, int y, int z, Direction f) {
		StringBuilder b = new StringBuilder();
		for (int dy = 2; dy >= -1; dy--) {
			BlockState s = cells.at(x + f.getStepX(), y + dy, z + f.getStepZ());
			b.append(b.isEmpty() ? "" : " / ").append(s == null ? "-" : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath()
					+ (s.hasProperty(StairBlock.HALF) ? s.getValue(StairBlock.HALF) == Half.TOP ? "(top)" : "(bottom)" : ""));
		}
		return b.toString();
	}

	/** How many cells one gets to on this side of a door without going back through it, up to 4. */
	private int beyond(int x, int y, int z, int doorX, int doorZ) {
		List<int[]> found = new ArrayList<>();
		found.add(new int[] {x, y, z});
		for (int k = 0; k < found.size() && found.size() < 4; k++) {
			int[] c = found.get(k);
			for (Direction f : Direction.Plane.HORIZONTAL) {
				int ny = step(c[0], c[1], c[2], f);
				int nx = c[0] + f.getStepX();
				int nz = c[2] + f.getStepZ();
				if (ny != Integer.MIN_VALUE && (nx != doorX || nz != doorZ) && found.stream().noneMatch(o -> o[0] == nx && o[1] == ny && o[2] == nz)) {
					found.add(new int[] {nx, ny, nz});
				}
			}
			if (climbable(c[0], c[1], c[2])) {
				return 4;
			}
		}
		return Math.min(4, found.size());
	}

	private double height(int x, int y, int z) {
		return y + floor[i(x, y, z)] / 16.0;
	}

	private boolean switched(int x, int y, int z) {
		for (int dy = -1; dy <= 2; dy++) {
			for (int b = -2; b <= 2; b++) {
				for (int a = -2; a <= 2; a++) {
					BlockState s = cells.at(x + a, y + dy, z + b);
					if (s != null && (s.getBlock() instanceof ButtonBlock || s.getBlock() instanceof LeverBlock || s.getBlock() instanceof PressurePlateBlock)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/**
	 * Rooms nobody gets into: groups of at least {@code least} neighbouring cells under a roof where one could stand but which weren't reached.
	 * One cell of each, and how many there are.
	 */
	public List<Problem> shutRooms(int x1, int y1, int z1, int x2, int y2, int z2, int least) {
		List<Problem> out = new ArrayList<>();
		boolean[] done = new boolean[seen.length];
		for (int y = y1; y <= y2; y++) {
			for (int z = z1; z <= z2; z++) {
				for (int x = x1; x <= x2; x++) {
					int at = i(x, y, z);
					if (floor[at] < 0 || seen[at] || done[at]) {
						continue;
					}
					ArrayDeque<int[]> todo = new ArrayDeque<>();
					todo.add(new int[] {x, y, z});
					done[at] = true;
					int n = 0;
					int roofed = 0;
					while (!todo.isEmpty()) {
						int[] c = todo.poll();
						n++;
						for (int up = c[1] + 2; up < c[1] + 14 && in(c[0], up, c[2]); up++) {
							BlockState s = cells.at(c[0], up, c[2]);
							if (s != null && !s.isAir()) {
								roofed++;
								break;
							}
						}
						for (Direction f : Direction.Plane.HORIZONTAL) {
							int ny = step(c[0], c[1], c[2], f);
							if (ny != Integer.MIN_VALUE && !done[i(c[0] + f.getStepX(), ny, c[2] + f.getStepZ())]) {
								done[i(c[0] + f.getStepX(), ny, c[2] + f.getStepZ())] = true;
								todo.add(new int[] {c[0] + f.getStepX(), ny, c[2] + f.getStepZ()});
							}
						}
					}
					if (n >= least && roofed * 3 >= n * 2) {
						out.add(new Problem(x, y, z, "a shut room of " + n));
					}
				}
			}
		}
		return out;
	}

	// ---------------------------------------------------------------- whole places

	/** Draws a City's chunks as they are needed and keeps the last few. */
	public static final class Sheets implements Cells {
		private final CityPlan plan;
		private final Map<Long, ChunkCanvas> drawn = new java.util.LinkedHashMap<>(64, 0.75f, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<Long, ChunkCanvas> e) {
				return size() > 80;
			}
		};

		public Sheets(CityPlan plan) {
			this.plan = plan;
		}

		/** By plan coordinates. */
		@Override
		public BlockState at(int u, int y, int v) {
			int x = u + plan.cx;
			int z = v + plan.cz;
			long key = net.minecraft.world.level.ChunkPos.asLong(x >> 4, z >> 4);
			ChunkCanvas c = drawn.get(key);
			if (c == null) {
				c = CityPainter.paint(plan, x >> 4, z >> 4, null);
				drawn.put(key, c);
			}
			BlockState s = c.atWorld(x, y, z);
			if (s == null) {
				int clear = c.clearAbove((z & 15) << 4 | x & 15);
				return y <= (clear == Integer.MAX_VALUE ? (int) Math.floor(plan.terrain.at(u, v)) : clear) ? net.minecraft.world.level.block.Blocks.STONE.defaultBlockState() : Kit.AIR;
			}
			return s;
		}
	}

	/**
	 * One building of a big City where it stands, with the street in front of it. {@code sheets} is asked by plan coordinates; problems are
	 * in the building's own.
	 */
	public static List<Problem> building(CityPlan p, int lot, Cells sheets, boolean rooms) {
		Lot l = p.lots().get(lot);
		Model m = Models.of(l);
		int out = 5;
		int top = m.highest() + 3;
		int low = Math.max(m.lowest(), -40);
		net.minecraft.world.level.block.Rotation back = Model.ROTATION[(4 - l.facing()) % 4];
		DoorCheck c = new DoorCheck((x, y, z) -> sheets.at(l.toU(x, z), l.level() + y, l.toV(x, z)).rotate(back), -out, low, -out, l.w() - 1 + out, top, l.d() - 1 + out);
		for (int z = -out; z < l.d() + out; z++) {
			for (int x = -out; x < l.w() + out; x++) {
				int u = l.toU(x, z);
				int v = l.toV(x, z);
				if (l.contains(u, v) || p.roadAt(u, v) == null && p.surfaceAt(u, v) != CityPlan.WALK) {
					continue;
				}
				int y = (int) Math.floor(p.groundAt(u, v) + 0.26) + 1 - l.level();
				c.walkFrom(x, y, z);
				c.walkFrom(x, y + 1, z);
			}
		}
		return c.verdict(m, l.w(), low, top, l.d(), rooms);
	}

	/** A building on its own, with a street along its front. */
	public static List<Problem> alone(Model m, boolean rooms) {
		int out = 3;
		DoorCheck c = new DoorCheck((x, y, z) -> m.at(x, y, z, 0), -1, m.lowest(), -1, m.w, m.highest() + 3, m.d - 1 + out);
		for (int x = 0; x < m.w; x++) {
			c.walkFrom(x, 1, m.d + 1);
		}
		return c.verdict(m, m.w, m.lowest(), m.highest(), m.d, rooms);
	}

	private List<Problem> verdict(Model m, int mw, int low, int top, int md, boolean rooms) {
		List<Problem> out = doors(0, low, 0, mw - 1, top - 1, md - 1);
		for (Model.Spot s : m.spots) {
			boolean onWall = s.mark() == Model.Mark.CRIME_BOARD || s.mark() == Model.Mark.JOB_BOARD || s.mark() == Model.Mark.CITY_TABLE;
			if (s.y() >= low && s.mark() != Model.Mark.BOAT && s.mark() != Model.Mark.CART && !reachedNear(s.x(), s.y(), s.z(), onWall ? 2 : 1)) {
				out.add(new Problem(s.x(), s.y(), s.z(), "nobody gets to " + s.mark()));
			}
		}
		if (rooms) {
			out.addAll(shutRooms(0, low, 0, mw - 1, top - 1, md - 1, 6));
		}
		return out;
	}
}
