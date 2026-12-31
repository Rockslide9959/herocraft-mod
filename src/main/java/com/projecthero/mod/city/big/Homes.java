package com.projecthero.mod.city.big;

import com.projecthero.mod.city.big.Draft.Box;
import com.projecthero.mod.city.big.Draft.Wall;
import com.projecthero.mod.city.big.Rooms.Room;
import com.projecthero.mod.city.big.Rooms.Shop;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Where people live: narrow old houses, terraces, houses with gardens, villas, and the shops with flats above. */
final class Homes {
	private static final Direction S = Direction.SOUTH, N = Direction.NORTH, E = Direction.EAST, W = Direction.WEST;

	private Homes() {
	}

	/** Timber frame: posts, beams and plaster. */
	private static Wall timber(Rooms k, Block post, Block beam, Block plaster) {
		return (side, t, len, row, h) -> {
			int m = Math.min(t, len - 1 - t);
			boolean flat = side == 0 || side == 2;
			if (row == 0) {
				return Kit.axis(beam, flat ? Direction.Axis.X : Direction.Axis.Z);
			}
			if (m == 0 || !k.openSide[side] && m % 4 == 0 || m % 4 == 0 && len > 9) {
				return post.defaultBlockState();
			}
			boolean win = k.openSide[side] && (len > 9 ? m % 4 == 2 || m % 4 == 1 && len > 12 : m >= 2 && (m - 2) % 3 < 2) && (row == 2 || row == 3 && h > 4);
			return (win ? Blocks.GLASS_PANE : plaster).defaultBlockState();
		};
	}

	/**
	 * The inside of a narrow house: a front room and a back room on every floor, stairs along the back right wall.
	 *
	 * @return the height of the plate above the last floor
	 */
	private static int narrow(Rooms k, Box b, int[] heights, Wall ground, Wall upper, boolean shopBelow, Shop shop, boolean flats) {
		int y = 0;
		int split = b.z1() + Math.max(6, b.d() / 2); // the wall between front and back
		if (b.z2() - split < 4) {
			split = b.z2() - 4;
		}
		int sx = b.x2() - 2;
		int n = heights.length;
		for (int f = 0; f < n; f++) {
			k.storey(b, y, heights[f], f == 0 ? ground : upper, f == 0 && shopBelow ? Blocks.POLISHED_ANDESITE : k.st.floor);
			y += heights[f];
		}
		int roof = y;
		y = 0;
		int run = Draft.run(4);
		int zs = b.z1() + 1 + Math.max(Draft.run(5), run); // foot of the stairs, against the back wall
		if (split <= zs) {
			split = zs + 1;
		}
		for (int f = 0; f < n - 1; f++) {
			int r = Draft.run(heights[f]);
			k.stairs(sx, b.z1() + 1 + r, -1, y, heights[f], 1, k.st.stair, k.st.floor);
			y += heights[f];
		}
		if (n > 1) {
			int last = heights[n - 2];
			k.stairRail(sx, b.z1() + 1 + Draft.run(last), -1, y - last, last, 1, k.st.fence);
		}
		y = 0;
		for (int f = 0; f < n; f++) {
			int h = heights[f];
			boolean cut = split < b.z2() - 2 && split > b.z1() + 3;
			int door = b.x1() + 1 + k.rng.below(Math.max(1, b.w() - 4));
			if (cut) {
				k.fill(b.x1() + 1, y + 1, split, b.x2() - 1, y + h - 1, split, k.st.inner);
				k.doorway(f == 0 && shopBelow ? sx : door, y + 1, split, S, f == 0 && shopBelow ? k.st.door : k.st.door, false);
			}
			int fz1 = cut ? split + 1 : b.z1() + 1;
			if (f == 0) {
				int ex = shopBelow ? b.mx() : b.x1() + 1 + (b.w() > 8 ? 1 : 0);
				k.entrance(ex, b.z2(), shopBelow && b.w() > 8, k.st.door);
				if (n > 1) {
					// a back door by the stairs
					k.doorway(b.x1() + 1, 1, b.z1(), N, k.st.door, false);
				}
			}
			int bx2 = n > 1 ? sx - 1 : b.x2() - 1;
			if (f == 0 && shopBelow) {
				k.shop(shop, b.x1() + 1, fz1, b.x2() - 1, b.z2() - 1, 1, h - 1);
				if (cut) {
					k.furnish(Room.STORE, b.x1() + 1, b.z1() + 1, bx2, split - 1, 1, h - 1);
				}
			} else if (flats) {
				k.furnish(Room.FLAT, b.x1() + 1, fz1, b.x2() - 1, b.z2() - 1, y + 1, y + h - 1);
				k.villager(b.mx(), y + 1, b.z2() - 1);
				if (cut) {
					k.furnish(Room.BATH, b.x1() + 1, b.z1() + 1, bx2, split - 1, y + 1, y + h - 1);
				}
			} else {
				Room front = f == 0 ? Room.LIVING : f == 1 ? Room.BEDROOM : Room.KIDS;
				Room back = f == 0 ? Room.KITCHEN : f == 1 ? Room.BATH : Room.STUDY;
				k.furnish(front, b.x1() + 1, fz1, b.x2() - 1, b.z2() - 1, y + 1, y + h - 1);
				if (cut) {
					k.furnish(back, b.x1() + 1, b.z1() + 1, bx2, split - 1, y + 1, y + h - 1);
				}
				if (f == 1) {
					k.villager(b.mx(), y + 1, b.z2() - 1);
				}
			}
			y += h;
		}
		return roof;
	}

