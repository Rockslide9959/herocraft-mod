package com.projecthero.mod.city.big;

import com.projecthero.mod.city.big.Draft.Box;
import com.projecthero.mod.city.big.Draft.Wall;
import com.projecthero.mod.city.big.Rooms.Room;
import com.projecthero.mod.city.big.Rooms.Shop;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Everything built floor upon floor: skyscrapers, flats, the hotel, the laboratories. Every floor can be walked into. */
final class Towers {
	private static final Direction S = Direction.SOUTH, N = Direction.NORTH, E = Direction.EAST, W = Direction.WEST;
	/** Height of an ordinary storey, and of the ground floor and the cellar. */
	static final int H = 4;
	static final int HALL = 5;

	private Towers() {
	}

	/** The column where the corridor and the stairs of a building start; narrow buildings have them along the left wall. */
	static int corridor(Box b) {
		return b.w() < 16 ? b.x1() + 1 : b.mx();
	}

	/**
	 * A storey with a corridor from front to back (ending in the stairs) and rooms on both sides of it.
	 *
	 * @param cx    the corridor's first column (it is two wide)
	 * @param homes each room is a flat somebody lives in
	 */
	static void spine(Rooms k, Box b, int cx, int y, int h, int roomLength, boolean homes, Room... kinds) {
		int foot = b.z1() + 1 + Draft.run(Math.max(h, HALL));
		int top = y + h - 1;
		for (int z = foot + 1; z <= b.z2() - 1; z += 6) {
			k.lamp(cx, top, z);
		}
		k.lamp(cx + 1, top, foot);
		int n = 0;
		for (int side = 0; side < 2; side++) {
			int x1 = side == 0 ? b.x1() + 1 : cx + 3;
			int x2 = side == 0 ? cx - 2 : b.x2() - 1;
			if (x2 - x1 < 1) {
				continue;
			}
			int wx = side == 0 ? cx - 1 : cx + 2;
			k.fill(wx, y + 1, b.z1() + 1, wx, top, b.z2() - 1, k.st.inner);
			int len = b.z2() - b.z1() - 1;
			int rooms = Math.max(1, (len + 2) / (roomLength + 1));
			int z = b.z1() + 1;
			for (int r = 0; r < rooms; r++) {
				int z2 = r == rooms - 1 ? b.z2() - 1 : b.z1() + (len + 1) * (r + 1) / rooms - 1;
				if (r < rooms - 1) {
					k.fill(x1, y + 1, z2 + 1, x2, top, z2 + 1, k.st.inner);
				}
				int dz = Math.min(z2, Math.max(foot + 1, (z + z2) / 2));
				k.doorway(wx, y + 1, dz, side == 0 ? E : W, k.st.door, side == 0);
				Room kind = kinds[n++ % kinds.length];
				if (homes && kind != Room.STORE) {
					k.villager(side == 0 ? x2 : x1, y + 1, dz);
				}
				k.furnish(kind, x1, z, x2, z2, y + 1, top);
				z = z2 + 2;
			}
		}
	}

	/** A storey without rooms: columns, desks, and the stairs behind a wall. */
	static void open(Rooms k, Box b, int cx, int y, int h, Room kind) {
		int foot = b.z1() + 1 + Draft.run(Math.max(h, HALL));
		int top = y + h - 1;
		int x1 = Math.max(b.x1() + 1, cx - 1);
		if (x1 == cx - 1) {
			k.fill(x1, y + 1, b.z1() + 1, x1, top, foot, k.st.inner);
		}
		k.fill(cx + 2, y + 1, b.z1() + 1, cx + 2, top, foot, k.st.inner);
		k.lamp(cx + 1, top, foot);
		k.keep(cx - 1, y + 1, foot + 1, cx + 2, foot + 2);
		k.furnish(kind, b.x1() + 1, foot + 1, b.x2() - 1, b.z2() - 1, y + 1, top);
		if (cx - 2 > b.x1() + 2) {
			int dz = foot - 1;
			k.furnish(y > HALL ? Room.LOCKERS : Room.STORE, b.x1() + 1, b.z1() + 1, cx - 2, foot - 1, y + 1, top);
			k.fill(b.x1() + 1, y + 1, foot, cx - 2, top, foot, k.st.inner);
			k.doorway(cx - 3, y + 1, foot, S, k.st.door, false);
		}
		if (cx + 3 < b.x2() - 2) {
			k.furnish(Room.BATH, cx + 3, b.z1() + 1, b.x2() - 1, foot - 1, y + 1, top);
			k.fill(cx + 3, y + 1, foot, b.x2() - 1, top, foot, k.st.inner);
			k.doorway(cx + 4, y + 1, foot, S, k.st.door, false);
		}
	}

