package com.projecthero.mod.city.big;

import com.projecthero.mod.city.big.Draft.Box;
import com.projecthero.mod.city.big.Draft.Wall;
import com.projecthero.mod.city.big.Rooms.Room;
import com.projecthero.mod.city.big.Rooms.Shop;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The buildings a City has one of: the mayor's, the police's, courts, church, school and the like. */
final class Civic {
	private static final Direction S = Direction.SOUTH, N = Direction.NORTH, E = Direction.EAST, W = Direction.WEST;
	private static final int H = Towers.H;
	private static final int HALL = Towers.HALL;

	private Civic() {
	}

	private static Rooms rooms(Lot l, int above) {
		Rooms k = new Rooms(l, 6, above);
		java.util.Arrays.fill(k.openSide, true);
		return k;
	}

	private static void pave(Rooms k, Block... stone) {
		k.mix(0, 0, 0, k.w - 1, k.d - 1, stone);
	}

	/** Cellar, storeys, stairs, flat roof with a hut. Returns the roof's height. */
	private static int shell(Rooms k, Box b, int cx, int floors, Wall low, Wall up, Block ground, Block rim) {
		Towers.cellar(k, b, cx);
		k.storey(b, 0, HALL, low, ground);
		for (int f = 1; f < floors; f++) {
			k.storey(b, HALL + (f - 1) * H, H, up, k.st.floor);
		}
		int roof = HALL + (floors - 1) * H;
		k.flat(b, roof, Blocks.SMOOTH_STONE, rim);
		k.stairs(cx, b.z1() + 1 + Draft.run(HALL), -1, 0, HALL, 1, k.st.stair, k.st.floor);
		for (int f = 1; f < floors; f++) {
			k.stairs(cx, b.z1() + 1 + Draft.run(H), -1, HALL + (f - 1) * H, H, 1, k.st.stair, k.st.floor);
		}
		return roof;
	}

	/** Columns carrying a pediment in front of a building, with steps up to it. */
	private static void portico(Rooms k, Box b, int x1, int x2, int height, Block pillar, Block stone, Block stair) {
		int z = b.z2() + 3;
		for (int x = x1; x <= x2; x++) {
			for (int zz = b.z2() + 1; zz <= z; zz++) {
				k.set(x, 0, zz, stone);
				k.set(x, height, zz, stone);
				k.keep(x, 1, zz);
			}
			if (z + 1 < k.d) {
				k.set(x, 0, z + 1, Kit.stair(stair, N, false));
			}
		}
		for (int i = x1; i <= x1 + x2 - i; i += 3) {
			if (Math.abs(i - (x1 + x2) / 2.0) > 1.4) {
				k.fill(i, 1, z, i, height - 1, z, pillar);
				k.fill(x1 + x2 - i, 1, z, x1 + x2 - i, height - 1, z, pillar);
			}
		}
		for (int i = 0; x1 + i <= x2 - i && i < 8; i += 2) { // a low triangle on top
			int row = height + 1 + i / 2;
			k.fill(x1 + i, row, b.z2() + 1, x2 - i, row, z, stone);
			k.set(x1 + i, row, z, Kit.stair(stair, E, false));
			k.set(x2 - i, row, z, Kit.stair(stair, W, false));
		}
		k.lamp((x1 + x2) / 2, height - 1, b.z2() + 2);
	}

	private static void dome(Rooms k, int mx, int y, int mz, int r, Block shell, Block rib, Block top) {
		for (int yy = 0; yy <= r; yy++) {
			for (int a = -r; a <= r; a++) {
				for (int b = -r; b <= r; b++) {
					double q = Math.sqrt(a * a + b * b + yy * yy);
					if (q <= r + 0.3 && q > r - 1.1) {
						k.set(mx + a, y + yy, mz + b, a == 0 || b == 0 ? rib : shell);
					}
				}
			}
		}
		k.set(mx, y + r + 1, mz, top);
		k.fill(mx, y + r + 2, mz, mx, y + r + 4, mz, Blocks.LIGHTNING_ROD);
	}