	private static void backyard(Rooms k, int x1, int x2, int z1, int z2) {
		if (z2 - z1 < 1) {
			return;
		}
		int kind = k.rng.below(3);
		for (int z = z1; z <= z2; z++) {
			for (int x = x1; x <= x2; x++) {
				k.set(x, 0, z, kind == 0 ? k.rng.pick(Blocks.COBBLESTONE, Blocks.ANDESITE, Blocks.STONE) : Blocks.GRASS_BLOCK);
			}
		}
		int gate = (x1 + x2) / 2;
		for (int x = x1; x <= x2; x++) {
			if (x != gate) {
				k.set(x, 1, z1, k.st.fence);
			}
		}
		k.fill(x1, 1, z1, x1, 1, z2, k.st.fence);
		k.fill(x2, 1, z1, x2, 1, z2, k.st.fence);
		k.keep(gate, 1, z1, gate, z2);
		if (kind != 0) {
			if (z2 - z1 > 5 && x2 - x1 > 5) {
				k.tree(x1 + 2, z1 + 3);
			}
			for (int z = z1 + 1; z < z2; z++) {
				k.put(x2 - 1, 1, z, k.rng.pick(Blocks.POPPY, Blocks.ALLIUM, Blocks.FERN, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER));
			}
			k.lawn(x1 + 1, z1 + 1, x2 - 1, z2);
		} else {
			k.put(x1 + 1, 1, z1 + 1, Blocks.BARREL);
			k.put(x2 - 1, 1, z1 + 1, Blocks.COMPOSTER);
			k.put(x2 - 1, 1, z2, Kit.stair(Blocks.OAK_STAIRS, E, false));
		}
		k.add(x1, 2, z2, Blocks.LANTERN);
		k.add(x2, 2, z1, Blocks.LANTERN);
	}

	/** A dormer window in the front slope of a roof running along x. */
	private static void dormer(Rooms k, int x, int y, int z, Block wall, Block stair) {
		k.fill(x - 1, y, z, x + 1, y + 1, z, wall);
		k.set(x, y + 1, z, Blocks.GLASS_PANE);
		for (int d = 0; d < 3; d++) {
			k.set(x - 1, y + 2, z - d, Kit.stair(stair, E, false));
			k.set(x + 1, y + 2, z - d, Kit.stair(stair, W, false));
			k.set(x, y + 2, z - d, wall);
			if (d > 0) {
				k.add(x - 1, y + 1, z - d, wall.defaultBlockState());
				k.add(x + 1, y + 1, z - d, wall.defaultBlockState());
			}
		}
	}

	private static void chimney(Rooms k, int x, int z, int y1, int y2) {
		k.fill(x, y1, z, x, y2, z, Blocks.BRICKS);
		k.set(x, y2 + 1, z, Blocks.FLOWER_POT);
	}

