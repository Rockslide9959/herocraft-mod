package com.projecthero.mod.city.big;

import com.projecthero.mod.city.big.Draft.Box;
import com.projecthero.mod.city.big.Draft.Wall;
import com.projecthero.mod.city.big.Rooms.Room;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Industry, docks, and everything about cars. */
final class Works {
	private static final Direction S = Direction.SOUTH, N = Direction.NORTH, E = Direction.EAST, W = Direction.WEST;
	private static final Block[] PAINT = {Blocks.RED_CONCRETE, Blocks.BLUE_CONCRETE, Blocks.ORANGE_CONCRETE, Blocks.GREEN_CONCRETE, Blocks.CYAN_CONCRETE, Blocks.PURPLE_CONCRETE, Blocks.WHITE_CONCRETE, Blocks.YELLOW_CONCRETE};

	private Works() {
	}

	private static void yard(Rooms k) {
		k.mix(0, 0, 0, k.w - 1, k.d - 1, Blocks.STONE, Blocks.ANDESITE, Blocks.GRAVEL, Blocks.COBBLESTONE);
	}

	/** A shipping container along x (6 long, 3 wide, 3 high), or along z. */
	static void container(Kit k, int x, int y, int z, boolean alongX) {
		Block c = k.rng.pick(PAINT);
		int lx = alongX ? 5 : 2;
		int lz = alongX ? 2 : 5;
		k.fill(x, y, z, x + lx, y + 2, z + lz, c);
		for (int i = 1; i < 5; i += 2) { // ribs
			k.fill(alongX ? x + i : x, y + 1, alongX ? z : z + i, alongX ? x + i : x, y + 1, alongX ? z : z + i, c == Blocks.WHITE_CONCRETE ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.WHITE_CONCRETE);
		}
		k.fill(alongX ? x + 5 : x, y, alongX ? z : z + 5, alongX ? x + 5 : x + 2, y + 2, alongX ? z + 2 : z + 5, Blocks.IRON_BLOCK);
	}

	/** A parked car, its nose towards {@code f}, on the ground at y 1 around (x, z). */
	static void car(Kit k, int x, int z, Direction f, Block paint) {
		int fx = f.getStepX();
		int fz = f.getStepZ();
		int sx = Math.abs(fz);
		int sz = Math.abs(fx);
		for (int s = -1; s <= 1; s += 1) {
			for (int a = -2; a <= 2; a++) {
				int px = x + fx * a + sx * s;
				int pz = z + fz * a + sz * s;
				if (Math.abs(s) == 1 && Math.abs(a) == 1 && false) {
					continue;
				}
				if (a == 2) {
					k.set(px, 1, pz, Kit.stair(stairs(paint), f.getOpposite(), false));
				} else {
					k.set(px, 1, pz, Math.abs(s) == 1 && a == -1 ? Blocks.BLACK_CONCRETE : paint);
				}
				if (a == 0 || a == -1) {
					k.set(px, 2, pz, s == 0 ? Blocks.GRAY_STAINED_GLASS : Blocks.GRAY_STAINED_GLASS);
				} else if (a == 1) {
					k.set(px, 2, pz, trapdoorFlat());
				}
			}
			k.set(x - fx * 0 + sx * s, 3, z - fz * 0 + sz * s, Kit.slab(Blocks.SMOOTH_STONE_SLAB, false));
			k.set(x - fx + sx * s, 3, z - fz + sz * s, Kit.slab(Blocks.SMOOTH_STONE_SLAB, false));
		}
	}

	private static net.minecraft.world.level.block.state.BlockState trapdoorFlat() {
		return Kit.AIR;
	}

	private static Block stairs(Block paint) {
		return paint == Blocks.RED_TERRACOTTA ? Blocks.CRIMSON_STAIRS : paint == Blocks.CUT_COPPER ? Blocks.CUT_COPPER_STAIRS : paint == Blocks.DARK_PRISMARINE ? Blocks.DARK_PRISMARINE_STAIRS
				: paint == Blocks.POLISHED_BLACKSTONE ? Blocks.POLISHED_BLACKSTONE_STAIRS : paint == Blocks.WARPED_PLANKS ? Blocks.WARPED_STAIRS : Blocks.SMOOTH_QUARTZ_STAIRS;
	}

	static Block paint(Rng r) {
		return r.pick(Blocks.SMOOTH_QUARTZ, Blocks.CUT_COPPER, Blocks.DARK_PRISMARINE, Blocks.POLISHED_BLACKSTONE, Blocks.WARPED_PLANKS, Blocks.SMOOTH_QUARTZ);
	}