	/** The entrance hall: a desk, seats, columns, the stairs at the back. */
	static void hall(Rooms k, Box b, int cx, boolean cellar) {
		int foot = b.z1() + 1 + Draft.run(HALL);
		int mx = b.mx();
		k.keep(mx, 1, foot + 1, mx + 1, b.z2());
		k.keep(cx, 1, foot, cx + 1, foot + 2);
		// the desk stands beside the way in
		int dx = Math.min(b.x2() - 5, mx + 4);
		int dz = Math.min(b.z2() - 4, foot + 5);
		if (b.w() > 14 && dz > foot + 2) {
			for (int x = dx; x < dx + 3; x++) {
				k.put(x, 1, dz, Blocks.SMOOTH_QUARTZ);
			}
			k.put(dx + 1, 1, dz - 1, k.seat(S));
			k.put(dx, 2, dz, Kit.trap(Blocks.IRON_TRAPDOOR, S, false, true));
		}
		open(k, b, cx, 0, HALL, Room.LOBBY);
		for (int z = foot + 3; z < b.z2() - 2; z += 5) {
			for (int x : new int[] {b.x1() + 4, b.x2() - 4}) {
				if (b.w() > 17 && k.canPut(x, 1, z)) {
					k.fill(x, 1, z, x, HALL - 1, z, Blocks.QUARTZ_PILLAR);
				}
			}
		}
	}

	/** A cellar under the whole house, mostly empty: crates along the walls and room for something secret. */
	static void cellar(Rooms k, Box b, int cx) {
		k.plate(b, -HALL, Blocks.POLISHED_DEEPSLATE);
		Wall stone = (side, t, len, row, h) -> Blocks.DEEPSLATE_BRICKS.defaultBlockState();
		k.storey(b, -HALL, HALL, stone, Blocks.STONE_BRICKS);
		int foot = b.z1() + 1 + Draft.run(HALL);
		k.stairs(cx, foot, -1, -HALL, HALL, 1, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICKS);
		k.afterGround = () -> k.stairs(cx, foot, -1, -HALL, HALL, 1, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICKS);
		boolean m = k.st.modern;
		k.st.modern = false;
		if (cx - 1 > b.x1()) {
			k.fill(cx - 1, 1 - HALL, b.z1() + 1, cx - 1, -1, foot, Blocks.STONE_BRICKS);
			k.furnish(Room.CELLAR, b.x1() + 1, b.z1() + 1, cx - 2, foot, 1 - HALL, -1);
		}
		k.fill(cx + 2, 1 - HALL, b.z1() + 1, cx + 2, -1, foot, Blocks.STONE_BRICKS);
		k.furnish(Room.STORE, cx + 3, b.z1() + 1, b.x2() - 1, foot, 1 - HALL, -1);
		for (int z = foot + 3; z < b.z2() - 1; z += 5) {
			for (int x = b.x1() + 5; x < b.x2() - 2; x += 5) {
				if (x < cx || x > cx + 1) {
					k.fill(x, 1 - HALL, z, x, -1, z, Blocks.STONE_BRICKS);
				}
			}
		}
		k.furnish(Room.STORE, b.x1() + 1, foot + 1, b.x2() - 1, b.z2() - 1, 1 - HALL, -1);
		k.st.modern = m;
		k.mark(Model.Mark.BASE_BASEMENT, b.x1() + 1, 1 - HALL, foot + 1, b.w() - 2, HALL - 1, b.z2() - foot - 1);
	}

