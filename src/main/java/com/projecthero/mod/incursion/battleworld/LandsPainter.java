package com.projecthero.mod.incursion.battleworld;

import static com.projecthero.mod.incursion.battleworld.Lands.CITY;
import static com.projecthero.mod.incursion.battleworld.Lands.COLONY;
import static com.projecthero.mod.incursion.battleworld.Lands.DEAD;
import static com.projecthero.mod.incursion.battleworld.Lands.FROST;
import static com.projecthero.mod.incursion.battleworld.Lands.hash;
import static com.projecthero.mod.incursion.battleworld.Lands.noise;

import com.projecthero.mod.incursion.latveria.LatveriaPlan;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * v0.18.11: what stands in Battleworld, chunk by chunk ({@link Lands} says where). Everything is drawn whole and cut to the chunk, so it
 * needs nothing from its neighbours. The looks are those of the approved preview: broken towers, ice needles, white Viltrumite spires,
 * the ribs of something huge.
 */
final class LandsPainter {
	static final int HEIGHT = 320;
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	/** The chunk's north-west corner, from the middle of the castle rock. */
	final int x0, z0;
	final BlockState[] cells = new BlockState[HEIGHT << 8];

	private LandsPainter(int x0, int z0) {
		this.x0 = x0;
		this.z0 = z0;
	}

	/** Everything in the chunk whose corner is (x0, z0) from the middle; null: nothing there. */
	static LandsPainter paint(int x0, int z0) {
		double near = Math.hypot(Math.max(0, Math.max(x0, -x0 - 15)), Math.max(0, Math.max(z0, -z0 - 15)));
		if (near > Lands.RADIUS + 60) {
			return null;
		}
		LandsPainter p = new LandsPainter(x0, z0);
		p.ground();
		if (near > 150) {
			p.wilds();
		}
		p.sites();
		return p;
	}

	// ================================================================ brushes

	private boolean mine(int x, int z) {
		return x >= x0 && z >= z0 && x < x0 + 16 && z < z0 + 16;
	}

	private boolean touches(int x, int z, int r) {
		return x + r >= x0 && z + r >= z0 && x - r < x0 + 16 && z - r < z0 + 16;
	}

	private void set(int x, int y, int z, BlockState s) {
		if (mine(x, z) && y >= 0 && y < HEIGHT) {
			cells[y << 8 | z - z0 << 4 | x - x0] = s;
		}
	}

	private void set(int x, int y, int z, Block b) {
		set(x, y, z, b.defaultBlockState());
	}

	private BlockState get(int x, int y, int z) {
		return mine(x, z) && y >= 0 && y < HEIGHT ? cells[y << 8 | z - z0 << 4 | x - x0] : null;
	}

	private void box(int xa, int ya, int za, int xb, int yb, int zb, Block b) {
		BlockState s = b.defaultBlockState();
		for (int x = Math.max(xa, x0); x <= Math.min(xb, x0 + 15); x++) {
			for (int z = Math.max(za, z0); z <= Math.min(zb, z0 + 15); z++) {
				for (int y = ya; y <= yb; y++) {
					set(x, y, z, s);
				}
			}
		}
	}

	private void disc(int cx, int cz, double r, int ya, int yb, Block b, double hole) {
		BlockState s = b.defaultBlockState();
		int n = (int) Math.ceil(r);
		for (int x = Math.max(cx - n, x0); x <= Math.min(cx + n, x0 + 15); x++) {
			for (int z = Math.max(cz - n, z0); z <= Math.min(cz + n, z0 + 15); z++) {
				double d = Math.hypot(x - cx, z - cz);
				if (d <= r && d >= hole) {
					for (int y = ya; y <= yb; y++) {
						set(x, y, z, s);
					}
				}
			}
		}
	}

	private static <T> T pick(double q, T[] of) {
		return of[Math.min(of.length - 1, (int) (q * of.length))];
	}

	// ================================================================ the ground

	private void ground() {
		LatveriaPlan plan = LatveriaPlan.first();
		for (int x = x0; x < x0 + 16; x++) {
			for (int z = z0; z < z0 + 16; z++) {
				Lands.Column c = Lands.column(x, z);
				if (c.land() == Lands.NOWHERE) {
					continue;
				}
				if (c.land() == Lands.CASTLE) {
					int u = (int) LatveriaPlan.u(x + 120), v = (int) LatveriaPlan.v(z + 130);
					for (int y = c.bottom(); y < LatveriaPlan.LOWEST; y++) {
						set(x, y, z, rock(x, y, z));
					}
					for (int y = LatveriaPlan.LOWEST; y < HEIGHT; y++) {
						BlockState s = plan.at(u, y, v);
						if (s != null && !s.isAir()) {
							set(x, y, z, s);
						}
					}
					continue;
				}
				double f = noise(x * .12, z * .12);
				for (int y = c.bottom(); y <= c.top(); y++) {
					set(x, y, z, soil(c, x, y, z, f));
				}
				if (c.land() == Lands.HILL && hash(x, 11, z) < .22 && !Lands.guarded(x, z)) {
					set(x, c.top() + 1, z, hash(x, 12, z) < .85 ? Blocks.SHORT_GRASS : Blocks.POPPY);
				}
			}
		}
	}