	static Model warehouse(Lot l) {
		Rooms k = new Rooms(l, 6, 24);
		java.util.Arrays.fill(k.openSide, true);
		yard(k);
		Box b = new Box(1, 1, l.w() - 2, l.d() - 4);
		Block wall = k.rng.pick(Blocks.BRICKS, Blocks.LIGHT_GRAY_CONCRETE, Blocks.CYAN_TERRACOTTA, Blocks.RED_TERRACOTTA, Blocks.GRAY_CONCRETE);
		Block post = k.rng.pick(Blocks.STONE_BRICKS, Blocks.IRON_BLOCK, Blocks.POLISHED_DEEPSLATE);
		int h = 8;
		Wall w = (side, t, len, row, hh) -> {
			int m = Math.min(t, len - 1 - t);
			return (m % 5 == 0 ? post : row == 6 ? Blocks.GLASS_PANE : wall).defaultBlockState();
		};
		int cx = b.x1() + 1;
		Towers.cellar(k, b, cx);
		k.storey(b, 0, h, w, Blocks.SMOOTH_STONE);
		k.gable(b, h, false, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_SLAB, wall);
		// the ground stairs only go down here
		int mx = b.mx();
		int foot = b.z1() + 1 + Draft.run(5);
		k.fill(cx, 0, b.z1() + 1, cx, 0, foot - 1, Blocks.SMOOTH_STONE);
		k.set(cx, 1, foot - 1, Blocks.IRON_BARS);
		k.fill(cx + 2, 1, b.z1() + 1, cx + 2, 3, foot, Blocks.IRON_BARS);
		// a big gate and a small door
		for (int x = mx - 2; x <= mx + 2; x++) {
			for (int y = 1; y <= 5; y++) {
				k.set(x, y, b.z2(), y == 5 ? Blocks.YELLOW_CONCRETE : Blocks.AIR);
			}
			k.keep(x, 1, b.z2() - 8, x, b.z2() + 2);
		}
		k.fill(mx - 2, 4, b.z2(), mx + 2, 4, b.z2(), Blocks.IRON_BARS);
		k.mark(Model.Mark.DOOR, mx, 1, b.z2());
		k.doorway(b.x2() - 2, 1, b.z2(), S, k.st.door, false);
		// an office in the corner, shelves and crates
		Box o = new Box(b.x2() - 6, b.z1(), b.x2(), b.z1() + 6);
		k.walls(o.x1(), 1, o.z1() + 1, o.x2() - 1, 4, o.z2(), Blocks.WHITE_CONCRETE);
		k.fill(o.x1(), 4, o.z1() + 1, o.x2() - 1, 4, o.z2(), k.st.floor);
		k.fill(o.x1() + 1, 1, o.z1() + 1, o.x2() - 1, 3, o.z2() - 1, Kit.AIR);
		k.set(o.x1() + 2, 2, o.z2(), Blocks.GLASS_PANE);
		k.doorway(o.x1() + 4, 1, o.z2(), S, k.st.door, false);
		k.furnish(Room.OFFICE, o.x1() + 1, o.z1() + 1, o.x2() - 1, o.z2() - 1, 1, 3);
		k.villager(o.x1() + 4, 1, o.z2() - 1);
		int z0 = foot + 3;
		for (int x : new int[] {b.x1() + 2, b.x2() - 4}) {
			for (int z = Math.max(z0, b.z1() + 9); z + 2 <= b.z2() - 3; z += 4) {
				if (k.rng.chance(0.75)) {
					Block c = k.rng.pick(Blocks.SPRUCE_PLANKS, Blocks.OAK_PLANKS, Blocks.HAY_BLOCK, Blocks.STRIPPED_SPRUCE_WOOD, Blocks.IRON_BLOCK);
					k.fill(x, 1, z, x + 2, k.rng.range(1, 3), z + 2, c);
				} else {
					k.put(x, 1, z, Blocks.BARREL);
					k.put(x + 1, 1, z, Blocks.BARREL);
					k.put(x, 1, z + 1, Blocks.CHEST);
				}
			}
		}
		k.villager(mx, 1, b.z2() - 3);
		k.put(b.x2() - 1, 1, b.z2() - 1, Blocks.STONECUTTER);
		k.lights(b.x1() + 1, b.z1() + 1, b.x2() - 1, b.z2() - 1, h - 1);
		k.lights(b.x1() + 1, o.z2() + 1, b.x2() - 1, b.z2() - 1, h - 1);
		k.mark(Model.Mark.BASE_WAREHOUSE, b.x1() + 1, 1, foot + 1, b.w() - 2, h - 1, b.z2() - foot - 1);
		k.sign(mx + 4, 3, b.z2() + 1, S, "warehouse", false);
		k.lampPost(0, 1, l.d() - 1);
		return k.build();
	}

