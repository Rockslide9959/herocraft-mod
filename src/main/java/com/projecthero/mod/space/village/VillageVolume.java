package com.projecthero.mod.space.village;

import java.util.ArrayDeque;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * v0.18.2: one whole Moon village in memory (local x / z 0..{@link #SIZE}, world Y), written by {@link VillageBuilder} and copied
 * into the world chunk by chunk by {@link MoonVillagePiece}. A null cell is untouched ground.
 */
public final class VillageVolume {
	public static final int SIZE = 128, HALF = SIZE / 2;
	static final BlockState AIR = Blocks.AIR.defaultBlockState();
	/** {@link #stand}: nobody can stand here. */
	public static final int NO = Integer.MIN_VALUE;

	public final int y0, sy;
	private final BlockState[] cells;

	VillageVolume(int y0, int y1) {
		this.y0 = y0;
		this.sy = y1 - y0 + 1;
		this.cells = new BlockState[SIZE * SIZE * sy];
	}

	public int maxY() {
		return y0 + sy - 1;
	}

	public boolean in(int x, int y, int z) {
		return x >= 0 && z >= 0 && x < SIZE && z < SIZE && y >= y0 && y < y0 + sy;
	}

	public int index(int x, int y, int z) {
		return ((y - y0) * SIZE + z) * SIZE + x;
	}

	/** The block at a cell: null = untouched ground (solid, underground). */
	public BlockState get(int x, int y, int z) {
		return in(x, y, z) ? cells[index(x, y, z)] : null;
	}

	void set(int x, int y, int z, BlockState s) {
		if (in(x, y, z)) {
			cells[index(x, y, z)] = s;
		}
	}

	public boolean air(int x, int y, int z) {
		BlockState s = get(x, y, z);
		return s != null && s.isAir();
	}

	/** A block you can't walk through and can stand on, as tall as its cell (untouched ground included). */
	public boolean full(int x, int y, int z) {
		BlockState s = get(x, y, z);
		if (s == null) {
			return true;
		}
		if (s.getBlock() instanceof SlabBlock) {
			return s.getValue(SlabBlock.TYPE) != SlabType.BOTTOM;
		}
		return !s.isAir() && !low(s) && !(s.getBlock() instanceof FenceBlock) && s.getFluidState().isEmpty();
	}

	/** Something people walk through or over without noticing (plants, rugs, mats, the veil, paintings). */
	static boolean low(BlockState s) {
		return s.getBlock() instanceof HangingPlantBlock || s.getBlock() instanceof BushBlock || s.getBlock() instanceof CarpetBlock
				|| s.getBlock() instanceof SleepingMatBlock || s.getBlock() instanceof AirVeilBlock || s.getBlock() instanceof MoonMuralBlock;
	}

	private boolean open(int x, int y, int z) {
		BlockState s = get(x, y, z);
		return s != null && (s.isAir() || low(s) && !(s.getBlock() instanceof CarpetBlock));
	}

	/** How high someone's feet are in the cell (x, y, z), in half blocks, or {@link #NO} (no floor, or under 2.5 blocks of room). */
	public int stand(int x, int y, int z) {
		BlockState s = get(x, y, z);
		if (s == null) {
			return NO;
		}
		int h;
		if (s.getBlock() instanceof SlabBlock && s.getValue(SlabBlock.TYPE) == SlabType.BOTTOM) {
			h = 2 * y + 1;
		} else if ((s.isAir() || low(s)) && full(x, y - 1, z)) {
			h = 2 * y;
		} else {
			return NO;
		}
		return open(x, y + 1, z) && open(x, y + 2, z) ? h : NO;
	}

	/** Every cell you can walk to from {@code from} (and back) in steps of at most {@code step} half blocks. */
	public boolean[] reach(BlockPos from, int step) {
		boolean[] seen = new boolean[cells.length];
		ArrayDeque<int[]> q = new ArrayDeque<>();
		if (stand(from.getX(), from.getY(), from.getZ()) == NO) {
			return seen;
		}
		q.add(new int[] { from.getX(), from.getY(), from.getZ() });
		seen[index(from.getX(), from.getY(), from.getZ())] = true;
		int[][] dirs = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
		while (!q.isEmpty()) {
			int[] c = q.poll();
			int h = stand(c[0], c[1], c[2]);
			for (int[] d : dirs) {
				int x = c[0] + d[0], z = c[2] + d[1];
				for (int y = c[1] - 1; y <= c[1] + 1; y++) {
					if (!in(x, y, z) || seen[index(x, y, z)]) {
						continue;
					}
					int o = stand(x, y, z);
					if (o != NO && Math.abs(o - h) <= step) {
						seen[index(x, y, z)] = true;
						q.add(new int[] { x, y, z });
					}
				}
			}
		}
		return seen;
	}

	public boolean reached(boolean[] seen, BlockPos p) {
		return in(p.getX(), p.getY(), p.getZ()) && seen[index(p.getX(), p.getY(), p.getZ())];
	}
}
