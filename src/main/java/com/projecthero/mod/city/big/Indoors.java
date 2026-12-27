package com.projecthero.mod.city.big;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The ways through one building: from its doors over every floor and stair a villager can walk, read from the model. A
 * villager's own path-finding gives up long before the street when it starts on the tenth floor, so it is led from
 * corner to corner instead.
 */
final class Indoors {
	/** Every so many steps there is a point to walk to. */
	private static final int STRIDE = 4;

	private final Model m;
	private final int low;
	private final int high;
	/** The cell before this one on the way from the door, itself at a door, -1 where nobody gets to. */
	private final int[] back;
	private final byte[] door;
	/** Steps from the door; getting up on something without a stair counts for {@link #CLIMB}. */
	private final int[] steps;
	private static final int CLIMB = 25;

	Indoors(Model m) {
		this.m = m;
		this.low = Math.max(m.lowest(), -12);
		this.high = m.highest() + 2;
		this.back = new int[m.w * m.d * (high - low + 1)];
		this.door = new byte[back.length];
		this.steps = new int[back.length];
		Arrays.fill(back, -1);
		ArrayDeque<Integer> todo = new ArrayDeque<>();
		java.util.TreeMap<Integer, ArrayDeque<Integer>> later = new java.util.TreeMap<>();
		List<Model.Spot> doors = m.spots(Model.Mark.DOOR);
		if (doors.isEmpty()) {
			start(m.w / 2, 1, m.d - 1, 0, todo);
		}
		for (int i = 0; i < Math.min(127, doors.size()); i++) {
			start(doors.get(i).x(), doors.get(i).y(), doors.get(i).z(), i, todo);
		}
		int at = 0;
		while (true) {
			if (todo.isEmpty()) {
				if (later.isEmpty()) {
					break;
				}
				at = later.firstKey();
				todo = later.pollFirstEntry().getValue();
			}
			int c = todo.poll();
			if (steps[c] < at) {
				continue; // found a shorter way since
			}
			int x = c % m.w;
			int z = c / m.w % m.d;
			int y = c / (m.w * m.d) + low;
			for (Direction d : Direction.Plane.HORIZONTAL) {
				int nx = x + d.getStepX();
				int nz = z + d.getStepZ();
				for (int dy = 1; dy >= -1; dy--) {
					int ny = y + dy;
					if (!stand(nx, ny, nz)) {
						continue;
					}
					int far = at + (dy == 0 || stair(x, y - 1, z) || stair(nx, ny - 1, nz) ? 1 : CLIMB); // over a desk only if there is no other way
					if (back[cell(nx, ny, nz)] >= 0 && steps[cell(nx, ny, nz)] <= far) {
						continue;
					}
					// one up or down: room for the head over the lower of the two
					if (dy == 1 && !free(x, y + 2, z) || dy == -1 && !free(nx, ny + 2, nz)) {
						continue;
					}
					int n = cell(nx, ny, nz);
					back[n] = c;
					door[n] = door[c];
					steps[n] = far;
					later.computeIfAbsent(far, k -> new ArrayDeque<>()).add(n);
				}
			}
		}
	}

	private boolean stair(int x, int y, int z) {
		BlockState s = inside(x, y, z) ? m.at(x, y, z, 0) : null;
		return s != null && s.getBlock() instanceof net.minecraft.world.level.block.StairBlock;
	}

	private int cell(int x, int y, int z) {
		return x + m.w * (z + m.d * (y - low));
	}

	private void start(int x, int y, int z, int i, ArrayDeque<Integer> todo) {
		for (int r = 0; r <= 2; r++) {
			for (int dy : new int[] {0, 1, -1}) {
				for (int dz = -r; dz <= r; dz++) {
					for (int dx = -r; dx <= r; dx++) {
						if (Math.abs(dx) + Math.abs(dz) == r && stand(x + dx, y + dy, z + dz)) {
							int c = cell(x + dx, y + dy, z + dz);
							if (back[c] < 0) {
								back[c] = c;
								door[c] = (byte) i;
								todo.add(c);
							}
							return;
						}
					}
				}
			}
		}
	}

	private boolean inside(int x, int y, int z) {
		return x >= 0 && z >= 0 && x < m.w && z < m.d && y >= low && y <= high;
	}

	/** How high the block in this cell stands up, 0 to 1.5. */
	private static double top(BlockState s) {
		return Math.max(0, s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).max(Direction.Axis.Y));
	}

	private boolean free(int x, int y, int z) {
		if (!inside(x, y, z)) {
			return y > high;
		}
		BlockState s = m.at(x, y, z, 0);
		if (s == null) {
			return y > 0;
		}
		if (s.getBlock() instanceof DoorBlock b) {
			return b.type().canOpenByHand();
		}
		return s.getFluidState().isEmpty() && !s.is(BlockTags.FIRE) && top(s) < 0.1;
	}

	private boolean stand(int x, int y, int z) {
		if (!inside(x, y, z) || y <= low || !free(x, y + 1, z)) {
			return false;
		}
		BlockState under = m.at(x, y - 1, z, 0);
		if (!free(x, y, z)) { // on a low slab
			BlockState s = m.at(x, y, z, 0);
			return s != null && s.getFluidState().isEmpty() && s.is(BlockTags.SLABS) && top(s) <= 0.5 && free(x, y + 2, z);
		}
		if (under == null) {
			return y == 1;
		}
		double t = top(under);
		return t > 0.8 && t <= 1 && !(under.getBlock() instanceof DoorBlock) && under.getFluidState().isEmpty();
	}

	/** Can somebody get to this cell from the street? */
	boolean reached(int x, int y, int z) {
		return inside(x, y, z) && back[cell(x, y, z)] >= 0;
	}

	/** Which of the building's doors is the nearest on foot. */
	int doorOf(int x, int y, int z) {
		return door[cell(x, y, z)];
	}

	/** The way out: cells {x, y, z} from this one to the door, one every few steps. */
	List<int[]> out(int x, int y, int z) {
		List<int[]> way = new ArrayList<>();
		int c = cell(x, y, z);
		for (int k = 1; back[c] != c; k++) {
			c = back[c];
			int[] p = {c % m.w, c / (m.w * m.d) + low, c / m.w % m.d};
			BlockState s = m.at(p[0], p[1], p[2], 0);
			if (k >= STRIDE && (s == null || !(s.getBlock() instanceof DoorBlock))) { // (nobody can be sent into a closed door, only past it)
				way.add(p);
				k = 0;
			}
		}
		return way;
	}
}