	/** Where the City's builders work: five Repair Benches along the back wall, a yard gate, everything a street is made of. */
	static Model depot(Lot l) {
		Rooms k = new Rooms(l, 1, 20);
		java.util.Arrays.fill(k.openSide, true);
		yard(k);
		Box b = new Box(1, 1, l.w() - 2, l.d() - 4);
		int h = 6;
		Wall w = (side, t, len, row, hh) -> {
			int m = Math.min(t, len - 1 - t);
			return (m % 5 == 0 ? Blocks.STONE_BRICKS : row == 5 ? Blocks.YELLOW_CONCRETE : row > 1 && row < 4 && m % 5 != 1 && m % 5 != 4 ? Blocks.GLASS_PANE : Blocks.BRICKS).defaultBlockState();
		};
		k.storey(b, 0, h, w, Blocks.SMOOTH_STONE);
		k.flat(b, h, Blocks.GRAY_CONCRETE, Blocks.STONE_BRICKS);
		int mx = b.mx();
		for (int x = mx - 2; x <= mx + 2; x++) {
			for (int y = 1; y <= 4; y++) {
				k.set(x, y, b.z2(), y == 4 ? Blocks.IRON_BARS : Blocks.AIR);
			}
			k.keep(x, 1, b.z1() + 2, x, b.z2() + 2);
		}
		k.mark(Model.Mark.DOOR, mx, 1, b.z2());
		k.keep(b.x1() + 1, 1, b.z1() + 2, b.x2() - 1, b.z1() + 4);
		for (int i = 0; i < 5; i++) {
			int x = mx - 6 + i * 3;
			k.set(x, 1, b.z1() + 1, Kit.hero("repair_bench", S));
			k.set(x + 1, 1, b.z1() + 1, i % 2 == 0 ? Blocks.CHEST.defaultBlockState() : Blocks.BARREL.defaultBlockState());
			k.villager(x, 1, b.z1() + 3);
		}
		Block[] stock = {Blocks.STONE_BRICKS, Blocks.GRAY_CONCRETE, Blocks.BRICKS, Blocks.SMOOTH_STONE, Blocks.OAK_PLANKS, Blocks.GLASS, Blocks.DIRT, Blocks.IRON_BLOCK};
		int n = k.rng.below(stock.length);
		for (int z = b.z1() + 6; z + 1 < b.z2() - 1; z += 3) {
			for (int x : new int[] {b.x1() + 1, b.x2() - 3}) {
				Block s = stock[n++ % stock.length];
				k.fill(x, 1, z, x + 2, 1, z + 1, s);
				k.fill(x + k.rng.below(2), 2, z, x + 1, 2, z + 1, s);
			}
		}
		k.lights(b.x1() + 1, b.z1() + 1, b.x2() - 1, b.z2() - 1, h - 1);
		k.sign(mx + 4, 3, b.z2() + 1, S, "depot", false);
		k.lampPost(0, 1, l.d() - 1);
		return k.build();
	}