	static Model oldhouse(Lot l) {
		Rooms k = new Rooms(l, 1, 40);
		int deep = Math.min(l.d() - 1, 15);
		// a row of crooked fronts: some stand a step back
		Box b = new Box(0, l.d() - 1 - deep, l.w() - 1, l.d() - 2);
		Block plaster = k.rng.pick(Blocks.WHITE_TERRACOTTA, Blocks.SMOOTH_SANDSTONE, Blocks.YELLOW_TERRACOTTA, Blocks.WHITE_CONCRETE, Blocks.TERRACOTTA, Blocks.MUSHROOM_STEM, Blocks.LIGHT_GRAY_TERRACOTTA);
		Block post = k.rng.pick(Blocks.DARK_OAK_LOG, Blocks.SPRUCE_LOG, Blocks.STRIPPED_DARK_OAK_LOG);
		Block[] roof = k.rng.pick(new Block[][] {{Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_SLAB}, {Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_SLAB},
				{Blocks.BRICK_STAIRS, Blocks.BRICKS, Blocks.BRICK_SLAB}, {Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_SLAB}});
		Block stone = k.rng.pick(Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.BRICKS);
		boolean shop = k.rng.chance(0.3);
		k.fill(0, 0, l.d() - 1, l.w() - 1, 0, l.d() - 1, Blocks.COBBLESTONE);
		int[] h = new int[l.floors()];
		for (int i = 0; i < h.length; i++) {
			h[i] = 4;
		}
		Wall low = k.punched(stone, stone, Blocks.GLASS_PANE, shop ? 3 : 2, shop ? 1 : 2, shop ? 1 : 2, 3);
		Shop kind = k.rng.pick(Shop.BAKERY, Shop.BOOKS, Shop.TAILOR, Shop.TOOLS, Shop.POTIONS, Shop.MASON, Shop.TOYS, Shop.ARMOUR);
		int y = narrow(k, b, h, low, timber(k, post, post, plaster), shop, kind, false);
		k.plate(b, y, k.st.floor);
		// the gable faces the lane on some, the slope on others
		boolean ridgeX = k.rng.chance(0.5) || l.w() > 9;
		if (ridgeX) {
			k.gable(b, y, true, roof[0], roof[1], roof[2], plaster);
			if (l.w() >= 7 && deep > 10) {
				dormer(k, b.mx(), y + 2, b.z2() - 1, plaster, roof[0]);
			}
		} else {
			gableFront(k, b, y, roof, plaster);
		}
		chimney(k, b.x1() + 1, b.z1() + 2, y + 1, y + Draft.rise(ridgeX ? deep : l.w()) + 1);
		// upper floors lean out over the lane
		int f1 = 4;
		if (k.rng.chance(0.55)) {
			for (int x = b.x1(); x <= b.x2(); x++) {
				k.add(x, f1, b.z2() + 1, Kit.stair(roof[0] == Blocks.BRICK_STAIRS ? Blocks.SPRUCE_STAIRS : roof[0], N, true));
			}
		}
		if (shop) {
			k.sign(b.mx() + (b.w() > 8 ? 2 : 1), 3, b.z2() + 1, S, kind.key(), true);
		}
		if (l.w() > 6) {
			k.add(b.x2() - 1, 3, b.z2() + 1, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, f1 == 4 && k.get(b.x2() - 1, 4, b.z2() + 1) != null));
			if (k.get(b.x2() - 1, 4, b.z2() + 1) == null) {
				k.set(b.x2() - 1, 3, b.z2() + 1, Blocks.WALL_TORCH.defaultBlockState().setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, S));
			}
		}
		backyard(k, 0, l.w() - 1, 0, b.z1() - 1);
		return k.build();
	}

	/** Gable end to the street, no overhang at the sides, so that neighbours can stand wall to wall. */
	private static void gableFront(Rooms k, Box b, int y, Block[] roof, Block end) {
		for (int i = 0; b.x1() + i <= b.x2() - i; i++) {
			int a = b.x1() + i;
			int c = b.x2() - i;
			for (int z = b.z1(); z <= Math.min(k.d - 1, b.z2() + 1); z++) {
				if (a == c) {
					k.set(a, y + i, z, roof[1]);
					k.set(a, y + i + 1, z, Kit.slab(roof[2], false));
				} else {
					k.set(a, y + i, z, roof[1]);
					k.set(c, y + i, z, roof[1]);
					k.set(a, y + i + 1, z, Kit.stair(roof[0], E, false));
					k.set(c, y + i + 1, z, Kit.stair(roof[0], W, false));
				}
				for (int x = a + 1; x < c; x++) {
					if (z <= b.z2()) {
						k.set(x, y + i, z, (z == b.z1() || z == b.z2() ? end : Blocks.AIR));
					}
				}
			}
		}
		k.plate(new Box(b.x1() + 1, b.z1() + 1, b.x2() - 1, b.z2() - 1), y, k.st.floor);
		if (b.w() > 6) {
			k.fill(b.mx(), y + 1, b.z2(), b.mx() + (b.w() + 1) % 2, y + 2, b.z2(), Blocks.GLASS_PANE);
		}
	}

	static Model rowhouse(Lot l) {
		Rooms k = new Rooms(l, 1, 40);
		int front = Math.min(4, Math.max(2, l.d() - 13));
		int deep = Math.min(l.d() - front, 14);
		int z2 = l.d() - 1 - front;
		Box b = new Box(0, z2 - deep + 1, l.w() - 1, z2);
		Block wall = k.rng.pick(Blocks.BRICKS, Blocks.BRICKS, Blocks.TERRACOTTA, Blocks.GRANITE, Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.CUT_SANDSTONE, Blocks.MUD_BRICKS);
		Block trim = k.rng.pick(Blocks.SMOOTH_SANDSTONE, Blocks.STONE_BRICKS, Blocks.SMOOTH_QUARTZ);
		int[] h = new int[l.floors()];
		java.util.Arrays.fill(h, 4);
		Wall w = k.punched(wall, trim, Blocks.GLASS_PANE, l.w() > 8 ? 2 : 1, 2, 2, 3);
		if (l.w() <= 8) {
			w = k.punched(wall, trim, Blocks.GLASS_PANE, 2, 1, 2, 3);
		}
		int y = narrow(k, b, h, w, w, false, null, false);
		boolean flat = k.rng.chance(0.4);
		if (flat) {
			k.flat(b, y, Blocks.SMOOTH_STONE, wall);
			for (int x = b.x1(); x <= b.x2(); x++) {
				k.add(x, y, b.z2() + 1, Kit.stair(Blocks.SMOOTH_QUARTZ_STAIRS, N, true));
			}
			k.ladder(b.x1() + 1, y - 3, y, b.z1() + 1, S);
			k.set(b.x1() + 1, y + 1, b.z1() + 1, Kit.trap(Blocks.SPRUCE_TRAPDOOR, S, false, false));
			k.roofscape(b, y, false);
		} else {
			k.plate(b, y, k.st.floor);
			k.gable(b, y, true, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_SLAB, wall);
			dormer(k, b.mx(), y + 2, b.z2() - 1, trim, Blocks.DEEPSLATE_TILE_STAIRS);
		}
		chimney(k, b.x1(), b.mz(), y + 1, y + (flat ? 3 : Draft.rise(deep) + 1));
		// a small front garden with a path to the door
		int door = b.x1() + 1 + (b.w() > 8 ? 1 : 0);
		k.fill(0, 0, z2 + 1, l.w() - 1, 0, l.d() - 1, Blocks.GRASS_BLOCK);
		k.fill(door, 0, z2 + 1, door, 0, l.d() - 1, trim);
		k.keep(door, 1, z2 + 1, door, l.d() - 1);
		for (int x = 0; x < l.w(); x++) {
			if (x != door) {
				k.put(x, 1, l.d() - 1, k.rng.chance(0.1) ? Blocks.AIR.defaultBlockState() : Kit.leaves(Blocks.OAK_LEAVES));
			}
			if (x != door && k.rng.chance(0.6)) {
				k.put(x, 1, z2 + 1, k.rng.pick(Blocks.POPPY, Blocks.ALLIUM, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY));
			}
		}
		k.set(door + 1, 3, z2 + 1, Blocks.WALL_TORCH.defaultBlockState().setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, S));
		backyard(k, 0, l.w() - 1, 0, b.z1() - 1);
		return k.build();
	}

	/** A family house in its garden: four rooms and a hall on each of two floors, under a pitched roof. */
	static Model house(Lot l) {
		Rooms k = new Rooms(l, 1, 30);
		for (int i = 0; i < 4; i++) {
			k.openSide[i] = true;
		}
		int front = l.d() > 24 ? 5 : 3;
		int deep = Math.min(l.d() - front - 2, 13);
		int z2 = l.d() - 1 - front;
		Box b = new Box(2, z2 - deep + 1, l.w() - 3, z2);
		Block plaster = k.rng.pick(Blocks.WHITE_TERRACOTTA, Blocks.SMOOTH_SANDSTONE, Blocks.LIGHT_BLUE_TERRACOTTA, Blocks.YELLOW_TERRACOTTA, Blocks.WHITE_CONCRETE, Blocks.BIRCH_PLANKS, Blocks.LIGHT_GRAY_CONCRETE);
		Block base = k.rng.pick(Blocks.BRICKS, Blocks.STONE_BRICKS, Blocks.BRICKS, Blocks.COBBLESTONE);
		Block post = k.rng.pick(Blocks.SPRUCE_LOG, Blocks.DARK_OAK_LOG, Blocks.BIRCH_LOG, Blocks.OAK_LOG);
		Block[] roof = k.rng.pick(new Block[][] {{Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_SLAB}, {Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_SLAB},
				{Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_SLAB}, {Blocks.BRICK_STAIRS, Blocks.BRICKS, Blocks.BRICK_SLAB}});
		Wall low = k.punched(base, base, Blocks.GLASS_PANE, 2, 2, 2, 3);
		Wall up = k.rng.chance(0.55) ? timber(k, post, post, plaster) : k.punched(plaster, post, Blocks.GLASS_PANE, 2, 2, 2, 3);
		k.storey(b, 0, 4, low, k.st.floor);
		k.storey(b, 4, 4, up, k.st.floor);
		// the hall in the middle with the stairs at its back
		int hx = b.mx() - 1 + (b.w() % 2 == 0 ? k.rng.below(2) : 0);
		int foot = b.z1() + 1 + Draft.run(4);
		k.stairs(hx, foot, -1, 0, 4, 1, k.st.stair, k.st.floor);
		k.stairRail(hx, foot, -1, 0, 4, 1, k.st.fence);
		int mz = Math.max(foot + 1, b.mz());
		for (int f = 0; f < 2; f++) {
			int y = f * 4;
			k.fill(hx - 1, y + 1, b.z1() + 1, hx - 1, y + 3, b.z2() - 1, k.st.inner);
			k.fill(hx + 2, y + 1, b.z1() + 1, hx + 2, y + 3, b.z2() - 1, k.st.inner);
			k.fill(b.x1() + 1, y + 1, mz, hx - 2, y + 3, mz, k.st.inner);
			k.fill(hx + 3, y + 1, mz, b.x2() - 1, y + 3, mz, k.st.inner);
			int dz = Math.min(b.z2() - 1, mz + 2);
			k.doorway(hx - 1, y + 1, dz, W, k.st.door, false);
			k.doorway(hx + 2, y + 1, dz, E, k.st.door, false);
			k.doorway(hx - 1, y + 1, mz - 1, W, k.st.door, true);
			k.doorway(hx + 2, y + 1, mz - 1, E, k.st.door, true);
			k.lamp(hx, y + 3, b.z2() - 2);
			Room[] r = f == 0 ? new Room[] {Room.LIVING, Room.KITCHEN, Room.STORE, Room.STUDY} : new Room[] {Room.BEDROOM, Room.KIDS, Room.BATH, Room.BEDROOM};
			if (f == 0) {
				k.entrance(hx, b.z2(), true, k.st.door);
				boolean wall = CityLook.since(CityLook.DOORS) && hx - 1 == b.x1() + 2; // (it used to open onto the hall's wall)
				k.doorway(b.x1() + (wall ? 1 : 2), 1, b.z1(), N, k.st.door, false);
			}
			k.furnish(r[0], b.x1() + 1, mz + 1, hx - 2, b.z2() - 1, y + 1, y + 3);
			k.furnish(r[1], hx + 3, mz + 1, b.x2() - 1, b.z2() - 1, y + 1, y + 3);
			k.furnish(r[2], b.x1() + 1, b.z1() + 1, hx - 2, mz - 1, y + 1, y + 3);
			k.furnish(r[3], hx + 3, b.z1() + 1, b.x2() - 1, mz - 1, y + 1, y + 3);
		}
		k.villager(hx, 5, b.z2() - 1);
		k.villager(hx, 1, b.z2() - 2);
		k.plate(b, 8, k.st.floor);
		boolean ridgeX = b.w() >= deep || k.rng.chance(0.5);
		k.gable(b, 8, ridgeX, roof[0], roof[1], roof[2], plaster);
		if (ridgeX) {
			dormer(k, b.x1() + 3, 10, b.z2() - 1, plaster, roof[0]);
			dormer(k, b.x2() - 3, 10, b.z2() - 1, plaster, roof[0]);
		}
		chimney(k, b.x1() + 1, b.z1() + 3, 9, 8 + Draft.rise(ridgeX ? deep : b.w()) + 1);
		// porch
		for (int x = hx - 1; x <= hx + 2; x++) {
			k.set(x, 4, z2 + 1, Kit.slab(roof[2], false));
			k.set(x, 4, z2 + 2, Kit.slab(roof[2], false));
			k.set(x, 0, z2 + 1, base);
			k.set(x, 0, z2 + 2, base);
		}
		k.fill(hx - 1, 1, z2 + 2, hx - 1, 3, z2 + 2, k.st.fence);
		k.fill(hx + 2, 1, z2 + 2, hx + 2, 3, z2 + 2, k.st.fence);
		k.set(hx - 1, 3, z2 + 1, Kit.hanging(Blocks.LANTERN));
		// the garden
		k.fill(hx, 0, z2 + 1, hx + 1, 0, l.d() - 1, k.rng.pick(Blocks.STONE_BRICKS, Blocks.GRAVEL, Blocks.BRICKS));
		k.keep(hx, 1, z2 + 1, hx + 1, l.d() - 1);
		boolean hedge = k.rng.chance(0.55);
		k.border(0, 0, l.w() - 1, l.d() - 1, hedge ? Kit.leaves(Blocks.OAK_LEAVES) : k.st.fence.defaultBlockState(), hx, hx + 1);
		if (b.z1() > 7) {
			k.tree(l.w() - 4, 4);
			if (k.rng.chance(0.4)) { // vegetable bed
				k.fill(2, 0, 2, 6, 0, Math.min(6, b.z1() - 3), Blocks.COARSE_DIRT);
				for (int z = 2; z <= Math.min(6, b.z1() - 3); z++) {
					for (int x = 2; x <= 6; x++) {
						if (x % 2 == 0) {
							k.put(x, 1, z, k.rng.pick(Blocks.SWEET_BERRY_BUSH, Blocks.PUMPKIN, Blocks.MELON, Blocks.FERN));
						}
					}
				}
			} else {
				k.table(4, 1, 4, 1, true);
			}
		}
		k.add(b.x2(), 3, z2 + 1, Blocks.WALL_TORCH.defaultBlockState().setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, S));
		k.add(b.x1() + 3, 3, b.z1() - 1, Blocks.WALL_TORCH.defaultBlockState().setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, N));
		if (front >= 5 && k.rng.chance(0.6)) {
			k.tree(k.rng.chance(0.5) ? 2 : l.w() - 3, l.d() - 3);
		}
		k.lawn(1, 1, l.w() - 2, l.d() - 2);
		return k.build();
	}

	/** A white villa in the modern style: two shifted boxes, a terrace, a pool. */
	static Model villa(Lot l) {
		Rooms k = new Rooms(l, 3, 24);
		k.st.modern = true;
		for (int i = 0; i < 4; i++) {
			k.openSide[i] = true;
		}
		k.st.inner = Blocks.SMOOTH_QUARTZ;
		k.st.floor = k.rng.pick(Blocks.DARK_OAK_PLANKS, Blocks.OAK_PLANKS, Blocks.POLISHED_DIORITE);
		Block accent = k.rng.pick(Blocks.DARK_OAK_PLANKS, Blocks.STRIPPED_SPRUCE_WOOD, Blocks.POLISHED_DEEPSLATE, Blocks.CUT_COPPER);
		Block white = Blocks.WHITE_CONCRETE;
		int front = 6;
		int deep = 13;
		int z2 = l.d() - 1 - front;
		Box b = new Box(3, z2 - deep + 1, l.w() - 4, z2);
		Wall big = (side, t, len, row, h) -> {
			int m = Math.min(t, len - 1 - t);
			boolean win = row > 0 && row < h - 1 && m > 1 && (side == 2 ? m > 2 : m % 6 != 0);
			return (win ? side == 0 || side == 2 ? Blocks.LIGHT_BLUE_STAINED_GLASS : Blocks.GLASS : m <= 1 && side == 0 ? accent : white).defaultBlockState();
		};
		k.storey(b, 0, 5, big, k.st.floor);
		boolean mirror = k.rng.chance(0.5);
		Box u = mirror ? new Box(b.x1() + 5, b.z1(), b.x2() + 1, b.z2() + 2) : new Box(b.x1() - 1, b.z1(), b.x2() - 5, b.z2() + 2);
		k.plate(new Box(b.x1() - 1, b.z1(), b.x2() + 1, b.z2() + 1), 5, white);
		k.storey(u, 5, 5, big, k.st.floor);
		k.flat(new Box(u.x1(), u.z1(), u.x2(), u.z2()), 10, white, white);
		// stairs and the wall between front and back
		int sx = u.mx();
		int foot = b.z1() + 1 + Draft.run(5);
		k.stairs(sx, foot, -1, 0, 5, 1, k.st.stair, k.st.floor);
		k.stairRail(sx, foot, -1, 0, 5, 1, Blocks.GLASS_PANE);
		int mz = foot + 1;
		for (int f = 0; f < 2; f++) {
			int y = f * 5;
			Box c = f == 0 ? b : u;
			k.fill(c.x1() + 1, y + 1, mz, c.x2() - 1, y + 4, mz, k.st.inner);
			k.fill(sx - 1, y + 1, c.z1() + 1, sx - 1, y + 4, mz, k.st.inner);
			k.fill(sx + 2, y + 1, c.z1() + 1, sx + 2, y + 4, mz, k.st.inner);
			for (int x = sx; x <= sx + 1; x++) {
				k.doorway(x, y + 1, mz, S, null, false);
				k.set(x, y + 3, mz, Kit.AIR);
			}
			k.doorway(sx - 3, y + 1, mz, S, k.st.door, false);
			k.doorway(sx + 4, y + 1, mz, S, k.st.door, false);
			if (f == 0) {
				int ex = mirror ? b.x1() + 3 : b.x2() - 4;
				k.entrance(ex, b.z2(), true, k.st.door);
				boolean wall = CityLook.since(CityLook.DOORS) && sx - 1 == c.x1() + 3;
				k.doorway(c.x1() + (wall ? 2 : 3), 1, c.z1(), N, k.st.door, false);
				k.furnish(Room.LIVING, c.x1() + 1, mz + 1, sx, c.z2() - 1, 1, 4);
				k.furnish(Room.RESTAURANT, sx + 1, mz + 1, c.x2() - 1, c.z2() - 1, 1, 4);
				k.furnish(Room.STUDY, c.x1() + 1, c.z1() + 1, sx - 2, mz - 1, 1, 4);
				k.furnish(Room.KITCHEN, sx + 3, c.z1() + 1, c.x2() - 1, mz - 1, 1, 4);
			} else {
				int wx = sx + 3;
				k.fill(wx - 1, 6, mz + 1, wx - 1, 9, c.z2() - 1, k.st.inner);
				k.doorway(wx - 1, 6, mz + 1, E, k.st.door, false);
				k.furnish(Room.SUITE, c.x1() + 1, mz + 1, wx - 2, c.z2() - 1, 6, 9);
				k.furnish(Room.BEDROOM, wx, mz + 1, c.x2() - 1, c.z2() - 1, 6, 9);
				k.furnish(Room.BATH, c.x1() + 1, c.z1() + 1, sx - 2, mz - 1, 6, 9);
				k.furnish(Room.KIDS, sx + 3, c.z1() + 1, c.x2() - 1, mz - 1, 6, 9);
				k.villager(c.x1() + 3, 6, mz + 2);
				k.villager(wx + 1, 6, mz + 2);
			}
		}
		// the terrace on the lower roof
		int tx1 = mirror ? b.x1() - 1 : u.x2() + 1;
		int tx2 = mirror ? u.x1() - 1 : b.x2() + 1;
		k.fill(tx1, 6, b.z1(), tx2, 6, b.z1(), Blocks.GLASS_PANE);
		k.fill(tx1, 6, b.z2() + 1, tx2, 6, b.z2() + 1, Blocks.GLASS_PANE);
		k.fill(mirror ? tx1 : tx2, 6, b.z1(), mirror ? tx1 : tx2, 6, b.z2() + 1, Blocks.GLASS_PANE);
		int gx = mirror ? u.x1() : u.x2();
		k.doorway(gx, 6, b.z1() + 2, mirror ? W : E, k.st.door, false);
		k.put((tx1 + tx2) / 2, 6, b.z2() - 2, Blocks.LANTERN);
		// posts under the overhang
		k.fill(u.x1(), 1, u.z2(), u.x1(), 4, u.z2(), white);
		k.fill(u.x2(), 1, u.z2(), u.x2(), 4, u.z2(), white);
		k.add(u.mx(), 4, u.z2(), Kit.hanging(Blocks.LANTERN));
		// drive, pool and garden
		int ex = mirror ? b.x1() + 3 : b.x2() - 4;
		k.fill(ex, 0, z2 + 1, ex + 1, 0, l.d() - 1, Blocks.SMOOTH_STONE);
		k.keep(ex, 1, z2 + 1, ex + 1, l.d() - 1);
		k.border(0, 0, l.w() - 1, l.d() - 1, Kit.leaves(Blocks.SPRUCE_LEAVES), ex, ex + 1);
		if (b.z1() > 9) {
			int px1 = 4;
			int px2 = l.w() - 9;
			int pz1 = 3;
			int pz2 = Math.min(b.z1() - 4, 8);
			k.fill(px1 - 1, 0, pz1 - 1, px2 + 1, 0, pz2 + 1, Blocks.SMOOTH_QUARTZ);
			k.fill(px1 - 1, -2, pz1 - 1, px2 + 1, -1, pz2 + 1, Blocks.QUARTZ_BRICKS);
			k.fill(px1, -1, pz1, px2, 0, pz2, Blocks.WATER);
			k.set(px1, -2, pz1, Blocks.SEA_LANTERN);
			k.set(px2, -2, pz2, Blocks.SEA_LANTERN);
			for (int x = px1; x <= px2 - 2; x += 4) {
				k.put(x, 1, pz2 + 2, Kit.stair(Blocks.QUARTZ_STAIRS, N, false));
				k.put(x, 1, pz2 + 3, Kit.slab(Blocks.QUARTZ_SLAB, false));
			}
			k.tree(l.w() - 4, 4);
		}
		k.tree(mirror ? l.w() - 5 : 4, l.d() - 4);
		k.lampPost(ex - 1, 1, l.d() - 3);
		k.lawn(1, 1, l.w() - 2, l.d() - 2);
		return k.build();
	}

	/** A shop on the street with one or more flats on top. */
	static Model shop(Lot l) {
		Rooms k = new Rooms(l, 1, 40);
		int deep = Math.min(l.d() - 1, 17);
		int z2 = l.d() - 2;
		Box b = new Box(0, z2 - deep + 1, l.w() - 1, z2);
		Block wall = k.rng.pick(Blocks.BRICKS, Blocks.SMOOTH_SANDSTONE, Blocks.WHITE_CONCRETE, Blocks.TERRACOTTA, Blocks.LIGHT_GRAY_CONCRETE, Blocks.CYAN_TERRACOTTA, Blocks.STONE_BRICKS, Blocks.PINK_TERRACOTTA);
		Block trim = k.rng.pick(Blocks.SMOOTH_QUARTZ, Blocks.POLISHED_ANDESITE, Blocks.DARK_OAK_PLANKS, Blocks.STONE_BRICKS);
		Block[] a = k.rng.pick(new Block[][] {{Blocks.QUARTZ_SLAB, Blocks.CRIMSON_SLAB}, {Blocks.QUARTZ_SLAB, Blocks.WARPED_SLAB}, {Blocks.QUARTZ_SLAB, Blocks.DARK_PRISMARINE_SLAB},
				{Blocks.BIRCH_SLAB, Blocks.ACACIA_SLAB}, {Blocks.QUARTZ_SLAB, Blocks.BAMBOO_SLAB}, {Blocks.QUARTZ_SLAB, Blocks.CHERRY_SLAB}});
		Shop kind = k.rng.pick(Shop.values());
		int[] h = new int[l.floors()];
		java.util.Arrays.fill(h, 4);
		h[0] = 5;
		k.fill(0, 0, l.d() - 1, l.w() - 1, 0, l.d() - 1, Blocks.POLISHED_ANDESITE);
		Wall glass = (side, t, len, row, hh) -> {
			int m = Math.min(t, len - 1 - t);
			boolean win = side == 0 ? m > 0 && row > 0 && row < 4 && !(row == 1 && t % 2 == 0 && m > 9) : side == 2 && m > 2 && row == 3;
			return (win ? Blocks.GLASS_PANE : m == 0 || row == 4 && side == 0 ? trim : wall).defaultBlockState();
		};
		Wall up = k.punched(wall, trim, Blocks.GLASS_PANE, 2, l.w() > 9 ? 2 : 1, 2, 3);
		int y = narrow(k, b, h, glass, up, true, kind, true);
		k.flat(b, y, Blocks.SMOOTH_STONE, wall);
		for (int x = 0; x < l.w(); x++) {
			k.set(x, y + 1, b.z2(), trim);
			k.set(x, 4, l.d() - 1, Kit.slab(a[x & 1], false));
		}
		k.sign(b.x1() + 1, 3, l.d() - 1, S, kind.key(), true);
		k.set(b.x2() - 1, 3, l.d() - 1, Blocks.WALL_TORCH.defaultBlockState().setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, S));
		k.ladder(b.x1() + 1, y - 3, y, b.z1() + 1, S);
		k.set(b.x1() + 1, y + 1, b.z1() + 1, Kit.trap(Blocks.SPRUCE_TRAPDOOR, S, false, false));
		k.roofscape(b, y, false);
		backyard(k, 0, l.w() - 1, 0, b.z1() - 1);
		return k.build();
	}
}