	private static Block rock(int x, int y, int z) {
		double q = hash(x, y, z), d = noise(x * .1 + y * .07, z * .1 - y * .1);
		// ore, in small nests: enough to live from
		double nest = noise(x * .31 + y * .23 + 60, z * .31 - y * .29 + 60);
		if (nest > .8 && q < .5) {
			double kind = hash(x >> 3, y >> 3, z >> 3);
			return y < 30 && kind < .12 ? Blocks.DEEPSLATE_DIAMOND_ORE : kind < .3 ? Blocks.DEEPSLATE_GOLD_ORE : kind < .62 ? Blocks.DEEPSLATE_IRON_ORE : kind < .7 ? Blocks.DEEPSLATE_REDSTONE_ORE : Blocks.DEEPSLATE_COAL_ORE;
		}
		return d < .5 ? Blocks.DEEPSLATE : Blocks.TUFF;
	}

	private static Block soil(Lands.Column c, int x, int y, int z, double f) {
		int deep = c.top() - y;
		double q = hash(x, y, z);
		if (c.land() == Lands.CRACK) {
			return deep < 3 ? q < .5 ? Blocks.VERDANT_FROGLIGHT : Blocks.CRYING_OBSIDIAN : rock(x, y, z);
		}
		if (c.rim() && deep == 0 && q < .3) {
			return Blocks.BLACKSTONE;
		}
		if (c.road() && deep == 0) {
			return c.land() == CITY ? q < .8 ? Blocks.GRAY_CONCRETE : Blocks.GRAVEL : q < .5 ? Blocks.COBBLED_DEEPSLATE : q < .8 ? Blocks.GRAVEL : Blocks.DEEPSLATE_TILES;
		}
		return switch (c.land()) {
			case CITY -> deep == 0 ? q < .75 ? Blocks.SMOOTH_STONE : Blocks.COBBLESTONE : deep < 5 ? Blocks.STONE : rock(x, y, z);
			case FROST -> deep < 3 ? Blocks.SNOW_BLOCK : deep < 7 ? Blocks.PACKED_ICE : rock(x, y, z);
			case COLONY -> deep == 0 ? f > .66 ? Blocks.LIGHT_GRAY_CONCRETE : f < .3 ? Blocks.RED_SAND : Blocks.TERRACOTTA : deep < 6 ? Blocks.TERRACOTTA : rock(x, y, z);
			case DEAD -> deep == 0 ? f < .5 ? Blocks.SOUL_SAND : q < .5 ? Blocks.SOUL_SOIL : Blocks.BASALT : deep < 6 ? Blocks.SOUL_SOIL : rock(x, y, z);
			default -> deep == 0 ? Blocks.GRASS_BLOCK : deep < 4 ? Blocks.DIRT : deep < 12 ? Blocks.STONE : rock(x, y, z);
		};
	}

	// ================================================================ what grew, fell or was built there

	private interface Thing {
		void draw(int cx, int cz, int i, int j);
	}

	/** One thing in every cell of a grid whose reach touches this chunk. */
	private void grid(int size, int reach, Thing t) {
		for (int i = Math.floorDiv(x0 - reach, size); i <= Math.floorDiv(x0 + 15 + reach, size); i++) {
			for (int j = Math.floorDiv(z0 - reach, size); j <= Math.floorDiv(z0 + 15 + reach, size); j++) {
				t.draw(i * size, j * size, i, j);
			}
		}
	}

	private void wilds() {
		grid(40, 34, (cx, cz, i, j) -> {
			if (cx + 20 > 0 && cz + 20 < 0 && touches(cx + 20, cz + 20, 34) && Lands.open(cx + 20, cz + 20, CITY, 17)) {
				tower(cx + 7, cz + 7, i, j);
			}
		});
		grid(14, 14, (cx, cz, i, j) -> {
			int x = cx + (int) (hash(i, 21, j) * 12), z = cz + (int) (hash(i, 22, j) * 12);
			if (x < 0 && z > 0 && hash(i, 23, j) < .5 && touches(x, z, 14) && Lands.open(x, z, FROST, 4)) {
				if (hash(i, 24, j) < .6) {
					needle(x, z, i, j);
				} else {
					spruce(x, Lands.top(x, z), z, 6 + (int) (hash(i, 25, j) * 5));
				}
			}
		});
		grid(46, 24, (cx, cz, i, j) -> {
			int x = cx + 10 + (int) (hash(i, 31, j) * 24), z = cz + 10 + (int) (hash(i, 32, j) * 24);
			if (x < 0 && z < 0 && hash(i, 33, j) < .6 && touches(x, z, 16) && Lands.open(x, z, COLONY, 12)) {
				spire(x, z, i, j);
			}
		});
		grid(18, 8, (cx, cz, i, j) -> {
			int x = cx + (int) (hash(i, 41, j) * 14), z = cz + (int) (hash(i, 42, j) * 14);
			if (x > 0 && z > 0 && hash(i, 43, j) < .7 && touches(x, z, 8) && Lands.open(x, z, DEAD, 6)) {
				grave(x, z, i, j);
			}
		});
		grid(150, 60, (cx, cz, i, j) -> {
			int x = cx + 40 + (int) (hash(i, 51, j) * 60), z = cz + 40 + (int) (hash(i, 52, j) * 60);
			if (x > 0 && z > 0 && hash(i, 53, j) < .65 && touches(x, z, 60) && Lands.open(x, z, DEAD, 34)) {
				ribs(x, z, hash(i, 54, j) < .5, 1 + hash(i, 55, j) * .6);
			}
		});
		grid(170, 40, (cx, cz, i, j) -> {
			int x = cx + 30 + (int) (hash(i, 61, j) * 110), z = cz + 30 + (int) (hash(i, 62, j) * 110);
			int l = Lands.quarter(x, z);
			if (l != CITY && touches(x, z, 20) && Lands.open(x, z, l, 14)) {
				ruin(x, z, (int) (hash(i, 63, j) * 5), i * 31 + j);
			}
		});
	}