	static Model factory(Lot l) {
		Rooms k = new Rooms(l, 1, 40);
		java.util.Arrays.fill(k.openSide, true);
		yard(k);
		Box b = new Box(1, 1, l.w() - 2, l.d() - 3);
		int h = 9;
		Block wall = k.rng.pick(Blocks.BRICKS, Blocks.MUD_BRICKS, Blocks.GRAY_TERRACOTTA);
		Wall w = (side, t, len, row, hh) -> {
			int m = Math.min(t, len - 1 - t);
			return (m % 4 == 0 ? Blocks.STONE_BRICKS : row > 2 && row < 7 && m % 4 != 0 ? Blocks.GLASS_PANE : wall).defaultBlockState();
		};
		k.storey(b, 0, h, w, Blocks.STONE);
		// saw-tooth roof with windows in the steep sides
		k.plate(b, h, wall);
		for (int x = b.x1(); x <= b.x2(); x++) {
			int s = (x - b.x1()) % 6;
			for (int z = b.z1(); z <= b.z2(); z++) {
				if (z > b.z1() && z < b.z2() && s < 5) {
					k.set(x, h, z, Kit.AIR);
				}
				if (s == 0) {
					k.fill(x, h + 1, z, x, h + 4, z, z == b.z1() || z == b.z2() ? wall : Blocks.GLASS);
					k.set(x, h, z, wall);
					k.set(x, h + 5, z, Kit.slab(Blocks.DEEPSLATE_TILE_SLAB, false));
				} else {
					int top = h + 5 - s;
					k.set(x, top, z, s % 2 == 0 ? Kit.stair(Blocks.DEEPSLATE_TILE_STAIRS, W, false) : Kit.stair(Blocks.DEEPSLATE_TILE_STAIRS, W, false));
					if (z == b.z1() || z == b.z2()) {
						k.fill(x, h, z, x, top - 1, z, wall);
					}
				}
			}
		}
		int mx = b.mx();
		k.entrance(mx, b.z2(), true, k.st.door);
		// machines in rows, with walkways between
		for (int z = b.z1() + 3; z + 3 <= b.z2() - 3; z += 6) {
			for (int x = b.x1() + 3; x + 3 <= b.x2() - 2; x += 7) {
				if (x <= mx + 1 && x + 3 >= mx) {
					continue;
				}
				switch (k.rng.below(4)) {
					case 0 -> { // a press
						k.fill(x, 1, z, x + 3, 1, z + 2, Blocks.IRON_BLOCK);
						k.fill(x, 2, z, x, 4, z + 2, Blocks.YELLOW_CONCRETE);
						k.fill(x + 3, 2, z, x + 3, 4, z + 2, Blocks.YELLOW_CONCRETE);
						k.fill(x, 5, z, x + 3, 5, z + 2, Blocks.IRON_BLOCK);
						k.fill(x + 1, 4, z + 1, x + 2, 4, z + 1, Kit.facing(Blocks.PISTON, Direction.DOWN));
					}
					case 1 -> { // a furnace line
						k.fill(x, 1, z, x + 3, 3, z, Blocks.BRICKS);
						for (int i = 0; i < 4; i++) {
							k.set(x + i, 1, z + 1, i == 1 ? Kit.facing(Blocks.BLAST_FURNACE, S) : Kit.facing(Blocks.FURNACE, S));
							k.set(x + i, 2, z + 1, Kit.slab(Blocks.BRICK_SLAB, false));
						}
					}
					case 2 -> { // a tank
						k.fill(x, 1, z, x + 2, 5, z + 2, Blocks.LIGHT_GRAY_CONCRETE);
						k.fill(x, 3, z, x + 2, 3, z + 2, Blocks.CUT_COPPER);
						k.set(x + 3, 2, z + 1, Kit.axis(Blocks.QUARTZ_PILLAR, Direction.Axis.X));
					}
					default -> { // a belt
						k.fill(x, 1, z + 1, x + 3, 1, z + 1, Blocks.BLACK_CONCRETE);
						k.fill(x, 2, z + 1, x + 3, 2, z + 1, Blocks.GRAY_CARPET);
						k.set(x + 1, 2, z + 1, Blocks.SPRUCE_PLANKS);
						k.set(x, 1, z, Blocks.SMITHING_TABLE);
					}
				}
			}
		}
		k.villager(mx, 1, b.z2() - 2);
		k.villager(mx, 1, b.z1() + 2);
		k.put(b.x2() - 1, 1, b.z2() - 1, Blocks.STONECUTTER);
		k.put(b.x1() + 1, 1, b.z2() - 1, Blocks.SMITHING_TABLE);
		k.lights(b.x1() + 1, b.z1() + 1, b.x2() - 1, b.z2() - 1, 6);
		k.lights(b.x1() + 1, b.z1() + 1, b.x2() - 1, b.z2() - 1, 3);
		// chimneys
		int n = l.floors() + 1;
		for (int i = 0; i < n; i++) {
			int x = b.x2() - 3 - i * 5;
			k.fill(x, h, b.z1(), x + 2, h + 14 - i * 3, b.z1() + 2, Blocks.BRICKS);
			k.fill(x, h + 12 - i * 3, b.z1(), x + 2, h + 12 - i * 3, b.z1() + 2, Blocks.WHITE_CONCRETE);
			k.set(x + 1, h + 14 - i * 3, b.z1() + 1, Blocks.CAMPFIRE);
			k.set(x + 1, h + 13 - i * 3, b.z1() + 1, Blocks.HAY_BLOCK);
		}
		k.mark(Model.Mark.BASE_WAREHOUSE, b.x1() + 1, 1, b.z1() + 1, b.w() - 2, h - 1, b.d() - 2);
		k.sign(mx + 3, 3, b.z2() + 1, S, "factory", false);
		return k.build();
	}

