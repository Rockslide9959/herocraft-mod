package com.projecthero.mod.space.viltrum;

import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.7: a clipped drawing surface for the code-built Viltrum structures. The generator draws one chunk at a time (the clip is the
 * chunk's columns); the arena reset and the tests draw everything. Every shape checks the clip before it loops.
 */
public final class ViltrumDraw {
	@FunctionalInterface
	public interface Sink {
		void put(int x, int y, int z, BlockState s);
	}

	/** A block that needs its block entity made (banners, campfires, chests); {@code lootTable} may be null. */
	@FunctionalInterface
	public interface EntitySink {
		void blockEntity(int x, int y, int z, BlockState s, String lootTable, long lootSeed);
	}

	public final int x0, z0, x1, z1, minY, maxY;
	private final Sink sink;
	private final EntitySink entities;

	public ViltrumDraw(int x0, int z0, int x1, int z1, int minY, int maxY, Sink sink, EntitySink entities) {
		this.x0 = x0;
		this.z0 = z0;
		this.x1 = x1;
		this.z1 = z1;
		this.minY = minY;
		this.maxY = maxY;
		this.sink = sink;
		this.entities = entities;
	}

	public boolean touches(int ax, int az, int bx, int bz) {
		return Math.max(ax, bx) >= x0 && Math.min(ax, bx) <= x1 && Math.max(az, bz) >= z0 && Math.min(az, bz) <= z1;
	}

	public boolean inside(int x, int z) {
		return x >= x0 && x <= x1 && z >= z0 && z <= z1;
	}

	public void set(int x, int y, int z, BlockState s) {
		if (inside(x, z) && y >= minY && y <= maxY) {
			sink.put(x, y, z, s);
		}
	}

	/** A block with a block entity (made from the state when the chunk loads). */
	public void entity(int x, int y, int z, BlockState s, String lootTable, long lootSeed) {
		if (inside(x, z) && y >= minY && y <= maxY) {
			sink.put(x, y, z, s);
			if (entities != null) {
				entities.blockEntity(x, y, z, s, lootTable, lootSeed);
			}
		}
	}

	public void box(int ax, int ay, int az, int bx, int by, int bz, BlockState s) {
		int lx = Math.max(Math.min(ax, bx), x0), hx = Math.min(Math.max(ax, bx), x1);
		int lz = Math.max(Math.min(az, bz), z0), hz = Math.min(Math.max(az, bz), z1);
		int ly = Math.max(Math.min(ay, by), minY), hy = Math.min(Math.max(ay, by), maxY);
		for (int x = lx; x <= hx; x++) {
			for (int z = lz; z <= hz; z++) {
				for (int y = ly; y <= hy; y++) {
					sink.put(x, y, z, s);
				}
			}
		}
	}
}
