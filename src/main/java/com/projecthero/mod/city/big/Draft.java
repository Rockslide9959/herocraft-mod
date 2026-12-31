package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A {@link Kit} that knows how buildings go together: storeys, walls with windows, stairwells, roofs, and rooms with
 * furniture. Furniture never lands on a cell marked with {@link #keep}, which is how doors and stairs stay free.
 */
class Draft extends Kit {
	static final Direction S = Direction.SOUTH, N = Direction.NORTH, E = Direction.EAST, W = Direction.WEST;

	/** The outside of a storey, walls included. */
	record Box(int x1, int z1, int x2, int z2) {
		Box in(int k) {
			return new Box(x1 + k, z1 + k, x2 - k, z2 - k);
		}

		int w() {
			return x2 - x1 + 1;
		}

		int d() {
			return z2 - z1 + 1;
		}

		int mx() {
			return (x1 + x2) / 2;
		}

		int mz() {
			return (z1 + z2) / 2;
		}
	}

	/** A wall's look. {@code side} 0 front, 1 left, 2 back, 3 right; {@code t} along it; {@code row} 0 is the floor plate. */
	interface Wall {
		BlockState at(int side, int t, int len, int row, int h);
	}

	/** Everything a building's look is made of. */
	static final class Style {
		Block wall = Blocks.BRICKS;
		Block trim = Blocks.STONE_BRICKS;
		Block glass = Blocks.GLASS_PANE;
		Block floor = Blocks.SPRUCE_PLANKS;
		Block inner = Blocks.WHITE_CONCRETE;
		Block roof = Blocks.STONE_BRICKS;
		Block roofStair = Blocks.STONE_BRICK_STAIRS;
		Block roofSlab = Blocks.STONE_BRICK_SLAB;
		Block door = Blocks.SPRUCE_DOOR;
		Block stair = Blocks.SPRUCE_STAIRS;
		Block carpet = Blocks.RED_CARPET;
		Block bed = Blocks.RED_BED;
		Block seat = Blocks.SPRUCE_STAIRS;
		Block table = Blocks.SPRUCE_SLAB;
		Block fence = Blocks.SPRUCE_FENCE;
		boolean modern;
	}

	final Lot lot;
	final Style st = new Style();
	private final Set<Long> kept = new HashSet<>();
	/** The steps of {@link #stairs}. */
	private final Set<Long> flights = new HashSet<>();
	/** Which sides have open air next to them, by side number. */
	final boolean[] openSide = {true, false, true, false};

	Draft(Lot l, int below, int above) {
		super(l.w(), l.d(), below, above, new Rng(l.seed()));
		this.lot = l;
		openSide[1] = (l.open() & 1) != 0;
		openSide[3] = (l.open() & 2) != 0;
	}

	// ---------------------------------------------------------------- keeping ways free

	void keep(int x, int y, int z) {
		kept.add(BlockPos.asLong(x, y, z));
	}

	void keep(int x1, int y, int z1, int x2, int z2) {
		for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
			for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
				keep(x, y, z);
			}
		}
	}

	boolean put(int x, int y, int z, BlockState s) {
		if (!free(x, y, z) || kept.contains(BlockPos.asLong(x, y, z))) {
			return false;
		}
		set(x, y, z, s);
		return true;
	}

	boolean put(int x, int y, int z, Block b) {
		return put(x, y, z, b.defaultBlockState());
	}

	boolean canPut(int x, int y, int z) {
		return free(x, y, z) && !kept.contains(BlockPos.asLong(x, y, z));
	}

	boolean solid(int x, int y, int z) {
		BlockState s = get(x, y, z);
		return s != null && s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) && !glassy(s);
	}

	static boolean glassy(BlockState s) {
		return s != null && (s.getBlock() instanceof net.minecraft.world.level.block.TransparentBlock || s.getBlock() instanceof net.minecraft.world.level.block.IronBarsBlock);
	}

	/** Someone starts out here, or on the nearest free spot of the same room; it stays free. */
	@Override
	public void villager(int x, int y, int z) {
		for (int r = 0; r <= 3; r++) {
			for (int b = -r; b <= r; b++) {
				for (int a = -r; a <= r; a++) {
					if (Math.max(Math.abs(a), Math.abs(b)) == r && free(x + a, y, z + b) && free(x + a, y + 1, z + b) && solid(x + a, y - 1, z + b) && sameRoom(x, y, z, x + a, z + b)) {
						mark(Model.Mark.VILLAGER, x + a, y, z + b);
						keep(x + a, y, z + b);
						return;
					}
				}
			}
		}
		mark(Model.Mark.VILLAGER, x, y, z);
	}

	private boolean sameRoom(int x, int y, int z, int x2, int z2) {
		int n = Math.max(Math.abs(x2 - x), Math.abs(z2 - z));
		for (int i = 0; i <= n; i++) {
			if (solid(n == 0 ? x : x + (x2 - x) * i / n, y + 1, n == 0 ? z : z + (z2 - z) * i / n)) {
				return false;
			}
		}
		return true;
	}

	/** Drawn as soon as the ground floor is there: the stairs down to the cellar, which that floor would cover. */
	Runnable afterGround;

	// ---------------------------------------------------------------- walls

	/** Windows {@code width} wide with {@code gap} between them, the same from both ends. */
	Wall punched(Block wall, Block trim, Block glass, int width, int gap, int lo, int hi) {
		return (side, t, len, row, h) -> {
			int m = Math.min(t, len - 1 - t);
			if (row == 0) {
				return trim.defaultBlockState();
			}
			int top = Math.min(hi, h - 1);
			boolean win = openSide[side] && m >= gap && (m - gap) % (width + gap) < width && row >= lo && row <= top;
			boolean lintel = openSide[side] && m >= gap && (m - gap) % (width + gap) < width && row == top + 1 && row < h;
			return (win ? glass : lintel ? trim : m == 0 && trim != wall ? trim : wall).defaultBlockState();
		};
	}

	/** All glass, with a post every few blocks and a band at each floor. */
	Wall curtain(Block glass, Block post, Block band, int every) {
		return (side, t, len, row, h) -> {
			int m = Math.min(t, len - 1 - t);
			return (row == 0 ? band : !openSide[side] || m % every == 0 ? post : glass).defaultBlockState();
		};
	}

	/** One long window right round each storey. */
	Wall ribbon(Block wall, Block glass, int lo, int hi) {
		return (side, t, len, row, h) -> (openSide[side] && row >= lo && row <= Math.min(hi, h - 1) && Math.min(t, len - 1 - t) > 0 ? glass : wall).defaultBlockState();
	}

	/** Upright piers with glass between, running past the floors. */
	Wall piers(Block pier, Block panel, Block glass, int every, int thick) {
		return (side, t, len, row, h) -> {
			int m = Math.min(t, len - 1 - t);
			return (!openSide[side] || m % every < thick ? pier : row == 0 || row == 1 && h > 3 ? panel : glass).defaultBlockState();
		};
	}

	/** Walls of one storey: rows {@code y .. y + h - 1}. */
	void wall(Box b, int y, int h, Wall w) {
		for (int row = 0; row < h; row++) {
			for (int t = 0; t < b.w(); t++) {
				set(b.x1 + t, y + row, b.z2, w.at(0, t, b.w(), row, h));
				set(b.x1 + t, y + row, b.z1, w.at(2, t, b.w(), row, h));
			}
			for (int t = 0; t < b.d(); t++) {
				if (t > 0 && t < b.d() - 1) {
					set(b.x1, y + row, b.z1 + t, w.at(1, t, b.d(), row, h));
					set(b.x2, y + row, b.z1 + t, w.at(3, t, b.d(), row, h));
				}
			}
		}
	}

	/** A whole storey: floor plate at {@code y}, air above it, walls round it. */
	void storey(Box b, int y, int h, Wall w, Block floor) {
		fill(b.x1 + 1, y, b.z1 + 1, b.x2 - 1, y, b.z2 - 1, floor);
		fill(b.x1 + 1, y + 1, b.z1 + 1, b.x2 - 1, y + h - 1, b.z2 - 1, AIR);
		wall(b, y, h, w);
		if (y == 0 && afterGround != null) {
			afterGround.run();
			afterGround = null;
		}
	}

	void plate(Box b, int y, Block s) {
		fill(b.x1, y, b.z1, b.x2, y, b.z2, s);
	}

	/** An opening with a door (or none if {@code door} is null) and nothing in front of it on either side. */
	void doorway(int x, int y, int z, Direction out, Block door, boolean hingeRight) {
		set(x, y, z, AIR);
		set(x, y + 1, z, AIR);
		if (door != null) {
			door(x, y, z, door, out, hingeRight);
		}
		ways.add(new Way(x, y, z, out));
		for (int k = -1; k <= 1; k++) {
			keep(x + out.getStepX() * k, y, z + out.getStepZ() * k);
			keep(x + out.getStepX() * k, y + 1, z + out.getStepZ() * k);
		}
	}

	/** The way in from the street in the front wall at {@code z}: one or two doors, and a mark. */
	void entrance(int x, int z, boolean twin, Block door) {
		doorway(x, 1, z, S, door, twin);
		if (twin) {
			doorway(x + 1, 1, z, S, door, false);
			doorSwap(x, z);
		}
		for (int k = 1; z - k >= 0 && k <= 2; k++) {
			keep(x, 1, z - k);
			keep(x + (twin ? 1 : 0), 1, z - k);
		}
		mark(Model.Mark.DOOR, x, 1, z);
	}

	private void doorSwap(int x, int z) {
		Block b = get(x, 1, z).getBlock();
		door(x, 1, z, b, S, false);
		door(x + 1, 1, z, b, S, true);
	}

	// ---------------------------------------------------------------- stairs

	/** Cells a stairwell of storey height {@code h} takes from its first step back, minus one. */
	static int run(int h) {
		return Math.max(h / 2, h - h / 2) + 1;
	}

	/**
	 * One storey of stairs in two flights side by side, each {@code fw} wide: up from {@code (x, z)} towards
	 * {@code dz}, round a landing and back, arriving next to where they began on the floor {@code h} higher.
	 */
	void stairs(int x, int z, int dz, int y, int h, int fw, Block stair, Block landing) {
		int k = h / 2;
		int l = run(h);
		Direction go = dz < 0 ? N : S;
		for (int f = 0; f < fw; f++) {
			int a = x + f;
			int b = x + fw + f;
			for (int i = 1; i <= l; i++) {
				int zz = z + dz * i;
				for (int yy = y + 1; yy <= y + h; yy++) {
					set(b, yy, zz, AIR);
					if (yy < y + h || i >= l - k) {
						set(a, yy, zz, AIR);
					}
				}
			}
			for (int i = 1; i <= k; i++) {
				set(a, y + i, z + dz * (l - k - 1 + i), stair(stair, go, false));
				flights.add(BlockPos.asLong(a, y + i, z + dz * (l - k - 1 + i)));
			}
			set(a, y + k, z + dz * l, landing);
			set(b, y + k, z + dz * l, landing);
			for (int j = 1; j <= h - k; j++) {
				set(b, y + k + j, z + dz * (l - j), stair(stair, go.getOpposite(), false));
				flights.add(BlockPos.asLong(b, y + k + j, z + dz * (l - j)));
			}
			for (int i = 0; i <= l; i++) {
				keep(a, y + 1, z + dz * i);
				keep(b, y + 1, z + dz * i);
				keep(a, y + h + 1, z + dz * i);
				keep(b, y + h + 1, z + dz * i);
			}
			keep(a, y + 1, z - dz);
			keep(b, y + 1, z - dz);
			keep(a, y + h + 1, z - dz);
			keep(b, y + h + 1, z - dz);
		}
	}

	/** A railing over the open part of the topmost flight. */
	void stairRail(int x, int z, int dz, int y, int h, int fw, Block fence) {
		for (int f = 0; f < fw; f++) {
			set(x + f, y + h + 1, z + dz * (run(h) - h / 2), fence);
		}
	}

	// ---------------------------------------------------------------- lights

	/** Lights under a room's ceiling, enough of them that nothing stays dark. {@code top} is the highest air row. */
	void lights(int x1, int z1, int x2, int z2, int top) {
		int nx = Math.max(1, (x2 - x1 + 1 + 5) / 9);
		int nz = Math.max(1, (z2 - z1 + 1 + 5) / 9);
		for (int j = 0; j < nz; j++) {
			for (int i = 0; i < nx; i++) {
				int x = x1 + (x2 - x1) * (2 * i + 1) / (2 * nx);
				int z = z1 + (z2 - z1) * (2 * j + 1) / (2 * nz);
				lamp(x, top, z);
			}
		}
	}

	/**
	 * Finds every place where one can stand in the dark, and hangs or sets up a lamp there, so that no monster ever
	 * appears in a City. Runs last.
	 */
	void brighten() {
		int h = below + above + 1;
		byte[] light = new byte[w * d * h];
		java.util.ArrayDeque<Integer> todo = new java.util.ArrayDeque<>();
		int[] sky = new int[w * d];
		for (int z = 0; z < d; z++) {
			for (int x = 0; x < w; x++) {
				sky[z * w + x] = -below;
				for (int row = 0; row < h; row++) {
					BlockState s = get(x, row - below, z);
					if (s != null && !s.isAir()) {
						sky[z * w + x] = row - below;
						if (s.getLightEmission() > 0) {
							int i = Model.index(x, row, z, w, d);
							light[i] = (byte) s.getLightEmission();
							todo.add(i);
						}
					}
				}
			}
		}
		flood(light, todo, h);
		for (int row = 1; row < h - 1; row++) {
			int y = row - below;
			for (int z = 0; z < d; z++) {
				for (int x = 0; x < w; x++) {
					if (light[Model.index(x, row, z, w, d)] > 0 || !walkable(x, y, z)) {
						continue;
					}
					int at = lampSpot(x, y, z, sky);
					if (at >= 0) {
						light[at] = (byte) 14;
						todo.add(at);
						flood(light, todo, h);
					}
				}
			}
		}
	}

	@Override
	void finish() {
		brighten();
		reach();
		// (last, so that a City that stands already only loses what is in the way)
		if (CityLook.since(CityLook.DOORS)) {
			for (Way w : ways) {
				clearWay(w, w.out);
				clearWay(w, w.out.getOpposite());
			}
			for (Way w : ways) {
				openCorner(w, w.out);
				openCorner(w, w.out.getOpposite());
			}
		}
	}

	private record Way(int x, int y, int z, Direction out) {
	}

	private final List<Way> ways = new ArrayList<>();

	/** Rooms are often furnished before their door is cut: whatever ended up right in front of or behind it goes. */
	private void clearWay(Way w, Direction f) {
		int x = w.x + f.getStepX();
		int z = w.z + f.getStepZ();
		if (steps(x, w.y, z) || opensInto(x, w.y, z) && opensInto(x, w.y + 1, z)) {
			return;
		}
		if (!opensInto(x, w.y + 1, z) && !opensInto(x, w.y + 2, z) && !opensInto(x + f.getStepX(), w.y + 1, z + f.getStepZ())) {
			return; // a wall runs off from here: the door is in the wrong place, and a hole in the wall won't mend that
		}
		for (int y = w.y; y <= w.y + 1; y++) {
			if (!opensInto(x, y, z)) {
				take(x, y, z);
			}
		}
	}

	/** Opens a way on into the room where the door leads into a corner between shelves. */
	private void openCorner(Way w, Direction f) {
		int x = w.x + f.getStepX();
		int z = w.z + f.getStepZ();
		for (int k = 0; k < 3; k++, x += f.getStepX(), z += f.getStepZ()) {
			if (!opensInto(x, w.y, z) || !opensInto(x, w.y + 1, z) || pocket(x, w.y, z, w) >= 4) {
				return;
			}
			int nx = x + f.getStepX();
			int nz = z + f.getStepZ();
			if (!opensInto(nx, w.y + 2, nz) || steps(nx, w.y, nz)) {
				return;
			}
			for (int y = w.y; y <= w.y + 1; y++) {
				if (!opensInto(nx, y, nz)) {
					take(nx, y, nz);
				}
			}
		}
	}

	/** How many cells one gets to from here without going back through the door, up to 4. */
	private int pocket(int x, int y, int z, Way w) {
		List<BlockPos> found = new ArrayList<>(List.of(new BlockPos(x, y, z)));
		for (int k = 0; k < found.size() && found.size() < 4; k++) {
			for (Direction f : Direction.Plane.HORIZONTAL) {
				BlockPos n = found.get(k).relative(f);
				if ((n.getX() != w.x || n.getZ() != w.z) && !found.contains(n) && (steps(n.getX(), y, n.getZ()) || opensInto(n.getX(), y, n.getZ()) && opensInto(n.getX(), y + 1, n.getZ()))) {
					found.add(n);
				}
			}
		}
		return found.size();
	}

	private boolean opensInto(int x, int y, int z) {
		BlockState s = get(x, y, z);
		return s == null ? y > 0 : s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock || s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty()
				|| s.getBlock() instanceof net.minecraft.world.level.block.CarpetBlock;
	}

	/** Part of a real staircase, not a chair. */
	private boolean steps(int x, int y, int z) {
		BlockState s = get(x, y, z);
		return s != null && s.getBlock() instanceof net.minecraft.world.level.block.StairBlock && flights.contains(BlockPos.asLong(x, y, z));
	}

	/** Removes a piece of furniture whole, with what stood on it. */
	private void take(int x, int y, int z) {
		BlockState s = get(x, y, z);
		if (s != null && s.getBlock() instanceof net.minecraft.world.level.block.BedBlock) {
			Direction d = net.minecraft.world.level.block.BedBlock.getConnectedDirection(s);
			set(x + d.getStepX(), y, z + d.getStepZ(), AIR);
		}
		set(x, y, z, AIR);
		BlockState on = get(x, y + 1, z);
		if (on != null && !on.isAir() && !on.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) && !solid(x, y + 2, z)) {
			set(x, y + 1, z, AIR);
		}
	}

	private boolean passable(int x, int y, int z) {
		BlockState s = get(x, y, z);
		if (s == null) {
			return y > 0;
		}
		Block b = s.getBlock();
		if (b instanceof net.minecraft.world.level.block.DoorBlock) {
			return !s.is(Blocks.IRON_DOOR);
		}
		return !(b instanceof net.minecraft.world.level.block.LiquidBlock) && (b instanceof net.minecraft.world.level.block.FenceGateBlock || b instanceof net.minecraft.world.level.block.CarpetBlock
				|| s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty() || climb(x, y, z));
	}

	private boolean climb(int x, int y, int z) {
		BlockState s = get(x, y, z);
		return s != null && (s.getBlock() instanceof net.minecraft.world.level.block.LadderBlock || s.getBlock() instanceof net.minecraft.world.level.block.TrapDoorBlock);
	}

	private boolean stand(int x, int y, int z) {
		BlockState s = get(x, y, z);
		if (s == null) {
			return y <= 0;
		}
		var shape = s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
		return !shape.isEmpty() && shape.max(Direction.Axis.Y) <= 1;
	}

	/** Walks the building from its doors: a bed, a workplace or somebody's spot that nobody can get to is taken out again. */
	void reach() {
		List<Model.Spot> doors = marks(Model.Mark.DOOR);
		if (doors.isEmpty()) {
			return;
		}
		int h = below + above + 1;
		int layer = w * d;
		boolean[] seen = new boolean[layer * h];
		java.util.ArrayDeque<Integer> todo = new java.util.ArrayDeque<>();
		for (Model.Spot s : doors) {
			int i = Model.index(s.x(), s.y() + below, s.z(), w, d);
			seen[i] = true;
			todo.add(i);
		}
		while (!todo.isEmpty()) {
			int i = todo.poll();
			int x = i % w;
			int z = i / w % d;
			int y = i / layer - below;
			for (int s = 0; s < 4; s++) {
				int a = x + (s == 0 ? 1 : s == 1 ? -1 : 0);
				int b = z + (s == 2 ? 1 : s == 3 ? -1 : 0);
				if (a < 0 || b < 0 || a >= w || b >= d) {
					continue;
				}
				for (int dy = 1; dy >= -2; dy--) {
					int c = y + dy;
					if (c + below < 1 || c + 2 > above) {
						continue;
					}
					int o = Model.index(a, c + below, b, w, d);
					if (seen[o] || !passable(a, c, b) || !passable(a, c + 1, b) || !climb(a, c, b) && !stand(a, c - 1, b) || dy == 1 && !passable(x, y + 2, z)
							|| dy < 0 && !passable(a, y + 1, b) || dy == -2 && !passable(a, y, b)) {
						continue;
					}
					seen[o] = true;
					todo.add(o);
				}
			}
			for (int dy = -1; dy <= 1; dy += 2) {
				int c = y + dy;
				int o = i + dy * layer;
				if (c + below >= 1 && c + 1 <= above && !seen[o] && passable(x, c, z) && (climb(x, c, z) || dy > 0 && climb(x, y, z))) {
					seen[o] = true;
					todo.add(o);
				}
			}
		}
		for (int y = -below; y < above; y++) {
			for (int z = 0; z < d; z++) {
				for (int x = 0; x < w; x++) {
					BlockState s = get(x, y, z);
					if (s == null || s.isAir()) {
						continue;
					}
					if (s.getBlock() instanceof net.minecraft.world.level.block.BedBlock) {
						if (s.getValue(net.minecraft.world.level.block.BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.HEAD && !near(seen, x, y, z)) {
							Direction f = s.getValue(net.minecraft.world.level.block.BedBlock.FACING).getOpposite();
							set(x, y, z, AIR);
							set(x + f.getStepX(), y, z + f.getStepZ(), AIR);
						}
					} else if (net.minecraft.world.entity.ai.village.poi.PoiTypes.hasPoi(s) && !s.is(Blocks.LIGHTNING_ROD) && !s.is(Blocks.BELL) && !near(seen, x, y, z)) {
						set(x, y, z, Blocks.BOOKSHELF);
					}
				}
			}
		}
		for (Model.Spot s : marks(Model.Mark.VILLAGER)) {
			if (seen[Model.index(s.x(), s.y() + below, s.z(), w, d)]) {
				continue;
			}
			unmark(s);
			int[] best = null;
			for (int r = 1; r <= 6 && best == null; r++) {
				for (int b = -r; b <= r && best == null; b++) {
					for (int a = -r; a <= r && best == null; a++) {
						int px = s.x() + a;
						int pz = s.z() + b;
						if (px >= 0 && pz >= 0 && px < w && pz < d && seen[Model.index(px, s.y() + below, pz, w, d)] && free(px, s.y(), pz)) {
							best = new int[] {px, pz};
						}
					}
				}
			}
			if (best != null) {
				mark(Model.Mark.VILLAGER, best[0], s.y(), best[1]);
			}
		}
	}

	private boolean near(boolean[] seen, int x, int y, int z) {
		for (int dy = -1; dy <= 1; dy++) {
			for (int b = -2; b <= 2; b++) {
				for (int a = -2; a <= 2; a++) {
					int px = x + a;
					int pz = z + b;
					int row = y + dy + below;
					if (Math.abs(a) + Math.abs(b) <= 2 && px >= 0 && pz >= 0 && px < w && pz < d && row >= 0 && row <= below + above && seen[Model.index(px, row, pz, w, d)]) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private boolean walkable(int x, int y, int z) {
		if (get(x, y, z) == null && y <= 0 || !free(x, y, z) || !free(x, y + 1, z)) {
			return false;
		}
		BlockState f = get(x, y - 1, z);
		return f == null ? y == 1 : !f.isAir() && !(f.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock) && !f.is(Blocks.LANTERN)
				&& f.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP);
	}

	/** Puts a lamp near a dark cell and returns its index, or -1. */
	private int lampSpot(int x, int y, int z, int[] sky) {
		int[][] near = {{2, 2}, {2, 0}, {0, 2}, {1, 1}, {0, 0}, {-1, 1}, {1, -1}, {-1, 0}, {0, -1}, {-1, -1}, {3, 0}, {0, 3}, {-3, 0}, {-2, 2}, {2, -2}, {3, 3}, {-3, 3}};
		if (sky[z * w + x] > y) { // under a roof: hang it up
			for (int[] o : near) {
				int px = x + o[0];
				int pz = z + o[1];
				if (!walkable(px, y, pz)) {
					continue;
				}
				for (int c = y + 2; c <= y + 9; c++) {
					if (get(px, c, pz) != null && !free(px, c, pz)) {
						if (c - 1 >= y + 2 && solid(px, c, pz)) {
							set(px, c - 1, pz, st.modern ? facing(Blocks.END_ROD, Direction.DOWN) : hanging(Blocks.LANTERN));
							return Model.index(px, c - 1 + below, pz, w, d);
						}
						break;
					}
				}
			}
		}
		for (int[] o : near) {
			int px = x + o[0];
			int pz = z + o[1];
			if (px < 0 || pz < 0 || px >= w || pz >= d || !walkable(px, y, pz) || !canPut(px, y, pz)) {
				continue;
			}
			if (y == 1 && sky[pz * w + px] <= 0 && canPut(px, 3, pz) && canPut(px, 4, pz)) {
				lampPost(px, 1, pz);
				return Model.index(px, 4 + below, pz, w, d);
			}
			set(px, y, pz, Blocks.LANTERN);
			return Model.index(px, y + below, pz, w, d);
		}
		return -1;
	}

	private void flood(byte[] light, java.util.ArrayDeque<Integer> todo, int h) {
		int layer = w * d;
		while (!todo.isEmpty()) {
			int i = todo.poll();
			int x = i % w;
			int z = i / w % d;
			int row = i / layer;
			int next = light[i] - 1;
			if (next <= 0) {
				continue;
			}
			for (int s = 0; s < 6; s++) {
				int a = x + (s == 0 ? 1 : s == 1 ? -1 : 0);
				int b = z + (s == 2 ? 1 : s == 3 ? -1 : 0);
				int c = row + (s == 4 ? 1 : s == 5 ? -1 : 0);
				if (a < 0 || b < 0 || c < 0 || a >= w || b >= d || c >= h) {
					continue;
				}
				int o = Model.index(a, c, b, w, d);
				if (light[o] >= next) {
					continue;
				}
				BlockState t = get(a, c - below, b);
				if (t == null ? c <= below : t.canOcclude() && t.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) {
					continue;
				}
				light[o] = (byte) next;
				todo.add(o);
			}
		}
	}

	void lamp(int x, int y, int z) {
		if (free(x, y, z)) {
			set(x, y, z, st.modern ? facing(Blocks.END_ROD, Direction.DOWN) : hanging(Blocks.LANTERN));
		}
	}

	// ---------------------------------------------------------------- furniture

	/** The cells along the walls of a room as {x, z, direction into the room}, in a random order starting anywhere. */
	List<int[]> edge(int x1, int z1, int x2, int z2) {
		List<int[]> out = new ArrayList<>();
		for (int x = x1; x <= x2; x++) {
			out.add(new int[] {x, z1, S.get2DDataValue()});
		}
		for (int z = z1 + 1; z <= z2; z++) {
			out.add(new int[] {x2, z, W.get2DDataValue()});
		}
		for (int x = x2 - 1; x >= x1; x--) {
			out.add(new int[] {x, z2, N.get2DDataValue()});
		}
		for (int z = z2 - 1; z > z1; z--) {
			out.add(new int[] {x1, z, E.get2DDataValue()});
		}
		int start = rng.below(out.size());
		List<int[]> turned = new ArrayList<>(out.subList(start, out.size()));
		turned.addAll(out.subList(0, start));
		return turned;
	}

	/** Is there real wall (not a window, not a door) behind a cell at two heights? */
	boolean backed(int[] c, int y) {
		Direction f = Direction.from2DDataValue(c[2]).getOpposite();
		return solid(c[0] + f.getStepX(), y, c[1] + f.getStepZ()) && solid(c[0] + f.getStepX(), y + 1, c[1] + f.getStepZ());
	}

	/** Puts {@code states} on top of each other on the first free wall cell (tall things only in front of real wall). */
	boolean stand(List<int[]> edge, int y, java.util.function.Function<Direction, BlockState[]> what) {
		for (int[] c : edge) {
			Direction f = Direction.from2DDataValue(c[2]);
			BlockState[] s = what.apply(f);
			if (!canPut(c[0], y, c[1]) || s.length > 1 && (!backed(c, y) || !free(c[0], y + s.length - 1, c[1]))) {
				continue;
			}
			// never shut a corner cell in
			set(c[0], y, c[1], s[0]);
			for (int k = 1; k < s.length; k++) {
				set(c[0], y + k, c[1], s[k]);
			}
			return true;
		}
		return false;
	}

	boolean stand(List<int[]> edge, int y, Block b) {
		return stand(edge, y, f -> new BlockState[] {facing(b, f)});
	}

	/** Beds with their pillows to the wall. */
	int beds(List<int[]> edge, int y, int most) {
		int n = 0;
		for (int[] c : edge) {
			if (n >= most) {
				break;
			}
			Direction f = Direction.from2DDataValue(c[2]);
			int fx = c[0] + f.getStepX();
			int fz = c[1] + f.getStepZ();
			if (canPut(c[0], y, c[1]) && canPut(fx, y, fz) && free(fx + f.getStepX(), y, fz + f.getStepZ()) && bed(fx, y, fz, st.bed, f.getOpposite())) {
				n++;
			}
		}
		return n;
	}

	BlockState seat(Direction looks) {
		return stair(st.seat, looks.getOpposite(), false);
	}

	BlockState plant() {
		return rng.pick(Blocks.POTTED_FERN, Blocks.POTTED_AZALEA, Blocks.POTTED_BAMBOO, Blocks.POTTED_FLOWERING_AZALEA, Blocks.POTTED_OXEYE_DAISY, Blocks.POTTED_CACTUS).defaultBlockState();
	}

	/** Two or three seats next to each other along a wall. */
	void sofa(List<int[]> edge, int y, int len) {
		for (int i = 0; i + len <= edge.size(); i++) {
			int[] a = edge.get(i);
			boolean ok = true;
			for (int k = 0; k < len; k++) {
				int[] c = edge.get(i + k);
				ok &= c[2] == a[2] && canPut(c[0], y, c[1]) && Math.abs(c[0] - a[0]) + Math.abs(c[1] - a[1]) == k;
			}
			if (ok) {
				for (int k = 0; k < len; k++) {
					set(edge.get(i + k)[0], y, edge.get(i + k)[1], seat(Direction.from2DDataValue(a[2])));
				}
				return;
			}
		}
	}

	/** A kitchen counter along a wall: oven, worktops, cupboards above. */
	void counter(List<int[]> edge, int y, int len, BlockState top, BlockState... special) {
		for (int i = 0; i + len <= edge.size(); i++) {
			int[] a = edge.get(i);
			boolean ok = true;
			for (int k = 0; k < len; k++) {
				int[] c = edge.get(i + k);
				ok &= c[2] == a[2] && canPut(c[0], y, c[1]) && Math.abs(c[0] - a[0]) + Math.abs(c[1] - a[1]) == k;
			}
			if (ok) {
				Direction f = Direction.from2DDataValue(a[2]);
				for (int k = 0; k < len; k++) {
					int[] c = edge.get(i + k);
					set(c[0], y, c[1], k < special.length ? turnedTo(special[k], f) : top);
					if (backed(c, y + 1) && free(c[0], y + 2, c[1]) && free(c[0], y + 1, c[1]) && k >= special.length) {
						set(c[0], y + 2, c[1], trap(st.modern ? Blocks.IRON_TRAPDOOR : Blocks.SPRUCE_TRAPDOOR, f, true, false));
					}
				}
				return;
			}
		}
	}

	static BlockState turnedTo(BlockState s, Direction f) {
		return s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
				? s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, f) : s;
	}

	/** A table with chairs in the open, if all of it fits. */
	boolean table(int x, int y, int z, int len, boolean alongX) {
		for (int k = -1; k <= len; k++) {
			for (int s = -1; s <= 1; s++) {
				if (!canPut(alongX ? x + k : x + s, y, alongX ? z + s : z + k)) {
					return false;
				}
			}
		}
		for (int k = 0; k < len; k++) {
			int a = alongX ? x + k : x;
			int b = alongX ? z : z + k;
			set(a, y, b, slab(st.table, true));
			set(alongX ? a : a - 1, y, alongX ? b - 1 : b, seat(alongX ? S : E));
			set(alongX ? a : a + 1, y, alongX ? b + 1 : b, seat(alongX ? N : W));
		}
		if (len > 1 && rng.chance(0.5)) {
			set(alongX ? x + len / 2 : x, y + 1, alongX ? z : z + len / 2, rng.chance(0.5) ? plant() : Blocks.CANDLE.defaultBlockState());
		}
		return true;
	}

	/** A desk with a screen and a chair, the sitter looking towards {@code f}. */
	boolean desk(int x, int y, int z, Direction f) {
		int cx = x - f.getStepX();
		int cz = z - f.getStepZ();
		if (!canPut(x, y, z) || !canPut(cx, y, cz)) {
			return false;
		}
		set(x, y, z, slab(st.table, true));
		set(x, y + 1, z, trap(Blocks.IRON_TRAPDOOR, f.getOpposite(), false, true));
		set(cx, y, cz, seat(f));
		return true;
	}

	void rug(int x1, int y, int z1, int x2, int z2, Block carpet) {
		for (int z = z1; z <= z2; z++) {
			for (int x = x1; x <= x2; x++) {
				if (free(x, y, z) && solid(x, y - 1, z)) {
					set(x, y, z, carpet);
				}
			}
		}
	}

	/** A sign on a wall with a translated text. */
	void sign(int x, int y, int z, Direction f, String key, boolean glow) {
		if (!free(x, y, z)) {
			return;
		}
		set(x, y, z, facing(Blocks.DARK_OAK_WALL_SIGN, f));
		CompoundTag t = new CompoundTag();
		t.putString("id", "minecraft:sign");
		for (String side : new String[] {"front_text", "back_text"}) {
			CompoundTag text = new CompoundTag();
			ListTag lines = new ListTag();
			for (int i = 0; i < 4; i++) {
				lines.add(StringTag.valueOf(side.startsWith("f") && i == 1 ? "{\"translate\":\"sign.projecthero.city." + key + "\"}" : "\"\""));
			}
			text.put("messages", lines);
			text.putString("color", "white");
			text.putBoolean("has_glowing_text", glow);
			t.put(side, text);
		}
		t.putBoolean("is_waxed", true);
		data(x, y, z, t);
	}

	// ---------------------------------------------------------------- roofs

	/** A pitched roof over a box, its ridge along x (or z), sticking out one block where there is room. */
	void gable(Box b, int y, boolean ridgeX, Block stair, Block full, Block slab, Block end) {
		int lo = ridgeX ? b.z1 - 1 : b.x1 - 1;
		int hi = ridgeX ? b.z2 + 1 : b.x2 + 1;
		int e1 = ridgeX ? b.x1 : b.z1;
		int e2 = ridgeX ? b.x2 : b.z2;
		int o1 = ridgeX ? openSide[1] ? e1 - 1 : e1 : e1 - 1;
		int o2 = ridgeX ? openSide[3] ? e2 + 1 : e2 : e2 + 1;
		for (int k = 0; lo + k <= hi - k; k++) {
			int a = lo + k;
			int c = hi - k;
			for (int e = o1; e <= o2; e++) {
				if (a == c) {
					roofCell(ridgeX, a, y + k, e, slab(slab, false));
				} else {
					roofCell(ridgeX, a, y + k, e, stair(stair, ridgeX ? S : E, false));
					roofCell(ridgeX, c, y + k, e, stair(stair, ridgeX ? N : W, false));
					if (a + 1 == c) {
						roofCell(ridgeX, a, y + k + 1, e, slab(slab, false));
						roofCell(ridgeX, c, y + k + 1, e, slab(slab, false));
					}
				}
			}
			for (int i = a + 1; i < c; i++) {
				roofCell(ridgeX, i, y + k, e1, end.defaultBlockState());
				roofCell(ridgeX, i, y + k, e2, end.defaultBlockState());
				for (int e = e1 + 1; e < e2; e++) {
					roofCell(ridgeX, i, y + k, e, AIR);
				}
			}
			if (k > 1 && k % 3 == 0 && c - a > 4) {
				// a light in the attic
				roofCell(ridgeX, (a + c) / 2, y + k - 1, (e1 + e2) / 2, AIR);
			}
		}
	}

	private void roofCell(boolean ridgeX, int across, int y, int along, BlockState s) {
		if (ridgeX) {
			set(along, y, across, s);
		} else {
			set(across, y, along, s);
		}
	}

	/** Height of the ridge of {@link #gable} above {@code y}. */
	static int rise(int across) {
		return (across + 1) / 2 + 1;
	}

	/** Roof running up on all four sides. */
	void hip(Box b, int y, Block stair, Block full, Block slab) {
		Box o = new Box(b.x1 - 1, b.z1 - 1, b.x2 + 1, b.z2 + 1);
		int k = 0;
		while (o.w() > 2 && o.d() > 2) {
			fill(o.x1, y + k, o.z1, o.x2, y + k, o.z1, stair(stair, S, false));
			fill(o.x1, y + k, o.z2, o.x2, y + k, o.z2, stair(stair, N, false));
			fill(o.x1, y + k, o.z1 + 1, o.x1, y + k, o.z2 - 1, stair(stair, E, false));
			fill(o.x2, y + k, o.z1 + 1, o.x2, y + k, o.z2 - 1, stair(stair, W, false));
			fill(o.x1 + 1, y + k, o.z1 + 1, o.x2 - 1, y + k, o.z2 - 1, k == 0 ? full.defaultBlockState() : AIR);
			o = o.in(1);
			k++;
		}
		fill(o.x1, y + k, o.z1, o.x2, y + k, o.z2, slab(slab, false));
	}

	/** A flat roof with a rim. */
	void flat(Box b, int y, Block floor, Block rim) {
		fill(b.x1, y, b.z1, b.x2, y, b.z2, floor);
		walls(b.x1, y, b.z1, b.x2, y + 1, b.z2, rim);
	}

	/** Machines, tanks, plants, and lights on a flat roof; whatever fits. */
	void roofscape(Box b, int y, boolean tall) {
		Box i = b.in(2);
		if (i.w() < 3 || i.d() < 3) {
			return;
		}
		int things = Math.min(7, i.w() * i.d() / 26 + 1);
		for (int n = 0; n < things; n++) {
			int x = rng.range(i.x1, i.x2 - 2);
			int z = rng.range(i.z1, i.z2 - 2);
			boolean ok = true;
			for (int a = -1; a <= 3; a++) {
				for (int c = -1; c <= 3; c++) {
					ok &= canPut(x + a, y + 1, z + c);
				}
			}
			if (!ok) {
				continue;
			}
			switch (rng.below(tall ? 4 : 5)) {
				case 0 -> { // air conditioning
					fill(x, y + 1, z, x + 2, y + 1, z + 1, Blocks.LIGHT_GRAY_CONCRETE);
					fill(x, y + 2, z, x + 2, y + 2, z + 1, trap(Blocks.IRON_TRAPDOOR, S, false, false));
				}
				case 1 -> { // skylight
					fill(x, y + 1, z, x + 2, y + 1, z + 2, slab(Blocks.SMOOTH_STONE_SLAB, false));
					set(x + 1, y + 1, z + 1, Blocks.SEA_LANTERN);
				}
				case 2 -> { // planter and a bench
					fill(x, y + 1, z, x + 2, y + 1, z, Blocks.GRASS_BLOCK);
					fill(x, y + 2, z, x + 2, y + 2, z, leaves(rng.pick(Blocks.AZALEA_LEAVES, Blocks.FLOWERING_AZALEA_LEAVES, Blocks.OAK_LEAVES)));
					fill(x, y + 1, z + 1, x + 2, y + 1, z + 1, stair(Blocks.SPRUCE_STAIRS, N, false));
				}
				case 3 -> { // pipes
					fill(x, y + 1, z, x, y + 2, z, Blocks.IRON_BLOCK);
					fill(x + 1, y + 2, z, x + 2, y + 2, z, axis(Blocks.QUARTZ_PILLAR, Direction.Axis.X));
					set(x + 2, y + 1, z, Blocks.IRON_BLOCK);
				}
				default -> tank(x, y + 1, z);
			}
		}
	}

	/** The wooden water tank of old city roofs, 3 x 3. */
	void tank(int x, int y, int z) {
		for (int[] c : new int[][] {{0, 0}, {2, 0}, {0, 2}, {2, 2}}) {
			fill(x + c[0], y, z + c[1], x + c[0], y + 1, z + c[1], Blocks.SPRUCE_FENCE);
		}
		fill(x, y + 2, z, x + 2, y + 4, z + 2, Blocks.STRIPPED_SPRUCE_WOOD);
		fill(x, y + 5, z, x + 2, y + 5, z + 2, slab(Blocks.DARK_OAK_SLAB, false));
		set(x + 1, y + 5, z + 1, Blocks.DARK_OAK_PLANKS);
	}

	/** A mast with a warning light. */
	void mast(int x, int y, int z, int h) {
		fill(x, y, z, x, y + h / 3, z, Blocks.IRON_BLOCK);
		fill(x, y + h / 3 + 1, z, x, y + h - 1, z, Blocks.LIGHTNING_ROD);
		set(x, y + h / 3 * 2, z, Blocks.IRON_BLOCK);
		set(x, y + h / 3 * 2 + 1, z, Blocks.REDSTONE_BLOCK);
	}

	// ---------------------------------------------------------------- green

	void lawn(int x1, int z1, int x2, int z2) {
		for (int z = z1; z <= z2; z++) {
			for (int x = x1; x <= x2; x++) {
				if (get(x, 0, z) == null) {
					set(x, 0, z, Blocks.GRASS_BLOCK);
				}
				if (free(x, 1, z) && canPut(x, 1, z) && get(x, 0, z).is(Blocks.GRASS_BLOCK)) {
					int r = rng.below(100);
					if (r < 12) {
						set(x, 1, z, Blocks.SHORT_GRASS);
					} else if (r < 15) {
						set(x, 1, z, rng.pick(Blocks.DANDELION, Blocks.POPPY, Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER));
					}
				}
			}
		}
	}

	/** A round tree with its trunk at (x, z); nothing it can't push aside is touched. */
	void tree(int x, int y, int z, int h, int r, Block log, Block leaf) {
		set(x, y - 1, z, Blocks.DIRT);
		BlockState lv = leaves(leaf);
		for (int yy = y + h - 3; yy <= y + h; yy++) {
			int rr = yy >= y + h ? r - 1 : yy == y + h - 3 ? r - 1 : r;
			for (int a = -rr; a <= rr; a++) {
				for (int b = -rr; b <= rr; b++) {
					if (a * a + b * b <= rr * rr + 1 && !(a * a + b * b > rr * rr - 1 && rng.chance(0.35))) {
						add(x + a, yy, z + b, lv);
					}
				}
			}
		}
		fill(x, y, z, x, y + h - 2, z, log);
	}

	void tree(int x, int z) {
		switch (rng.below(4)) {
			case 0 -> tree(x, 1, z, rng.range(5, 6), 2, Blocks.BIRCH_LOG, Blocks.BIRCH_LEAVES);
			case 1 -> tree(x, 1, z, rng.range(5, 6), 2, Blocks.CHERRY_LOG, Blocks.CHERRY_LEAVES);
			default -> tree(x, 1, z, rng.range(5, 7), 2, Blocks.OAK_LOG, Blocks.OAK_LEAVES);
		}
	}

	void lampPost(int x, int y, int z) {
		set(x, y, z, Blocks.POLISHED_BLACKSTONE_WALL);
		fill(x, y + 1, z, x, y + 2, z, Blocks.DARK_OAK_FENCE);
		set(x, y + 3, z, Blocks.LANTERN);
	}

	/** Hedge or fence round a rectangle, open at the front between {@code g1} and {@code g2}. */
	void border(int x1, int z1, int x2, int z2, BlockState s, int g1, int g2) {
		for (int x = x1; x <= x2; x++) {
			add(x, 1, z1, s);
			if (x < g1 || x > g2) {
				add(x, 1, z2, s);
			}
		}
		for (int z = z1; z <= z2; z++) {
			add(x1, 1, z, s);
			add(x2, 1, z, s);
		}
	}
}
