package com.projecthero.mod.space.mars.city;

import static com.projecthero.mod.space.mars.city.CityHomes.*;

import com.projecthero.mod.space.SpaceBlocks;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.2: draws one chunk of a {@link CityPlan}: the cavern's ground, walls and roof, then every building that touches the chunk. */
final class CityPainter {
	private static final BlockState SLAB_PAVE = st(MarsCityBlocks.ARES_PAVING_SLAB), WATER = st(Blocks.WATER), LAVA = st(Blocks.LAVA), SCORCHED = st(SpaceBlocks.SCORCHED_ROCK),
			VEIN = st(SpaceBlocks.CANYON_CRYSTAL);

	private CityPainter() {
	}

	static Canvas paint(CityPlan p, int chunkX, int chunkZ) {
		boolean cave = p.index(chunkX << 4, chunkZ << 4) >= 0 || p.index((chunkX << 4) + 15, (chunkZ << 4) + 15) >= 0;
		var parts = p.parts(chunkX, chunkZ);
		if (!cave && parts.isEmpty()) {
			return null;
		}
		Canvas c = new Canvas(chunkX, chunkZ);
		if (cave) {
			for (int x = c.x0; x < c.x0 + 16; x++) {
				for (int z = c.z0; z < c.z0 + 16; z++) {
					column(p, c, x, z);
				}
			}
		}
		for (CityPlan.Part t : parts) {
			t.draw().draw(c);
		}
		return c;
	}

	/** 0 a water channel, 1 its bank, 2 a path, 3 and up soil. */
	static int farmRow(int x, int z) {
		int k = Math.floorMod(x, 11);
		return k == 0 ? 0 : k == 10 || k == 1 ? 1 : Math.floorMod(z, 13) == 0 || k == 5 ? 2 : 3;
	}