	static Model cityHall(Lot l) {
		Rooms k = rooms(l, 45);
		k.wood(2);
		k.st.inner = Blocks.SMOOTH_QUARTZ;
		k.st.carpet = Blocks.RED_CARPET;
		pave(k, Blocks.POLISHED_DIORITE, Blocks.POLISHED_ANDESITE);
		Box b = new Box(1, 1, l.w() - 2, l.d() - 6);
		int cx = b.mx();
		Wall w = k.piers(Blocks.SMOOTH_QUARTZ, Blocks.CHISELED_QUARTZ_BLOCK, Blocks.GLASS_PANE, 4, 2);
		int roof = shell(k, b, cx, 3, w, w, Blocks.POLISHED_DIORITE, Blocks.SMOOTH_QUARTZ);
		k.entrance(b.mx(), b.z2(), true, k.st.door);
		Towers.hall(k, b, cx, true);
		k.rug(b.mx(), 1, b.z1() + 7, b.mx() + 1, b.z2() - 1, Blocks.RED_CARPET);
		portico(k, b, b.x1() + 3, b.x2() - 3, HALL + H, Blocks.QUARTZ_PILLAR, Blocks.SMOOTH_QUARTZ, Blocks.SMOOTH_QUARTZ_STAIRS);
		k.sign(b.mx() + 3, 3, b.z2() + 1, S, "city_hall", true);
		// the City Table goes in the middle of the council chamber on the first floor
		int foot = b.z1() + 1 + Draft.run(HALL);
		int tz = (foot + b.z2()) / 2 + 1;
		int y = HALL;
		k.keep(cx - 3, y + 1, tz - 3, cx + 4, tz + 3);
		k.mark(Model.Mark.CITY_TABLE, cx, y + 1, tz, 2, 2, 1);
		k.furniture("city_table", cx, y + 1, tz, S);
		k.fill(cx - 2, y, tz - 2, cx + 3, y, tz + 2, Blocks.POLISHED_DIORITE);
		k.fill(cx - 1, y, tz - 1, cx + 2, y, tz + 1, Blocks.GOLD_BLOCK);
		Towers.open(k, b, cx, y, H, Room.LOBBY);
		for (int x = b.x1() + 3; x <= b.x2() - 3; x += 2) { // the benches of the council
			if (Math.abs(x - cx) > 5) {
				k.put(x, y + 1, tz - 1, k.seat(S));
				k.put(x, y + 1, tz + 1, k.seat(N));
			}
		}
		k.put(b.x1() + 2, y + 1, b.z2() - 1, Kit.facing(Blocks.LECTERN, N));
		k.villager(cx - 2, y + 1, tz + 3);
		k.villager(cx + 3, y + 1, tz + 3);
		Towers.spine(k, b, cx, HALL + H, H, 8, false, Room.OFFICE, Room.ARCHIVE, Room.MEETING, Room.OFFICE);
		k.villager(cx, HALL + H + 1, b.z2() - 1);
		Towers.hut(k, b, cx, roof, H, Blocks.SMOOTH_QUARTZ);
		int r = Math.min(7, Math.min(b.w() / 2 - 3, (b.z2() - foot - 3) / 2));
		int mz = b.z2() - r - 2;
		for (int a = -r; a <= r; a++) {
			for (int c = -r; c <= r; c++) {
				double q = Math.sqrt(a * a + c * c);
				if (q <= r + 0.3 && q > r - 1.1) {
					k.fill(b.mx() + a, roof + 1, mz + c, b.mx() + a, roof + 3, mz + c, (a + c & 1) == 0 ? Blocks.SMOOTH_QUARTZ : Blocks.LIGHT_BLUE_STAINED_GLASS);
				}
			}
		}
		if (CityLook.since(CityLook.DOORS)) { // from the stairs into the dome
			for (int z = foot + 2; z < mz && k.get(cx + 1, roof + 1, z) != null && !k.get(cx + 1, roof + 1, z).isAir(); z++) {
				k.fill(cx + 1, roof + 1, z, cx + 1, roof + 2, z, Kit.AIR);
			}
		}
		dome(k, b.mx(), roof + 4, mz, r, Blocks.OXIDIZED_COPPER, Blocks.GOLD_BLOCK, Blocks.GOLD_BLOCK);
		k.set(b.mx(), roof + 4, mz, Blocks.SEA_LANTERN);
		jobBoard(k, b);
		return k.build();
	}

	/**
	 * Part 5: the Job Board, on a wall of the ground floor as near to the entrance as there is room. It comes last and takes only empty
	 * cells, nothing is drawn by lot: in a City that stands already the builders put it up without anything else changing.
	 */
	private static void jobBoard(Rooms k, Box b) {
		int bx = 0;
		int bz = 0;
		Direction bf = null;
		boolean stand = false;
		double least = Double.MAX_VALUE;
		for (int x = b.x1() + 1; x < b.x2(); x++) {
			for (int z = b.z1() + 1; z < b.z2(); z++) {
				for (Direction f : new Direction[] {S, N, E, W}) {
					for (boolean own : new boolean[] {false, true}) {
						double d = Math.hypot(x - b.mx(), z - b.z2() + 2) + (own ? 1000 : 0);
						if (d < least && roomForBoard(k, b, x, z, f, own)) {
							least = d;
							bx = x;
							bz = z;
							bf = f;
							stand = own;
						}
					}
				}
			}
		}
		if (bf == null) {
			return;
		}
		if (stand) {
			for (int i = 0; i < 3; i++) {
				k.fill(bx + bf.getCounterClockWise().getStepX() * i - bf.getStepX(), 1, bz + bf.getCounterClockWise().getStepZ() * i - bf.getStepZ(), bx + bf.getCounterClockWise().getStepX() * i - bf.getStepX(), 3,
						bz + bf.getCounterClockWise().getStepZ() * i - bf.getStepZ(), Blocks.DARK_OAK_PLANKS);
			}
		}
		k.mark(Model.Mark.JOB_BOARD, bx, 2, bz, 3, 2, 1);
		k.furniture("job_board", bx, 2, bz, bf);
	}

	/** Three wide, two high at eye level, with two steps of free floor in front, and a wall behind it (or room for one of its own). */
	private static boolean roomForBoard(Rooms k, Box b, int x, int z, Direction f, boolean own) {
		Direction right = f.getCounterClockWise();
		for (int i = 0; i < 3; i++) {
			for (int out = -1; out <= 2; out++) {
				int px = x + right.getStepX() * i + f.getStepX() * out;
				int pz = z + right.getStepZ() * i + f.getStepZ() * out;
				if (px < b.x1() || px > b.x2() || pz < b.z1() || pz > b.z2() || out >= 0 && (px == b.x1() || px == b.x2() || pz == b.z1() || pz == b.z2())) {
					return false;
				}
				for (int y = 1; y <= 3; y++) {
					if (out == -1 && !own ? y > 1 && !k.solid(px, y, pz) : !(k.free(px, y, pz) || out > 0 && y == 1 && k.get(px, y, pz).getBlock() instanceof net.minecraft.world.level.block.CarpetBlock)) {
						return false;
					}
				}
			}
		}
		return true;
	}