	static Model containerYard(Lot l) {
		Rooms k = new Rooms(l, 1, 26);
		k.mix(0, 0, 0, l.w() - 1, l.d() - 1, Blocks.GRAY_CONCRETE, Blocks.GRAY_CONCRETE, Blocks.STONE, Blocks.ANDESITE);
		int mx = l.w() / 2;
		k.keep(mx - 1, 1, 0, mx + 1, l.d() - 1);
		for (int z = 1; z + 5 < l.d() - 1; z += 7) {
			for (int x = 1; x + 2 < l.w(); x += 4) {
				if (x + 2 >= mx - 1 && x <= mx + 1) {
					continue;
				}
				int n = k.rng.below(4);
				for (int i = 0; i < n; i++) {
					container(k, x, 1 + i * 3, z, false);
				}
			}
		}
		if (l.w() >= 20 && l.d() >= 16) { // a gantry crane over the yard
			int z = l.d() / 2;
			int top = 16;
			for (int x : new int[] {0, l.w() - 1}) {
				k.fill(x, 1, z - 2, x, top, z - 2, Blocks.YELLOW_CONCRETE);
				k.fill(x, 1, z + 2, x, top, z + 2, Blocks.YELLOW_CONCRETE);
				k.fill(x, top, z - 2, x, top, z + 2, Blocks.YELLOW_CONCRETE);
				k.fill(x, 6, z - 2, x, 6, z + 2, Blocks.YELLOW_CONCRETE);
			}
			k.fill(0, top + 1, z, l.w() - 1, top + 1, z, Blocks.YELLOW_CONCRETE);
			k.fill(0, top + 1, z - 1, l.w() - 1, top + 1, z - 1, Blocks.YELLOW_CONCRETE);
			int hx = k.rng.range(3, l.w() - 6);
			k.fill(hx, top - 1, z - 1, hx + 2, top, z, Blocks.BLACK_CONCRETE);
			k.fill(hx + 1, top - 5, z, hx + 1, top - 2, z, Blocks.CHAIN);
			container(k, Math.max(1, hx - 1), top - 8, z - 1, true);
		}
		k.lampPost(mx + 2, 1, l.d() - 1);
		k.lampPost(mx - 2, 1, 0);
		k.put(0, 1, l.d() - 1, Blocks.BARREL);
		return k.build();
	}

	static Model powerPlant(Lot l) {
		Rooms k = new Rooms(l, 1, 44);
		java.util.Arrays.fill(k.openSide, true);
		yard(k);
		int half = l.w() / 2;
		// two cooling towers
		int r0 = Math.min(6, Math.min(half / 2 - 1, (l.d() - 16) / 2 + 2));
		for (int t = 0; t < 2; t++) {
			int mx = half / 2 + t * half;
			int mz = r0 + 1;
			for (int y = 1; y <= 22; y++) {
				double r = r0 - 1.8 * Math.sin(Math.min(1, y / 18.0) * Math.PI / 2) + (y > 18 ? (y - 18) * 0.25 : 0);
				for (int a = -r0 - 1; a <= r0 + 1; a++) {
					for (int b = -r0 - 1; b <= r0 + 1; b++) {
						double q = Math.sqrt(a * a + b * b);
						if (q <= r + 0.4 && q > r - 0.75) {
							k.set(mx + a, y, mz + b, y > 20 ? Blocks.RED_CONCRETE : y == 1 && (a + b & 1) == 0 ? Blocks.AIR : Blocks.WHITE_CONCRETE);
						}
					}
				}
			}
			k.fill(mx - 1, 1, mz - 1, mx + 1, 1, mz + 1, Blocks.HAY_BLOCK);
			k.set(mx, 2, mz, Blocks.CAMPFIRE);
			k.set(mx - 1, 2, mz, Blocks.CAMPFIRE);
			k.set(mx, 2, mz + 1, Blocks.CAMPFIRE);
		}
		// the turbine hall
		Box b = new Box(1, 2 * r0 + 4, l.w() - 2, l.d() - 3);
		Wall w = (side, t, len, row, hh) -> {
			int m = Math.min(t, len - 1 - t);
			return (m % 5 == 0 ? Blocks.POLISHED_DEEPSLATE : row == 5 || row == 6 ? Blocks.ORANGE_STAINED_GLASS : row == 8 ? Blocks.YELLOW_CONCRETE : Blocks.GRAY_CONCRETE).defaultBlockState();
		};
		k.storey(b, 0, 9, w, Blocks.POLISHED_DEEPSLATE);
		k.flat(b, 9, Blocks.SMOOTH_STONE, Blocks.POLISHED_DEEPSLATE);
		int mx = b.mx();
		k.entrance(mx, b.z2(), true, k.st.door);
		for (int x = b.x1() + 3; x + 4 < b.x2(); x += 8) {
			if (x <= mx + 1 && x + 4 >= mx) {
				continue;
			}
			k.fill(x, 1, b.mz() - 1, x + 4, 3, b.mz() + 1, Blocks.IRON_BLOCK);
			k.fill(x + 1, 4, b.mz(), x + 3, 4, b.mz(), Blocks.CUT_COPPER);
			k.fill(x + 2, 2, b.mz() - 1, x + 2, 2, b.mz() + 1, Blocks.REDSTONE_LAMP);
			k.fill(x + 2, 2, b.mz(), x + 2, 2, b.mz(), Blocks.REDSTONE_BLOCK);
		}
		k.put(b.x1() + 1, 1, b.z2() - 1, Blocks.SMITHING_TABLE);
		k.put(b.x2() - 1, 1, b.z2() - 1, Blocks.BLAST_FURNACE);
		k.put(b.x2() - 1, 1, b.z1() + 1, Blocks.SMITHING_TABLE);
		k.villager(mx, 1, b.z2() - 2);
		k.villager(mx, 1, b.z1() + 2);
		k.lights(b.x1() + 1, b.z1() + 1, b.x2() - 1, b.z2() - 1, 8);
		k.lights(b.x1() + 1, b.z1() + 1, b.x2() - 1, b.z2() - 1, 4);
		k.mark(Model.Mark.BASE_LAB, b.x1() + 1, 1, b.z1() + 1, b.w() - 2, 8, b.d() - 2);
		k.sign(mx + 3, 3, b.z2() + 1, S, "power_plant", true);
		k.roofscape(b, 9, true);
		return k.build();
	}

