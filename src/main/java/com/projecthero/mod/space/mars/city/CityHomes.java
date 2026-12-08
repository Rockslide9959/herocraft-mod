package com.projecthero.mod.space.mars.city;

import java.util.SplittableRandom;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.village.SleepingMatBlock;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/** v0.18.2: the ordinary buildings of a Martian city: houses and shops with rooms inside, cliff homes, round towers, lamps and yards. */
final class CityHomes {
	enum Room {
		HOME, TAVERN, SMITHY, WEAVER, LIBRARY, APOTHECARY, SHRINE
	}

	static final BlockState AIR = Canvas.AIR, BRICKS = st(MarsCityBlocks.ARES_BRICKS), PAVING = st(MarsCityBlocks.ARES_PAVING), PILLAR = st(MarsCityBlocks.ARES_PILLAR),
			GLYPHS = st(MarsCityBlocks.ARES_GLYPHS), WINDOW = st(MarsCityBlocks.EMBER_WINDOW), HEART = st(MarsCityBlocks.HEART_CRYSTAL),
			LANTERN = st(MarsCityBlocks.MARTIAN_LANTERN), HANGING = LANTERN.setValue(LanternBlock.HANGING, true), WALL = st(MarsCityBlocks.ARES_BRICK_WALL),
			SLAB = st(MarsCityBlocks.ARES_BRICK_SLAB), SLAB_TOP = SLAB.setValue(SlabBlock.TYPE, SlabType.TOP), CLOTH = st(MarsCityBlocks.ARES_CLOTH),
			ROCK = st(SpaceBlocks.MARTIAN_ROCK), POLISHED = st(SpaceBlocks.POLISHED_MARTIAN_ROCK), ROCK_BRICKS = st(SpaceBlocks.MARTIAN_ROCK_BRICKS),
			MAT = st(MarsCityBlocks.MARTIAN_MAT), DRUM = st(MarsCityBlocks.WAR_DRUM), CHAIN = st(Blocks.CHAIN), BARREL = st(Blocks.BARREL), POT = st(Blocks.DECORATED_POT),
			COPPER = st(Blocks.WAXED_CUT_COPPER), PATINA = st(Blocks.WAXED_OXIDIZED_CUT_COPPER), FENCE = st(Blocks.CRIMSON_FENCE), SOIL = st(MarsCityBlocks.RED_SOIL),
			FERN = st(MarsCityBlocks.SCARLET_FERN), CHEST = st(Blocks.CHEST).setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);

	/** Walls, trim, the roof's edge. */
	private record Look(BlockState wall, BlockState second, BlockState trim, BlockState edge) {
	}

	private static final Look[] LOOKS = { new Look(ROCK_BRICKS, POLISHED, PILLAR, BRICKS), new Look(st(Blocks.MUD_BRICKS), st(Blocks.PACKED_MUD), BRICKS, PILLAR),
			new Look(st(Blocks.SMOOTH_RED_SANDSTONE), st(Blocks.CUT_RED_SANDSTONE), PILLAR, COPPER), new Look(st(Blocks.TERRACOTTA), st(Blocks.ORANGE_TERRACOTTA), BRICKS, PATINA),
			new Look(BRICKS, st(Blocks.POLISHED_BLACKSTONE_BRICKS), COPPER, PILLAR), new Look(st(Blocks.RED_TERRACOTTA), st(Blocks.BROWN_TERRACOTTA), PILLAR, COPPER) };
	private static final BlockState[] WOOLS = { st(Blocks.RED_WOOL), CLOTH, st(Blocks.ORANGE_WOOL), st(Blocks.CYAN_WOOL), st(Blocks.YELLOW_WOOL), st(Blocks.WHITE_WOOL) };
	private static final BlockState[] RUGS = { st(Blocks.RED_CARPET), st(Blocks.ORANGE_CARPET), st(Blocks.CYAN_CARPET), st(Blocks.BROWN_CARPET) };

	private CityHomes() {
	}

	static BlockState st(Block b) {
		return b.defaultBlockState();
	}

	static BlockState stair(Block b, Direction d) {
		return st(b).setValue(StairBlock.FACING, d);
	}

	static BlockState wool(SplittableRandom r) {
		return WOOLS[r.nextInt(WOOLS.length)];
	}

	// ------------------------------------------------------------------ houses

	static void house(CityPlan p, Canvas.Frame f, int w, int d, int floors, Room room, SplittableRandom r) {
		Look k = LOOKS[r.nextInt(LOOKS.length)];
		int back = 0, front = d - 1, left = 0, right = w - 1;
		boolean awning = r.nextInt(3) != 0, banner = r.nextInt(3) == 0;
		BlockState cloth = wool(r);
		f.fill(-1, -1, -1, w, 0, d, BRICKS);
		for (int fl = 0; fl < floors; fl++) {
			int y = fl * 5;
			if (fl > 0 && front > 6 && r.nextInt(3) != 0) {
				// a terrace over the street
				f.fill(left, y, front, right, y, front, k.trim);
				for (int x = left; x <= right; x++) {
					f.set(x, y + 1, front, x % 2 == 0 ? k.edge : SLAB);
				}
				front -= 2;
				f.fill(left + 1, y, front + 1, right - 1, y, front + 1, k.second);
			}
			f.fill(left, y, back, right, y + 5, front, k.wall);
			f.fill(left + 1, y, back + 1, right - 1, y, front - 1, fl == 0 ? PAVING : st(Blocks.CRIMSON_PLANKS));
			f.fill(left + 1, y + 1, back + 1, right - 1, y + 4, front - 1, AIR);
			for (int x = left; x <= right; x += Math.max(1, right - left)) {
				f.fill(x, y + 1, back, x, y + 5, back, k.trim);
				f.fill(x, y + 1, front, x, y + 5, front, k.trim);
			}
			f.fill(left, y + 5, front, right, y + 5, front, k.trim);
			f.fill(left, y + 5, back, right, y + 5, back, k.second);
			for (int x = left + 2; x < right - 1; x += 3) {
				light(f, x, y + 2, front, r);
				light(f, x, y + 2, back, r);
			}
			for (int z = back + 2; z < front - 1; z += 3) {
				light(f, left, y + 2, z, r);
				light(f, right, y + 2, z, r);
			}
			f.set((left + right) / 2, y + 4, (back + front) / 2, HANGING);
			if (fl > 0) {
				bedroom(f, left, y, back, right, front, r);
			}
		}
		int roof = floors * 5;
		f.fill(left, roof, back, right, roof, front, k.second);
		for (int x = left; x <= right; x++) {
			f.set(x, roof + 1, back, x % 2 == 0 ? k.edge : SLAB);
			f.set(x, roof + 1, front, x % 2 == 0 ? k.edge : SLAB);
		}
		for (int z = back; z <= front; z++) {
			f.set(left, roof + 1, z, z % 2 == 0 ? k.edge : SLAB);
			f.set(right, roof + 1, z, z % 2 == 0 ? k.edge : SLAB);
		}
		// the ladder goes up to the roof
		f.fill(right - 1, 1, back + 1, right - 1, roof, back + 1, st(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.SOUTH));
		f.fill(right - 1, 1, back, right - 1, roof, back, k.wall);
		f.set(right - 1, roof + 1, back + 1, st(Blocks.CRIMSON_TRAPDOOR).setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, Direction.SOUTH));
		roofTop(f, left, roof, back, right, front, cloth, r);
		// the door, on the ground floor's front
		int mid = w / 2, door = d - 1;
		f.fill(mid - 1, 1, door, mid + 1, 3, door, k.trim);
		f.fill(mid, 1, door, mid, 2, door, AIR);
		f.set(mid, 0, door, PAVING);
		f.set(mid, 3, door, r.nextInt(3) == 0 ? GLYPHS : k.trim);
		if (awning) {
			for (int x = 1; x < w - 1; x++) {
				f.set(x, 4, d, (x & 1) == 0 ? cloth : st(Blocks.WHITE_WOOL));
			}
			f.set(1, 3, d, HANGING);
		}
		if (banner && floors > 1 && front == d - 1) {
			for (int y = 9; y >= 6; y--) {
				f.set(mid, y, d, st(MarsCityBlocks.ARES_BANNER).setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH).setValue(AresBannerBlock.PART, y == 9 ? 0 : y == 6 ? 2 : 1));
			}
		}
		room(f, w, d, room, r);
	}

	private static void light(Canvas.Frame f, int x, int y, int z, SplittableRandom r) {
		int k = r.nextInt(8);
		if (k < 5) {
			f.fill(x, y, z, x, y + 1, z, WINDOW);
		} else if (k < 7) {
			f.fill(x, y, z, x, y + 1, z, st(Blocks.IRON_BARS));
		}
	}

	private static void bedroom(Canvas.Frame f, int left, int y, int back, int right, int front, SplittableRandom r) {
		for (int x = left + 1; x < right - 2; x += 2) {
			f.set(x, y + 1, back + 1, MAT.setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH).setValue(SleepingMatBlock.HEAD, true));
			f.set(x, y + 1, back + 2, MAT.setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
		}
		f.set(left + 1, y + 1, front - 1, POT);
		f.fill(left + 2, y + 1, front - 2, right - 2, y + 1, front - 2, RUGS[r.nextInt(RUGS.length)]);
		if (r.nextInt(5) == 0) {
			f.loot(right - 1, y + 1, front - 1, CHEST.setValue(HorizontalDirectionalBlock.FACING, Direction.WEST), "mars_city_home", r.nextLong());
		} else {
			f.set(right - 1, y + 1, front - 1, BARREL);
		}
	}

	private static void roofTop(Canvas.Frame f, int left, int y, int back, int right, int front, BlockState cloth, SplittableRandom r) {
		switch (r.nextInt(5)) {
			case 0, 1 -> {
				// shade on posts, with something to sit on
				int bx = Math.min(right - 2, left + 4), bz = front - 1;
				for (int x = left + 1; x <= bx; x++) {
					for (int z = bz - 2; z <= bz; z++) {
						f.set(x, y + 4, z, (x + z & 1) == 0 ? cloth : CLOTH);
					}
				}
				f.fill(left + 1, y + 1, bz, left + 1, y + 3, bz, FENCE);
				f.fill(bx, y + 1, bz, bx, y + 3, bz, FENCE);
				f.set(left + 2, y + 1, bz - 2, RUGS[r.nextInt(RUGS.length)]);
				f.set(left + 3, y + 1, bz - 2, POT);
			}
			case 2 -> {
				f.fill(left + 1, y, front - 2, left + 3, y, front - 1, SOIL);
				f.fill(left + 1, y + 1, front - 2, left + 3, y + 1, front - 1, FERN);
			}
			case 3 -> {
				// a small dome
				int mx = (left + right) / 2, mz = (back + front) / 2 + 1;
				f.fill(mx - 2, y + 1, mz - 1, mx + 1, y + 2, mz + 1, PATINA);
				f.fill(mx - 1, y + 3, mz - 1, mx, y + 3, mz + 1, PATINA);
				f.set(mx, y + 4, mz, st(Blocks.LIGHTNING_ROD));
			}
			default -> {
				f.set(left + 2, y + 1, front - 2, BARREL);
				f.set(left + 2, y + 1, front - 3, POT);
				f.set(right - 2, y + 1, front - 2, LANTERN);
			}
		}
	}

	private static void room(Canvas.Frame f, int w, int d, Room room, SplittableRandom r) {
		int e = w - 2, g = d - 2;
		switch (room) {
			case HOME -> {
				f.set(1, 1, 1, MAT.setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH).setValue(SleepingMatBlock.HEAD, true));
				f.set(1, 1, 2, MAT.setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
				f.set(1, 1, 4, POT);
				f.set(e - 1, 1, 1, r.nextBoolean() ? st(Blocks.FURNACE).setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH) : BARREL);
				f.fill(2, 1, g - 2, e - 1, 1, g - 2, RUGS[r.nextInt(RUGS.length)]);
				if (r.nextInt(9) == 0) {
					f.loot(1, 1, g, CHEST.setValue(HorizontalDirectionalBlock.FACING, Direction.EAST), "mars_city_home", r.nextLong());
				}
			}
			case TAVERN -> {
				f.fill(2, 1, 3, e - 2, 1, 3, st(Blocks.POLISHED_BLACKSTONE_SLAB).setValue(SlabBlock.TYPE, SlabType.TOP));
				f.fill(1, 1, 1, e - 2, 1, 1, BARREL);
				f.set(2, 2, 1, BARREL);
				f.set(3, 2, 1, st(Blocks.SMOKER).setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
				f.set(2, 2, 3, LANTERN);
				for (int x : new int[] { 1, e }) {
					f.set(x == 1 ? 2 : e - 1, 1, g - 1, stair(Blocks.CRIMSON_STAIRS, x == 1 ? Direction.WEST : Direction.EAST));
					f.set(x, 1, g, st(Blocks.CRIMSON_FENCE));
					f.set(x, 2, g, st(Blocks.CRIMSON_PRESSURE_PLATE));
				}
			}
			case SMITHY -> {
				f.set(1, 1, 1, st(Blocks.BLAST_FURNACE).setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH).setValue(net.minecraft.world.level.block.BlastFurnaceBlock.LIT, true));
				f.set(2, 1, 1, st(Blocks.LAVA_CAULDRON));
				f.set(w / 2 - 1, 1, d / 2 - 1, st(Blocks.ANVIL));
				f.set(1, 1, 3, st(Blocks.SMITHING_TABLE));
				f.set(1, 1, 4, st(Blocks.GRINDSTONE).setValue(net.minecraft.world.level.block.GrindstoneBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
				f.set(e, 1, g, BARREL);
				if (r.nextInt(2) == 0) {
					f.loot(e, 1, g - 1, CHEST.setValue(HorizontalDirectionalBlock.FACING, Direction.WEST), "mars_city_smithy", r.nextLong());
				}
			}
			case WEAVER -> {
				f.set(1, 1, 1, st(Blocks.LOOM).setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
				f.set(3, 1, 1, st(Blocks.LOOM).setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
				for (int i = 0; i < 4; i++) {
					f.set(i < 2 ? 1 : e, 1 + (i & 1), g - 1, wool(r));
				}
				f.fill(2, 4, 2, e - 1, 4, 2, CLOTH);
			}
			case LIBRARY -> {
				f.fill(1, 1, 1, 1, 3, g - 1, st(Blocks.BOOKSHELF));
				f.fill(2, 1, 1, e - 2, 3, 1, st(Blocks.BOOKSHELF));
				f.set(w / 2, 1, d / 2, st(Blocks.LECTERN).setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
				f.set(e, 1, g, st(Blocks.CARTOGRAPHY_TABLE));
			}
			case APOTHECARY -> {
				f.fill(1, 1, 1, 3, 1, 1, POT);
				f.set(1, 1, 3, st(Blocks.BREWING_STAND));
				f.set(1, 1, 4, st(Blocks.WATER_CAULDRON).setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
				f.set(e, 1, g, SOIL);
				f.set(e, 2, g, FERN);
				f.fill(2, 4, 3, e - 1, 4, 3, st(Blocks.HANGING_ROOTS));
			}
			case SHRINE -> {
				int m = w / 2;
				f.fill(m - 1, 1, 0, m + 1, 3, 0, st(MarsCityBlocks.MURAL_CHAMPION));
				f.fill(m - 1, 1, 1, m + 1, 1, 1, SLAB);
				f.set(m, 2, 1, st(Blocks.CANDLE).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true).setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3)
						.setValue(net.minecraft.world.level.block.CandleBlock.WATERLOGGED, false));
				f.set(1, 1, 1, DRUM);
				f.fill(m, 1, 2, m, 1, g, st(Blocks.RED_CARPET));
			}
		}
	}

	// ------------------------------------------------------------------ cliff homes

	/** Cut into a cliff: two blocks of facade outside, the room in the rock. */
	static void cliff(CityPlan p, Canvas.Frame f, int w, int d, int tall, SplittableRandom r) {
		Look k = LOOKS[r.nextInt(LOOKS.length)];
		int front = d - 1, m = w / 2, h = 5 * tall + 1;
		f.fill(0, 0, 0, w - 1, h, front, k.wall);
		f.fill(1, 0, 1, w - 2, 0, front, PAVING);
		for (int t = 0; t < tall; t++) {
			f.fill(1, t * 5 + 1, 1, w - 2, t * 5 + 4, front - 1, AIR);
			f.set(m, t * 5 + 4, d / 2, HANGING);
			f.fill(m - 2, t * 5 + 2, front, m - 2, t * 5 + 3, front, WINDOW);
			f.fill(m + 2, t * 5 + 2, front, m + 2, t * 5 + 3, front, WINDOW);
		}
		if (tall > 1) {
			f.fill(m, 7, front, m, 8, front, AIR);
			f.fill(m - 2, 5, d, m + 2, 5, d, SLAB_TOP);
			f.fill(m - 2, 6, d, m + 2, 6, d, WALL);
			f.fill(w - 2, 1, 1, w - 2, 6, 1, st(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.SOUTH));
		}
		for (int x = 0; x < w; x += w - 1) {
			f.fill(x, 0, front, x, h + 1, front, k.trim);
		}
		f.fill(0, h, front, w - 1, h, front, k.trim);
		f.fill(1, h + 1, front, w - 2, h + 1, front, SLAB);
		f.fill(m, 1, front, m, 2, front, AIR);
		f.set(m, 3, front, GLYPHS);
		f.fill(m - 1, 0, d, m + 1, 0, d, PAVING);
		f.set(1, 1, 1, MAT.setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH).setValue(SleepingMatBlock.HEAD, true));
		f.set(1, 1, 2, MAT.setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
		f.set(w - 2, 1, front - 1, POT);
		f.set(1, 1, front - 1, BARREL);
		f.fill(m, 1, 3, m, 1, front - 2, RUGS[r.nextInt(RUGS.length)]);
		if (r.nextInt(7) == 0) {
			f.loot(w - 2, 1, 3, CHEST.setValue(HorizontalDirectionalBlock.FACING, Direction.WEST), "mars_city_home", r.nextLong());
		}
	}

	// ------------------------------------------------------------------ towers

	static void tower(CityPlan p, Canvas c, int x, int y, int z, int rad, int h, int turns, SplittableRandom r) {
		Look k = LOOKS[r.nextInt(LOOKS.length)];
		boolean dome = r.nextBoolean();
		BlockState cap = r.nextInt(3) == 0 ? COPPER : PATINA;
		for (int dx = -6; dx <= 6; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				int wx = x + dx, wz = z + dz;
				if (!c.in(wx, wz)) {
					continue;
				}
				double d = Math.hypot(dx, dz);
				double a = Math.atan2(dz, dx);
				if (d < rad + 1.4) {
					c.set(wx, y, wz, BRICKS);
					c.set(wx, y + 1, wz, d > rad + 0.4 ? SLAB : BRICKS);
				}
				for (int q = 0; q <= h; q++) {
					int band = q % 9;
					double out = rad + (band == 8 ? 0.9 : 0.4) - (q > h * 0.6 ? 0.8 : 0);
					if (d < out) {
						boolean wall = d >= out - (band == 8 ? 1.9 : 1.4);
						BlockState s = wall ? band == 8 ? k.trim : band == 0 && q > 0 ? k.second : k.wall : AIR;
						if (wall && (band == 3 || band == 4) && q > 5 && Math.floorMod((int) Math.round(a * 6 / Math.PI) + q / 9, 3) == 0) {
							s = WINDOW;
						}
						// a spiral stair up the inside, one step an eighth of a turn
						if (!wall) {
							int step = Math.floorMod((int) Math.floor((a / (2 * Math.PI) + 1) * 8), 8);
							if (q == 0) {
								s = PAVING;
							} else if (d < 0.7) {
								s = k.trim;
							} else if (q < h && Math.floorMod(q - 1, 8) == step) {
								s = SLAB_TOP;
							} else if (q < h && Math.floorMod(q - 2, 8) == step && q % 8 == 5) {
								s = AIR;
							}
							if (q == h) {
								s = step == Math.floorMod(h - 1, 8) || step == Math.floorMod(h - 2, 8) || step == Math.floorMod(h - 3, 8) ? AIR : k.second;
							}
						}
						c.set(wx, y + q, wz, s);
					}
				}
				// the gallery and its roof
				if (d < rad + 1.6) {
					if (d >= rad - 0.4) {
						c.set(wx, y + h, wz, k.trim);
						c.set(wx, y + h + 1, wz, (dx + dz & 1) == 0 ? BRICKS : SLAB);
						if ((Math.abs(dx) == Math.abs(dz) || dx == 0 || dz == 0) && d < rad + 0.9) {
							c.fill(wx, y + h + 1, wz, wx, y + h + 4, wz, PILLAR);
						}
					}
					double up = dome ? Math.sqrt(Math.max(0, (rad + 1.6) * (rad + 1.6) - d * d)) * 0.9 : (rad + 1.6 - d) * 1.9;
					for (int q = 0; q <= up; q++) {
						if (q >= up - 2 || q == 0) {
							c.set(wx, y + h + 5 + q, wz, q == 0 ? k.trim : cap);
						}
					}
				}
			}
		}
		int peak = y + h + 6 + (int) ((rad + 1.6) * (dome ? 0.9 : 1.9));
		c.fill(x, peak, z, x, peak + 3, z, st(Blocks.COPPER_BLOCK));
		c.set(x, peak + 4, z, HEART);
		c.set(x + 1, y + h + 4, z, HANGING);
		// the door
		int fx = CityPlan.turnX(0, 1, turns), fz = CityPlan.turnZ(0, 1, turns);
		for (int s = rad - 2; s <= 6; s++) {
			c.fill(x + fx * s, y + 1, z + fz * s, x + fx * s, y + 3, z + fz * s, AIR);
			c.set(x + fx * s, y, z + fz * s, PAVING);
		}
		c.set(x + fx * rad, y + 4, z + fz * rad, GLYPHS);
	}

	// ------------------------------------------------------------------ small things

	static void lamp(Canvas c, int x, int y, int z, int h) {
		c.set(x, y + 1, z, PILLAR);
		c.fill(x, y + 2, z, x, y + h, z, WALL);
		c.set(x, y + h + 1, z, LANTERN);
	}

	/** A corner of open ground: a red tree, or something left lying about. */
	static void yard(CityPlan p, Canvas c, int x, int y, int z, boolean tree, SplittableRandom r) {
		if (tree) {
			int h = 4 + r.nextInt(4);
			c.fill(x - 1, y, z - 1, x + 1, y, z + 1, SOIL);
			c.fill(x, y + 1, z, x, y + h, z, st(Blocks.CRIMSON_STEM));
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					for (int q = -1; q <= 2; q++) {
						double d = dx * dx + dz * dz + q * q * 3.2;
						if (d < 8.5 + 2.5 * p.hash(x + dx, q, z + dz) && !(dx == 0 && dz == 0 && q < 1) && c.free(x + dx, y + h + q, z + dz)) {
							c.set(x + dx, y + h + q, z + dz, p.hash(x + dx, q + 9, z + dz) < 0.05 ? st(Blocks.SHROOMLIGHT) : st(Blocks.NETHER_WART_BLOCK));
						}
					}
				}
			}
			c.set(x + 1, y + 1, z, FERN);
			c.set(x - 1, y + 1, z + 1, FERN);
			return;
		}
		switch (r.nextInt(6)) {
			case 0 -> {
				// a handcart
				c.fill(x - 1, y + 1, z, x + 1, y + 1, z, st(Blocks.CRIMSON_SLAB).setValue(SlabBlock.TYPE, SlabType.TOP));
				c.set(x, y + 2, z, r.nextBoolean() ? BARREL : st(Blocks.HAY_BLOCK));
				c.set(x + 1, y + 2, z, POT);
			}
			case 1 -> {
				c.set(x, y + 1, z, BARREL);
				c.set(x, y + 2, z, BARREL);
				c.set(x + 1, y + 1, z, BARREL);
				c.set(x, y + 1, z + 1, POT);
			}
			case 2 -> {
				// washing on a line
				c.fill(x - 1, y + 1, z, x - 1, y + 3, z, FENCE);
				c.fill(x + 1, y + 1, z, x + 1, y + 3, z, FENCE);
				c.set(x, y + 3, z, wool(r));
			}
			case 3 -> {
				// a small champion on a block
				c.set(x, y + 1, z, BRICKS);
				c.set(x, y + 2, z, st(MarsCityBlocks.MURAL_CHAMPION));
				c.set(x, y + 3, z, LANTERN);
			}
			case 4 -> {
				c.fill(x - 1, y, z - 1, x + 1, y, z + 1, SOIL);
				c.fill(x - 1, y + 1, z - 1, x + 1, y + 1, z + 1, FERN);
				c.set(x, y + 1, z, st(Blocks.CAMPFIRE).setValue(net.minecraft.world.level.block.CampfireBlock.LIT, true));
			}
			default -> {
				c.fill(x - 1, y + 1, z, x + 1, y + 1, z, SLAB);
				c.set(x + 1, y + 1, z + 1, DRUM);
			}
		}
	}
}