	private static void column(CityPlan p, Canvas c, int x, int z) {
		int i = p.index(x, z);
		if (i < 0) {
			return;
		}
		byte k = p.kind[i];
		if (k == CityPlan.ROCK) {
			wall(p, c, x, z, i);
			return;
		}
		int top = p.ground[i] >> 1, roof = p.roof[i];
		boolean slab = (p.ground[i] & 1) != 0;
		double h = p.hash(x, 0, z);
		c.fill(x, top + 1, z, x, roof - 1, z, AIR);
		// the roof: bare rock, with crystal in it like stars
		double v = p.noise(x / 23.0, 40, z / 23.0);
		c.set(x, roof, z, h < 0.004 ? HEART : Math.abs(v) < 0.025 && h < 0.5 ? VEIN : v > 0.4 ? SCORCHED : v < -0.45 ? st(Blocks.RED_TERRACOTTA) : ROCK);
		// what shows of a terrace or a tier above its lower neighbour
		int low = top;
		boolean drop = false;
		for (int s = 0; s < 4; s++) {
			int j = p.index(x + (s == 0 ? 1 : s == 1 ? -1 : 0), z + (s == 2 ? 1 : s == 3 ? -1 : 0));
			if (j >= 0 && p.kind[j] != CityPlan.ROCK) {
				int t = p.ground[j] >> 1;
				low = Math.min(low, t);
				drop |= t < top - 2 || p.kind[j] == CityPlan.WATER && k != CityPlan.WATER || p.kind[j] == CityPlan.LAVA && k != CityPlan.LAVA;
			}
		}
		int post = Math.floorMod(x + z, 9);
		for (int y = Math.max(low, c.LOW + 3); y < top; y++) {
			int up = top - y;
			c.set(x, y, z, k == CityPlan.LAVA ? up > 3 ? st(Blocks.BASALT) : SCORCHED : y < -236 && p.style == CityPlan.Style.RIFT ? h < 0.5 ? SCORCHED : ROCK
					: post == 0 ? PILLAR : up == 1 ? COPPER : up == 5 && post > 2 && post < 7 ? GLYPHS : h < 0.3 ? ROCK_BRICKS : BRICKS);
		}
		BlockState s = switch (k) {
			case CityPlan.STREET, CityPlan.SHELF -> h < 0.12 ? POLISHED : h < 0.2 ? BRICKS : PAVING;
			case CityPlan.PLAZA -> Math.floorMod(x - p.cx, 8) == 0 || Math.floorMod(z - p.cz, 8) == 0 ? POLISHED : PAVING;
			case CityPlan.WATER -> h < 0.5 ? st(SpaceBlocks.MARTIAN_SAND) : POLISHED;
			case CityPlan.LAVA -> h < 0.4 ? st(Blocks.MAGMA_BLOCK) : SCORCHED;
			case CityPlan.FARM -> farmRow(x, z) == 2 ? st(Blocks.PACKED_MUD) : farmRow(x, z) == 1 ? BRICKS : SOIL;
			default -> {
				double g = p.noise(x / 13.0, 60, z / 13.0);
				yield g > 0.35 ? SOIL : h < 0.3 ? st(Blocks.PACKED_MUD) : h < 0.55 ? ROCK : h < 0.75 ? st(Blocks.COARSE_DIRT) : PAVING;
			}
		};
		c.set(x, top, z, s);
		if (top - 1 > c.LOW + 2 && c.get(x, top - 1, z) == null && s.is(SpaceBlocks.MARTIAN_SAND)) {
			c.set(x, top - 1, z, ROCK);
		}
		if (slab) {
			c.set(x, top + 1, z, SLAB_PAVE);
		}
		if (k == CityPlan.WATER) {
			c.fill(x, top + 1, z, x, p.style == CityPlan.Style.SPIRE ? -221 : -227, z, WATER);
		} else if (k == CityPlan.LAVA) {
			if (top < -243) {
				c.fill(x, top + 1, z, x, -244, z, SCORCHED); // one block deep: every block of lava is a light
				c.set(x, -243, z, LAVA);
			}
		} else if (k == CityPlan.FARM) {
			int row = farmRow(x, z);
			if (row == 0) {
				c.set(x, top, z, WATER);
				c.set(x, top - 1, z, BRICKS);
			} else if (row == 3 && h < 0.93) {
				c.set(x, top + 1, z, st(MarsCityBlocks.BLOODROOT).setValue(CropBlock.AGE, (int) (p.hash(x / 11, 3, z / 13) * 4) + 4 - (h < 0.2 ? 1 : 0)));
			} else if (row == 1 && Math.floorMod(z, 13) == 6) {
				CityHomes.lamp(c, x, top, z, 3);
			}
		} else if (k == CityPlan.LOT && s == SOIL && h > 0.6) {
			c.set(x, top + 1, z, FERN);
		}
		if (drop && k != CityPlan.WATER && k != CityPlan.LAVA && k != CityPlan.MARK && !slab) {
			c.set(x, top + 1, z, post == 0 ? BRICKS : WALL);
		}
	}

	/** Rock that shows in the cavern's outer wall: bands of colour, and crystal. */
	private static void wall(CityPlan p, Canvas c, int x, int z, int i) {
		int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				int j = p.index(x + dx, z + dz);
				if (j >= 0 && p.kind[j] != CityPlan.ROCK) {
					low = Math.min(low, p.ground[j] >> 1);
					high = Math.max(high, p.roof[j]);
				}
			}
		}
		for (int y = low; y <= high; y++) {
			int band = Math.floorMod(y + (int) Math.round(3 * Math.sin(x / 29.0 + z / 41.0)), 17);
			double h = p.hash(x, y, z);
			c.set(x, y, z, h < 0.006 ? HEART : band == 3 || band == 4 ? st(Blocks.RED_TERRACOTTA) : band == 8 ? st(Blocks.ORANGE_TERRACOTTA) : band == 12 || band == 13 ? SCORCHED
					: band == 15 ? st(Blocks.BROWN_TERRACOTTA) : ROCK);
		}
	}
}
