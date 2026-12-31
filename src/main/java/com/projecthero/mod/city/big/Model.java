package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One building as a box of blocks, drawn facing south (its front is the side with the highest z). Cells nobody drew on are
 * null: the ground, or whatever was there, stays. Made by a {@link Kit}, or read from one of v0.16.2's templates.
 */
public final class Model {
	/** Something about a place that isn't a block. Saved nowhere: always asked from the model. */
	public enum Mark {
		/** A villager who lives or works here starts out on this spot. */
		VILLAGER,
		IRON_GOLEM,
		/** The way in from the street. */
		DOOR,
		/** Where part 4 puts the mayor's City Table and the police's Crime Board. */
		CITY_TABLE, CRIME_BOARD,
		/** Part 5: where a player starts a shift. */
		JOB_BOARD,
		/** Rooms with space for a hidden villain base. */
		BASE_WAREHOUSE, BASE_BASEMENT, BASE_PENTHOUSE, BASE_LAB, BASE_SEWER, BASE_METRO,
		CART, BOAT,
		/**
		 * A parked car's middle; {@code sx} is where its nose points (0 south, 1 west, 2 north, 3 east), {@code sy} its kind's
		 * number + 1 (0: whatever parks in the street), {@code sz} how far the old one of blocks reached from here. */
		CAR;

		public boolean base() {
			return name().startsWith("BASE_");
		}
	}

	/** A mark at a cell; {@code sx, sy, sz} is the free space from there on (0 where it means nothing). */
	public record Spot(Mark mark, int x, int y, int z, int sx, int sy, int sz) {
	}

	public static final Rotation[] ROTATION = {Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90};

	public final int w;
	public final int h;
	public final int d;
	/** The row of the box that is the ground's surface. */
	public final int base;
	private final short[] cells;
	private final BlockState[][] palette = new BlockState[4][];
	public final List<Spot> spots;
	/** Block entity data by cell index (sign texts, banners), or empty. */
	final Map<Integer, CompoundTag> data;

	Model(int w, int h, int d, int base, short[] cells, List<BlockState> states, List<Spot> spots, Map<Integer, CompoundTag> data) {
		this.w = w;
		this.h = h;
		this.d = d;
		this.base = base;
		this.cells = cells;
		this.palette[0] = states.toArray(new BlockState[0]);
		this.spots = List.copyOf(spots);
		this.data = data;
	}

	static int index(int x, int y, int z, int w, int d) {
		return (y * d + z) * w + x;
	}

	/** The block at a cell ({@code y} counted from the ground's surface), turned to {@code facing}; null for "nothing drawn". */
	public BlockState at(int x, int y, int z, int facing) {
		int row = y + base;
		if (x < 0 || z < 0 || row < 0 || x >= w || z >= d || row >= h) {
			return null;
		}
		int c = cells[index(x, row, z, w, d)];
		return c == 0 ? null : turned(facing)[c - 1];
	}

	CompoundTag dataAt(int x, int y, int z) {
		return data.isEmpty() ? null : data.get(index(x, y + base, z, w, d));
	}

	private BlockState[] turned(int facing) {
		BlockState[] p = palette[facing];
		if (p == null) {
			p = new BlockState[palette[0].length];
			for (int i = 0; i < p.length; i++) {
				BlockState s = palette[0][i];
				// a template's connectors are gone by now, and can't be turned outside a world
				p[i] = s.getBlock() instanceof net.minecraft.world.level.block.JigsawBlock ? s : s.rotate(ROTATION[facing]);
			}
			palette[facing] = p;
		}
		return p;
	}

	public int lowest() {
		return -base;
	}

	public int highest() {
		return h - base - 1;
	}

	public List<Spot> spots(Mark mark) {
		List<Spot> out = new ArrayList<>();
		for (Spot s : spots) {
			if (s.mark() == mark) {
				out.add(s);
			}
		}
		return out;
	}

	/** Counts the cells holding a block that passes {@code test} (beds, job sites...). */
	public int count(java.util.function.Predicate<BlockState> test) {
		int n = 0;
		boolean[] ok = new boolean[palette[0].length + 1];
		for (int i = 0; i < palette[0].length; i++) {
			ok[i + 1] = test.test(palette[0][i]);
		}
		for (short c : cells) {
			n += ok[c] ? 1 : 0;
		}
		return n;
	}

	/** Every cell with a block that passes {@code test}, as (x, y from the ground, z). */
	public List<BlockPos> find(java.util.function.Predicate<BlockState> test) {
		List<BlockPos> out = new ArrayList<>();
		boolean[] ok = new boolean[palette[0].length + 1];
		for (int i = 0; i < palette[0].length; i++) {
			ok[i + 1] = test.test(palette[0][i]);
		}
		for (int i = 0; i < cells.length; i++) {
			if (ok[cells[i]]) {
				out.add(new BlockPos(i % w, i / w / d - base, i / w % d));
			}
		}
		return out;
	}
}