	/** The little house over the stairs on a roof. */
	static void hut(Rooms k, Box b, int cx, int y, int h, Block wall) {
		int foot = b.z1() + 1 + Draft.run(h);
		Box o = new Box(cx - 1, b.z1(), cx + 2, foot + 1);
		k.walls(o.x1(), y + 1, o.z1(), o.x2(), y + 3, o.z2(), wall);
		k.fill(o.x1(), y + 4, o.z1(), o.x2(), y + 4, o.z2(), wall);
		k.stairRail(cx, foot, -1, y - h, h, 1, Blocks.IRON_BARS);
		k.doorway(cx + 1, y + 1, o.z2(), S, k.st.door, false);
		k.set(cx, y + 3, foot, k.st.modern ? Kit.facing(Blocks.END_ROD, Direction.DOWN) : Kit.hanging(Blocks.LANTERN));
		k.set(cx, y + 3, o.z2() + 1, Blocks.WALL_TORCH.defaultBlockState().setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, S));
		k.keep(cx - 1, y + 1, o.z2() + 1, cx + 2, o.z2() + 3);
	}

	/** The paved edge between a tower and the street. */
	private static void apron(Rooms k, Box b, Block stone) {
		for (int z = 0; z < k.d; z++) {
			for (int x = 0; x < k.w; x++) {
				if (x < b.x1() || x > b.x2() || z < b.z1() || z > b.z2()) {
					k.set(x, 0, z, stone);
				}
			}
		}
		for (int x = b.x1() + 1; x < b.x2(); x++) {
			if (Math.abs(x - b.mx()) > 3 && x % 4 != 0 && b.z2() + 1 < k.d) {
				k.set(x, 1, b.z2() + 1, Kit.leaves(Blocks.FLOWERING_AZALEA_LEAVES));
			}
		}
	}

	private record Look(Wall wall, Block band, Block apron, Block glow) {
	}

	private static Look look(Rooms k, int kind) {
		return switch (kind) {
			case 0 -> new Look(k.curtain(Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.WHITE_CONCRETE, Blocks.WHITE_CONCRETE, 4), Blocks.WHITE_CONCRETE, Blocks.POLISHED_DIORITE, Blocks.SEA_LANTERN);
			case 1 -> new Look(k.piers(Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.GLASS_PANE, 3, 1), Blocks.CHISELED_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.OCHRE_FROGLIGHT);
			case 2 -> new Look(k.punched(Blocks.BRICKS, Blocks.SMOOTH_SANDSTONE, Blocks.GLASS_PANE, 2, 2, 2, 3), Blocks.SMOOTH_SANDSTONE, Blocks.STONE_BRICKS, Blocks.OCHRE_FROGLIGHT);
			case 3 -> new Look(k.ribbon(Blocks.WHITE_CONCRETE, Blocks.GRAY_STAINED_GLASS, 2, 3), Blocks.WHITE_CONCRETE, Blocks.POLISHED_ANDESITE, Blocks.SEA_LANTERN);
			case 4 -> new Look(k.piers(Blocks.GRAY_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.GRAY_STAINED_GLASS, 4, 1), Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE, Blocks.SEA_LANTERN);
			case 5 -> new Look(k.piers(Blocks.QUARTZ_PILLAR, Blocks.SMOOTH_QUARTZ, Blocks.BLUE_STAINED_GLASS, 3, 1), Blocks.QUARTZ_BRICKS, Blocks.SMOOTH_QUARTZ, Blocks.PEARLESCENT_FROGLIGHT);
			case 6 -> new Look(k.curtain(Blocks.CYAN_STAINED_GLASS, Blocks.LIGHT_GRAY_CONCRETE, Blocks.CYAN_TERRACOTTA, 5), Blocks.LIGHT_GRAY_CONCRETE, Blocks.POLISHED_ANDESITE, Blocks.VERDANT_FROGLIGHT);
			default -> new Look(k.punched(Blocks.TERRACOTTA, Blocks.STONE_BRICKS, Blocks.GLASS_PANE, 2, 1, 1, 3), Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.OCHRE_FROGLIGHT);
		};
	}

	static Model skyscraper(Lot l) {
		int floors = l.floors();
		Rooms k = new Rooms(l, 6, HALL + floors * H + 34);
		java.util.Arrays.fill(k.openSide, true);
		k.st.modern = true;
		int kind = k.rng.below(8);
		Look look = look(k, kind);
		Block solid = look.band;
		Box b = new Box(1, 1, l.w() - 2, l.d() - 2);
		int cx = corridor(b);
		apron(k, b, look.apron);
		cellar(k, b, cx);
		Wall ground = (side, t, len, row, h) -> {
			int m = Math.min(t, len - 1 - t);
			return (row == 0 || row == h - 1 || m % 4 == 0 ? solid : Blocks.GLASS).defaultBlockState();
		};
		k.storey(b, 0, HALL, ground, k.rng.pick(Blocks.POLISHED_ANDESITE, Blocks.SMOOTH_QUARTZ, Blocks.POLISHED_DIORITE));
		int steps = kind == 0 || kind == 3 || kind == 6 ? k.rng.below(2) : k.rng.range(1, 3);
		int[] at = new int[steps];
		for (int i = 0; i < steps; i++) {
			at[i] = floors * (steps == 1 ? 75 : 55 + 17 * i) / 100;
		}
		int homes = Math.min(4, Math.max(1, floors / 6));
		boolean pent = k.rng.chance(0.6);
		int y = HALL;
		Box c = b;
		// the shells first, then the stairs, then what is in the rooms
		Box[] boxes = new Box[floors];
		for (int f = 0; f < floors; f++) {
			for (int s : at) {
				if (s == f && c.w() > 15 && c.d() > 15) {
					Box in = new Box(c.x1() + 2, c.z1(), c.x2() - 2, c.z2() - 2);
					k.flat(c, y, Blocks.SMOOTH_STONE, solid);
					// green terraces where the tower steps back
					for (int z = c.z1() + 1; z < c.z2(); z++) {
						k.set(c.x1() + 1, y + 1, z, Kit.leaves(k.rng.chance(0.5) ? Blocks.AZALEA_LEAVES : Blocks.FLOWERING_AZALEA_LEAVES));
						k.set(c.x2() - 1, y + 1, z, Kit.leaves(k.rng.chance(0.5) ? Blocks.AZALEA_LEAVES : Blocks.FLOWERING_AZALEA_LEAVES));
					}
					c = in;
				}
			}
			boxes[f] = c;
			k.storey(c, y, H, look.wall, k.st.floor);
			y += H;
		}
		int roof = y;
		k.flat(c, roof, Blocks.SMOOTH_STONE, solid);
		k.stairs(cx, b.z1() + 1 + Draft.run(HALL), -1, 0, HALL, 1, Blocks.QUARTZ_STAIRS, Blocks.SMOOTH_QUARTZ);
		y = HALL;
		for (int f = 0; f < floors; f++) {
			k.stairs(cx, b.z1() + 1 + Draft.run(H), -1, y, H, 1, Blocks.QUARTZ_STAIRS, Blocks.SMOOTH_QUARTZ);
			y += H;
		}
		k.entrance(b.mx(), b.z2(), true, k.st.door);
		hall(k, b, cx, true);
		k.sign(b.mx() + 3, 3, b.z2() + 1, S, "tower" + (1 + k.rng.below(6)), true);
		y = HALL;
		int glow = k.rng.below(3);
		for (int f = 0; f < floors; f++) {
			Box i = boxes[f];
			boolean top = f == floors - 1;
			if (top && pent) {
				penthouse(k, i, cx, y);
			} else if (f >= floors - 1 - homes) {
				spine(k, i, cx, y, H, 6, true, Room.FLAT);
			} else {
				switch (k.rng.below(5)) {
					case 0, 1 -> open(k, i, cx, y, H, Room.OPEN_OFFICE);
					case 2 -> spine(k, i, cx, y, H, 7, false, Room.OFFICE, Room.MEETING, Room.OFFICE, Room.ARCHIVE);
					case 3 -> spine(k, i, cx, y, H, 9, false, Room.OPEN_OFFICE, Room.MEETING);
					default -> spine(k, i, cx, y, H, 7, false, k.rng.chance(0.3) ? Room.SERVER : Room.OFFICE, Room.OFFICE, Room.KITCHEN, Room.OFFICE);
				}
			}
			y += H;
		}
		hut(k, c, cx, roof, H, solid);
		// the crown
		Box r = c;
		if (kind == 1 || kind == 5 || kind == 4) {
			for (int x = r.x1(); x <= r.x2(); x += 3) {
				k.fill(x, roof + 2, r.z2(), x, roof + 3, r.z2(), solid);
			}
			for (int z = r.z1(); z <= r.z2(); z += 3) {
				k.fill(r.x1(), roof + 2, z, r.x1(), roof + 3, z, solid);
				k.fill(r.x2(), roof + 2, z, r.x2(), roof + 3, z, solid);
			}
		}
		for (int[] p : new int[][] {{r.x1(), r.z1()}, {r.x2(), r.z1()}, {r.x1(), r.z2()}, {r.x2(), r.z2()}}) {
			k.set(p[0], roof + 2, p[1], look.glow);
		}
		int foot = r.z1() + 9;
		if (r.w() >= 14 && r.z2() - foot >= 10 && k.rng.chance(0.45)) {
			helipad(k, r.mx(), roof, r.z2() - 6);
		} else if (k.rng.chance(0.6)) {
			int mx = r.mx();
			int mz = Math.max(foot + 1, r.mz() + 2);
			int s = Math.min(3, Math.min(mx - r.x1() - 2, r.z2() - mz - 2));
			for (int q = 0; q <= Math.max(0, s); q++) {
				int o = Math.max(0, s) - q;
				k.fill(mx - o, roof + 1 + q * 2, mz - o, mx + o, roof + 2 + q * 2, mz + o, q % 2 == 0 ? solid : look.apron);
				if (o > 0) {
					k.set(mx - o, roof + 2 + q * 2, mz + o, look.glow);
					k.set(mx + o, roof + 2 + q * 2, mz + o, look.glow);
				}
			}
			k.mast(mx, roof + 3 + Math.max(0, s) * 2, mz, k.rng.range(9, 15));
			k.roofscape(r, roof, true);
		} else {
			k.roofscape(r, roof, true);
		}
		return k.build();
	}

	static void helipad(Rooms k, int mx, int y, int mz) {
		for (int a = -4; a <= 4; a++) {
			for (int b = -4; b <= 4; b++) {
				int q = a * a + b * b;
				if (q <= 20) {
					boolean letter = Math.abs(a) == 1 && Math.abs(b) <= 2 || a == 0 && b == 0;
					k.set(mx + a, y, mz + b, letter ? Blocks.WHITE_CONCRETE : q > 13 ? Blocks.YELLOW_CONCRETE : Blocks.GRAY_CONCRETE);
					k.keep(mx + a, y + 1, mz + b);
				}
			}
		}
		for (int[] c : new int[][] {{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
			k.set(mx + c[0], y, mz + c[1], Blocks.SEA_LANTERN);
		}
	}

	/** The top floor as one grand flat with a view, big enough to hide something in. */
	private static void penthouse(Rooms k, Box b, int cx, int y) {
		int foot = b.z1() + 1 + Draft.run(HALL);
		int top = y + H - 1;
		k.fill(cx - 1, y + 1, b.z1() + 1, cx - 1, top, foot, k.st.inner);
		k.fill(cx + 2, y + 1, b.z1() + 1, cx + 2, top, foot, k.st.inner);
		k.lamp(cx + 1, top, foot);
		k.keep(cx - 1, y + 1, foot + 1, cx + 2, foot + 2);
		if (cx - 2 > b.x1() + 1) {
			k.fill(b.x1() + 1, y + 1, foot, cx - 2, top, foot, k.st.inner);
			k.doorway(cx - 2, y + 1, foot, S, k.st.door, false);
			k.furnish(Room.SUITE, b.x1() + 1, b.z1() + 1, cx - 2, foot - 1, y + 1, top);
		}
		k.fill(cx + 3, y + 1, foot, b.x2() - 1, top, foot, k.st.inner);
		k.doorway(cx + 3, y + 1, foot, S, k.st.door, false);
		k.furnish(Room.BATH, cx + 3, b.z1() + 1, b.x2() - 1, foot - 1, y + 1, top);
		k.furnish(Room.LIVING, b.x1() + 1, foot + 1, b.x2() - 1, b.z2() - 1, y + 1, top);
		k.furnish(Room.KITCHEN, b.x1() + 1, foot + 1, b.x2() - 1, b.z2() - 1, y + 1, top);
		k.villager(cx, y + 1, foot + 1);
		k.mark(Model.Mark.BASE_PENTHOUSE, b.x1() + 1, y + 1, foot + 1, b.w() - 2, H - 1, b.z2() - foot - 1);
	}

	/** Flats: five to eight floors of brick or plaster, shops at street level. */
	static Model midrise(Lot l) {
		int floors = l.floors();
		Rooms k = new Rooms(l, 6, HALL + floors * H + 12);
		int deep = Math.min(l.d() - 1, 24);
		Box b = new Box(0, l.d() - 1 - deep, l.w() - 1, l.d() - 2);
		Block wall = k.rng.pick(Blocks.BRICKS, Blocks.SMOOTH_SANDSTONE, Blocks.TERRACOTTA, Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.MUD_BRICKS, Blocks.BRICKS, Blocks.YELLOW_TERRACOTTA, Blocks.ORANGE_TERRACOTTA);
		Block trim = wall == Blocks.WHITE_CONCRETE ? Blocks.LIGHT_GRAY_CONCRETE : k.rng.pick(Blocks.SMOOTH_QUARTZ, Blocks.SMOOTH_SANDSTONE, Blocks.STONE_BRICKS);
		int cx = corridor(b);
		cellar(k, b, cx);
		k.fill(0, 0, l.d() - 1, l.w() - 1, 0, l.d() - 1, Blocks.POLISHED_ANDESITE);
		Shop kind = k.rng.pick(Shop.values());
		Wall front = (side, t, len, row, h) -> {
			int m = Math.min(t, len - 1 - t);
			boolean win = side == 0 && row > 0 && row < 4 && m > 0 && m % 5 != 0;
			return (win ? Blocks.GLASS_PANE : row == 0 || row == 4 || m == 0 ? trim : wall).defaultBlockState();
		};
		k.storey(b, 0, HALL, front, Blocks.POLISHED_ANDESITE);
		Wall up = switch (k.rng.below(3)) {
			case 0 -> k.punched(wall, trim, Blocks.GLASS_PANE, 2, 2, 2, 3);
			case 1 -> k.punched(wall, trim, Blocks.GLASS_PANE, 1, 2, 1, 3);
			default -> k.punched(wall, trim, Blocks.GLASS_PANE, 3, 2, 2, 3);
		};
		// party walls stay blank, even above lower neighbours
		int y = HALL;
		for (int f = 0; f < floors; f++) {
			k.storey(b, y, H, up, k.st.floor);
			y += H;
		}
		int roof = y;
		k.flat(b, roof, Blocks.SMOOTH_STONE, wall);
		k.fill(b.x1(), roof + 1, b.z2(), b.x2(), roof + 1, b.z2(), trim);
		int foot5 = b.z1() + 1 + Draft.run(HALL);
		k.stairs(cx, foot5, -1, 0, HALL, 1, k.st.stair, k.st.floor);
		y = HALL;
		for (int f = 0; f < floors; f++) {
			k.stairs(cx, b.z1() + 1 + Draft.run(H), -1, y, H, 1, k.st.stair, k.st.floor);
			y += H;
		}
		// the way to the stairs runs beside the shop
		int wx = cx + 2;
		int shopX = wx + 1;
		k.fill(wx, 1, b.z1() + 1, wx, HALL - 1, b.z2() - 1, k.st.inner);
		k.entrance(cx, b.z2(), false, k.st.door);
		k.set(cx + 1, 1, b.z2(), trim);
		for (int z = foot5; z < b.z2(); z += 6) {
			k.lamp(cx, HALL - 1, z);
		}
		int sx = Math.min(b.x2() - 2, shopX + 2);
		k.doorway(sx, 1, b.z2(), S, k.st.door, false);
		k.mark(Model.Mark.DOOR, sx, 1, b.z2());
		k.doorway(wx, 1, foot5 + 1, E, k.st.door, false);
		k.shop(kind, shopX, foot5 + 1, b.x2() - 1, b.z2() - 1, 1, HALL - 1);
		k.fill(shopX, 1, foot5, b.x2() - 1, HALL - 1, foot5, k.st.inner);
		k.doorway(shopX + 1, 1, foot5, S, k.st.door, false);
		k.furnish(Room.STORE, shopX, b.z1() + 1, b.x2() - 1, foot5 - 1, 1, HALL - 1);
		if (cx - 2 > b.x1() + 1) {
			Shop other = k.rng.pick(Shop.values());
			k.fill(cx - 1, 1, b.z1() + 1, cx - 1, HALL - 1, b.z2() - 1, k.st.inner);
			k.doorway(b.x1() + 3, 1, b.z2(), S, k.st.door, true);
			k.mark(Model.Mark.DOOR, b.x1() + 3, 1, b.z2());
			k.shop(other, b.x1() + 1, b.z1() + 1, cx - 2, b.z2() - 1, 1, HALL - 1);
			k.sign(b.x1() + 5, 3, b.z2() + 1, S, other.key(), true);
		}
		k.sign(sx + 1, 3, b.z2() + 1, S, kind.key(), true);
		Block[] a = k.rng.pick(new Block[][] {{Blocks.QUARTZ_SLAB, Blocks.CRIMSON_SLAB}, {Blocks.QUARTZ_SLAB, Blocks.WARPED_SLAB}, {Blocks.QUARTZ_SLAB, Blocks.DARK_PRISMARINE_SLAB}, {Blocks.BIRCH_SLAB, Blocks.ACACIA_SLAB}});
		for (int x = 0; x < l.w(); x++) {
			if (x != cx && x != cx + 1) {
				k.set(x, 4, l.d() - 1, Kit.slab(a[x & 1], false));
			}
		}
		y = HALL;
		for (int f = 0; f < floors; f++) {
			spine(k, b, cx, y, H, 7, true, Room.FLAT);
			// balconies on every other floor
			if (f % 2 == 1 && b.w() > 14) {
				for (int bx : new int[] {b.x1() + 3, b.x2() - 5}) {
					for (int x = bx; x < bx + 3; x++) {
						k.set(x, y, l.d() - 1, Kit.slab(Blocks.SMOOTH_STONE_SLAB, true));
						k.set(x, y + 1, l.d() - 1, Blocks.IRON_BARS);
					}
				}
			}
			y += H;
		}
		hut(k, b, cx, roof, H, wall);
		k.roofscape(b, roof, false);
		if (l.w() > 14) {
			k.tank(b.x1() + 3, roof + 1, b.z2() - 7);
		}
		Block yard = k.rng.pick(Blocks.STONE, Blocks.ANDESITE, Blocks.GRASS_BLOCK);
		if (b.z1() > 0) {
			k.fill(0, 0, 0, l.w() - 1, 0, b.z1() - 1, yard);
			k.put(1, 1, b.z1() - 1, Blocks.COMPOSTER);
			k.put(2, 1, b.z1() - 1, Blocks.BARREL);
			k.lampPost(l.w() - 2, 1, 0);
			if (b.z1() > 5) {
				k.tree(l.w() / 2, 2);
			}
		}
		return k.build();
	}

	static Model hotel(Lot l) {
		int floors = l.floors();
		Rooms k = new Rooms(l, 6, HALL + floors * H + 20);
		java.util.Arrays.fill(k.openSide, true);
		k.wood(2);
		k.st.carpet = Blocks.RED_CARPET;
		k.st.bed = Blocks.RED_BED;
		Box b = new Box(1, 1, l.w() - 2, l.d() - 3);
		int cx = corridor(b);
		apron(k, b, Blocks.POLISHED_GRANITE);
		cellar(k, b, cx);
		Wall w = k.punched(Blocks.CUT_SANDSTONE, Blocks.SMOOTH_QUARTZ, Blocks.GLASS_PANE, 2, 1, 1, 3);
		k.storey(b, 0, HALL, k.punched(Blocks.SMOOTH_QUARTZ, Blocks.CHISELED_QUARTZ_BLOCK, Blocks.GLASS_PANE, 3, 1, 1, 3), Blocks.POLISHED_GRANITE);
		for (int f = 0; f < floors; f++) {
			k.storey(b, HALL + f * H, H, w, k.st.floor);
		}
		int roof = HALL + floors * H;
		k.flat(b, roof, Blocks.SMOOTH_STONE, Blocks.SMOOTH_QUARTZ);
		k.stairs(cx, b.z1() + 1 + Draft.run(HALL), -1, 0, HALL, 1, k.st.stair, k.st.floor);
		for (int f = 0; f < floors; f++) {
			k.stairs(cx, b.z1() + 1 + Draft.run(H), -1, HALL + f * H, H, 1, k.st.stair, k.st.floor);
		}
		k.entrance(b.mx(), b.z2(), true, k.st.door);
		hall(k, b, cx, true);
		k.rug(b.mx(), 1, b.z1() + 8, b.mx() + 1, b.z2() - 1, Blocks.RED_CARPET);
		// canopy over the door
		for (int x = b.mx() - 2; x <= b.mx() + 3; x++) {
			k.set(x, 4, b.z2() + 1, Blocks.RED_WOOL);
			k.set(x, 4, b.z2() + 2, Blocks.RED_WOOL);
		}
		k.fill(b.mx() - 2, 1, b.z2() + 2, b.mx() - 2, 3, b.z2() + 2, Blocks.QUARTZ_PILLAR);
		k.fill(b.mx() + 3, 1, b.z2() + 2, b.mx() + 3, 3, b.z2() + 2, Blocks.QUARTZ_PILLAR);
		k.sign(b.mx() + 5, 3, b.z2() + 1, S, "hotel", true);
		for (int f = 0; f < floors; f++) {
			int y = HALL + f * H;
			if (f == 0) {
				open(k, b, cx, y, H, Room.RESTAURANT);
			} else if (f == floors - 1) {
				penthouse(k, b, cx, y);
			} else {
				spine(k, b, cx, y, H, 5, false, Room.HOTEL);
				k.rug(cx, y + 1, b.z1() + 6, cx + 1, b.z2() - 1, Blocks.RED_CARPET);
				if (f % 2 == 1) {
					k.villager(cx, y + 1, b.z2() - 1);
				}
			}
		}
		hut(k, b, cx, roof, H, Blocks.SMOOTH_QUARTZ);
		// a big lit crown
		for (int x = b.x1() + 2; x <= b.x2() - 2; x++) {
			k.set(x, roof + 2, b.z2(), x % 2 == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.GOLD_BLOCK);
		}
		k.roofscape(b, roof, false);
		return k.build();
	}

	static Model labTower(Lot l) {
		int floors = l.floors();
		Rooms k = new Rooms(l, 6, HALL + floors * H + 24);
		java.util.Arrays.fill(k.openSide, true);
		k.st.modern = true;
		k.wood(3);
		k.st.floor = Blocks.SMOOTH_QUARTZ;
		Box b = new Box(1, 1, l.w() - 2, l.d() - 2);
		int cx = corridor(b);
		apron(k, b, Blocks.POLISHED_DIORITE);
		cellar(k, b, cx);
		Wall w = (side, t, len, row, h) -> {
			int m = Math.min(t, len - 1 - t);
			return (m < 2 ? Blocks.WHITE_CONCRETE : row == 0 ? Blocks.LIGHT_BLUE_CONCRETE : m % 5 == 1 ? Blocks.IRON_BLOCK : Blocks.LIGHT_BLUE_STAINED_GLASS).defaultBlockState();
		};
		k.storey(b, 0, HALL, w, Blocks.POLISHED_DIORITE);
		for (int f = 0; f < floors; f++) {
			k.storey(b, HALL + f * H, H, w, k.st.floor);
		}
		int roof = HALL + floors * H;
		k.flat(b, roof, Blocks.SMOOTH_STONE, Blocks.WHITE_CONCRETE);
		k.stairs(cx, b.z1() + 1 + Draft.run(HALL), -1, 0, HALL, 1, Blocks.QUARTZ_STAIRS, Blocks.SMOOTH_QUARTZ);
		for (int f = 0; f < floors; f++) {
			k.stairs(cx, b.z1() + 1 + Draft.run(H), -1, HALL + f * H, H, 1, Blocks.QUARTZ_STAIRS, Blocks.SMOOTH_QUARTZ);
		}
		k.entrance(b.mx(), b.z2(), true, k.st.door);
		hall(k, b, cx, true);
		k.sign(b.mx() + 3, 3, b.z2() + 1, S, "labs", true);
		int secret = floors - 2;
		for (int f = 0; f < floors; f++) {
			int y = HALL + f * H;
			if (f == secret) {
				open(k, b, cx, y, H, Room.LAB);
				k.mark(Model.Mark.BASE_LAB, b.x1() + 1, y + 1, b.z1() + 6, b.w() - 2, H - 1, b.z2() - b.z1() - 6);
			} else {
				spine(k, b, cx, y, H, 8, false, Room.LAB, f % 3 == 1 ? Room.SERVER : Room.LAB, Room.OFFICE, Room.LAB);
			}
			if (f % 2 == 0) {
				k.villager(cx, y + 1, b.z2() - 1);
			}
		}
		hut(k, b, cx, roof, H, Blocks.WHITE_CONCRETE);
		if (l.d() >= 22) {
			helipad(k, b.mx(), roof, b.z2() - 6);
		}
		k.mast(b.x1() + 2, roof + 1, b.z1() + 2, 12);
		k.roofscape(b, roof, true);
		return k.build();
	}

	/** The smaller laboratories of the campus. */
	static Model lab(Lot l) {
		int floors = l.floors();
		Rooms k = new Rooms(l, 6, HALL + floors * H + 12);
		java.util.Arrays.fill(k.openSide, true);
		k.st.modern = true;
		k.st.floor = Blocks.SMOOTH_QUARTZ;
		Box b = new Box(1, 1, l.w() - 2, l.d() - 2);
		int cx = corridor(b);
		apron(k, b, Blocks.POLISHED_ANDESITE);
		cellar(k, b, cx);
		Block c = k.rng.pick(Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.CYAN_TERRACOTTA, Blocks.BRICKS);
		Wall w = k.ribbon(c, k.rng.pick(Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.GRAY_STAINED_GLASS, Blocks.GLASS), 1, 3);
		k.storey(b, 0, HALL, w, Blocks.POLISHED_DIORITE);
		for (int f = 0; f < floors; f++) {
			k.storey(b, HALL + f * H, H, w, k.st.floor);
		}
		int roof = HALL + floors * H;
		k.flat(b, roof, Blocks.SMOOTH_STONE, c);
		k.stairs(cx, b.z1() + 1 + Draft.run(HALL), -1, 0, HALL, 1, Blocks.QUARTZ_STAIRS, Blocks.SMOOTH_QUARTZ);
		for (int f = 0; f < floors; f++) {
			k.stairs(cx, b.z1() + 1 + Draft.run(H), -1, HALL + f * H, H, 1, Blocks.QUARTZ_STAIRS, Blocks.SMOOTH_QUARTZ);
		}
		k.entrance(b.mx(), b.z2(), true, k.st.door);
		hall(k, b, cx, true);
		for (int f = 0; f < floors; f++) {
			int y = HALL + f * H;
			if (f == floors - 1) {
				open(k, b, cx, y, H, Room.LAB);
				k.mark(Model.Mark.BASE_LAB, b.x1() + 1, y + 1, b.z1() + 6, b.w() - 2, H - 1, b.z2() - b.z1() - 6);
			} else {
				spine(k, b, cx, y, H, 7, false, Room.LAB, Room.OFFICE, Room.LAB, Room.CLASS);
			}
			k.villager(cx, y + 1, b.z2() - 1);
		}
		hut(k, b, cx, roof, H, c);
		k.roofscape(b, roof, true);
		return k.build();
	}
}
