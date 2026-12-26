package com.projecthero.mod.city.big;

import com.projecthero.mod.city.big.Draft.Box;
import com.projecthero.mod.city.big.Draft.Wall;
import com.projecthero.mod.city.big.Rooms.Room;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Parks, squares, gardens, the farms round the City, and the metro's entrances. */
final class Greens {
	private static final Direction S = Direction.SOUTH, N = Direction.NORTH, E = Direction.EAST, W = Direction.WEST;

	private Greens() {
	}

	private static Rooms open(Lot l, int below, int above) {
		Rooms k = new Rooms(l, below, above);
		java.util.Arrays.fill(k.openSide, true);
		return k;
	}

	private static void bench(Rooms k, int x, int z, Direction looks) {
		boolean x2 = looks.getAxis() == Direction.Axis.Z;
		for (int i = 0; i < 2; i++) {
			k.put(x + (x2 ? i : 0), 1, z + (x2 ? 0 : i), Kit.stair(Blocks.SPRUCE_STAIRS, looks.getOpposite(), false));
		}
	}

	private static void fountain(Rooms k, int mx, int mz, int r, Block stone, Block stair) {
		for (int a = -r; a <= r; a++) {
			for (int b = -r; b <= r; b++) {
				double q = Math.sqrt(a * a + b * b);
				if (q <= r + 0.3) {
					if (q > r - 0.75) {
						k.set(mx + a, 1, mz + b, stone);
					} else {
						k.set(mx + a, 0, mz + b, stone);
						k.set(mx + a, 1, mz + b, Blocks.WATER);
					}
				}
			}
		}
		k.fill(mx, 1, mz, mx, 3, mz, stone);
		k.set(mx, 4, mz, Blocks.WATER);
		k.set(mx, 2, mz, Blocks.SEA_LANTERN);
	}

	static Model plaza(Lot l) {
		Rooms k = open(l, 1, 14);
		Block a = k.rng.pick(Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS, Blocks.POLISHED_GRANITE, Blocks.SMOOTH_SANDSTONE);
		Block b = k.rng.pick(Blocks.POLISHED_DIORITE, Blocks.SMOOTH_STONE);
		for (int z = 0; z < l.d(); z++) {
			for (int x = 0; x < l.w(); x++) {
				int m = Math.min(Math.min(x, l.w() - 1 - x), Math.min(z, l.d() - 1 - z));
				k.set(x, 0, z, m == 1 || (x + z) % 5 == 0 ? b : a);
			}
		}
		int mx = l.w() / 2;
		int mz = Math.min(l.d() / 2, l.d() - 6);
		int r = Math.min(4, Math.min(l.w(), l.d()) / 2 - 3);
		if (r >= 2) {
			if (k.rng.chance(0.65)) {
				fountain(k, mx, mz, r, Blocks.STONE_BRICKS, Blocks.STONE_BRICK_STAIRS);
			} else { // a hero on a pedestal
				k.fill(mx - 1, 1, mz - 1, mx + 1, 1, mz + 1, Blocks.POLISHED_BLACKSTONE);
				k.fill(mx, 2, mz, mx, 3, mz, Blocks.CHISELED_POLISHED_BLACKSTONE);
				Block m = k.rng.pick(Blocks.OXIDIZED_COPPER, Blocks.GOLD_BLOCK, Blocks.IRON_BLOCK);
				k.fill(mx, 4, mz, mx, 7, mz, m);
				k.set(mx - 1, 6, mz, m);
				k.set(mx + 1, 7, mz, m);
				k.set(mx + 1, 8, mz, m);
				k.set(mx, 6, mz - 1, Blocks.RED_WOOL);
				k.set(mx, 5, mz - 1, Blocks.RED_WOOL);
			}
			bench(k, mx, mz + r + 1, N);
			bench(k, mx, mz - r - 1, S);
		}
		for (int[] c : new int[][] {{1, 1}, {l.w() - 2, 1}, {1, l.d() - 2}, {l.w() - 2, l.d() - 2}}) {
			k.set(c[0], 0, c[1], Blocks.GRASS_BLOCK);
			k.tree(c[0], c[1]);
		}
		for (int z = 6; z < l.d() - 5; z += 8) {
			k.lampPost(1, 1, z);
			k.lampPost(l.w() - 2, 1, z);
		}
		return k.build();
	}

	private static final Block[][] AWNINGS = {{Blocks.RED_WOOL, Blocks.WHITE_WOOL}, {Blocks.YELLOW_WOOL, Blocks.WHITE_WOOL}, {Blocks.CYAN_WOOL, Blocks.WHITE_WOOL},
			{Blocks.LIME_WOOL, Blocks.WHITE_WOOL}, {Blocks.MAGENTA_WOOL, Blocks.WHITE_WOOL}, {Blocks.ORANGE_WOOL, Blocks.WHITE_WOOL}, {Blocks.BLUE_WOOL, Blocks.WHITE_WOOL}};
	private static final Block[][] WARES = {{Blocks.PUMPKIN, Blocks.MELON, Blocks.HAY_BLOCK}, {Blocks.BARREL, Blocks.DRIED_KELP_BLOCK, Blocks.BARREL}, {Blocks.HONEYCOMB_BLOCK, Blocks.HAY_BLOCK, Blocks.BARREL},
			{Blocks.BLUE_WOOL, Blocks.PINK_WOOL, Blocks.GREEN_WOOL}, {Blocks.POTTED_POPPY, Blocks.POTTED_BLUE_ORCHID, Blocks.POTTED_ALLIUM}, {Blocks.DECORATED_POT, Blocks.TERRACOTTA, Blocks.FLOWER_POT}};
	private static final Block[] TRADES = {Blocks.COMPOSTER, Blocks.BARREL, Blocks.SMOKER, Blocks.LOOM, Blocks.COMPOSTER, Blocks.STONECUTTER};