	static Model policeHq(Lot l) {
		Rooms k = rooms(l, 40);
		k.st.modern = true;
		k.wood(3);
		k.st.floor = Blocks.LIGHT_GRAY_CONCRETE;
		k.st.carpet = Blocks.BLUE_CARPET;
		pave(k, Blocks.POLISHED_ANDESITE, Blocks.SMOOTH_STONE);
		Box b = new Box(1, 1, l.w() - 2, l.d() - 4);
		int cx = b.mx();
		Wall w = (side, t, len, row, h) -> {
			int m = Math.min(t, len - 1 - t);
			return (row == 0 ? Blocks.BLUE_CONCRETE : m == 0 || row == 1 ? Blocks.WHITE_CONCRETE : m % 5 == 0 ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.LIGHT_BLUE_STAINED_GLASS).defaultBlockState();
		};
		int roof = shell(k, b, cx, l.floors(), w, w, Blocks.POLISHED_ANDESITE, Blocks.WHITE_CONCRETE);
		k.entrance(b.mx(), b.z2(), true, k.st.door);
		Towers.hall(k, b, cx, true);
		k.sign(b.mx() + 3, 3, b.z2() + 1, S, "police", true);
		// the Crime Board: a wall of the incident room on the first floor
		int foot = b.z1() + 1 + Draft.run(HALL);
		int y = HALL;
		int tz = foot + 4;
		int bx = b.x1() + 3;
		k.keep(bx - 1, y + 1, tz - 1, bx + 5, tz + 3);
		k.fill(bx, y + 1, tz - 1, bx + 4, y + 3, tz - 1, Blocks.BLUE_CONCRETE);
		k.mark(Model.Mark.CRIME_BOARD, bx, y + 1, tz, 5, 3, 1);
		k.furniture("crime_board", bx, y + 1, tz, S);
		Towers.open(k, b, cx, y, H, Room.OPEN_OFFICE);
		for (int x = bx - 1; x <= bx + 5; x++) { // no lamp in front of the board
			for (int z = tz + 1; z <= tz + 4; z++) {
				for (int up = y + 3; up < y + H; up++) {
					if (k.get(x, up, z) != null && k.get(x, up, z).is(Blocks.END_ROD)) {
						k.set(x, up, z, Blocks.AIR.defaultBlockState());
					}
				}
			}
		}
		k.villager(b.mx(), y + 1, b.z2() - 1);
		k.villager(b.mx() + 1, 1, b.z2() - 3);
		for (int f = 2; f < l.floors(); f++) {
			int yy = HALL + (f - 1) * H;
			if (f == 2) { // the cells
				Towers.spine(k, b, cx, yy, H, 5, false, Room.LOCKERS, Room.BEDROOM);
				for (int x : new int[] {cx - 1, cx + 2}) {
					for (int z = foot + 1; z < b.z2(); z++) {
						if (k.solid(x, yy + 1, z) && k.solid(x, yy + 2, z)) {
							k.fill(x, yy + 1, z, x, yy + 3, z, Blocks.IRON_BARS);
						}
					}
				}
			} else {
				Towers.spine(k, b, cx, yy, H, 7, false, Room.OFFICE, Room.MEETING, Room.LOCKERS, Room.ARCHIVE);
			}
			k.villager(cx, yy + 1, b.z2() - 1);
		}
		k.mark(Model.Mark.IRON_GOLEM, b.mx() - 3, 1, l.d() - 2);
		Towers.hut(k, b, cx, roof, H, Blocks.WHITE_CONCRETE);
		Towers.helipad(k, b.mx(), roof, b.z2() - 6);
		k.mast(b.x1() + 2, roof + 1, b.z1() + 2, 10);
		k.fill(b.x1() + 2, roof + 2, b.z2(), b.x1() + 6, roof + 2, b.z2(), Blocks.BLUE_CONCRETE);
		k.fill(b.x2() - 6, roof + 2, b.z2(), b.x2() - 2, roof + 2, b.z2(), Blocks.RED_CONCRETE);
		return k.build();
	}

	static Model courthouse(Lot l) {
		Rooms k = rooms(l, 34);
		k.wood(2);
		k.st.inner = Blocks.SMOOTH_SANDSTONE;
		pave(k, Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE);
		Box b = new Box(1, 1, l.w() - 2, l.d() - 6);
		int cx = b.mx();
		Wall w = k.piers(Blocks.CUT_SANDSTONE, Blocks.CHISELED_SANDSTONE, Blocks.GLASS_PANE, 4, 2);
		int roof = shell(k, b, cx, 2, w, w, Blocks.POLISHED_GRANITE, Blocks.SMOOTH_SANDSTONE);
		k.entrance(b.mx(), b.z2(), true, k.st.door);
		int foot = b.z1() + 1 + Draft.run(HALL);
		// the courtroom: the judge at the back, rows of benches
		k.fill(b.mx() - 3, 1, foot + 3, b.mx() + 4, 1, foot + 3, k.st.floor);
		k.set(b.mx(), 2, foot + 3, Kit.facing(Blocks.LECTERN, N));
		k.keep(cx, 1, foot, cx + 1, foot + 2);
		k.keep(b.mx(), 1, foot + 4, b.mx() + 1, b.z2());
		for (int z = foot + 6; z <= b.z2() - 2; z += 2) {
			for (int x = b.x1() + 3; x <= b.x2() - 3; x++) {
				k.put(x, 1, z, k.seat(N));
			}
		}
		Towers.open(k, b, cx, 0, HALL, Room.ARCHIVE);
		portico(k, b, b.x1() + 2, b.x2() - 2, HALL + H, Blocks.QUARTZ_PILLAR, Blocks.SMOOTH_SANDSTONE, Blocks.SMOOTH_SANDSTONE_STAIRS);
		k.sign(b.mx() + 3, 3, b.z2() + 1, S, "courthouse", true);
		Towers.spine(k, b, cx, HALL, H, 7, false, Room.OFFICE, Room.ARCHIVE, Room.MEETING);
		k.villager(cx, HALL + 1, b.z2() - 1);
		k.villager(cx + 1, 1, foot + 1);
		Towers.hut(k, b, cx, roof, H, Blocks.SMOOTH_SANDSTONE);
		k.roofscape(b, roof, true);
		return k.build();
	}