	static Model parking(Lot l) {
		Rooms k = new Rooms(l, 1, l.floors() * 4 + 6);
		java.util.Arrays.fill(k.openSide, true);
		k.st.modern = true;
		Box b = new Box(0, 0, l.w() - 1, l.d() - 1);
		int cx = 1;
		for (int f = 0; f <= l.floors(); f++) {
			int y = f * 4;
			k.fill(0, y, 0, b.x2(), y, b.z2(), f == 0 ? Blocks.GRAY_CONCRETE : Blocks.LIGHT_GRAY_CONCRETE);
			if (f > 0) {
				k.fill(1, y, 1, b.x2() - 1, y, b.z2() - 1, Blocks.GRAY_CONCRETE);
				k.walls(0, y + 1, 0, b.x2(), y + 1, b.z2(), Kit.slab(Blocks.SMOOTH_STONE_SLAB, false));
				k.walls(0, y + 1, 0, b.x2(), y + 1, b.z2(), Blocks.LIGHT_GRAY_CONCRETE);
			}
			if (f < l.floors()) {
				for (int z = 0; z <= b.z2(); z++) {
					for (int x = 0; x <= b.x2(); x++) {
						boolean edge = x == 0 || z == 0 || x == b.x2() || z == b.z2();
						if (edge && Math.min(x, b.x2() - x) % 6 == 0 && Math.min(z, b.z2() - z) % 6 == 0) {
							k.fill(x, y + 1, z, x, y + 3, z, Blocks.LIGHT_GRAY_CONCRETE);
						}
					}
				}
			}
		}
		// the ramp runs up along the right side, floor to floor
		for (int f = 0; f < l.floors(); f++) {
			int y = f * 4;
			boolean up = f % 2 == 0;
			for (int i = 0; i < 8; i++) {
				int z = up ? b.z2() - 5 - i : b.z2() - 12 + i;
				for (int x = b.x2() - 4; x <= b.x2() - 1; x++) {
					k.fill(x, y + 1, z, x, y + 4, z, Kit.AIR);
					if (i % 2 == 0) {
						k.set(x, y + 1 + i / 2, z, Kit.slab(Blocks.SMOOTH_STONE_SLAB, false));
					} else {
						k.set(x, y + 1 + i / 2, z, i == 7 ? Blocks.GRAY_CONCRETE : Blocks.SMOOTH_STONE);
					}
					k.keep(x, y + 1, z);
				}
			}
		}
		int foot = 1 + Draft.run(4);
		for (int f = 0; f < l.floors(); f++) {
			k.stairs(cx, foot, -1, f * 4, 4, 1, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICKS);
			k.fill(cx + 2, f * 4 + 1, 1, cx + 2, f * 4 + 3, foot - 1, Blocks.LIGHT_GRAY_CONCRETE);
			k.lamp(cx, f * 4 + 3, foot);
		}
		for (int f = 0; f <= l.floors(); f++) {
			int y = f * 4;
			for (int z = foot + 3; z <= b.z2() - 4; z += 5) {
				if (k.rng.chance(0.55) && k.canPut(4, y + 1, z)) {
					carAt(k, 4, y, z, E);
				}
				if (b.x2() - 5 > 14 && k.rng.chance(0.5)) {
					carAt(k, b.x2() - 9, y, z, W);
				}
			}
			if (f < l.floors()) {
				k.lights(1, foot + 1, b.x2() - 1, b.z2() - 1, y + 3);
				k.lights(5, 1, b.x2() - 1, foot + 4, y + 3);
			} else {
				k.set(b.mx(), y + 1, b.z2() - 1, Blocks.SEA_LANTERN);
				k.set(b.mx(), y + 1, 1, Blocks.SEA_LANTERN);
			}
		}
		for (int x = b.x2() - 5; x < b.x2(); x++) {
			k.keep(x, 1, b.z2());
		}
		k.mark(Model.Mark.DOOR, b.mx(), 1, b.z2());
		k.set(1, 3, b.z2(), Blocks.BLUE_CONCRETE);
		k.set(2, 3, b.z2(), Blocks.WHITE_CONCRETE);
		return k.build();
	}

