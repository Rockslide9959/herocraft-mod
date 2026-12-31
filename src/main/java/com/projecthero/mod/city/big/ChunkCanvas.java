package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.city.cars.CarKind;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a City wants to stand in one chunk: every block it cares about (null where it doesn't), worked out from the plan
 * alone. World generation writes it into the world, and the repair system asks it what belongs at a position, so the two
 * can never disagree. Drawing is in plan coordinates and simply leaves out what falls outside this chunk, which is why a
 * chunk never needs its neighbours.
 */
public final class ChunkCanvas {
	/**
	 * A parked car near this chunk, in world coordinates; {@code turn} is where its nose points (0 south, 1 west, 2 north, 3 east),
	 * {@code kind} null for whatever parks in the street, {@code reach} how far the old one of blocks went from here. */
	public record Car(int x, int y, int z, int turn, CarKind kind, int reach) {
		/** Is this one of the cells that the car of blocks could have stood on? */
		boolean covers(int px, int py, int pz) {
			int along = Math.abs(turn % 2 == 0 ? pz - z : px - x);
			int across = Math.abs(turn % 2 == 0 ? px - x : pz - z);
			return along <= reach && across <= (reach > 3 ? 2 : 1) && py >= y && py <= y + (reach > 2 ? 3 : 2);
		}
	}

	/** A mark in world coordinates, with the lot it belongs to (-1: the streets). */
	public record WorldSpot(Model.Mark mark, int x, int y, int z, int lot) {
	}

	public final CityPlan plan;
	public final int chunkX;
	public final int chunkZ;
	/** Plan coordinates of this chunk's first column. */
	public final int u0;
	public final int v0;
	public final int minY;
	public final int height;
	/** What a cell is to the repair system. */
	static final byte GROUND = 0, ROAD = 1, BUILDING = 2;
	final BlockState[] cells;
	final byte[] kinds;
	/** The kind of whatever is drawn from here on. */
	byte pen = GROUND;
	/** Per column: everything above this height (world y) that the City doesn't draw on is cleared; MAX_VALUE for "nothing". */
	final int[] clearAbove = new int[256];
	final List<WorldSpot> spots = new ArrayList<>();
	final List<Car> cars = new ArrayList<>();
	final java.util.Map<Integer, CompoundTag> data = new java.util.HashMap<>();

	ChunkCanvas(CityPlan plan, int chunkX, int chunkZ, int minY, int height) {
		this.plan = plan;
		this.chunkX = chunkX;
		this.chunkZ = chunkZ;
		this.u0 = (chunkX << 4) - plan.cx;
		this.v0 = (chunkZ << 4) - plan.cz;
		this.minY = minY;
		this.height = height;
		this.cells = new BlockState[256 * height];
		this.kinds = new byte[256 * height];
		java.util.Arrays.fill(clearAbove, Integer.MAX_VALUE);
	}

	private int idx(int u, int y, int v) {
		int a = u - u0;
		int b = v - v0;
		int row = y - minY;
		return (a & -16) != 0 || (b & -16) != 0 || row < 0 || row >= height ? -1 : (row << 8) | (b << 4) | a;
	}

	public int clearAbove(int column) {
		return clearAbove[column];
	}

	public boolean touches(int u1, int v1, int u2, int v2) {
		return u2 >= u0 && u1 < u0 + 16 && v2 >= v0 && v1 < v0 + 16;
	}

	public void set(int u, int y, int v, BlockState s) {
		int i = idx(u, y, v);
		if (i >= 0) {
			cells[i] = s;
			kinds[i] = pen;
			if (!data.isEmpty()) {
				data.remove(i);
			}
		}
	}

	public void set(int u, int y, int v, Block b) {
		set(u, y, v, b.defaultBlockState());
	}

	void data(int u, int y, int v, CompoundTag tag) {
		int i = idx(u, y, v);
		if (i >= 0) {
			data.put(i, tag);
		}
	}

	public BlockState get(int u, int y, int v) {
		int i = idx(u, y, v);
		return i < 0 ? null : cells[i];
	}

	/** What the City wants at a world position of this chunk (null: nothing in particular). */
	public BlockState atWorld(int x, int y, int z) {
		int row = y - minY;
		return row < 0 || row >= height ? null : cells[(row << 8) | ((z & 15) << 4) | (x & 15)];
	}

	public void fill(int u1, int y1, int v1, int u2, int y2, int v2, BlockState s) {
		int a1 = Math.max(Math.min(u1, u2), u0);
		int a2 = Math.min(Math.max(u1, u2), u0 + 15);
		int b1 = Math.max(Math.min(v1, v2), v0);
		int b2 = Math.min(Math.max(v1, v2), v0 + 15);
		for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
			for (int v = b1; v <= b2; v++) {
				for (int u = a1; u <= a2; u++) {
					set(u, y, v, s);
				}
			}
		}
	}

	public void fill(int u1, int y1, int v1, int u2, int y2, int v2, Block b) {
		fill(u1, y1, v1, u2, y2, v2, b.defaultBlockState());
	}

	void spot(Model.Mark mark, int u, int y, int v, int lot) {
		if (idx(u, minY, v) >= 0) {
			spots.add(new WorldSpot(mark, u + plan.cx, y, v + plan.cz, lot));
		}
	}

	/** Parks a car with its middle here. */
	void car(int u, int y, int v, int turn, CarKind kind, int reach) {
		if (touches(u - reach, v - reach, u + reach, v + reach)) {
			cars.add(new Car(u + plan.cx, y, v + plan.cz, turn & 3, kind, reach));
		}
	}

	/** Draws a model with its corner at a lot's place. */
	void model(Model m, Lot l, int lotIndex) {
		int u1 = Math.max(l.u(), u0);
		int u2 = Math.min(l.maxU(), u0 + 15);
		int v1 = Math.max(l.v(), v0);
		int v2 = Math.min(l.maxV(), v0 + 15);
		if (u1 > u2 || v1 > v2) {
			return;
		}
		int lo = Math.max(m.lowest(), minY - l.level());
		int hi = Math.min(m.highest(), minY + height - 1 - l.level());
		for (int v = v1; v <= v2; v++) {
			for (int u = u1; u <= u2; u++) {
				int x = l.toX(u, v);
				int z = l.toZ(u, v);
				for (int y = lo; y <= hi; y++) {
					BlockState s = m.at(x, y, z, l.facing());
					if (s != null) {
						// lawns and beds are ground, not building: whoever digs there by hand keeps the pit
						pen = y <= 0 && (s.is(BlockTags.DIRT) || s.is(BlockTags.SAND)) ? GROUND : BUILDING;
						set(u, l.level() + y, v, s);
						CompoundTag t = m.dataAt(x, y, z);
						if (t != null) {
							data(u, l.level() + y, v, t);
						}
					}
				}
			}
		}
		pen = BUILDING;
		int people = m.spots(Model.Mark.VILLAGER).size();
		int quota = people == 0 ? 0 : Math.min(people, plan.villagers(lotIndex));
		int k = 0;
		for (Model.Spot s : m.spots) {
			if (s.mark() == Model.Mark.CAR) {
				car(l.toU(s.x(), s.z()), l.level() + s.y(), l.toV(s.x(), s.z()), s.sx() + l.facing(), s.sy() == 0 ? null : CarKind.of(s.sy() - 1), Math.max(2, s.sz()));
				continue;
			}
			if (s.mark() == Model.Mark.VILLAGER) { // so many of them, spread over the building
				k++;
				if (k * quota / people == (k - 1) * quota / people) {
					continue;
				}
			}
			spot(s.mark(), l.toU(s.x(), s.z()), l.level() + s.y(), l.toV(s.x(), s.z()), lotIndex);
		}
	}
}