	static Model university(Lot l) {
		Rooms k = rooms(l, 44);
		k.wood(2);
		pave(k, Blocks.STONE_BRICKS, Blocks.ANDESITE);
		Box b = new Box(1, 1, l.w() - 2, l.d() - 5);
		int cx = b.mx();
		Wall w = k.punched(Blocks.BRICKS, Blocks.STONE_BRICKS, Blocks.GLASS_PANE, 2, 2, 1, 3);
		int roof = shell(k, b, cx, 3, w, w, Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS);
		k.entrance(b.mx(), b.z2(), true, k.st.door);
		Towers.spine(k, b, cx, 0, HALL, 8, false, Room.CLASS, Room.LOBBY, Room.CLASS, Room.KITCHEN);
		Towers.spine(k, b, cx, HALL, H, 8, false, Room.CLASS, Room.READING, Room.LAB, Room.CLASS);
		Towers.spine(k, b, cx, HALL + H, H, 7, true, Room.BEDROOM, Room.STUDY);
		k.sign(b.mx() + 3, 3, b.z2() + 1, S, "university", true);
		// a clock tower over the door
		int mx = b.mx();
		Box t = new Box(mx - 2, b.z2() - 4, mx + 3, b.z2() + 1);
		k.walls(t.x1(), roof, t.z1(), t.x2(), roof + 9, t.z2(), Blocks.STONE_BRICKS);
		k.fill(t.x1() + 1, roof + 1, t.z1() + 1, t.x2() - 1, roof + 9, t.z2() - 1, Kit.AIR);
		k.fill(mx, roof + 5, t.z2(), mx + 1, roof + 6, t.z2(), Blocks.OCHRE_FROGLIGHT);
		k.set(mx, roof + 2, t.z2(), Blocks.GLASS_PANE);
		k.set(mx + 1, roof + 2, t.z2(), Blocks.GLASS_PANE);
		k.lamp(mx, roof + 9, t.z1() + 2);
		k.doorway(mx, roof + 1, t.z1(), N, k.st.door, false);
		k.hip(t, roof + 10, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_SLAB);
		Towers.hut(k, b, cx, roof, H, Blocks.BRICKS);
		k.roofscape(new Box(b.x1(), b.z1(), mx - 3, b.z2()), roof, false);
		k.roofscape(new Box(mx + 4, b.z1(), b.x2(), b.z2()), roof, false);
		k.villager(cx, 1, b.z2() - 2);
		k.villager(cx, HALL + 1, b.z2() - 2);
		for (int x = 3; x < l.w() - 3; x += 7) {
			if (Math.abs(x - mx) > 4) {
				k.tree(x, l.d() - 2);
			}
		}
		return k.build();
	}

	static Model library(Lot l) {
		Rooms k = rooms(l, 34);
		k.wood(0);
		pave(k, Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS);
		Box b = new Box(1, 1, l.w() - 2, l.d() - 6);
		int cx = b.mx();
		Wall w = k.piers(Blocks.STONE_BRICKS, Blocks.CHISELED_STONE_BRICKS, Blocks.GLASS_PANE, 4, 2);
		int roof = shell(k, b, cx, 2, w, w, Blocks.SPRUCE_PLANKS, Blocks.STONE_BRICKS);
		k.entrance(b.mx(), b.z2(), true, k.st.door);
		int foot = b.z1() + 1 + Draft.run(HALL);
		k.keep(b.mx(), 1, foot, b.mx() + 1, b.z2());
		k.table(b.mx() - 5, 1, b.z2() - 4, 2, true);
		k.table(b.mx() + 5, 1, b.z2() - 4, 2, true);
		Towers.open(k, b, cx, 0, HALL, Room.READING);
		Towers.open(k, b, cx, HALL, H, Room.READING);
		k.villager(b.mx(), 1, b.z2() - 2);
		k.villager(b.mx(), HALL + 1, b.z2() - 2);
		portico(k, b, b.x1() + 4, b.x2() - 4, HALL, Blocks.STONE_BRICK_WALL, Blocks.STONE_BRICKS, Blocks.STONE_BRICK_STAIRS);
		k.sign(b.mx() + 3, 3, b.z2() + 1, S, "library", true);
		Towers.hut(k, b, cx, roof, H, Blocks.STONE_BRICKS);
		k.roofscape(b, roof, true);
		return k.build();
	}