	private static void carAt(Rooms k, int x, int y, int z, Direction f) {
		Kit c = new Kit(7, 5, 0, 4, k.rng);
		car(c, 3, 2, f, paint(k.rng));
		for (int yy = 1; yy <= 3; yy++) {
			for (int a = 0; a < 7; a++) {
				for (int b = 0; b < 5; b++) {
					if (c.get(a, yy, b) != null && !c.get(a, yy, b).isAir() && !k.canPut(x + a - 3 + 1, y + yy, z + b - 2)) {
						return;
					}
				}
			}
		}
		for (int yy = 1; yy <= 3; yy++) {
			for (int a = 0; a < 7; a++) {
				for (int b = 0; b < 5; b++) {
					if (c.get(a, yy, b) != null && !c.get(a, yy, b).isAir()) {
						if (CityLook.since(CityLook.CARS)) {
							k.borrow(x + a - 3 + 1, y + yy, z + b - 2); // (drawn all the same, so that everything else in the building stays where it was)
						}
						k.set(x + a - 3 + 1, y + yy, z + b - 2, c.get(a, yy, b));
					}
				}
			}
		}
		if (CityLook.since(CityLook.CARS)) {
			k.mark(Model.Mark.CAR, x + 1, y + 1, z, f.get2DDataValue(), 0, 0);
		}
	}

	static Model gasStation(Lot l) {
		Rooms k = new Rooms(l, 1, 14);
		java.util.Arrays.fill(k.openSide, true);
		k.st.modern = true;
		k.mix(0, 0, 0, l.w() - 1, l.d() - 1, Blocks.GRAY_CONCRETE, Blocks.GRAY_CONCRETE, Blocks.GRAY_CONCRETE_POWDER);
		Box b = new Box(1, 1, l.w() - 2, 7);
		Wall w = (side, t, len, row, h) -> (row == 4 ? Blocks.RED_CONCRETE : side == 0 && row > 0 && Math.min(t, len - 1 - t) > 0 ? Blocks.GLASS : Blocks.WHITE_CONCRETE).defaultBlockState();
		k.storey(b, 0, 5, w, Blocks.SMOOTH_QUARTZ);
		k.flat(b, 5, Blocks.SMOOTH_STONE, Blocks.WHITE_CONCRETE);
		int mx = b.mx();
		k.entrance(mx, b.z2(), false, k.st.door);
		k.shop(Rooms.Shop.TOOLS, b.x1() + 1, b.z1() + 1, b.x2() - 1, b.z2() - 1, 1, 4);
		int z1 = 9;
		int z2 = l.d() - 3;
		if (z2 - z1 >= 4) {
			k.fill(2, 6, z1, l.w() - 3, 6, z2, Blocks.WHITE_CONCRETE);
			k.walls(2, 6, z1, l.w() - 3, 6, z2, Blocks.RED_CONCRETE);
			int mz = (z1 + z2) / 2;
			for (int x : new int[] {4, l.w() - 5}) {
				k.fill(x, 1, mz, x, 5, mz, Blocks.IRON_BLOCK);
			}
			for (int x = 6; x <= l.w() - 7; x += 4) {
				k.set(x, 1, mz, Blocks.RED_CONCRETE);
				k.set(x, 2, mz, Kit.facing(Blocks.OBSERVER, S));
				k.set(x, 5, mz, Kit.facing(Blocks.END_ROD, Direction.DOWN));
			}
			if (k.rng.chance(0.7)) {
				carAt(k, l.w() / 2 - 1, 0, mz + 3 <= l.d() - 3 ? mz + 3 : mz - 3, E);
			}
		}
		k.sign(mx + 2, 3, b.z2() + 1, S, "gas", true);
		return k.build();
	}