	/** A tower of the broken City: a plan of windows, floors every five blocks, and most of it bitten off. */
	private void tower(int x, int z, int i, int j) {
		int size = 26, y = Lands.base(CITY), floors = 5 + (int) (hash(i, 3, j) * 13), full = y + floors * 5 + 4, style = (int) (hash(i, 4, j) * 5);
		Block[] walls = { Blocks.WHITE_CONCRETE, Blocks.BRICKS, Blocks.LIGHT_GRAY_CONCRETE, Blocks.SMOOTH_SANDSTONE, Blocks.POLISHED_ANDESITE }, trims = { Blocks.IRON_BLOCK, Blocks.SMOOTH_STONE, Blocks.CYAN_TERRACOTTA, Blocks.CUT_SANDSTONE, Blocks.GRAY_CONCRETE };
		Block wall = walls[style], trim = trims[style], glass = style % 2 == 0 ? Blocks.LIGHT_BLUE_STAINED_GLASS : Blocks.GLASS;
		double cut = y + (full - y) * (.35 + .5 * hash(i, 5, j)), tilt = (hash(i, 6, j) - .5) * 1.8;
		for (int a = Math.max(0, x0 - x); a < Math.min(size, x0 + 16 - x); a++) {
			for (int b = Math.max(0, z0 - z); b < Math.min(size, z0 + 16 - z); b++) {
				boolean out = a == 0 || b == 0 || a == size - 1 || b == size - 1, post = out && (a % 5 == 0 && (b == 0 || b == size - 1) || b % 5 == 0 && (a == 0 || a == size - 1));
				boolean core = a > 10 && a < 15 && b > 10 && b < 15, rim = core && (a == 11 || a == 14 || b == 11 || b == 14);
				double top = cut + (a - size / 2.0) * tilt + (noise((x + a) * .2, (z + b) * .2) - .5) * 22;
				for (int q = y - 3; q <= Math.min(full, top); q++) {
					if (q > y + 1 && noise((x + a) * .13 + q * .09, (z + b) * .13 - q * .11) > .74) {
						continue;
					}
					int in = Math.floorMod(q - y, 5);
					BlockState s = null;
					if (q <= y || in == 0) {
						s = (out ? trim : a % 5 == 0 && b % 5 == 0 ? Blocks.SEA_LANTERN : Blocks.SMOOTH_STONE).defaultBlockState();
						if (core && !rim && q > y) {
							s = null;
						}
					} else if (out) {
						boolean door = q < y + 4 && (Math.abs(a - 13) < 2 || Math.abs(b - 13) < 2);
						s = door ? null : (post || in == 1 || in == 4 ? wall : glass).defaultBlockState();
					} else if (rim) {
						s = a == 11 && b == 12 ? null : Blocks.STONE_BRICKS.defaultBlockState();
					}
					if (core && a == 12 && b == 13 && q > y) {
						s = Blocks.LADDER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
					}
					if (s != null) {
						set(x + a, q, z + b, s);
					}
				}
				if (hash(x + a, 9, z + b) < .07) {
					set(x + a, y + 1, z + b, hash(x + a, 10, z + b) < .5 ? Blocks.COBBLESTONE : wall);
				}
			}
		}
		for (int k = 0; k < 40; k++) { // rubble in the street
			int a = x - 5 + (int) (hash(i, 70 + k, j) * 36), b = z - 5 + (int) (hash(i, 170 + k, j) * 36);
			if (a < x || b < z || a >= x + size || b >= z + size) {
				int h = 1 + (int) (hash(a, 8, b) * 2.4);
				box(a, y + 1, b, a, y + h, b, k % 3 == 0 ? Blocks.IRON_BARS : k % 3 == 1 ? wall : Blocks.COBBLESTONE);
			}
		}
		if (hash(i, 7, j) < .4) {
			chest(x + 4, y + 1, z + 4);
		}
	}

	private void needle(int x, int z, int i, int j) {
		boolean big = hash(i, 26, j) < .4;
		double h = big ? 16 + hash(i, 27, j) * 30 : 5 + hash(i, 27, j) * 8, r = big ? 3 + hash(i, 28, j) * 2.4 : 1.4, lx = (hash(i, 29, j) - .5) * .35, lz = (hash(i, 30, j) - .5) * .35;
		int y = Lands.top(x, z);
		for (int k = -3; k < h; k++) {
			disc((int) Math.round(x + lx * k), (int) Math.round(z + lz * k), r * Math.pow(1 - Math.max(0, k) / h, .8), y + k, y + k, k < h * .3 ? k % 3 == 1 ? Blocks.SNOW_BLOCK : Blocks.PACKED_ICE : k % 3 == 0 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE, 0);
		}
	}