	static Model museum(Lot l) {
		Rooms k = rooms(l, 34);
		k.wood(2);
		pave(k, Blocks.POLISHED_GRANITE, Blocks.POLISHED_DIORITE);
		Box b = new Box(1, 1, l.w() - 2, l.d() - 6);
		int cx = b.mx();
		Wall w = k.punched(Blocks.WHITE_TERRACOTTA, Blocks.SMOOTH_SANDSTONE, Blocks.GLASS_PANE, 1, 3, 2, 3);
		int roof = shell(k, b, cx, 2, w, w, Blocks.POLISHED_BLACKSTONE, Blocks.SMOOTH_SANDSTONE);
		k.entrance(b.mx(), b.z2(), true, k.st.door);
		int foot = b.z1() + 1 + Draft.run(HALL);
		k.keep(b.mx(), 1, foot, b.mx() + 1, b.z2());
		// exhibits under glass
		Block[] things = {Blocks.DRAGON_EGG, Blocks.BONE_BLOCK, Blocks.GOLD_BLOCK, Blocks.AMETHYST_CLUSTER, Blocks.GILDED_BLACKSTONE, Blocks.CONDUIT, Blocks.ANCIENT_DEBRIS, Blocks.LODESTONE, Blocks.SKELETON_SKULL, Blocks.SNIFFER_EGG, Blocks.CRYING_OBSIDIAN};
		for (int y : new int[] {0, HALL}) {
			for (int z = foot + 3; z <= b.z2() - 4; z += 4) {
				for (int x = b.x1() + 3; x <= b.x2() - 3; x += 4) {
					if (Math.abs(x - b.mx()) > 2 && k.canPut(x, y + 1, z)) {
						Block q = k.rng.pick(things);
						k.set(x, y + 1, z, Blocks.CHISELED_QUARTZ_BLOCK);
						k.set(x, y + 2, z, q);
						if (y == 0) {
							k.set(x, y + 3, z, Blocks.GLASS);
						}
					}
				}
			}
			Towers.open(k, b, cx, y, y == 0 ? HALL : H, Room.LOBBY);
			k.villager(b.mx(), y + 1, b.z2() - 2);
			k.put(b.x2() - 1, y + 1, b.z2() - 1, Kit.facing(Blocks.LECTERN, N));
		}
		portico(k, b, b.x1() + 3, b.x2() - 3, HALL + 2, Blocks.QUARTZ_PILLAR, Blocks.SMOOTH_SANDSTONE, Blocks.SMOOTH_SANDSTONE_STAIRS);
		k.sign(b.mx() + 3, 3, b.z2() + 1, S, "museum", true);
		Towers.hut(k, b, cx, roof, H, Blocks.SMOOTH_SANDSTONE);
		int r = Math.min(5, (b.z2() - foot - 3) / 2);
		dome(k, b.mx(), roof + 1, b.z2() - r - 2, r, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.SMOOTH_SANDSTONE, Blocks.SMOOTH_SANDSTONE);
		return k.build();
	}