	static Model gym(Lot l) {
		int floors = l.floors();
		Rooms k = new Rooms(l, 6, 24);
		java.util.Arrays.fill(k.openSide, true);
		k.st.modern = true;
		k.mix(0, 0, 0, l.w() - 1, l.d() - 1, Blocks.POLISHED_ANDESITE, Blocks.SMOOTH_STONE);
		Box b = new Box(1, 1, l.w() - 2, l.d() - 2);
		int cx = Towers.corridor(b);
		Wall w = (side, t, len, row, h) -> {
			int m = Math.min(t, len - 1 - t);
			return (row == 0 ? Blocks.ORANGE_CONCRETE : m % 5 == 0 ? Blocks.GRAY_CONCRETE : row == h - 1 ? Blocks.GRAY_CONCRETE : Blocks.GLASS).defaultBlockState();
		};
		Towers.cellar(k, b, cx);
		k.storey(b, 0, 5, w, Blocks.BIRCH_PLANKS);
		k.storey(b, 5, 4, w, Blocks.BIRCH_PLANKS);
		k.flat(b, 9, Blocks.SMOOTH_STONE, Blocks.ORANGE_CONCRETE);
		k.stairs(cx, b.z1() + 1 + Draft.run(5), -1, 0, 5, 1, Blocks.QUARTZ_STAIRS, Blocks.SMOOTH_QUARTZ);
		k.stairs(cx, b.z1() + 1 + Draft.run(4), -1, 5, 4, 1, Blocks.QUARTZ_STAIRS, Blocks.SMOOTH_QUARTZ);
		k.entrance(b.mx(), b.z2(), true, k.st.door);
		int foot = b.z1() + 1 + Draft.run(5);
		for (int y : new int[] {0, 5}) {
			for (int z = foot + 3; z <= b.z2() - 4; z += 4) {
				for (int x = b.x1() + 2; x <= b.x2() - 3; x += 4) {
					if (x == b.mx() || x == b.mx() + 1 || !k.canPut(x, y + 1, z) || !k.canPut(x + 1, y + 1, z)) {
						continue;
					}
					if (k.rng.chance(0.5)) { // treadmill
						k.set(x, y + 1, z, Kit.slab(Blocks.BLACKSTONE_SLAB, false));
						k.set(x, y + 1, z - 1, Blocks.IRON_BARS);
					} else { // weights
						k.set(x, y + 1, z, Blocks.ANVIL);
						k.set(x + 1, y + 1, z, Kit.slab(Blocks.SMOOTH_STONE_SLAB, false));
					}
				}
			}
			Towers.open(k, b, cx, y, y == 0 ? 5 : 4, Room.LOCKERS);
			k.villager(b.mx(), y + 1, b.z2() - 1);
		}
		Towers.hut(k, b, cx, 9, 4, Blocks.GRAY_CONCRETE);
		k.roofscape(b, 9, true);
		k.sign(b.mx() + 3, 3, b.z2() + 1, S, "gym", true);
		return k.build();
	}

	static Model diner(Lot l) {
		Rooms k = new Rooms(l, 1, 14);
		java.util.Arrays.fill(k.openSide, true);
		k.st.modern = true;
		k.st.seat = Blocks.CRIMSON_STAIRS;
		k.st.table = Blocks.SMOOTH_QUARTZ_SLAB;
		k.mix(0, 0, 0, l.w() - 1, l.d() - 1, Blocks.SMOOTH_STONE, Blocks.STONE_BRICKS);
		Box b = new Box(1, Math.max(1, l.d() - 18), l.w() - 2, l.d() - 3);
		Wall w = (side, t, len, row, h) -> {
			int m = Math.min(t, len - 1 - t);
			return (row == 1 ? Blocks.RED_CONCRETE : row > 1 && row < 4 && m > 0 && side != 2 ? Blocks.GLASS_PANE : row == 4 ? Blocks.CYAN_CONCRETE : Blocks.SMOOTH_QUARTZ).defaultBlockState();
		};
		k.storey(b, 0, 5, w, Blocks.WHITE_CONCRETE);
		k.checker(b.x1() + 1, 0, b.z1() + 1, b.x2() - 1, b.z2() - 1, Blocks.WHITE_CONCRETE, Blocks.BLACK_CONCRETE);
		k.flat(b, 5, Blocks.SMOOTH_STONE, Blocks.RED_CONCRETE);
		int mx = b.mx();
		k.entrance(mx, b.z2(), true, k.st.door);
		int kz = b.z1() + 4;
		k.fill(b.x1() + 1, 1, kz, b.x2() - 3, 1, kz, Blocks.SMOOTH_QUARTZ);
		k.fill(b.x1() + 1, 1, b.z1() + 1, b.x1() + 4, 1, b.z1() + 1, Kit.facing(Blocks.SMOKER, S));
		k.fill(b.x1() + 2, 1, b.z1() + 1, b.x1() + 3, 1, b.z1() + 1, Kit.facing(Blocks.FURNACE, S));
		k.put(b.x2() - 1, 1, b.z1() + 1, Blocks.BARREL);
		for (int x = b.x1() + 2; x <= b.x2() - 4; x += 2) {
			k.put(x, 1, kz + 1, Kit.slab(Blocks.CRIMSON_SLAB, false));
		}
		for (int z = kz + 4; z <= b.z2() - 2; z += 4) {
			k.table(b.x1() + 2, 1, z, 1, false);
			k.table(b.x2() - 2, 1, z, 1, false);
		}
		k.lights(b.x1() + 1, b.z1() + 1, b.x2() - 1, b.z2() - 1, 4);
		k.villager(mx, 1, b.z1() + 2);
		k.villager(mx, 1, kz + 2);
		for (int x = mx - 3; x <= mx + 4; x++) {
			k.set(x, 7, b.z2(), x % 2 == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.RED_CONCRETE);
		}
		k.sign(mx + 3, 4, b.z2() + 1, S, "diner", true);
		if (b.z1() > 3) {
			carAt(k, l.w() / 2 - 1, 0, 2, E);
		}
		return k.build();
	}
}