	/** A field of market stalls under striped cloth, open to the street on every side. */
	static Model stalls(Lot l) {
		Rooms k = open(l, 1, 10);
		k.mix(0, 0, 0, l.w() - 1, l.d() - 1, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.ANDESITE, Blocks.POLISHED_ANDESITE);
		int across = (l.w() - 1) / 7;
		int left = (l.w() - across * 7 + 2) / 2;
		int n = 0;
		for (int z = 2; z + 3 < l.d() - 1; z += 7) {
			for (int i = 0; i < across; i++) {
				stall(k, left + i * 7, z, n++);
			}
		}
		for (int x : new int[] {0, l.w() - 1}) {
			for (int z = 0; z < l.d(); z += 7) {
				k.lampPost(x, 1, z);
			}
		}
		return k.build();
	}

	/** Five wide and four deep: a counter towards the street, the trader and their workplace behind it. */
	private static void stall(Rooms k, int x, int z, int n) {
		Block[] cloth = k.rng.pick(AWNINGS);
		int kind = k.rng.below(WARES.length);
		for (int a : new int[] {x, x + 4}) {
			for (int b : new int[] {z, z + 3}) {
				k.fill(a, 1, b, a, b == z ? 3 : 2, b, Blocks.SPRUCE_FENCE);
			}
		}
		for (int i = 0; i < 5; i++) { // the cloth slopes down to the front
			Block c = cloth[i % 2];
			k.fill(x + i, 4, z, x + i, 4, z + 1, c);
			k.fill(x + i, 3, z + 2, x + i, 3, z + 3, c);
		}
		for (int i = 1; i < 4; i++) {
			k.set(x + i, 1, z + 3, Kit.slab(Blocks.SPRUCE_SLAB, true));
			Block w = WARES[kind][i - 1];
			k.set(x + i, i == 2 ? 2 : 1, z + 3, w);
		}
		k.set(x + 2, 3, z + 1, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
		k.set(x + 1, 1, z, Draft.turnedTo(TRADES[kind].defaultBlockState(), S));
		k.set(x, 1, z + 1, WARES[kind][0]);
		if (n % 3 == 0) {
			k.villager(x + 2, 1, z + 1);
		}
	}

	static Model playground(Lot l) {
		Rooms k = open(l, 1, 14);
		k.mix(0, 0, 0, l.w() - 1, l.d() - 1, Blocks.GRASS_BLOCK);
		k.border(0, 0, l.w() - 1, l.d() - 1, Blocks.OAK_FENCE.defaultBlockState(), l.w() / 2 - 1, l.w() / 2 + 1);
		int mx = l.w() / 2;
		k.fill(mx - 4, 0, l.d() - 10, mx + 4, 0, l.d() - 3, Blocks.SAND);
		int z = l.d() - 9;
		// a tower with a slide
		k.fill(mx - 3, 3, z, mx - 1, 3, z + 2, Blocks.OAK_PLANKS);
		for (int[] c : new int[][] {{-3, 0}, {-1, 0}, {-3, 2}, {-1, 2}}) {
			k.fill(mx + c[0], 1, z + c[1], mx + c[0], 2, z + c[1], Blocks.OAK_FENCE);
			k.fill(mx + c[0], 4, z + c[1], mx + c[0], 5, z + c[1], Blocks.OAK_FENCE);
		}
		k.fill(mx - 3, 6, z, mx - 1, 6, z + 2, Blocks.RED_WOOL);
		k.set(mx - 2, 7, z + 1, Blocks.RED_WOOL);
		k.ladder(mx - 4, 1, 3, z + 1, W);
		for (int i = 0; i < 3; i++) {
			k.set(mx + i, 3 - i, z + 1, Kit.stair(Blocks.QUARTZ_STAIRS, W, false));
		}
		// swings
		int sz = l.d() - 4;
		k.fill(mx - 3, 1, sz, mx - 3, 4, sz, Blocks.SPRUCE_LOG);
		k.fill(mx + 3, 1, sz, mx + 3, 4, sz, Blocks.SPRUCE_LOG);
		k.fill(mx - 3, 5, sz, mx + 3, 5, sz, Kit.axis(Blocks.SPRUCE_LOG, Direction.Axis.X));
		for (int x : new int[] {mx - 1, mx + 1}) {
			k.fill(x, 2, sz, x, 4, sz, Blocks.CHAIN);
			k.set(x, 1, sz, Kit.slab(Blocks.SPRUCE_SLAB, true));
		}
		k.lampPost(1, 1, 1);
		k.lampPost(l.w() - 2, 1, l.d() - 2);
		bench(k, 2, l.d() - 5, E);
		if (l.d() > 18) {
			for (int zz = 4; zz < l.d() - 13; zz += 7) {
				k.tree(4, zz);
				k.tree(l.w() - 5, zz + 1);
			}
			k.lampPost(mx, 1, 2);
		}
		k.lawn(0, 0, l.w() - 1, l.d() - 1);
		return k.build();
	}

	static Model garden(Lot l) {
		Rooms k = open(l, 1, 14);
		k.lawn(0, 0, l.w() - 1, -1);
		if (l.w() > 4 && l.d() > 4) {
			for (int z = 3; z < l.d() - 2; z += 7) {
				k.tree(k.rng.range(2, l.w() - 3), z);
			}
			for (int n = 0; n < l.w() * l.d() / 18; n++) {
				k.put(k.rng.below(l.w()), 1, k.rng.below(l.d()), k.rng.pick(Kit.leaves(Blocks.AZALEA_LEAVES), Kit.leaves(Blocks.FLOWERING_AZALEA_LEAVES), Blocks.FERN.defaultBlockState(), Blocks.PINK_TULIP.defaultBlockState()));
			}
			if (l.d() > 9) {
				k.lampPost(l.w() / 2, 1, l.d() - 1);
			}
		}
		k.lawn(0, 0, l.w() - 1, l.d() - 1);
		return k.build();
	}

	/** Left-over ground between buildings: paving, bins, a bicycle rack, sometimes a tree. */
	static Model yard(Lot l) {
		Rooms k = open(l, 1, 12);
		k.mix(0, 0, 0, l.w() - 1, l.d() - 1, Blocks.STONE_BRICKS, Blocks.ANDESITE, Blocks.STONE);
		if (l.w() > 2 && l.d() > 4) {
			k.put(0, 1, 2, Blocks.COMPOSTER);
			k.put(0, 1, 3, Blocks.BARREL);
			k.lampPost(l.w() - 1, 1, l.d() / 2);
			if (l.w() > 4 && l.d() > 8) {
				k.set(l.w() / 2, 0, l.d() - 5, Blocks.GRASS_BLOCK);
				k.tree(l.w() / 2, l.d() - 5);
			}
			for (int z = 6; z < l.d() - 6; z += 9) {
				k.put(0, 1, z, k.rng.pick(Blocks.SPRUCE_PLANKS, Blocks.HAY_BLOCK, Blocks.STRIPPED_OAK_WOOD));
				k.lampPost(l.w() - 1, 1, z);
			}
		}
		return k.build();
	}

	// ---------------------------------------------------------------- parks

	private static void path(Rooms k, double x, double z, int r) {
		for (int a = -r; a <= r; a++) {
			for (int b = -r; b <= r; b++) {
				int px = (int) Math.round(x) + a;
				int pz = (int) Math.round(z) + b;
				if (px >= 0 && pz >= 0 && px < k.w && pz < k.d && a * a + b * b <= r * r + 1 && (k.get(px, 0, pz) == null || k.get(px, 0, pz).is(Blocks.GRASS_BLOCK))) {
					k.set(px, 0, pz, k.rng.pick(Blocks.DIRT_PATH, Blocks.DIRT_PATH, Blocks.GRAVEL, Blocks.DIRT_PATH));
					k.keep(px, 1, pz);
					k.keep(px, 2, pz);
				}
			}
		}
	}

	/** Paths from the middle of each side to an oval round the middle. */
	private static void paths(Rooms k, double rx, double rz) {
		int mx = k.w / 2;
		int mz = k.d / 2;
		for (int i = 0; i < 400; i++) {
			double t = i * Math.PI / 200;
			path(k, mx + Math.cos(t) * rx, mz + Math.sin(t) * rz, 1);
		}
		for (int z = 0; z < k.d; z++) {
			if (Math.abs(z - mz) >= rz - 1) {
				path(k, mx + Math.sin(z * 0.2) * 1.5, z, 1);
			}
		}
		for (int x = 0; x < k.w; x++) {
			if (Math.abs(x - mx) >= rx - 1) {
				path(k, x, mz + Math.sin(x * 0.2) * 1.5, 1);
			}
		}
	}

	private static void furnishPark(Rooms k, double rx, double rz, int every) {
		int mx = k.w / 2;
		int mz = k.d / 2;
		for (int i = 0; i < 16; i++) {
			double t = i * Math.PI / 8 + 0.2;
			int x = (int) Math.round(mx + Math.cos(t) * (rx + 3));
			int z = (int) Math.round(mz + Math.sin(t) * (rz + 3));
			if (i % 2 == 0) {
				if (k.canPut(x, 1, z)) {
					k.lampPost(x, 1, z);
				}
			} else {
				bench(k, x, z, Math.abs(Math.cos(t)) > 0.7 ? Math.cos(t) > 0 ? W : E : Math.sin(t) > 0 ? N : S);
			}
		}
		for (int z = 3; z < k.d - 3; z += every) {
			for (int x = 3; x < k.w - 3; x += every) {
				int px = x + k.rng.below(3) - 1;
				int pz = z + k.rng.below(3) - 1;
				double q = Math.hypot((px - mx) / (rx + 5), (pz - mz) / (rz + 5));
				if (q > 1 && k.canPut(px, 1, pz) && k.canPut(px + 1, 1, pz) && k.canPut(px - 1, 1, pz) && k.get(px, 0, pz) == null) {
					if (k.rng.chance(0.75)) {
						k.tree(px, pz);
					} else if (k.rng.chance(0.5)) {
						k.lampPost(px, 1, pz);
					}
				}
			}
		}
		for (int n = 0; n < k.w * k.d / 90; n++) {
			k.put(k.rng.below(k.w), 1, k.rng.below(k.d), Kit.leaves(k.rng.pick(Blocks.AZALEA_LEAVES, Blocks.FLOWERING_AZALEA_LEAVES)));
		}
		k.lawn(0, 0, k.w - 1, k.d - 1);
	}

	static Model parkPond(Lot l) {
		Rooms k = open(l, 5, 16);
		int mx = l.w() / 2;
		int mz = l.d() / 2;
		double rx = l.w() * 0.27;
		double rz = l.d() * 0.27;
		for (int z = 0; z < l.d(); z++) {
			for (int x = 0; x < l.w(); x++) {
				double a = Math.atan2(z - mz, x - mx);
				double q = Math.hypot((x - mx) / rx, (z - mz) / rz) + Math.sin(a * 3) * 0.08;
				if (q < 1) {
					int deep = q < 0.55 ? 3 : q < 0.8 ? 2 : 1;
					k.fill(x, -deep, z, x, 0, z, Blocks.WATER);
					k.fill(x, -4, z, x, -deep - 1, z, Blocks.CLAY);
					if (k.rng.chance(0.03)) {
						k.set(x, 1, z, Blocks.LILY_PAD);
					}
				} else if (q < 1.12) {
					k.set(x, 0, z, Blocks.SAND);
				}
			}
		}
		// an island with a cherry tree, and a jetty
		for (int a = -2; a <= 2; a++) {
			for (int b = -2; b <= 2; b++) {
				if (a * a + b * b < 7) {
					k.fill(mx + a, -4, mz + b, mx + a, -1, mz + b, Blocks.DIRT);
					k.set(mx + a, 0, mz + b, Blocks.GRASS_BLOCK);
				}
			}
		}
		k.tree(mx, 1, mz, 7, 3, Blocks.CHERRY_LOG, Blocks.CHERRY_LEAVES);
		paths(k, rx + 4, rz + 4);
		int jz = (int) (mz + rz);
		k.fill(mx - 1, 1, jz - 4, mx, 1, jz + 2, Kit.slab(Blocks.SPRUCE_SLAB, false));
		k.set(mx - 2, 1, jz - 4, Blocks.SPRUCE_FENCE);
		k.set(mx - 2, 2, jz - 4, Blocks.LANTERN);
		k.mark(Model.Mark.BOAT, mx + 3, 1, jz - 5);
		furnishPark(k, rx + 4, rz + 4, 8);
		return k.build();
	}

	static Model parkGardens(Lot l) {
		Rooms k = open(l, 2, 16);
		int mx = l.w() / 2;
		int mz = l.d() / 2;
		fountain(k, mx, mz, 5, Blocks.SMOOTH_QUARTZ, Blocks.SMOOTH_QUARTZ_STAIRS);
		paths(k, 9, 9);
		// beds in bands of one colour, edged with hedges
		Block[] colours = {Blocks.RED_TULIP, Blocks.ORANGE_TULIP, Blocks.DANDELION, Blocks.ALLIUM, Blocks.BLUE_ORCHID, Blocks.PINK_TULIP, Blocks.WHITE_TULIP, Blocks.CORNFLOWER};
		int n = 0;
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				for (int r = 0; r < 3; r++) {
					int x1 = mx + sx * 13;
					int x2 = mx + sx * Math.min(l.w() / 2 - 4, 26);
					int z1 = mz + sz * (5 + r * 6);
					if (Math.abs(z1 - mz) + 4 > l.d() / 2 - 3) {
						break;
					}
					Block f = colours[n++ % colours.length];
					for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
						for (int z = Math.min(z1, z1 + sz * 3); z <= Math.max(z1, z1 + sz * 3); z++) {
							boolean edge = x == x1 || x == x2 || z == z1 || z == z1 + sz * 3;
							k.put(x, 1, z, edge ? Kit.leaves(Blocks.OAK_LEAVES) : f.defaultBlockState());
						}
					}
				}
			}
		}
		// a glass house at the back
		int gz = 3;
		if (l.d() > 48 && l.w() > 34) {
			Box g = new Box(mx + 6, gz, mx + 18, gz + 8);
			k.storey(g, 0, 4, (side, t, len, row, h) -> (row == 0 ? Blocks.STONE_BRICKS : Math.min(t, len - 1 - t) % 4 == 0 ? Blocks.WHITE_CONCRETE : Blocks.GLASS).defaultBlockState(), Blocks.GRASS_BLOCK);
			k.fill(g.x1(), 4, g.z1(), g.x2(), 4, g.z2(), Blocks.GLASS);
			k.fill(g.x1() + 2, 5, g.z1() + 2, g.x2() - 2, 5, g.z2() - 2, Blocks.GLASS);
			k.fill(g.x1() + 2, 4, g.z1() + 2, g.x2() - 2, 4, g.z2() - 2, Kit.AIR);
			k.doorway(g.mx(), 1, g.z2(), S, k.st.door, false);
			for (int x = g.x1() + 2; x < g.x2(); x += 2) {
				k.put(x, 1, g.z1() + 2, k.rng.pick(Blocks.POTTED_BAMBOO, Blocks.FLOWERING_AZALEA, Blocks.POTTED_CACTUS, Blocks.FERN));
				k.put(x, 1, g.z1() + 5, k.rng.pick(Blocks.POTTED_BAMBOO, Blocks.FLOWERING_AZALEA, Blocks.BLUE_ORCHID, Blocks.FERN));
			}
			k.put(g.x1() + 1, 1, g.z1() + 1, Blocks.COMPOSTER);
			k.set(g.mx(), 4, g.mz(), Kit.hanging(Blocks.LANTERN));
			k.villager(g.mx(), 1, g.z2() - 1);
		}
		furnishPark(k, 9, 9, 9);
		return k.build();
	}

	static Model parkSports(Lot l) {
		Rooms k = open(l, 1, 18);
		int mx = l.w() / 2;
		int fz1 = 6;
		int fz2 = Math.min(l.d() - 8, 6 + 34);
		int hw = Math.min(11, l.w() / 2 - 8);
		for (int z = fz1; z <= fz2; z++) {
			for (int x = mx - hw; x <= mx + hw; x++) {
				int mid = (fz1 + fz2) / 2;
				double q = Math.hypot(x - mx, z - mid);
				boolean line = x == mx - hw || x == mx + hw || z == fz1 || z == fz2 || z == mid || Math.abs(q - 4) < 0.5;
				k.set(x, 0, z, line ? Blocks.WHITE_CONCRETE : (z / 4 & 1) == 0 ? Blocks.GREEN_CONCRETE : Blocks.LIME_TERRACOTTA);
				k.keep(x, 1, z);
			}
		}
		for (int s = 0; s < 2; s++) { // goals
			int z = s == 0 ? fz1 : fz2;
			int back = s == 0 ? z - 1 : z + 1;
			k.fill(mx - 2, 1, z, mx - 2, 3, z, Blocks.WHITE_CONCRETE);
			k.fill(mx + 2, 1, z, mx + 2, 3, z, Blocks.WHITE_CONCRETE);
			k.fill(mx - 2, 3, z, mx + 2, 3, z, Blocks.WHITE_CONCRETE);
			k.fill(mx - 2, 1, back, mx + 2, 2, back, Blocks.WHITE_STAINED_GLASS_PANE);
		}
		// stands on both sides
		for (int z = fz1 + 4; z <= fz2 - 4; z++) {
			for (int r = 0; r < 3; r++) {
				int a = mx - hw - 2 - r;
				int b = mx + hw + 2 + r;
				k.fill(a, 1, z, a, r, z, Blocks.SMOOTH_STONE);
				k.fill(b, 1, z, b, r, z, Blocks.SMOOTH_STONE);
				k.set(a, r + 1, z, Kit.stair(Blocks.WARPED_STAIRS, W, false));
				k.set(b, r + 1, z, Kit.stair(Blocks.CRIMSON_STAIRS, E, false));
			}
		}
		for (int[] c : new int[][] {{mx - hw - 6, fz1}, {mx + hw + 6, fz1}, {mx - hw - 6, fz2}, {mx + hw + 6, fz2}}) {
			if (c[0] > 0 && c[0] < l.w() - 1) { // floodlights
				k.fill(c[0], 1, c[1], c[0], 11, c[1], Blocks.IRON_BLOCK);
				k.fill(c[0] - 1, 12, c[1], c[0] + 1, 13, c[1], Blocks.SEA_LANTERN);
			}
		}
		for (int z = 0; z < l.d(); z++) {
			if (z > fz2 + 2) {
				path(k, mx, z, 1);
			}
		}
		if (l.d() - fz2 > 18) { // a basketball court behind it
			int cz = fz2 + 5;
			k.fill(mx + 4, 0, cz, mx + 14, 0, cz + 8, Blocks.ORANGE_TERRACOTTA);
			k.walls(mx + 4, 0, cz, mx + 14, 0, cz + 8, Blocks.WHITE_CONCRETE);
			for (int x : new int[] {mx + 4, mx + 14}) {
				k.fill(x, 1, cz + 4, x, 3, cz + 4, Blocks.IRON_BARS);
				k.fill(x, 4, cz + 3, x, 5, cz + 5, Blocks.WHITE_CONCRETE);
			}
			k.keep(mx + 3, 1, cz - 1, mx + 15, cz + 9);
		}
		furnishPark(k, hw + 6, (fz2 - fz1) / 2.0 + 2, 8);
		return k.build();
	}

	static Model parkStage(Lot l) {
		Rooms k = open(l, 1, 18);
		int mx = l.w() / 2;
		int mz = l.d() / 2;
		// the bandstand
		for (int a = -4; a <= 4; a++) {
			for (int b = -4; b <= 4; b++) {
				double q = Math.sqrt(a * a + b * b);
				if (q <= 4.3) {
					k.set(mx + a, 1, mz + b, q > 3.4 ? Blocks.SMOOTH_QUARTZ : Blocks.SPRUCE_PLANKS);
					k.set(mx + a, 6, mz + b, Kit.slab(Blocks.OXIDIZED_CUT_COPPER_SLAB, false));
					if (q <= 3.2) {
						k.set(mx + a, 6, mz + b, Blocks.OXIDIZED_CUT_COPPER);
						k.set(mx + a, 7, mz + b, Kit.slab(Blocks.OXIDIZED_CUT_COPPER_SLAB, false));
					}
					if (q <= 1.5) {
						k.set(mx + a, 7, mz + b, Blocks.OXIDIZED_CUT_COPPER);
						k.set(mx + a, 8, mz + b, Kit.slab(Blocks.OXIDIZED_CUT_COPPER_SLAB, false));
					}
				}
			}
		}
		for (int[] c : new int[][] {{-4, 0}, {4, 0}, {-3, -3}, {3, -3}, {-3, 3}, {3, 3}, {0, -4}}) {
			k.fill(mx + c[0], 2, mz + c[1], mx + c[0], 5, mz + c[1], Blocks.QUARTZ_PILLAR);
		}
		k.set(mx, 5, mz, Kit.hanging(Blocks.LANTERN));
		k.set(mx - 2, 2, mz - 1, Blocks.NOTE_BLOCK);
		k.set(mx + 2, 2, mz - 1, Blocks.JUKEBOX);
		k.fill(mx - 1, 1, mz + 5, mx + 1, 1, mz + 5, Kit.stair(Blocks.QUARTZ_STAIRS, N, false));
		paths(k, 9, 9);
		for (int r = 12; r <= 18; r += 3) { // seats in arcs in front of it
			for (int i = -8; i <= 8; i++) {
				double t = Math.PI / 2 + i * 0.07;
				int x = (int) Math.round(mx + Math.cos(t) * r);
				int z = (int) Math.round(mz + Math.sin(t) * r);
				if (z < l.d() - 2) {
					k.put(x, 1, z, Kit.stair(Blocks.SPRUCE_STAIRS, S, false));
				}
			}
		}
		furnishPark(k, 16, 16, 8);
		return k.build();
	}

	static Model parkWoods(Lot l) {
		Rooms k = open(l, 1, 18);
		if (l.w() > 24 && l.d() > 24) {
			paths(k, l.w() * 0.25, l.d() * 0.25);
		} else {
			for (int z = 0; z < l.d(); z++) {
				path(k, l.w() / 2.0 + Math.sin(z * 0.25) * 2, z, 1);
			}
		}
		for (int z = 3; z < l.d() - 2; z += 6) {
			for (int x = 3; x < l.w() - 2; x += 6) {
				int px = x + k.rng.below(3) - 1;
				int pz = z + k.rng.below(3) - 1;
				if (k.canPut(px, 1, pz) && k.canPut(px, 2, pz)) {
					if (k.rng.chance(0.8)) {
						k.tree(px, pz);
					} else {
						k.lampPost(px, 1, pz);
					}
				}
			}
		}
		if (l.w() > 16) {
			k.table(l.w() / 2 + 5, 1, l.d() - 6, 2, true);
			bench(k, l.w() / 2 - 5, l.d() - 4, S);
		}
		k.lawn(0, 0, l.w() - 1, l.d() - 1);
		return k.build();
	}

	// ---------------------------------------------------------------- farms

	static Model crops(Lot l) {
		Rooms k = open(l, 2, 5);
		Block crop = k.rng.pick(Blocks.WHEAT, Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS);
		int gate = l.w() / 2;
		k.border(0, 0, l.w() - 1, l.d() - 1, Blocks.OAK_FENCE.defaultBlockState(), gate, gate);
		k.fill(0, 0, 0, l.w() - 1, 0, l.d() - 1, Blocks.GRASS_BLOCK);
		for (int z = 1; z < l.d() - 1; z++) {
			for (int x = 1; x < l.w() - 1; x++) {
				int m = (x + 3) % 9;
				if (m == 4 && z > 1 && z < l.d() - 2) {
					k.set(x, 0, z, Blocks.WATER);
					k.set(x, -1, z, Blocks.DIRT);
				} else if (x == gate) {
					k.set(x, 0, z, Blocks.DIRT_PATH);
				} else {
					k.set(x, 0, z, Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7));
					BlockState s = crop.defaultBlockState();
					var age = crop == Blocks.BEETROOTS ? BlockStateProperties.AGE_3 : BlockStateProperties.AGE_7;
					k.set(x, 1, z, s.setValue(age, k.rng.range(age == BlockStateProperties.AGE_3 ? 2 : 5, age == BlockStateProperties.AGE_3 ? 3 : 7)));
				}
			}
		}
		k.set(0, 2, 0, Blocks.LANTERN);
		k.set(l.w() - 1, 2, l.d() - 1, Blocks.LANTERN);
		k.set(l.w() - 1, 2, 0, Blocks.LANTERN);
		k.set(0, 2, l.d() - 1, Blocks.LANTERN);
		int sx = Math.max(2, l.w() / 3);
		int sz = l.d() / 2;
		k.set(sx, 0, sz, Blocks.DIRT);
		k.set(sx, 1, sz, Blocks.OAK_FENCE);
		k.set(sx, 2, sz, Blocks.HAY_BLOCK);
		k.set(sx, 3, sz, Kit.facing(Blocks.CARVED_PUMPKIN, S));
		k.set(sx - 1, 2, sz, Blocks.OAK_FENCE);
		k.set(sx + 1, 2, sz, Blocks.OAK_FENCE);
		k.set(gate, 0, 0, Blocks.DIRT);
		k.set(gate, 1, 1, Blocks.COMPOSTER);
		k.set(gate, 0, 1, Blocks.DIRT);
		return k.build();
	}

	static Model orchard(Lot l) {
		Rooms k = open(l, 1, 12);
		k.border(0, 0, l.w() - 1, l.d() - 1, Blocks.SPRUCE_FENCE.defaultBlockState(), l.w() / 2 - 1, l.w() / 2 + 1);
		Block leaf = k.rng.pick(Blocks.OAK_LEAVES, Blocks.CHERRY_LEAVES, Blocks.FLOWERING_AZALEA_LEAVES);
		for (int z = 4; z < l.d() - 2; z += 6) {
			for (int x = 4; x < l.w() - 2; x += 6) {
				k.tree(x, 1, z, 5, 2, leaf == Blocks.CHERRY_LEAVES ? Blocks.CHERRY_LOG : Blocks.OAK_LOG, leaf);
			}
		}
		k.set(0, 2, 0, Blocks.LANTERN);
		k.set(l.w() - 1, 2, l.d() - 1, Blocks.LANTERN);
		k.put(1, 1, l.d() - 2, Blocks.BARREL);
		k.put(7, 1, 7, Blocks.BEE_NEST);
		k.lampPost(l.w() / 2 + 3, 1, l.d() / 2);
		k.lawn(0, 0, l.w() - 1, l.d() - 1);
		return k.build();
	}

	static Model pasture(Lot l) {
		Rooms k = open(l, 2, 8);
		k.border(0, 0, l.w() - 1, l.d() - 1, Blocks.OAK_FENCE.defaultBlockState(), l.w() / 2, l.w() / 2);
		k.set(l.w() / 2, 1, l.d() - 1, Kit.facing(Blocks.OAK_FENCE_GATE, S));
		k.fill(3, 0, 3, 5, 0, 4, Blocks.WATER);
		k.fill(3, -1, 3, 5, -1, 4, Blocks.DIRT);
		int x = l.w() - 7;
		k.fill(x, 4, 1, x + 5, 4, 4, Kit.slab(Blocks.SPRUCE_SLAB, false));
		for (int[] c : new int[][] {{0, 1}, {5, 1}, {0, 4}, {5, 4}}) {
			k.fill(x + c[0], 1, c[1], x + c[0], 3, c[1], Blocks.SPRUCE_FENCE);
		}
		k.fill(x + 1, 1, 1, x + 4, 1, 1, Blocks.HAY_BLOCK);
		k.set(x + 2, 3, 2, Kit.hanging(Blocks.LANTERN));
		k.set(0, 2, l.d() - 1, Blocks.LANTERN);
		k.set(0, 2, 0, Blocks.LANTERN);
		k.lampPost(l.w() / 2 + 3, 1, l.d() - 3);
		k.lawn(0, 0, l.w() - 1, l.d() - 1);
		return k.build();
	}

	static Model barn(Lot l) {
		Rooms k = open(l, 1, 26);
		Box b = new Box(2, 1, l.w() - 3, Math.min(l.d() - 4, 18));
		Wall w = (side, t, len, row, h) -> {
			int m = Math.min(t, len - 1 - t);
			return (m == 0 || row == 0 ? Blocks.WHITE_CONCRETE : row == 4 && m % 5 == 2 ? Blocks.GLASS_PANE : Blocks.RED_TERRACOTTA).defaultBlockState();
		};
		k.storey(b, 0, 6, w, Blocks.COARSE_DIRT);
		k.gable(b, 6, false, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_SLAB, Blocks.RED_TERRACOTTA);
		int mx = b.mx();
		for (int x = mx - 1; x <= mx + 2; x++) {
			for (int y = 1; y <= 4; y++) {
				k.set(x, y, b.z2(), y == 4 || x == mx - 1 || x == mx + 2 ? Blocks.WHITE_CONCRETE : Blocks.AIR);
			}
			k.keep(x, 1, b.z1(), x, b.z2() + 2);
		}
		k.mark(Model.Mark.DOOR, mx, 1, b.z2());
		for (int z = b.z1() + 2; z < b.z2() - 2; z += 4) {
			k.fill(b.x1() + 1, 1, z, mx - 2, 1, z, Blocks.OAK_FENCE);
			k.fill(mx + 3, 1, z, b.x2() - 1, 1, z, Blocks.OAK_FENCE);
			k.fill(b.x1() + 1, 1, z + 1, b.x1() + 2, k.rng.range(1, 2), z + 2, Blocks.HAY_BLOCK);
		}
		k.lights(b.x1() + 1, b.z1() + 1, b.x2() - 1, b.z2() - 1, 5);
		k.put(b.x2() - 1, 1, b.z2() - 1, Blocks.COMPOSTER);
		k.villager(mx, 1, b.z2() - 2);
		k.fill(mx - 1, 0, b.z2() + 1, mx + 2, 0, l.d() - 1, Blocks.DIRT_PATH);
		k.lampPost(1, 1, l.d() - 2);
		k.lawn(0, 0, l.w() - 1, l.d() - 1);
		return k.build();
	}

	static Model windmill(Lot l) {
		Rooms k = open(l, 1, 34);
		int mx = l.w() / 2;
		int mz = Math.min(l.d() - 9, l.d() / 2);
		for (int y = 0; y <= 15; y++) {
			double r = 4.4 - y * 0.09;
			for (int a = -5; a <= 5; a++) {
				for (int b = -5; b <= 5; b++) {
					double q = Math.sqrt(a * a + b * b);
					if (q <= r) {
						boolean wall = q > r - 1.05;
						k.set(mx + a, y, mz + b, wall ? y < 3 ? Blocks.COBBLESTONE : y == 15 ? Blocks.SPRUCE_PLANKS : Blocks.WHITE_TERRACOTTA : y % 5 == 0 ? Blocks.SPRUCE_PLANKS : Blocks.AIR);
					}
				}
			}
		}
		k.hip(new Box(mx - 3, mz - 3, mx + 3, mz + 3), 16, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_SLAB);
		k.ladder(mx - 2, 1, 11, mz, E);
		k.fill(mx - 3, 1, mz, mx - 3, 11, mz, Blocks.WHITE_TERRACOTTA);
		for (int y : new int[] {4, 9, 14}) {
			k.set(mx, y, mz, Kit.hanging(Blocks.LANTERN));
			k.set(mx, y - 1, mz - 4, y == 14 ? Blocks.WHITE_TERRACOTTA : Blocks.GLASS_PANE);
		}
		k.doorway(mx, 1, mz + 4, S, k.st.door, false);
		k.set(mx, 1, mz + 3, Kit.AIR);
		k.set(mx, 2, mz + 3, Kit.AIR);
		k.mark(Model.Mark.DOOR, mx, 1, mz + 4);
		// sails
		int sz = mz + 5;
		k.set(mx, 13, mz + 4, Blocks.DARK_OAK_LOG);
		k.set(mx, 13, sz, Blocks.DARK_OAK_LOG);
		for (int i = 1; i <= 6; i++) {
			k.set(mx + i, 13, sz, Blocks.DARK_OAK_FENCE);
			k.set(mx - i, 13, sz, Blocks.DARK_OAK_FENCE);
			k.set(mx, 13 + i, sz, Blocks.DARK_OAK_FENCE);
			k.set(mx, 13 - i, sz, Blocks.DARK_OAK_FENCE);
			if (i > 1) {
				k.set(mx + i, 14, sz, Blocks.WHITE_WOOL);
				k.set(mx - i, 12, sz, Blocks.WHITE_WOOL);
				k.set(mx - 1, 13 + i, sz, Blocks.WHITE_WOOL);
				k.set(mx + 1, 13 - i, sz, Blocks.WHITE_WOOL);
			}
		}
		k.put(mx + 1, 1, mz - 1, Blocks.SMOKER);
		k.put(mx + 2, 1, mz, Blocks.HAY_BLOCK);
		k.villager(mx, 1, mz + 1);
		k.fill(mx, 0, mz + 5, mx, 0, l.d() - 1, Blocks.DIRT_PATH);
		k.lampPost(1, 1, l.d() - 2);
		k.lawn(0, 0, l.w() - 1, l.d() - 1);
		return k.build();
	}

	// ---------------------------------------------------------------- metro

	/** The glass pavilion over a metro entrance. The shaft below it belongs to {@link Underground}. */
	static Model metro(Lot l) {
		Rooms k = open(l, 1, 10);
		k.st.modern = true;
		k.mix(0, 0, 0, l.w() - 1, l.d() - 1, Blocks.POLISHED_ANDESITE, Blocks.SMOOTH_STONE);
		int mx = l.w() / 2;
		Box b = new Box(1, l.d() - 14, l.w() - 2, l.d() - 4);
		Wall w = (side, t, len, row, h) -> (Math.min(t, len - 1 - t) == 0 || row == 0 ? Blocks.BLUE_CONCRETE : Blocks.GLASS).defaultBlockState();
		k.storey(b, 0, 5, w, Blocks.POLISHED_ANDESITE);
		k.fill(b.x1(), 5, b.z1(), b.x2(), 5, b.z2(), Blocks.WHITE_CONCRETE);
		k.walls(b.x1(), 5, b.z1(), b.x2(), 5, b.z2(), Blocks.BLUE_CONCRETE);
		for (int x = mx - 1; x <= mx + 1; x++) {
			k.fill(x, 1, b.z2(), x, 3, b.z2(), Kit.AIR);
			k.keep(x, 1, b.z2() - 2, x, b.z2() + 2);
		}
		k.mark(Model.Mark.DOOR, mx, 1, b.z2());
		k.sign(mx + 3, 3, b.z2() + 1, S, "metro", true);
		k.sign(mx - 3, 3, b.z2() + 1, S, "metro", true);
		// a big M on the roof
		for (int y = 6; y <= 10; y++) {
			k.set(mx - 2, y, b.z2(), Blocks.YELLOW_CONCRETE);
			k.set(mx + 2, y, b.z2(), Blocks.YELLOW_CONCRETE);
		}
		k.set(mx - 1, 9, b.z2(), Blocks.YELLOW_CONCRETE);
		k.set(mx + 1, 9, b.z2(), Blocks.YELLOW_CONCRETE);
		k.set(mx, 8, b.z2(), Blocks.OCHRE_FROGLIGHT);
		k.lampPost(0, 1, l.d() - 1);
		k.lampPost(l.w() - 1, 1, l.d() - 1);
		bench(k, mx - 1, l.d() - 2, S);
		if (b.z1() > 5) {
			k.set(mx, 0, 2, Blocks.GRASS_BLOCK);
			k.tree(mx, 2);
		}
		return k.build();
	}

}