	static Model church(Lot l) {
		Rooms k = rooms(l, 44);
		k.wood(0);
		pave(k, Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.MOSSY_COBBLESTONE);
		k.fill(0, 0, 0, l.w() - 1, 0, 1, Blocks.GRASS_BLOCK);
		Box nave = new Box(2, 2, l.w() - 3, l.d() - 6);
		int mx = nave.mx();
		Wall w = (side, t, len, row, h) -> {
			int m = Math.min(t, len - 1 - t);
			boolean win = (side == 1 || side == 3) && m > 1 && m % 4 == 2 && row > 1 && row < 7;
			return (win ? (m / 4 & 1) == 0 ? Blocks.BLUE_STAINED_GLASS_PANE : Blocks.RED_STAINED_GLASS_PANE : m % 4 == 0 ? Blocks.STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState();
		};
		k.storey(nave, 0, 9, w, Blocks.POLISHED_ANDESITE);
		k.gable(nave, 9, false, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_SLAB, Blocks.STONE_BRICKS);
		// a round window over the altar
		for (int a = -1; a <= 1; a++) {
			for (int c = -1; c <= 1; c++) {
				k.set(mx + a, 7 + c, nave.z1(), a == 0 && c == 0 ? Blocks.YELLOW_STAINED_GLASS_PANE : Blocks.PURPLE_STAINED_GLASS_PANE);
			}
		}
		// the tower at the front, with a bell and a ladder up to it
		Box t = new Box(mx - 3, l.d() - 8, mx + 3, l.d() - 2);
		k.fill(t.x1(), 0, t.z1(), t.x2(), 24, t.z2(), Blocks.STONE_BRICKS);
		k.fill(t.x1() + 1, 1, t.z1() + 1, t.x2() - 1, 23, t.z2() - 1, Kit.AIR);
		k.fill(t.x1() + 1, 12, t.z1() + 1, t.x2() - 1, 12, t.z2() - 1, Blocks.SPRUCE_PLANKS);
		k.fill(t.x1() + 1, 18, t.z1() + 1, t.x2() - 1, 18, t.z2() - 1, Blocks.SPRUCE_PLANKS);
		k.ladder(t.x1() + 1, 1, 18, t.z1() + 2, E);
		for (int a = -1; a <= 1; a++) {
			k.fill(mx + a, 19, t.z1(), mx + a, 22, t.z1(), Kit.AIR);
			k.fill(mx + a, 19, t.z2(), mx + a, 22, t.z2(), Kit.AIR);
			k.fill(t.x1(), 19, t.mz() + a, t.x1(), 22, t.mz() + a, Kit.AIR);
			k.fill(t.x2(), 19, t.mz() + a, t.x2(), 22, t.mz() + a, Kit.AIR);
			k.set(mx + a, 19, t.z1(), Blocks.STONE_BRICK_WALL);
			k.set(mx + a, 19, t.z2(), Blocks.STONE_BRICK_WALL);
			k.set(t.x1(), 19, t.mz() + a, Blocks.STONE_BRICK_WALL);
			k.set(t.x2(), 19, t.mz() + a, Blocks.STONE_BRICK_WALL);
		}
		k.set(mx, 23, t.mz(), Blocks.BELL.defaultBlockState().setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.CEILING));
		k.set(mx + 2, 23, t.mz(), Kit.hanging(Blocks.LANTERN));
		k.set(mx, 17, t.mz(), Kit.hanging(Blocks.LANTERN));
		k.set(mx, 11, t.mz(), Kit.hanging(Blocks.LANTERN));
		k.hip(t, 24, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_SLAB);
		k.set(mx, 9, t.z2(), Blocks.YELLOW_STAINED_GLASS_PANE);
		k.set(mx, 8, t.z2(), Blocks.YELLOW_STAINED_GLASS_PANE);
		for (int z = t.z1(); z <= t.z1(); z++) {
			k.fill(mx - 1, 1, z, mx + 1, 4, z, Kit.AIR);
		}
		k.entrance(mx, t.z2(), true, k.st.door);
		// pews, altar, candles
		int az = nave.z1() + 3;
		k.fill(nave.x1() + 1, 1, nave.z1() + 1, nave.x2() - 1, 1, az, Blocks.SMOOTH_STONE);
		k.fill(nave.x1() + 1, 1, az + 1, nave.x2() - 1, 1, az + 1, Kit.stair(Blocks.STONE_BRICK_STAIRS, N, false));
		k.fill(mx - 1, 2, az - 1, mx + 1, 2, az - 1, Blocks.SMOOTH_QUARTZ);
		k.set(mx - 1, 3, az - 1, Kit.lit(Blocks.CANDLE, true));
		k.set(mx + 1, 3, az - 1, Kit.lit(Blocks.CANDLE, true));
		k.set(mx, 2, az + 0, Kit.facing(Blocks.LECTERN, S));
		k.set(nave.x2() - 1, 2, nave.z1() + 1, Blocks.BREWING_STAND);
		for (int z = az + 4; z < t.z1() - 1; z += 2) {
			for (int x = nave.x1() + 1; x < nave.x2(); x++) {
				if (Math.abs(x - mx) > 1) {
					k.put(x, 1, z, k.seat(N));
				}
			}
		}
		for (int z = az; z < t.z1(); z += 5) {
			k.set(mx, 8, z, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
			k.set(mx, 9, z, Blocks.SPRUCE_PLANKS);
			k.fill(nave.x1() + 1, 9, z, nave.x2() - 1, 9, z, Kit.axis(Blocks.SPRUCE_LOG, Direction.Axis.X));
		}
		k.rug(mx, 1, az + 2, mx, t.z1(), Blocks.RED_CARPET);
		k.villager(mx, 2, az);
		// buttresses and a small graveyard
		for (int z = nave.z1(); z <= nave.z2(); z += 4) {
			for (int x : new int[] {nave.x1() - 1, nave.x2() + 1}) {
				k.fill(x, 1, z, x, 5, z, Blocks.STONE_BRICKS);
				k.set(x, 6, z, Kit.stair(Blocks.STONE_BRICK_STAIRS, x < mx ? E : W, false));
			}
		}
		k.sign(mx + 3, 3, l.d() - 1, S, "church", false);
		k.lampPost(1, 1, l.d() - 1);
		k.lampPost(l.w() - 2, 1, l.d() - 1);
		return k.build();
	}

	static Model townInn(Lot l) {
		Rooms k = rooms(l, 34);
		k.wood(0);
		pave(k, Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.ANDESITE);
		Box b = new Box(1, 1, l.w() - 2, l.d() - 3);
		int cx = corridorLeft(b);
		Towers.cellar(k, b, cx);
		Wall low = k.punched(Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.GLASS_PANE, 2, 2, 2, 3);
		Wall up = (side, t, len, row, h) -> {
			int m = Math.min(t, len - 1 - t);
			return (row == 0 || m % 4 == 0 ? Blocks.SPRUCE_LOG : m % 4 == 2 && (row == 2 || row == 3) ? Blocks.GLASS_PANE : Blocks.WHITE_TERRACOTTA).defaultBlockState();
		};
		k.storey(b, 0, HALL, low, k.st.floor);
		k.storey(b, HALL, H, up, k.st.floor);
		k.storey(b, HALL + H, H, up, k.st.floor);
		k.stairs(cx, b.z1() + 1 + Draft.run(HALL), -1, 0, HALL, 1, k.st.stair, k.st.floor);
		k.stairs(cx, b.z1() + 1 + Draft.run(H), -1, HALL, H, 1, k.st.stair, k.st.floor);
		k.stairRail(cx, b.z1() + 1 + Draft.run(H), -1, HALL, H, 1, k.st.fence);
		k.entrance(b.mx(), b.z2(), true, k.st.door);
		Towers.open(k, b, cx, 0, HALL, Room.RESTAURANT);
		Towers.spine(k, b, cx, HALL, H, 5, false, Room.HOTEL);
		Towers.spine(k, b, cx, HALL + H, H, 5, true, Room.BEDROOM);
		k.villager(b.mx(), 1, b.z2() - 2);
		k.plate(b, HALL + 2 * H, k.st.floor);
		k.gable(b, HALL + 2 * H, b.w() > b.d(), Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_SLAB, Blocks.WHITE_TERRACOTTA);
		k.sign(b.mx() + 3, 3, b.z2() + 1, S, "inn", true);
		k.put(b.x1() + 1, 1, l.d() - 2, Blocks.BARREL);
		k.table(b.x2() - 2, 1, l.d() - 2, 1, true);
		k.lampPost(0, 1, l.d() - 1);
		return k.build();
	}

	private static int corridorLeft(Box b) {
		return Towers.corridor(b);
	}

	static Model theatre(Lot l) {
		Rooms k = rooms(l, 30);
		k.wood(2);
		pave(k, Blocks.POLISHED_ANDESITE, Blocks.POLISHED_BLACKSTONE);
		Box b = new Box(1, 1, l.w() - 2, l.d() - 3);
		Wall w = (side, t, len, row, h) -> {
			int m = Math.min(t, len - 1 - t);
			return (side == 0 && row > 0 && row < 4 && m > 2 ? Blocks.GLASS_PANE : m % 6 == 0 ? Blocks.CUT_RED_SANDSTONE : row > h - 3 ? Blocks.CHISELED_RED_SANDSTONE : Blocks.RED_TERRACOTTA).defaultBlockState();
		};
		k.storey(b, 0, 12, w, Blocks.DARK_OAK_PLANKS);
		k.flat(b, 12, Blocks.SMOOTH_STONE, Blocks.CUT_RED_SANDSTONE);
		int mx = b.mx();
		int foyer = b.z2() - 5;
		k.fill(b.x1() + 1, 1, foyer, b.x2() - 1, 11, foyer, Blocks.RED_WOOL);
		k.doorway(mx, 1, foyer, S, k.st.door, false);
		k.doorway(b.x1() + 3, 1, foyer, S, k.st.door, false);
		k.entrance(mx, b.z2(), true, k.st.door);
		k.furnish(Room.LOBBY, b.x1() + 1, foyer + 1, b.x2() - 1, b.z2() - 1, 1, 6);
		k.lights(b.x1() + 1, foyer + 1, b.x2() - 1, b.z2() - 1, 11);
		k.put(b.x2() - 1, 1, foyer + 1, Kit.facing(Blocks.LOOM, S));
		// the stage with its curtain
		int sz = b.z1() + 5;
		k.fill(b.x1() + 1, 1, b.z1() + 1, b.x2() - 1, 1, sz, Blocks.SPRUCE_PLANKS);
		k.fill(b.x1() + 1, 2, sz, b.x1() + 3, 10, sz, Blocks.RED_WOOL);
		k.fill(b.x2() - 3, 2, sz, b.x2() - 1, 10, sz, Blocks.RED_WOOL);
		k.fill(b.x1() + 4, 8, sz, b.x2() - 4, 11, sz, Blocks.RED_WOOL);
		k.set(b.x1() + 1, 1, sz + 1, Kit.stair(Blocks.SPRUCE_STAIRS, N, false));
		for (int x = b.x1() + 4; x < b.x2() - 3; x += 3) {
			k.set(x, 1, sz, Blocks.OCHRE_FROGLIGHT);
		}
		k.lights(b.x1() + 1, b.z1() + 1, b.x2() - 1, sz - 1, 11);
		k.lights(b.x1() + 1, b.z1() + 1, b.x2() - 1, sz - 1, 6);
		k.keep(mx, 1, sz + 1, mx, foyer - 1);
		k.keep(b.x1() + 1, 1, sz + 1, b.x1() + 1, foyer - 1);
		for (int z = sz + 4; z < foyer - 1; z += 2) {
			for (int x = b.x1() + 2; x < b.x2(); x++) {
				k.put(x, 1, z, Kit.stair(Blocks.CRIMSON_STAIRS, S, false));
			}
		}
		for (int z = sz + 3; z < foyer; z += 5) {
			k.set(b.x1() + 1, 5, z, Kit.facing(Blocks.END_ROD, E));
			k.set(b.x2() - 1, 5, z, Kit.facing(Blocks.END_ROD, W));
		}
		k.villager(mx, 2, sz - 2);
		k.villager(mx, 1, b.z2() - 2);
		// the lit front
		for (int x = mx - 5; x <= mx + 6; x++) {
			k.set(x, 5, b.z2() + 1, x % 2 == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.WHITE_CONCRETE);
			k.set(x, 6, b.z2() + 1, Blocks.WHITE_CONCRETE);
			k.set(x, 7, b.z2() + 1, x % 2 != 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.WHITE_CONCRETE);
		}
		k.sign(mx + 3, 3, b.z2() + 1, S, "theatre", true);
		k.roofscape(b, 12, true);
		return k.build();
	}

	static Model supermarket(Lot l) {
		Rooms k = rooms(l, 16);
		k.st.modern = true;
		pave(k, Blocks.SMOOTH_STONE, Blocks.STONE);
		Box b = new Box(1, 1, l.w() - 2, l.d() - 4);
		Wall w = (side, t, len, row, h) -> {
			int m = Math.min(t, len - 1 - t);
			return (row >= 5 ? Blocks.LIME_CONCRETE : side == 0 && row > 0 && m > 0 ? Blocks.GLASS : Blocks.WHITE_CONCRETE).defaultBlockState();
		};
		k.storey(b, 0, 7, w, Blocks.SMOOTH_QUARTZ);
		k.flat(b, 7, Blocks.SMOOTH_STONE, Blocks.LIME_CONCRETE);
		int mx = b.mx();
		k.entrance(mx, b.z2(), true, k.st.door);
		int back = b.z1() + 5;
		k.fill(b.x1() + 1, 1, back, b.x2() - 1, 6, back, Blocks.WHITE_CONCRETE);
		k.doorway(mx, 1, back, S, k.st.door, false);
		k.furnish(Room.STORE, b.x1() + 1, b.z1() + 1, b.x2() - 1, back - 1, 1, 6);
		k.lights(b.x1() + 1, back + 1, b.x2() - 1, b.z2() - 1, 6);
		Block[] goods = {Blocks.MELON, Blocks.PUMPKIN, Blocks.HAY_BLOCK, Blocks.DRIED_KELP_BLOCK, Blocks.CHEST, Blocks.BARREL, Blocks.PACKED_ICE, Blocks.HONEYCOMB_BLOCK, Blocks.BROWN_MUSHROOM_BLOCK};
		for (int x = b.x1() + 2; x <= b.x2() - 2; x += 3) {
			if (x == mx || x == mx + 1) {
				continue;
			}
			for (int z = back + 3; z <= b.z2() - 6; z++) {
				Block g = goods[(z / 3 + x) % goods.length];
				k.put(x, 1, z, g == Blocks.BARREL && z % 3 != 0 ? Blocks.CHEST : g);
				k.put(x, 2, z, Kit.slab(Blocks.SMOOTH_STONE_SLAB, false));
			}
		}
		for (int x = b.x1() + 3; x <= mx - 3; x += 3) { // tills
			k.put(x, 1, b.z2() - 3, Blocks.SMOOTH_QUARTZ);
			k.put(x, 1, b.z2() - 2, Blocks.BLACK_CONCRETE);
			k.villager(x + 1, 1, b.z2() - 3);
		}
		k.put(b.x2() - 1, 1, back + 1, Blocks.COMPOSTER);
		k.put(b.x1() + 1, 1, back + 1, Blocks.SMOKER);
		k.put(b.x2() - 1, 1, b.z2() - 1, Blocks.BARREL);
		k.sign(mx + 3, 4, b.z2() + 1, S, "supermarket", true);
		for (int x = mx - 4; x <= mx + 5; x++) {
			k.set(x, 5, b.z2() + 1, Kit.slab(Blocks.SMOOTH_QUARTZ_SLAB, false));
		}
		k.ladder(b.x2() + 1 < l.w() ? b.x2() + 1 : b.x2(), 1, 8, b.z1() + 2, E);
		k.roofscape(b, 7, true);
		return k.build();
	}

	static Model school(Lot l) {
		Rooms k = rooms(l, 24);
		k.wood(3);
		pave(k, Blocks.SMOOTH_STONE, Blocks.STONE_BRICKS);
		Box b = new Box(1, 1, l.w() - 2, Math.min(l.d() - 7, 21));
		int cx = b.mx();
		Wall w = k.punched(Blocks.BRICKS, Blocks.SMOOTH_QUARTZ, Blocks.GLASS_PANE, 3, 1, 2, 3);
		int roof = shell(k, b, cx, 2, w, w, Blocks.BIRCH_PLANKS, Blocks.BRICKS);
		k.entrance(b.mx(), b.z2(), true, k.st.door);
		Towers.spine(k, b, cx, 0, HALL, 9, false, Room.CLASS, Room.KITCHEN, Room.CLASS, Room.LOCKERS);
		Towers.spine(k, b, cx, HALL, H, 9, false, Room.CLASS, Room.READING, Room.CLASS, Room.OFFICE);
		k.villager(cx, 1, b.z2() - 2);
		k.villager(cx, HALL + 1, b.z2() - 2);
		Towers.hut(k, b, cx, roof, H, Blocks.BRICKS);
		k.roofscape(b, roof, false);
		k.sign(b.mx() + 3, 3, b.z2() + 1, S, "school", true);
		// the schoolyard
		int z1 = b.z2() + 3;
		if (l.d() - z1 > 3) {
			k.set(4, 1, z1 + 1, Blocks.TARGET);
			k.lampPost(1, 1, l.d() - 1);
			k.lampPost(l.w() - 2, 1, l.d() - 1);
			k.tree(5, l.d() - 3);
			k.tree(l.w() - 6, l.d() - 3);
			for (int x = b.mx() + 6; x < b.mx() + 11 && x < l.w() - 2; x++) { // hopscotch
				k.set(x, 0, z1 + 1, x % 2 == 0 ? Blocks.YELLOW_CONCRETE : Blocks.WHITE_CONCRETE);
			}
		}
		return k.build();
	}

	static Model observatory(Lot l) {
		Rooms k = rooms(l, 34);
		k.wood(2);
		pave(k, Blocks.POLISHED_DIORITE, Blocks.STONE_BRICKS);
		Box b = new Box(1, 1, l.w() - 2, Math.min(l.d() - 4, l.w() - 2));
		int cx = corridorLeft(b);
		Wall w = k.piers(Blocks.STONE_BRICKS, Blocks.POLISHED_ANDESITE, Blocks.GLASS_PANE, 4, 2);
		int roof = shell(k, b, cx, 2, w, w, Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS);
		k.entrance(b.mx(), b.z2(), true, k.st.door);
		Towers.open(k, b, cx, 0, HALL, Room.READING);
		Towers.open(k, b, cx, HALL, H, Room.LAB);
		k.mark(Model.Mark.BASE_LAB, b.x1() + 1, HALL + 1, b.z1() + 6, b.w() - 2, H - 1, b.z2() - b.z1() - 6);
		k.villager(b.mx(), HALL + 1, b.z2() - 1);
		Towers.hut(k, b, cx, roof, H, Blocks.STONE_BRICKS);
		int foot = b.z1() + 1 + Draft.run(H);
		int r = Math.min(6, (b.z2() - foot - 2) / 2);
		int mz = b.z2() - r - 1;
		int mx = b.mx();
		dome(k, mx, roof + 1, mz, r, Blocks.OXIDIZED_CUT_COPPER, Blocks.WEATHERED_CUT_COPPER, Blocks.OXIDIZED_COPPER);
		// the slit and the telescope looking out of it
		for (int i = 2; i <= r; i++) {
			k.fill(mx, roof + 1 + i, mz, mx, roof + 1 + i, mz + r, Kit.AIR);
		}
		for (int i = 0; i <= r + 1; i++) {
			k.set(mx, roof + 2 + i, mz - 1 + i, i > r - 1 ? Blocks.LIGHT_BLUE_STAINED_GLASS : Blocks.CUT_COPPER);
		}
		k.set(mx, roof + 1, mz - 1, Blocks.IRON_BLOCK);
		k.set(mx + 2, roof + 1, mz, Blocks.SEA_LANTERN);
		k.doorway(mx - 1, roof + 1, mz - r, N, null, false);
		k.sign(b.mx() + 3, 3, b.z2() + 1, S, "observatory", true);
		k.lampPost(1, 1, l.d() - 1);
		k.lampPost(l.w() - 2, 1, l.d() - 1);
		return k.build();
	}
}