	private void spruce(int x, int y, int z, int h) {
		for (int k = 2; k <= h + 1; k++) {
			double q = k > h ? .5 : (h + 1 - k) * .42 * (k % 2 == 1 ? 1 : .7) + .4;
			for (int a = -3; a <= 3; a++) {
				for (int b = -3; b <= 3; b++) {
					if (Math.hypot(a, b) <= q) {
						set(x + a, y + 1 + k, z + b, k % 2 == 1 ? Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true) : Blocks.SNOW_BLOCK.defaultBlockState());
					}
				}
			}
		}
		box(x, y + 1, z, x, y + h, z, Blocks.SPRUCE_LOG);
	}

	private void spire(int x, int z, int i, int j) {
		int y = Lands.top(x, z), h = 34 + (int) (hash(i, 34, j) * 58);
		double r = 5.5 + hash(i, 35, j) * 2;
		disc(x, z, r + 4, y - 5, y + 1, Blocks.LIGHT_GRAY_CONCRETE, 0);
		for (int k = 2; k < h; k++) {
			double q = r * (1 - Math.pow(k / (double) h, 2.2) * .9);
			disc(x, z, q, y + k, y + k, k % 9 == 0 ? Blocks.SEA_LANTERN : k % 9 == 1 ? Blocks.RED_CONCRETE : Blocks.SMOOTH_QUARTZ, 0);
		}
		for (double k : new double[] { .45, .7 }) {
			int a = y + (int) (h * k), s = (int) r + 5;
			disc(x, z, r + 6, a, a + 1, Blocks.SMOOTH_QUARTZ, r + 2.6);
			box(x - s, a, z, x + s, a, z, Blocks.LIGHT_GRAY_CONCRETE);
			box(x, a, z - s, x, a, z + s, Blocks.LIGHT_GRAY_CONCRETE);
		}
		box(x, y + h, z, x, y + h + 7, z, Blocks.QUARTZ_PILLAR);
	}

	private void grave(int x, int z, int i, int j) {
		int k = (int) (hash(i, 44, j) * 5), y = Lands.top(x, z);
		if (k == 0) {
			int h = 6 + (int) (hash(i, 45, j) * 20);
			box(x - 1, y - 2, z - 1, x + 1, y + h, z + 1, Blocks.BASALT);
			box(x, y + h, z, x, y + h + 3, z, Blocks.POLISHED_BASALT);
		} else if (k == 1) {
			box(x - 1, y - 2, z - 1, x + 1, y + 1, z + 1, Blocks.POLISHED_BLACKSTONE);
			set(x, y + 2, z, Blocks.SOUL_CAMPFIRE);
		} else {
			Block[] stones = { Blocks.MOSSY_COBBLESTONE, Blocks.POLISHED_DEEPSLATE, Blocks.STONE_BRICKS };
			for (int q = 0; q < 6; q++) {
				int a = x + q % 3 * 4 - 4, b = z + (q > 2 ? 4 : -1), h = Lands.top(a, b);
				box(a, h + 1, b, a, h + 2 + (hash(a, 1, b) < .4 ? 1 : 0), b, stones[q % 3]);
			}
		}
	}

	private void ribs(int x, int z, boolean along, double sc) {
		int y = Lands.top(x, z) - 2;
		for (int k = 0; k < 9; k++) {
			double rr = (9 + 8 * Math.sin((k + 1) / 10.0 * 3.1)) * sc;
			int off = k * 7 - 28;
			for (int a = 0; a <= 26; a++) {
				for (int s = -1; s <= 1; s += 2) {
					double an = a / 26.0 * 1.45, u = s * Math.cos(an) * rr, h = Math.sin(an) * rr * 1.5;
					int px = (int) Math.round(x + (along ? u : off)), pz = (int) Math.round(z + (along ? off : u)), py = (int) Math.round(y + h);
					box(px, py, pz, px + 1, py + 1, pz + 1, Blocks.BONE_BLOCK);
				}
			}
			int px = along ? x : x + off, pz = along ? z + off : z, t = (int) (y + rr * 1.5);
			box(px - 1, t - 1, pz - 1, px + (along ? 1 : 6), t + 1, pz + (along ? 6 : 1), Blocks.BONE_BLOCK);
		}
	}

	/** Pieces of other worlds that came down here, each with something in it. */
	private void ruin(int x, int z, int kind, int seed) {
		int y = Lands.top(x, z);
		switch (kind) {
			case 0 -> { // a spaceship, nose in the ground
				for (int k = -12; k <= 12; k++) {
					double r = 4.2 * Math.sqrt(Math.max(0, 1 - Math.pow(k / 13.0, 2)));
					int cy = y + 3 + k / 4;
					for (int a = -5; a <= 5; a++) {
						for (int b = -5; b <= 5; b++) {
							double d = Math.hypot(a, b);
							if (d <= r && d > r - 1.5 && hash(x + a, cy + b + seed, z + k) > .13) {
								set(x + a, cy + b, z + k, Math.abs(k) % 6 == 0 ? Blocks.ORANGE_CONCRETE : k > 7 && b > 0 ? Blocks.CYAN_STAINED_GLASS : Blocks.IRON_BLOCK);
							}
						}
					}
				}
				box(x - 9, y + 3, z - 8, x + 9, y + 3, z - 5, Blocks.LIGHT_GRAY_CONCRETE);
				disc(x, z + 12, 5, y, y, Blocks.MAGMA_BLOCK, 3);
				chest(x, y + 1, z);
			}
			case 1 -> { // half a school
				for (int a = -9; a <= 9; a++) {
					for (int b = -7; b <= 7; b++) {
						boolean out = Math.abs(a) == 9 || Math.abs(b) == 7;
						double gone = 9 - (a + 9) * .55 + (noise((x + a) * .4, (z + b) * .4) - .5) * 5;
						set(x + a, y, z + b, (a + b) % 2 == 0 ? Blocks.WHITE_CONCRETE : Blocks.LIGHT_GRAY_CONCRETE);
						for (int h = 1; h <= 9; h++) {
							if (h > gone) {
								break;
							}
							if (h == 5 || h == 9) {
								set(x + a, y + h, z + b, Blocks.SMOOTH_STONE);
							} else if (out) {
								set(x + a, y + h, z + b, (a + b) % 4 < 2 && h % 5 > 1 && h % 5 < 4 ? Blocks.GLASS : Blocks.RED_TERRACOTTA);
							}
						}
						if (!out && a % 3 == 0 && b % 3 == 0) {
							set(x + a, y + 1, z + b, Blocks.OAK_SLAB);
						}
					}
				}
				box(x - 8, y + 2, z - 3, x - 8, y + 3, z + 3, Blocks.GREEN_CONCRETE);
				chest(x - 7, y + 1, z + 5);
			}
			case 2 -> { // the corner of a desert temple
				for (int h = 0; h < 9; h++) {
					box(x - 9 + h, y + h, z - 9 + h, x + 5 - h, y + h, z + 5 - h, h % 3 == 2 ? Blocks.CHISELED_SANDSTONE : Blocks.SANDSTONE);
				}
				box(x - 4, y + 1, z - 4, x, y + 4, z, Blocks.AIR);
				box(x - 3, y + 1, z, x - 1, y + 3, z + 6, Blocks.AIR);
				box(x - 5, y, z - 5, x + 1, y, z + 1, Blocks.ORANGE_TERRACOTTA);
				chest(x - 2, y + 1, z - 3);
			}
			case 3 -> { // giant mushrooms on their own earth
				disc(x, z, 8, y, y, Blocks.MYCELIUM, 0);
				for (int k = 0; k < 3; k++) {
					int a = x - 5 + k * 5, b = z + (k % 2 == 0 ? -3 : 4), h = 6 + (int) (hash(seed, 3, k) * 5);
					box(a, y + 1, b, a, y + h, b, Blocks.MUSHROOM_STEM);
					disc(a, b, 3.4, y + h, y + h, k == 1 ? Blocks.BROWN_MUSHROOM_BLOCK : Blocks.RED_MUSHROOM_BLOCK, 0);
					disc(a, b, 2.2, y + h + 1, y + h + 1, k == 1 ? Blocks.BROWN_MUSHROOM_BLOCK : Blocks.RED_MUSHROOM_BLOCK, 0);
				}
				chest(x, y + 1, z);
			}
			default -> { // a ship that has no sea any more
				for (int k = -11; k <= 11; k++) {
					int w = (int) Math.round(4 * Math.sqrt(1 - Math.pow(k / 12.0, 2)));
					for (int a = -w; a <= w; a++) {
						for (int h = 1; h <= 5; h++) {
							if (hash(x + a, y + h, z + k) > .12 && (Math.abs(a) == w || h == 1 && Math.abs(a) < w || h == 4)) {
								set(x + a, y + h, z + k, h == 5 ? Blocks.SPRUCE_FENCE : h == 4 ? Blocks.OAK_PLANKS : Blocks.SPRUCE_PLANKS);
							}
						}
					}
				}
				box(x, y + 4, z, x, y + 15, z, Blocks.SPRUCE_LOG);
				box(x - 4, y + 13, z, x + 4, y + 13, z, Blocks.SPRUCE_LOG);
				box(x - 3, y + 9, z + 1, x + 1, y + 12, z + 1, Blocks.WHITE_WOOL);
				chest(x, y + 2, z + 4);
			}
		}
	}

	private void chest(int x, int y, int z) {
		set(x, y, z, Blocks.CHEST);
	}

	// ================================================================ camps, battlefields, vaults, pits, cages and the giant door

	private record Look(Block wall, Block frame, Block floor, Block cloth, Block light, Block roof) {
	}

	private static final Look[] LOOKS = { new Look(Blocks.STONE_BRICKS, Blocks.IRON_BLOCK, Blocks.GRAY_CONCRETE, Blocks.BLUE_WOOL, Blocks.SEA_LANTERN, Blocks.LIGHT_GRAY_CONCRETE),
			new Look(Blocks.PACKED_ICE, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SNOW_BLOCK, Blocks.LIGHT_BLUE_WOOL, Blocks.BLUE_ICE, Blocks.SPRUCE_PLANKS),
			new Look(Blocks.SMOOTH_QUARTZ, Blocks.QUARTZ_PILLAR, Blocks.LIGHT_GRAY_CONCRETE, Blocks.RED_WOOL, Blocks.SEA_LANTERN, Blocks.WHITE_CONCRETE),
			new Look(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BASALT, Blocks.SOUL_SOIL, Blocks.PURPLE_WOOL, Blocks.SHROOMLIGHT, Blocks.DARK_OAK_PLANKS) };

	private void sites() {
		for (int l = 0; l < 4; l++) {
			Lands.Site c = Lands.CAMPS[l], f = Lands.FIELDS[l], v = Lands.VAULTS[l], p = Lands.PITS[l];
			if (touches(c.x(), c.z(), 44)) {
				camp(c, LOOKS[l]);
			}
			if (touches(f.x(), f.z(), 58)) {
				field(f, LOOKS[l]);
			}
			if (touches(v.x(), v.z(), 24)) {
				vault(v, LOOKS[l]);
			}
			if (touches(p.x(), p.z(), 26)) {
				pit(p, LOOKS[l]);
			}
		}
		for (Lands.Site c : Lands.CAGES) {
			if (touches(c.x(), c.z(), 5)) {
				cage(c);
			}
		}
		if (touches(0, 120, 30)) {
			door();
		}
		if (touches(0, Lands.LEDGE_Z, 10)) {
			home();
		}
	}

	private void camp(Lands.Site s, Look k) {
		int x = s.x(), z = s.z(), y = s.y();
		for (int a = -40; a <= 40; a++) {
			for (int b = -40; b <= 40; b++) {
				double d = Math.hypot(a, b);
				if (d < 40 && (Math.abs(a) < 3 || Math.abs(b) < 3 || d < 9)) {
					set(x + a, y, z + b, k.floor == Blocks.SOUL_SOIL || k.floor == Blocks.SNOW_BLOCK ? hash(a, 2, b) < .6 ? Blocks.GRAVEL : Blocks.COBBLESTONE : k.floor);
				}
				if (d >= 38 && d < 40 && Math.abs(a) > 4 && Math.abs(b) > 4) { // the wall, open on all four sides
					int h = 4 + (int) (hash(a, 3, b) * 2);
					box(x + a, y + 1, z + b, x + a, y + h, z + b, hash(a, 4, b) < .3 ? k.frame : k.wall);
				}
			}
		}
		for (int g = 0; g < 4; g++) { // gate posts with banners
			int a = g == 0 ? 39 : g == 1 ? -39 : 0, b = g == 2 ? 39 : g == 3 ? -39 : 0;
			for (int q = -5; q <= 5; q += 10) {
				int px = x + a + (a == 0 ? q : 0), pz = z + b + (b == 0 ? q : 0);
				box(px - 1, y + 1, pz - 1, px + 1, y + 9, pz + 1, k.wall);
				box(px, y + 10, pz, px, y + 10, pz, k.light);
				box(px - (a == 0 ? 0 : 2), y + 4, pz - (b == 0 ? 0 : 2), px + (a == 0 ? 0 : 2), y + 8, pz + (b == 0 ? 0 : 2), k.cloth);
			}
		}
		// the war table under its canopy
		for (int a = -4; a <= 4; a += 8) {
			for (int b = -4; b <= 4; b += 8) {
				box(x + a, y + 1, z + b, x + a, y + 5, z + b, k.frame);
			}
		}
		box(x - 5, y + 6, z - 5, x + 5, y + 6, z + 5, k.cloth);
		box(x - 3, y + 7, z - 3, x + 3, y + 7, z + 3, k.cloth);
		set(x, y + 5, z, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
		set(x, y + 1, z, BattleworldBlocks.WAR_TABLE);
		// the supply hall
		hall(x - 27, y, z - 24, 15, 11, 6, k);
		set(x - 20, y + 1, z - 21, BattleworldBlocks.SUPPLIES);
		for (int i = 0; i < 6; i++) {
			set(x - 25 + (i % 3), y + 1 + i / 3, z - 16, Blocks.BARREL);
		}
		// the market
		hall(x + 13, y, z - 24, 15, 11, 5, k);
		box(x + 16, y + 1, z - 18, x + 24, y + 1, z - 18, Blocks.SMOOTH_STONE);
		set(x + 20, y + 1, z - 18, BattleworldBlocks.MARKET);
		// where the sources are kept
		disc(x, z + 22, 6, y, y, Blocks.POLISHED_DEEPSLATE, 0);
		for (int i = -1; i <= 1; i++) {
			box(x + i * 3, y + 1, z + 22, x + i * 3, y + 1, z + 22, Blocks.CHISELED_DEEPSLATE);
			set(x + i * 3, y + 2, z + 22, BattleworldBlocks.PEDESTAL);
		}
		// tents with beds, a kitchen garden, fires
		for (int i = 0; i < 4; i++) {
			tent(x - 26 + i % 2 * 11, y, z + 9 + i / 2 * 10, k);
		}
		for (int a = 16; a < 26; a++) {
			for (int b = 10; b < 18; b++) {
				boolean w = b == 14;
				set(x + a, y, z + b, w ? Blocks.WATER.defaultBlockState() : Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7));
				set(x + a, y - 1, z + b, Blocks.DIRT);
				if (!w) {
					set(x + a, y + 1, z + b, (b < 14 ? Blocks.WHEAT : Blocks.POTATOES).defaultBlockState().setValue(BlockStateProperties.AGE_7, (int) (hash(a, 5, b) * 5)));
				}
			}
		}
		for (int[] f : new int[][] { { 9, 9 }, { -9, 9 }, { 9, -9 }, { -9, -9 }, { 0, 32 }, { 0, -32 }, { 32, 0 }, { -32, 0 } }) {
			box(x + f[0], y + 1, z + f[1], x + f[0], y + 3, z + f[1], k.frame);
			set(x + f[0], y + 4, z + f[1], k.light);
		}
		set(x + 6, y + 1, z + 6, Blocks.CAMPFIRE);
		set(x - 7, y + 1, z - 7, BattleworldBlocks.CATAPULT);
		set(x + 28, y + 1, z + 24, Blocks.CRAFTING_TABLE);
		set(x + 29, y + 1, z + 24, Blocks.FURNACE);
		set(x + 30, y + 1, z + 24, Blocks.ANVIL);
	}

	private void hall(int x, int y, int z, int w, int d, int h, Look k) {
		for (int a = 0; a < w; a++) {
			for (int b = 0; b < d; b++) {
				boolean out = a == 0 || b == 0 || a == w - 1 || b == d - 1, corner = (a == 0 || a == w - 1) && (b == 0 || b == d - 1);
				set(x + a, y, z + b, Blocks.SMOOTH_STONE);
				for (int q = 1; q <= h; q++) {
					boolean open = b == d - 1 && Math.abs(a - w / 2) < 3 && q < 4;
					if (out && !open) {
						set(x + a, y + q, z + b, corner ? k.frame : q == 3 && (a + b) % 4 == 2 ? Blocks.GLASS : k.wall);
					}
				}
				int up = Math.min(b, d - 1 - b);
				set(x + a, y + h + 1 + up / 2, z + b, k.roof);
				if (!out && a % 5 == 2 && b == d / 2) {
					set(x + a, y + h, z + b, k.light);
				}
			}
		}
	}

	private void tent(int x, int y, int z, Look k) {
		for (int b = 0; b < 7; b++) {
			for (int a = 0; a < 7; a++) {
				int h = 1 + Math.min(a, 6 - a);
				set(x + a, y + h, z + b, k.cloth);
				if (b == 0) {
					for (int q = 1; q < h; q++) {
						set(x + a, y + q, z + b, k.cloth);
					}
				}
			}
		}
		for (int a = 2; a <= 4; a += 2) {
			BlockState bed = Blocks.WHITE_BED.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
			set(x + a, y + 1, z + 2, bed.setValue(BlockStateProperties.BED_PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
			set(x + a, y + 1, z + 3, bed);
		}
	}

	private void field(Lands.Site s, Look k) {
		int x = s.x(), z = s.z(), y = s.y();
		for (int a = -56; a <= 56; a++) {
			for (int b = -56; b <= 56; b++) {
				double d = Math.hypot(a, b), q = hash(x + a, 5, z + b);
				if (d < 55 && q < .5) {
					set(x + a, y, z + b, q < .2 ? Blocks.COARSE_DIRT : q < .32 ? Blocks.GRAVEL : q < .42 ? Blocks.PACKED_MUD : Blocks.ROOTED_DIRT);
				}
				if (d > 54 && d < 56 && Math.floorMod(a * 3 + b, 7) == 0) {
					box(x + a, y + 1, z + b, x + a, y + 3, z + b, Blocks.POLISHED_BLACKSTONE);
				}
			}
		}
		for (int i = 0; i < 26; i++) { // cover: broken walls and wrecks
			int a = (int) (hash(i, 6, s.land()) * 84) - 42, b = (int) (hash(i, 7, s.land()) * 84) - 42;
			if (Math.hypot(a, b) > 46 || Math.abs(b) < 6 && (Math.abs(a) < 6 || Math.abs(Math.abs(a) - 28) < 6)) {
				continue;
			}
			boolean along = hash(i, 8, s.land()) < .5;
			for (int q = -2; q <= 2; q++) {
				int h = 1 + (int) (hash(i, 9, q) * 2.6);
				box(x + a + (along ? q : 0), y + 1, z + b + (along ? 0 : q), x + a + (along ? q : 0), y + h, z + b + (along ? 0 : q), i % 3 == 0 ? k.wall : i % 3 == 1 ? Blocks.COBBLED_DEEPSLATE : k.frame);
			}
		}
		set(x - 20, y + 1, z + 44, BattleworldBlocks.CATAPULT);
		set(x + 20, y + 1, z + 44, BattleworldBlocks.CATAPULT);
		for (int i = -1; i <= 1; i++) { // where the banners stand
			disc(x + i * 28, z, 4, y, y, Blocks.POLISHED_DEEPSLATE, 0);
			disc(x + i * 28, z, 4.4, y, y, Blocks.GOLD_BLOCK, 3.6);
			box(x + i * 28, y + 1, z, x + i * 28, y + 7, z, Blocks.POLISHED_BLACKSTONE_WALL);
		}
	}

	private void vault(Lands.Site s, Look k) {
		int x = s.x(), z = s.z(), y = s.y();
		for (int a = -18; a <= 18; a++) {
			for (int b = -18; b <= 18; b++) {
				int m = Math.max(Math.abs(a), Math.abs(b));
				set(x + a, y, z + b, m > 16 ? k.wall : (a + b) % 5 == 0 ? Blocks.CHISELED_DEEPSLATE : Blocks.DEEPSLATE_TILES);
				if (m == 18 || m == 17) { // a wall with two doors, towards the castle and away from it
					boolean gate = Math.abs(a) < 3;
					box(x + a, y + (gate ? 6 : 1), z + b, x + a, y + 10 + (a + b & 1), z + b, m == 18 ? k.wall : Blocks.DEEPSLATE_BRICKS);
				}
				if (m <= 16 && m > 12) {
					set(x + a, y + 9, z + b, k.roof);
				}
				if (m == 12 && a % 4 == 0 && b % 4 == 0) {
					box(x + a, y + 1, z + b, x + a, y + 9, z + b, k.frame);
				}
				if (Math.abs(a) == 14 && Math.abs(b) == 14) {
					box(x + a, y + 1, z + b, x + a, y + 1, z + b, k.light);
				}
			}
		}
		disc(x, z, 5, y + 1, y + 1, Blocks.POLISHED_DEEPSLATE, 0);
		disc(x, z, 2.5, y + 2, y + 2, Blocks.GOLD_BLOCK, 0);
		set(x, y + 3, z, BattleworldBlocks.PEDESTAL);
	}

	private void pit(Lands.Site s, Look k) {
		int x = s.x(), z = s.z(), y = s.y();
		for (int a = -25; a <= 25; a++) {
			for (int b = -25; b <= 25; b++) {
				double d = Math.hypot(a, b);
				if (d < 17) {
					set(x + a, y, z + b, hash(a, 6, b) < .7 ? Blocks.SAND : Blocks.RED_SAND);
				} else if (d < 25) { // steps for those who watch
					int h = 2 + (int) ((d - 17) / 2);
					if (Math.abs(a) > 2 || b < 0) {
						box(x + a, y + 1, z + b, x + a, y + h, z + b, h % 2 == 0 ? k.wall : Blocks.POLISHED_DEEPSLATE);
					}
				}
			}
		}
		set(x + 4, y + 1, z + 17, BattleworldBlocks.PIT_BELL);
		for (int i = 0; i < 8; i++) {
			int a = (int) Math.round(Math.cos(i * .785 + .39) * 16), b = (int) Math.round(Math.sin(i * .785 + .39) * 16);
			box(x + a, y + 1, z + b, x + a, y + 4, z + b, k.frame);
			set(x + a, y + 5, z + b, k.light);
		}
	}

	private void cage(Lands.Site s) {
		int x = s.x(), z = s.z(), y = s.y();
		box(x - 3, y, z - 3, x + 3, y, z + 3, Blocks.POLISHED_BLACKSTONE);
		for (int a = -3; a <= 3; a++) {
			for (int b = -3; b <= 3; b++) {
				if (Math.max(Math.abs(a), Math.abs(b)) == 3) {
					box(x + a, y + 1, z + b, x + a, y + 4, z + b, Math.abs(a) == 3 && Math.abs(b) == 3 ? Blocks.POLISHED_BLACKSTONE : Blocks.IRON_BARS);
				}
				set(x + a, y + 5, z + b, Blocks.POLISHED_BLACKSTONE_SLAB);
			}
		}
		set(x, y + 2, z + 3, BattleworldBlocks.LOCK);
		set(x, y + 1, z + 3, Blocks.POLISHED_BLACKSTONE);
	}

	/** Before the bridge, on the hill: a wall as high as the castle's own, and in it a door for a god. */
	private void door() {
		int f = 122, z = 119;
		Block[] w = { Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES, Blocks.POLISHED_DEEPSLATE, Blocks.CRACKED_DEEPSLATE_BRICKS };
		for (int x = Math.max(-25, x0); x <= Math.min(25, x0 + 15); x++) {
			for (int b = Math.max(z - 7, z0); b <= Math.min(145, z0 + 15); b++) {
				int q = Math.abs(x);
				set(x, f - 1, b, q < 5 ? Blocks.POLISHED_DEEPSLATE : q == 5 ? Blocks.GOLD_BLOCK : (x + b) % 3 != 0 ? Blocks.DEEPSLATE_TILES : Blocks.POLISHED_DEEPSLATE);
				if (b > z + 1) {
					continue;
				}
				for (int y = f; y < f + 46 - q / 5; y++) {
					boolean in = q <= 11 && y <= f + 34;
					if (in && b < z) {
						continue;
					}
					if (in && b == z + 1) {
						continue; // the door itself hangs in the wall's face
					}
					Block s = pick(hash(x, y, b), w);
					if (in) {
						set(x, y, b, BattleworldBlocks.doorAt(x, y - f));
						continue;
					}
					if (q <= 13 && y <= f + 36) {
						s = b == z + 1 && (q == 13 || y == f + 36) ? Blocks.GOLD_BLOCK : Blocks.POLISHED_BLACKSTONE;
					}
					set(x, y, b, s);
				}
			}
		}
		for (int g = -19; g <= 19; g += 38) { // columns, banners and braziers
			disc(g, z + 5, 2.4, f, f + 38, Blocks.POLISHED_BASALT, 0);
			disc(g, z + 5, 3.4, f + 39, f + 40, Blocks.GOLD_BLOCK, 0);
			box(g - 2, f + 12, z + 2, g + 2, f + 30, z + 2, Blocks.GREEN_CONCRETE);
			box(g - 1, f, z + 14, g + 1, f + 1, z + 16, Blocks.POLISHED_BLACKSTONE);
			set(g, f + 2, z + 15, Blocks.SOUL_CAMPFIRE);
		}
	}

	/** A piece of home, where the players wake. */
	private void home() {
		int y = Lands.LEDGE_Y, z = Lands.LEDGE_Z;
		for (int a = -9; a <= 9; a++) {
			for (int b = -9; b <= 9; b++) {
				if (Math.hypot(a, b) < 9 && hash(a, 1, b) < .3 && !(Math.abs(a) < 3 && b < 3)) {
					set(a, y, z + b, hash(a, 2, b) < .85 ? Blocks.SHORT_GRASS : Blocks.POPPY);
				}
			}
		}
		box(-6, y, z - 2, -6, y + 4, z - 2, Blocks.STRIPPED_SPRUCE_LOG);
		box(-6, y, z - 1, -6, y + 2, z + 1, Blocks.WHITE_TERRACOTTA);
		box(-6, y, z + 2, -6, y + 3, z + 2, Blocks.STRIPPED_SPRUCE_LOG);
		box(-6, y + 3, z - 2, -6, y + 3, z, Blocks.SPRUCE_PLANKS);
		set(6, y, z - 1, Blocks.STONE_BRICKS);
		set(6, y + 1, z - 1, Blocks.SPRUCE_FENCE);
		set(6, y + 2, z - 1, Blocks.LANTERN);
	}
}
