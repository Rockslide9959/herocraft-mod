package com.projecthero.mod.space.mars.city;

import static com.projecthero.mod.space.mars.city.CityHomes.*;
import static com.projecthero.mod.space.mars.city.CityPlan.*;

import java.util.SplittableRandom;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.mars.city.CityFolk.Job;
import com.projecthero.mod.space.mars.city.CityFolk.Place;
import com.projecthero.mod.space.mars.city.CityFolk.Use;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BlastFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/** v0.18.2: the great buildings of a Martian city, its bridges, and what hangs from its roof. The statues are {@link CityStatues}. */
final class CityLandmarks {
	private static final BlockState LAVA_ = st(Blocks.LAVA), WATER_ = st(Blocks.WATER), CHAMPION = st(MarsCityBlocks.MURAL_CHAMPION), BEAST = st(MarsCityBlocks.MURAL_BEAST),
			CHAINS = st(MarsCityBlocks.MURAL_CHAINS), GOLD = st(Blocks.GILDED_BLACKSTONE);

	private CityLandmarks() {
	}

	static BlockState mural(int i) {
		return i % 3 == 0 ? CHAMPION : i % 3 == 1 ? BEAST : CHAINS;
	}

	static void banner(Canvas.Frame f, int x, int top, int z, int len, Direction facing) {
		for (int i = 0; i < len; i++) {
			f.set(x, top - i, z, st(MarsCityBlocks.ARES_BANNER).setValue(HorizontalDirectionalBlock.FACING, facing).setValue(AresBannerBlock.PART, i == 0 ? 0 : i == len - 1 ? 2 : 1));
		}
	}

	// ------------------------------------------------------------------ the temple

	static final CityLayout.Landmark TEMPLE = new CityLayout.Landmark() {
		@Override
		public void draw(CityLayout l, Canvas.Frame f, int w, int d, SplittableRandom r) {
			int m = w / 2;
			f.fill(0, 0, 0, w - 1, 0, d - 1, PAVING);
			d = w; // the rest is where the stair starts
			for (int s = 0; s < 5; s++) {
				int a = 1 + s * 4, y = 1 + s * 5;
				f.fill(a, y, a, w - 1 - a, y + 4, d - 1 - a, s % 2 == 0 ? BRICKS : ROCK_BRICKS);
				f.fill(a, y + 4, a, w - 1 - a, y + 4, d - 1 - a, s % 2 == 0 ? COPPER : PILLAR);
				for (int x = a + 2; x < w - 1 - a; x += 4) {
					f.fill(x, y + 1, a, x, y + 2, a, WINDOW);
					f.fill(x, y + 1, d - 1 - a, x, y + 2, d - 1 - a, WINDOW);
					f.fill(a, y + 1, x, a, y + 2, x, WINDOW);
					f.fill(w - 1 - a, y + 1, x, w - 1 - a, y + 2, x, WINDOW);
				}
				for (int q = 0; q < 4 && s < 4; q++) {
					int x = q < 2 ? a : w - 1 - a, z = (q & 1) == 0 ? a : d - 1 - a;
					f.set(x, y + 4, z, st(Blocks.NETHERRACK));
					f.set(x, y + 5, z, st(Blocks.FIRE));
				}
			}
			// the shrine on top: a crystal over four pillars
			int top = 26, a = 17;
			for (int q = 0; q < 4; q++) {
				int x = q < 2 ? a : w - 1 - a, z = (q & 1) == 0 ? a : d - 1 - a;
				f.fill(x, top, z, x, top + 6, z, PILLAR);
			}
			f.fill(a, top + 7, a, w - 1 - a, top + 7, d - 1 - a, PATINA);
			f.fill(a + 1, top + 8, a + 1, w - 2 - a, top + 8, d - 2 - a, PATINA);
			f.fill(m, top + 9, m, m, top + 13, m, COPPER);
			f.fill(m - 1, top + 2, m - 1, m + 1, top + 4, m + 1, HEART);
			// the stair up the front: cut into each step of the temple, with a landing between
			for (int i = 0; i < 25; i++) {
				int z = d + 6 - i;
				f.fill(m - 3, 1, z, m + 3, i, z, BRICKS);
				f.fill(m - 3, i + 1, z, m + 3, i + 4, z, AIR);
				f.fill(m - 3, i + 1, z, m + 3, i + 1, z, stair(MarsCityBlocks.ARES_PAVING_STAIRS, Direction.NORTH));
				for (int x : new int[] { m - 4, m + 4 }) {
					f.fill(x, 1, z, x, i + 2, z, i % 6 == 3 ? PILLAR : BRICKS);
					if (i % 6 == 3) {
						f.set(x, i + 3, z, LANTERN);
					}
				}
			}
			// the hall inside, in from both sides
			f.fill(9, 1, 5, w - 10, 9, 20, AIR);
			f.fill(9, 0, 5, w - 10, 0, 20, PAVING);
			f.fill(0, 1, 12, w - 1, 4, 14, AIR);
			f.fill(0, 5, 12, 0, 5, 14, GLYPHS);
			f.fill(w - 1, 5, 12, w - 1, 5, 14, GLYPHS);
			for (int z = 8; z < 20; z += 4) {
				for (int x : new int[] { 12, w - 13 }) {
					f.fill(x, 1, z, x, 9, z, PILLAR);
					f.set(x, 9, z + 1, HANGING);
				}
			}
			for (int x = 10; x < w - 10; x++) {
				f.fill(x, 3, 4, x, 5, 4, mural(x / 3));
			}
			f.fill(m - 3, 1, 6, m + 3, 1, 8, GOLD);
			f.fill(m - 1, 2, 6, m + 1, 2, 6, HEART);
			f.loot(m - 2, 2, 7, CHEST, "mars_city_temple", r.nextLong());
			f.loot(m + 2, 2, 7, CHEST, "mars_city_temple", r.nextLong());
			f.fill(m, 1, 9, m, 1, 19, st(Blocks.RED_CARPET));
		}

		@Override
		public void people(CityLayout l, Canvas.Frame f, int w, int d) {
			l.live(Job.SCHOLAR, l.place(f, w / 2, 1, 10, 0, Use.STAND), null);
			l.live(Job.SCHOLAR, l.place(f, w / 2 - 4, 1, 15, 180, Use.SIT), null);
			l.live(Job.FOLK, l.place(f, w / 2 + 4, 1, 16, 180, Use.SIT), null);
			l.live(Job.FOLK, l.place(f, w / 2 + 2, 1, 18, 180, Use.SIT), null);
			l.live(Job.GUARD, l.place(f, 3, 1, 12, 90, Use.STAND), null);
		}
	};

	// ------------------------------------------------------------------ the hall of champions

	static final CityLayout.Landmark HALL = new CityLayout.Landmark() {
		@Override
		public void draw(CityLayout l, Canvas.Frame f, int w, int d, SplittableRandom r) {
			int m = w / 2, h = 19, porch = d - 9;
			f.fill(0, 0, 0, w - 1, 0, d - 1, PAVING);
			f.fill(1, 1, 1, w - 2, h, porch, BRICKS);
			f.fill(2, 1, 2, w - 3, h - 1, porch - 1, AIR);
			f.fill(m, 1, 7, m, 1, d - 2, st(Blocks.RED_CARPET));
			// the roof: steps and a lit ridge, over the porch too
			for (int s = 0; s < 4; s++) {
				f.fill(s * 3, h + s * 2, 0, w - 1 - s * 3, h + 1 + s * 2, d - 1, s % 2 == 0 ? PATINA : COPPER);
			}
			f.fill(m - 1, h + 8, 1, m + 1, h + 8, d - 2, WINDOW);
			for (int i = 0; i < 6; i++) {
				int x = i < 3 ? 1 + i * 5 : w - 3 - (5 - i) * 5;
				f.fill(x, 1, d - 2, x + 1, h - 1, d - 2, PILLAR);
				f.fill(x, 1, d - 3, x + 1, 1, d - 1, POLISHED);
				f.fill(x, h - 1, d - 3, x + 1, h - 1, d - 1, COPPER);
				if (i != 2 && i != 3) {
					banner(f, x, h - 2, porch + 1, 9, Direction.SOUTH);
				}
			}
			f.fill(m - 2, 1, porch, m + 2, 9, porch, AIR);
			f.fill(m - 3, 10, porch, m + 3, 10, porch, GLYPHS);
			f.fill(m - 3, 12, porch, m + 3, 16, porch, CHAMPION);
			f.set(m - 4, h - 1, d - 5, HANGING);
			f.set(m + 4, h - 1, d - 5, HANGING);
			for (int z = 5; z < porch - 3; z += 8) {
				for (int side = 0; side < 2; side++) {
					int x = side == 0 ? 5 : w - 6;
					f.fill(x - 2, 1, z - 2, x + 2, 1, z + 2, POLISHED);
					f.set(side == 0 ? x + 2 : x - 2, 1, z, GLYPHS);
					CityStatues.draw(l.p, f.c, f.x(x, z), f.oy + 2, f.z(x, z), 12, f.rot.ordinal() + (side == 0 ? 3 : 1), z / 8 + side * 2, true);
					f.fill(side == 0 ? 2 : w - 3, 1, z + 4, side == 0 ? 2 : w - 3, h - 1, z + 4, PILLAR);
					f.set(side == 0 ? 3 : w - 4, 7, z + 4, SLAB_TOP);
					f.set(side == 0 ? 3 : w - 4, 8, z + 4, LANTERN);
				}
				f.fill(m, 13, z + 1, m, h - 1, z + 1, CHAIN);
				f.fill(m - 1, 12, z, m + 1, 12, z + 2, COPPER);
				f.set(m, 11, z + 1, HEART);
			}
			// the champion's seat
			f.fill(m - 5, 1, 2, m + 5, 1, 6, POLISHED);
			f.fill(m - 3, 2, 2, m + 3, 2, 4, GOLD);
			f.fill(m - 1, 3, 2, m + 1, 7, 2, GOLD);
			f.set(m, 3, 3, stair(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.NORTH));
			f.set(m - 1, 3, 3, GOLD);
			f.set(m + 1, 3, 3, GOLD);
			f.fill(m - 6, 4, 1, m + 6, 12, 1, CLOTH);
			f.fill(m - 2, 8, 1, m + 2, 11, 1, CHAMPION);
			f.loot(m - 5, 2, 3, CHEST, "mars_city_temple", r.nextLong());
			f.set(m + 5, 2, 3, DRUM);
		}

		@Override
		public void people(CityLayout l, Canvas.Frame f, int w, int d) {
			l.live(Job.HERALD, l.place(f, w / 2 + 2, 2, 5, 0, Use.STAND), null);
			l.live(Job.GUARD, l.place(f, w / 2 - 4, 1, d - 7, 0, Use.STAND), null);
			l.live(Job.GUARD, l.place(f, w / 2 + 4, 1, d - 7, 0, Use.STAND), null);
			l.live(Job.FIGHTER, l.place(f, 10, 1, 12, 90, Use.STAND), null);
			l.live(Job.FOLK, l.place(f, w - 11, 1, 20, -90, Use.STAND), null);
			l.live(Job.SCHOLAR, l.place(f, 10, 1, 28, 90, Use.STAND), null);
		}
	};

	// ------------------------------------------------------------------ the great forge

	static final CityLayout.Landmark FORGE = new CityLayout.Landmark() {
		@Override
		public void draw(CityLayout l, Canvas.Frame f, int w, int d, SplittableRandom r) {
			int m = w / 2, h = 12;
			BlockState black = st(Blocks.POLISHED_BLACKSTONE_BRICKS);
			f.fill(0, -1, 0, w - 1, 0, d - 1, BRICKS);
			f.fill(1, 1, 1, w - 2, h, d - 4, BRICKS);
			f.fill(2, 1, 2, w - 3, h - 1, d - 4, AIR);
			f.fill(1, h, 1, w - 2, h, d - 3, black);
			f.fill(5, h + 1, 5, w - 6, h + 4, d - 8, BRICKS);
			f.fill(6, h, 6, w - 7, h + 3, d - 9, AIR);
			f.fill(7, h + 4, 7, w - 8, h + 4, d - 10, st(Blocks.COPPER_GRATE));
			for (int x = 1; x < w; x += 7) {
				f.fill(x, 1, d - 4, x, h, d - 4, PILLAR);
				f.set(x, h - 1, d - 3, HANGING);
			}
			// lava comes down the back wall and runs to the middle
			f.fill(m - 2, 1, 1, m + 2, h - 2, 2, black);
			f.fill(m - 1, 1, 2, m + 1, h - 3, 2, LAVA_);
			f.fill(m - 2, 0, 2, m + 2, 0, d / 2 + 1, black);
			f.fill(m - 1, 0, 3, m + 1, 0, d / 2 - 1, LAVA_);
			f.fill(m - 2, 1, 3, m - 2, 1, d / 2, WALL);
			f.fill(m + 2, 1, 3, m + 2, 1, d / 2, WALL);
			f.fill(m - 2, 1, 3, m + 2, 1, 3, black);
			f.fill(m - 2, 1, d / 2, m + 2, 1, d / 2, WALL);
			for (int side = -1; side <= 1; side += 2) {
				for (int z = 5; z < d - 7; z += 6) {
					f.set(m + side * 6, 1, z, st(Blocks.ANVIL).setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
					f.set(m + side * 8, 1, z + 1, st(Blocks.SMITHING_TABLE));
					f.fill(m + side * 12, 1, z, m + side * 12, 2, z + 1, st(Blocks.BLAST_FURNACE).setValue(BlastFurnaceBlock.LIT, true).setValue(HorizontalDirectionalBlock.FACING,
							side < 0 ? Direction.EAST : Direction.WEST));
					f.fill(m + side * 12, 3, z, m + side * 12, 3, z + 1, st(Blocks.RAW_COPPER_BLOCK));
				}
				// the chimneys
				int x = m + side * 11;
				f.fill(x - 2, h, 2, x + 2, h + 24, 6, BRICKS);
				f.fill(x - 2, h + 8, 2, x + 2, h + 8, 6, COPPER);
				f.fill(x - 2, h + 18, 2, x + 2, h + 18, 6, COPPER);
				f.fill(x - 1, h + 22, 3, x + 1, h + 24, 5, AIR);
				f.fill(x - 1, h + 21, 3, x + 1, h + 21, 5, st(Blocks.MAGMA_BLOCK));
				f.set(x, h + 22, 4, st(Blocks.CAMPFIRE).setValue(CampfireBlock.SIGNAL_FIRE, true));
			}
			f.loot(2, 1, d - 6, CHEST.setValue(HorizontalDirectionalBlock.FACING, Direction.EAST), "mars_city_smithy", r.nextLong());
			f.loot(w - 3, 1, d - 6, CHEST.setValue(HorizontalDirectionalBlock.FACING, Direction.WEST), "mars_city_smithy", r.nextLong());
			f.fill(3, 1, d - 8, 4, 2, d - 8, st(SpaceBlocks.MARTIAN_IRON_ORE));
		}

		@Override
		public void people(CityLayout l, Canvas.Frame f, int w, int d) {
			int m = w / 2;
			for (int z = 5; z < d - 7; z += 6) {
				l.live(Job.SMITH, l.place(f, m - 5, 1, z, 90, Use.WORK), null);
				l.live(Job.SMITH, l.place(f, m + 5, 1, z, -90, Use.WORK), null);
			}
			l.live(Job.OUTFITTER, l.place(f, m, 1, d - 5, 0, Use.STAND), null);
		}
	};

	// ------------------------------------------------------------------ the barracks

	static final CityLayout.Landmark BARRACKS = new CityLayout.Landmark() {
		@Override
		public void draw(CityLayout l, Canvas.Frame f, int w, int d, SplittableRandom r) {
			int m = w / 2;
			f.fill(0, -1, 0, w - 1, -1, d - 1, BRICKS);
			f.fill(0, 0, 0, w - 1, 0, d - 1, st(SpaceBlocks.MARTIAN_SAND));
			f.fill(0, 1, 0, w - 1, 7, d - 1, BRICKS);
			f.fill(1, 1, 1, w - 2, 8, d - 2, AIR);
			for (int x = 0; x < w; x += 2) {
				f.set(x, 8, d - 1, BRICKS);
				f.set(x, 8, 0, BRICKS);
				f.set(0, 8, x, BRICKS);
				f.set(w - 1, 8, x, BRICKS);
			}
			for (int q = 0; q < 4; q++) {
				int x = q < 2 ? 0 : w - 4, z = (q & 1) == 0 ? 0 : d - 4;
				f.fill(x, 1, z, x + 3, 13, z + 3, ROCK_BRICKS);
				f.fill(x, 14, z, x + 3, 14, z + 3, COPPER);
				f.fill(x + 1, 15, z + 1, x + 2, 15, z + 2, st(Blocks.NETHERRACK));
				f.fill(x + 1, 16, z + 1, x + 2, 16, z + 2, st(Blocks.FIRE));
				f.fill(x + 1, 9, z, x + 2, 10, z, WINDOW);
				f.fill(x + 1, 9, z + 3, x + 2, 10, z + 3, WINDOW);
			}
			f.fill(m - 2, 1, d - 1, m + 2, 5, d - 1, AIR);
			f.fill(m - 3, 6, d - 1, m + 3, 6, d - 1, GLYPHS);
			// the bunkhouse along the back
			f.fill(5, 1, 1, w - 6, 5, 9, ROCK_BRICKS);
			f.fill(6, 1, 2, w - 7, 5, 8, AIR);
			f.fill(6, 0, 2, w - 7, 0, 8, PAVING);
			f.fill(5, 6, 1, w - 6, 6, 9, PATINA);
			f.fill(m, 1, 9, m, 2, 9, AIR);
			for (int x = 7; x < w - 7; x += 2) {
				if (Math.abs(x - m) > 1) {
					BlockState mat = MAT.setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH);
					f.set(x, 1, 2, mat.setValue(com.projecthero.mod.space.village.SleepingMatBlock.HEAD, true));
					f.set(x, 1, 3, mat);
					if (x % 4 == 1) {
						f.fill(x, 2, 9, x, 3, 9, WINDOW);
					}
				}
			}
			f.set(m - 4, 5, 5, HANGING);
			f.set(m + 4, 5, 5, HANGING);
			f.loot(6, 1, 8, CHEST.setValue(HorizontalDirectionalBlock.FACING, Direction.EAST), "mars_city_smithy", r.nextLong());
			// the yard: straw men, drums, a ring to fight in
			for (int x = 6; x < w - 5; x += 5) {
				f.set(x, 1, 13, FENCE);
				f.set(x, 2, 13, st(Blocks.HAY_BLOCK));
				f.set(x, 3, 13, st(Blocks.CARVED_PUMPKIN).setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
			}
			for (int x = -6; x <= 6; x++) {
				for (int z = -6; z <= 6; z++) {
					double q = Math.hypot(x, z);
					if (q < 6.4 && q > 5.4) {
						f.set(m + x, 0, 23 + z, POLISHED);
					}
				}
			}
			f.set(3, 1, 20, DRUM);
			f.set(3, 1, 22, DRUM);
			f.set(w - 4, 1, 21, DRUM);
			f.set(3, 1, 29, LANTERN);
			f.set(w - 4, 1, 29, LANTERN);
			f.set(3, 1, 12, LANTERN);
			f.set(w - 4, 1, 12, LANTERN);
		}

		@Override
		public void people(CityLayout l, Canvas.Frame f, int w, int d) {
			int m = w / 2;
			l.live(Job.FIGHTER, l.place(f, m - 1, 1, 23, -90, Use.SPAR), null);
			l.live(Job.FIGHTER, l.place(f, m + 1, 1, 23, 90, Use.SPAR), null);
			for (int x = 6; x < w - 5; x += 5) {
				l.live(Job.FIGHTER, l.place(f, x, 1, 15, 180, Use.SPAR), null);
			}
			l.live(Job.GUARD, l.place(f, m - 4, 1, d + 1, 0, Use.STAND), null);
			l.live(Job.GUARD, l.place(f, m + 4, 1, d + 1, 0, Use.STAND), null);
			l.live(Job.GUARD, l.place(f, m - 6, 1, 18, 0, Use.STAND), null);
			l.live(Job.OUTFITTER, l.place(f, w - 6, 1, 24, 90, Use.STAND), null);
		}
	};

	// ------------------------------------------------------------------ the market

	private static final Job[] STALLS = { Job.FARMER, Job.JEWELLER, Job.COOK, Job.WEAVER, Job.OUTFITTER, Job.APOTHECARY, Job.FARMER, Job.SMITH };

	static final CityLayout.Landmark MARKET = new CityLayout.Landmark() {
		@Override
		public void draw(CityLayout l, Canvas.Frame f, int w, int d, SplittableRandom r) {
			int m = w / 2;
			for (int x = 0; x < w; x++) {
				for (int z = 0; z < d; z++) {
					f.set(x, 0, z, (x + z) % 6 == 0 || Math.abs(x - z) % 6 == 0 ? POLISHED : PAVING);
				}
			}
			for (int x = -5; x <= 5; x++) {
				for (int z = -5; z <= 5; z++) {
					double q = Math.hypot(x, z);
					if (q < 5.4) {
						f.set(m + x, 1, m + z, q > 4.3 ? st(Blocks.POLISHED_BLACKSTONE) : WATER_);
					}
				}
			}
			f.fill(m - 1, 1, m - 1, m + 1, 3, m + 1, POLISHED);
			CityStatues.draw(l.p, f.c, f.x(m, m), f.oy + 4, f.z(m, m), 11, f.rot.ordinal(), 1, true);
			for (int i = 0; i < 8; i++) {
				int x = 5 + (i & 3) * 9, z = i < 4 ? 4 : d - 9;
				BlockState cloth = wool(r), other = i % 2 == 0 ? st(Blocks.WHITE_WOOL) : CLOTH;
				f.fill(x - 2, 1, z + 1, x + 2, 1, z + 1, st(Blocks.CRIMSON_SLAB).setValue(SlabBlock.TYPE, SlabType.TOP));
				f.fill(x - 2, 1, z - 2, x + 2, 1, z - 2, BARREL);
				for (int dx = -2; dx <= 2; dx += 4) {
					f.fill(x + dx, 1, z - 2, x + dx, 3, z - 2, FENCE);
					f.fill(x + dx, 1, z + 1, x + dx, 3, z + 1, FENCE);
				}
				for (int dx = -3; dx <= 3; dx++) {
					BlockState s = (dx & 1) == 0 ? cloth : other;
					f.fill(x + dx, 4, z - 2, x + dx, 4, z + 1, s);
					f.set(x + dx, 3, z + 2, s);
				}
				f.set(x, 3, z, HANGING);
				BlockState cluster = st(SpaceBlocks.ARES_CRYSTAL_CLUSTER);
				BlockState[] goods = switch (STALLS[i]) {
					case FARMER -> new BlockState[] { st(Blocks.MELON), st(Blocks.HAY_BLOCK), POT };
					case JEWELLER -> new BlockState[] { cluster, POT, cluster };
					case COOK -> new BlockState[] { st(Blocks.SMOKER), POT, st(Blocks.CAKE) };
					case WEAVER -> new BlockState[] { wool(r), wool(r), wool(r) };
					case APOTHECARY -> new BlockState[] { POT, st(Blocks.BREWING_STAND), POT };
					default -> new BlockState[] { POT, st(Blocks.ANVIL), st(Blocks.COPPER_BLOCK) };
				};
				for (int k = 0; k < 3; k++) {
					f.set(x - 1 + k, 2, z - 2, goods[k]);
				}
				f.set(x + 1, 2, z + 1, POT);
			}
		}

		@Override
		public void people(CityLayout l, Canvas.Frame f, int w, int d) {
			for (int i = 0; i < 8; i++) {
				int x = 5 + (i & 3) * 9, z = i < 4 ? 4 : d - 9;
				l.live(STALLS[i], l.place(f, x, 1, z, 0, Use.WORK), null);
				l.live(Job.FOLK, l.place(f, x + (i & 1), 1, z + 3, 180, Use.STAND), null);
			}
			l.live(Job.GUARD, l.place(f, w / 2 + 8, 1, w / 2, 0, Use.STAND), null);
			l.live(Job.FOLK, l.place(f, w / 2 - 7, 1, w / 2 + 1, -90, Use.SIT), null);
			l.live(Job.FOLK, l.place(f, w / 2 - 7, 1, w / 2 - 1, -90, Use.SIT), null);
		}
	};

	// ------------------------------------------------------------------ the arena

	/** Seats rise this much for each block outward. */
	static final double RISE = 0.72;

	/** A round arena centred on the plan's (u, v): sand at {@code floor}, seats rising outward, its outer arcade standing on {@code ground}. */
	static void colosseum(CityLayout l, int u, int v, int inner, int outer, int floor, int ground) {
		CityPlan p = l.p;
		int x = p.wx(u, v), z = p.wz(u, v), top = Math.max(floor + 8 + (int) ((outer - 5 - inner) * RISE), ground + 12);
		boolean sunk = ground - floor > 6;
		for (int dx = -outer - 3; dx <= outer + 3; dx++) {
			for (int dz = -outer - 3; dz <= outer + 3; dz++) {
				double d = Math.hypot(dx, dz);
				if (d < outer + 3) {
					p.level(x + dx, z + dz, x + dx, z + dz, d < outer ? floor : ground, d < outer ? MARK : PLAZA);
					p.take(x + dx, z + dz, x + dx, z + dz);
				}
			}
		}
		p.add(x - outer, z - outer, x + outer, z + outer, c -> {
			for (int wx = Math.max(c.x0, x - outer); wx <= Math.min(c.x0 + 15, x + outer); wx++) {
				for (int wz = Math.max(c.z0, z - outer); wz <= Math.min(c.z0 + 15, z + outer); wz++) {
					arena(c, wx, wz, wx - x, wz - z, inner, outer, floor, ground, top, sunk);
				}
			}
		});
		p.arenas.add(new CityCrowd.Arena(x, z, inner, outer, floor));
		// some fight, the rest watch (CityLayout.seats gives them their seats)
		for (int i = 0; i < 4; i++) {
			l.live(Job.FIGHTER, i % 3 == 0, 0, new Place(new BlockPos(x - 1 + 2 * (i & 1), floor + 1, z + (i >> 1) * 8), (i & 1) == 0 ? -90 : 90, Use.SPAR), null);
		}
		for (int i = 0; i < outer * 2; i++) {
			double a = p.random.nextDouble() * Math.PI * 2, d = inner + 2 + p.random.nextDouble() * Math.min(18, outer - inner - 8);
			int dx = (int) Math.round(d * Math.cos(a)), dz = (int) Math.round(d * Math.sin(a));
			d = Math.hypot(dx, dz);
			if (Math.abs(dx) > 3 && Math.abs(dz) > 3) {
				l.live(Job.FOLK, new Place(new BlockPos(x + dx, floor + 5 + (int) ((d - inner) * RISE), z + dz), (float) Math.toDegrees(Math.atan2(dx, -dz)), Use.WATCH), null);
			}
		}
	}

	private static void arena(Canvas c, int wx, int wz, int dx, int dz, int inner, int outer, int floor, int ground, int top, boolean sunk) {
		double d = Math.hypot(dx, dz);
		if (d >= outer) {
			return;
		}
		if (d < inner) {
			c.set(wx, floor, wz, d > inner - 2 ? BRICKS : (int) d == inner / 2 ? POLISHED : st(SpaceBlocks.MARTIAN_SAND));
			return;
		}
		int seat = floor + 4 + (int) ((d - inner) * RISE), off = Math.min(Math.abs(dx), Math.abs(dz));
		double a = Math.atan2(dz, dx) * outer;
		if (d < outer - 5) {
			int cell = Math.floorMod((int) Math.floor(a), 22);
			c.fill(wx, floor, wz, wx, seat, wz, BRICKS);
			c.set(wx, seat, wz, cell < 2 ? COPPER : (int) d % 3 == 0 ? POLISHED : PAVING);
			if (d < inner + 1) {
				c.set(wx, seat + 1, wz, WALL);
				c.fill(wx, floor + 1, wz, wx, floor + 3, wz, mural((int) Math.floor(a / 4) & 7));
			} else if ((int) d % 9 == 4 && cell == 11) {
				c.set(wx, seat + 1, wz, LANTERN);
			}
		} else {
			// the arcade: rows of arches, a lit frieze, a walk along the top
			int cell = Math.floorMod((int) Math.floor(a), 7);
			for (int y = Math.min(floor, ground); y <= top; y++) {
				int q = Math.floorMod(y - ground, 8);
				boolean arch = y > ground && y < top - 3 && cell > 1 && cell < 6 && q > 0 && (q < 5 || q == 5 && cell > 2 && cell < 5) && d > outer - 4;
				BlockState s = y == top - 2 && d > outer - 2 ? cell == 3 ? GLYPHS : GOLD : y == top ? COPPER : q == 7 ? PILLAR : ROCK_BRICKS;
				c.set(wx, y, wz, !arch ? s : d < outer - 3 && (q == 3 || q == 2) && cell > 2 && cell < 5 ? WINDOW : AIR);
			}
			if (d > outer - 1.2 && cell % 2 == 0) {
				c.set(wx, top + 1, wz, BRICKS);
			}
		}
		if (off > 2) {
			return;
		}
		// the four ways in
		if (!sunk) {
			int y = (int) Math.round(floor + (ground - floor) * Math.min(1, Math.max(0, (d - inner - 2) / 10.0)));
			c.fill(wx, y + 1, wz, wx, y + 4, wz, AIR);
			c.set(wx, y, wz, PAVING);
			c.set(wx, y + 5, wz, off == 0 && (int) d % 4 == 0 ? GLYPHS : BRICKS);
		} else if (d > outer - 6) {
			c.fill(wx, ground + 1, wz, wx, ground + 5, wz, AIR);
			c.set(wx, ground, wz, PAVING);
			c.set(wx, ground + 6, wz, off == 0 ? GLYPHS : BRICKS);
		} else {
			// down through the seats; under them the fighters' gates
			c.set(wx, seat, wz, PAVING);
			if (d < inner + 8) {
				c.fill(wx, floor + 1, wz, wx, floor + 3, wz, d < inner + 1 ? st(Blocks.IRON_BARS) : AIR);
			}
		}
	}

	// ------------------------------------------------------------------ bridges

	/** A bridge over the rift at plan {@code u}, its deck at {@code y}. */
	static void bridge(CityLayout l, int u, int y, int half) {
		CityPlan p = l.p;
		int far = RIFT_HALF + 18;
		p.add(p.wx(u - half - 1, -far), p.wz(u - half - 1, -far), p.wx(u + half + 1, far), p.wz(u + half + 1, far), c -> {
			Canvas.Frame f = new Canvas.Frame(c, p.cx, 0, p.cz, p.turn);
			for (int x = -half - 1; x <= half + 1; x++) {
				boolean side = Math.abs(x) == half + 1;
				for (int v = -far; v <= far; v++) {
					double off = Math.abs(p.rift(u + x, v)), k = off / RIFT_HALF;
					if (k > 1.1) {
						continue;
					}
					f.set(u + x, y, v, side ? BRICKS : Math.abs(x) == half ? COPPER : PAVING);
					f.fill(u + x, y - 2 - (int) (18 * k * k), v, u + x, y - 1, v, Math.floorMod(v, 8) == 0 ? PILLAR : BRICKS);
					if (side) {
						f.set(u + x, y + 1, v, WALL);
						if (Math.floorMod(v, 8) == 0) {
							f.fill(u + x, y + 1, v, u + x, y + 3, v, PILLAR);
							f.set(u + x, y + 4, v, LANTERN);
						}
					}
				}
			}
		});
	}

	/** The way over the lake on plan side {@code t}. */
	static void causeway(CityLayout l, int t) {
		CityPlan p = l.p;
		int half = (t & 1) == 0 ? AVENUE : 4, s = half + 1, y = -218;
		p.add(p.wx(turnX(-s, LAKE_IN - 1, t), turnZ(-s, LAKE_IN - 1, t)), p.wz(turnX(-s, LAKE_IN - 1, t), turnZ(-s, LAKE_IN - 1, t)),
				p.wx(turnX(s, LAKE_OUT, t), turnZ(s, LAKE_OUT, t)), p.wz(turnX(s, LAKE_OUT, t), turnZ(s, LAKE_OUT, t)), c -> {
					Canvas.Frame f = new Canvas.Frame(c, p.cx, 0, p.cz, p.turn + t);
					for (int d = LAKE_IN - 1; d <= LAKE_OUT; d++) {
						int arch = Math.abs(Math.floorMod(d - LAKE_IN, 10) - 5);
						for (int x = -s; x <= s; x++) {
							f.set(x, y, d, Math.abs(x) >= half ? POLISHED : PAVING);
							f.fill(x, y - 12, d, x, y - 1, d, BRICKS);
							if (arch < 4) {
								f.fill(x, y - 11, d, x, y - 4, d, WATER_);
								f.fill(x, y - 3, d, x, arch < 3 ? y - 2 : y - 3, d, AIR);
							}
							if (Math.abs(x) == s) {
								f.set(x, y + 1, d, WALL);
								if (arch == 5) {
									f.fill(x, y + 1, d, x, y + 3, d, PILLAR);
									f.set(x, y + 4, d, LANTERN);
								}
							}
						}
					}
				});
	}

	/** Lava pours out of the cliff at both ends of the rift. */
	static void lavaFalls(CityLayout l) {
		CityPlan p = l.p;
		for (int side = -1; side <= 1; side += 2) {
			int u = side * ((int) p.radius(side, 0) + TIERS * LEDGE - 2), v = (int) Math.round(-13 * Math.sin(u / 47.0));
			int x = p.wx(u, v), z = p.wz(u, v);
			p.add(x - 8, z - 8, x + 8, z + 8, c -> {
				for (int dx = -8; dx <= 8; dx++) {
					for (int dz = -8; dz <= 8; dz++) {
						double d = Math.hypot(dx, dz);
						if (d < 5 && d >= 3.6) {
							c.fill(x + dx, -250, z + dz, x + dx, -168 - (int) d, z + dz, LAVA_);
						} else if (d < 3.6) {
							c.fill(x + dx, -250, z + dz, x + dx, -171, z + dz, st(SpaceBlocks.SCORCHED_ROCK));
						} else if (d < 8) {
							c.fill(x + dx, -171, z + dz, x + dx, -162, z + dz, st(SpaceBlocks.SCORCHED_ROCK));
						}
					}
				}
			});
		}
	}

	// ------------------------------------------------------------------ the spire

	static void spire(CityLayout l) {
		CityPlan p = l.p;
		int x = p.cx, z = p.cz, y0 = -218;
		p.take(x - 32, z - 32, x + 32, z + 32);
		p.add(x - 33, z - 33, x + 33, z + 33, c -> {
			for (int wx = Math.max(c.x0, x - 33); wx <= Math.min(c.x0 + 15, x + 33); wx++) {
				for (int wz = Math.max(c.z0, z - 33); wz <= Math.min(c.z0 + 15, z + 33); wz++) {
					for (int y = y0; y <= ROOF + 4; y++) {
						spire(c, wx, y, wz, wx - x, y - y0, wz - z);
					}
				}
			}
			// four doors
			for (int t = 0; t < 4; t++) {
				Canvas.Frame f = new Canvas.Frame(c, x, y0, z, t);
				f.fill(-3, 1, 15, 3, 7, 31, AIR);
				f.fill(-3, 0, 15, 3, 0, 31, PAVING);
				f.fill(-2, 8, 15, 2, 8, 27, GLYPHS);
				f.fill(-5, 1, 27, -4, 10, 28, PILLAR);
				f.fill(4, 1, 27, 5, 10, 28, PILLAR);
				banner(f, -5, 9, 29, 6, Direction.SOUTH);
				banner(f, 5, 9, 29, 6, Direction.SOUTH);
				f.loot(8, 1, 9, CHEST, "mars_city_temple", p.seed + t);
			}
			// a ring of fire high up
			for (int i = 0; i < 24; i++) {
				double a = i * Math.PI / 12;
				int rx = x + (int) Math.round(Math.cos(a) * 24), rz = z + (int) Math.round(Math.sin(a) * 24);
				c.fill(rx, -103, rz, rx, ROOF + 2, rz, CHAIN);
				c.fill(rx, -108, rz, rx, -104, rz, HEART);
			}
		});
		for (int i = 0; i < 14; i++) {
			double a = i * Math.PI / 7 + 0.2;
			l.live(i % 5 == 0 ? Job.GUARD : i == 1 ? Job.JEWELLER : i % 3 == 0 ? Job.SCHOLAR : Job.FOLK,
					new Place(new BlockPos(x + (int) Math.round(10 * Math.cos(a)), y0 + 1, z + (int) Math.round(10 * Math.sin(a))), (float) Math.toDegrees(a), Use.STAND), null);
		}
	}

	/** One block of the spire, {@code q} above its foot. */
	private static void spire(Canvas c, int wx, int y, int wz, int dx, int q, int dz) {
		double d = Math.hypot(dx, dz), a = Math.atan2(dz, dx), k = q / 144.0;
		double rad = 23 - 13 * Math.sin(Math.min(1, k * 1.25) * Math.PI / 2) + 14 * CityMath.smooth(0.82, 1, k) + (q < 10 ? (10 - q) * 0.5 : 0);
		int floor = q % 12;
		// a road winds round the outside, a turn every 36 blocks, one step up at a time
		if (q > 0 && q < 126 && d >= rad - 1 && d < rad + 5) {
			double turn = a / (2 * Math.PI) - q / 36.0;
			if (turn - Math.floor(turn) < 1 / 36.0 + 1e-9) {
				boolean edge = d >= rad + 4;
				c.set(wx, y, wz, edge ? COPPER : PAVING);
				c.set(wx, y - 1, wz, BRICKS);
				if (edge) {
					c.set(wx, y + 1, wz, WALL);
				}
				return;
			}
		}
		if (d >= rad) {
			return;
		}
		double hall = rad - 2.5;
		BlockState s;
		if (dx == 0 && dz == 0) {
			s = PILLAR;
		} else if (dx == 0 && dz == 1 && q > 0 && q < 121) {
			s = st(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.SOUTH);
		} else if (d > hall) {
			int m = Math.floorMod((int) Math.floor(a * rad), 5);
			s = floor == 0 ? COPPER : floor == 11 ? PILLAR : floor >= 4 && floor <= 7 && m >= 2 && m <= 3 && d > rad - 1.6 ? WINDOW : m == 0 ? PILLAR : q % 24 < 12 ? BRICKS : ROCK_BRICKS;
		} else if (q >= 132) {
			s = BRICKS;
		} else if (floor == 0) {
			s = dz > 0 && dz < 3 && Math.abs(dx) < 2 && q > 0 ? AIR : PAVING; // the ladder goes through every floor
		} else {
			s = floor == 11 && (Math.abs(dx) == 5 && Math.abs(dz) == 5 || Math.abs(dx) == 3 && dz == 0) ? HANGING : AIR;
		}
		c.set(wx, y, wz, s);
	}

	// ------------------------------------------------------------------ what hangs from the roof

	/** The Heart of Ares: a great crystal on chains over the middle of the city, its light. */
	static void heart(CityLayout l) {
		CityPlan p = l.p;
		int x = p.cx, z = p.cz, y = -128;
		p.add(x - 24, z - 24, x + 24, z + 24, c -> {
			for (int wx = Math.max(c.x0, x - 24); wx <= Math.min(c.x0 + 15, x + 24); wx++) {
				for (int wz = Math.max(c.z0, z - 24); wz <= Math.min(c.z0 + 15, z + 24); wz++) {
					int dx = wx - x, dz = wz - z;
					// a long cut gem, eight-sided, in two tilted bronze rings
					double d = Math.hypot(dx, dz), side = Math.max(Math.max(Math.abs(dx), Math.abs(dz)), (Math.abs(dx) + Math.abs(dz)) * 0.72);
					for (int q = -26; q <= 24; q++) {
						double wide = q < 4 ? 10.5 * (q + 26) / 30.0 : 10.5 * (24 - q) / 20.0;
						if (side < wide && side > wide - 3) {
							c.set(wx, y + q, wz, Math.floorMod(q + dx, 7) == 0 ? st(SpaceBlocks.BRIGHT_CANYON_CRYSTAL) : HEART);
						} else if (d > 15 && d < 18 && q == dx / 4 || d > 20 && d < 23 && q == -dz / 3) {
							c.set(wx, y + q, wz, d < 19 ? COPPER : PATINA);
						}
					}
					// four chains of big links
					int along = Math.min(Math.abs(dx), Math.abs(dz));
					if (Math.max(Math.abs(dx), Math.abs(dz)) == 16 && along <= 1) {
						for (int h = y + dx / 4 + 1; h <= ROOF + 4; h++) {
							int link = Math.floorMod(h, 6);
							if (along == 0 ? link == 0 || link == 5 || link == 2 : link > 0 && link < 5 && link != 2) {
								c.set(wx, h, wz, st(Blocks.WAXED_COPPER_BLOCK));
							}
						}
					}
				}
			}
		});
	}

	/** A tower built downward from the roof. */
	static void hangingTower(Canvas c, int x, int y, int z, int rad, int len, boolean dark) {
		for (int dx = -rad - 2; dx <= rad + 2; dx++) {
			for (int dz = -rad - 2; dz <= rad + 2; dz++) {
				int wx = x + dx, wz = z + dz;
				if (!c.in(wx, wz)) {
					continue;
				}
				double d = Math.hypot(dx, dz), a = Math.atan2(dz, dx);
				for (int q = -8; q < len; q++) {
					int step = Math.max(0, q) / 9, band = Math.floorMod(q, 9);
					double out = rad + 0.5 - step * (rad - 1.5) / (len / 9.0) + (band == 0 && q > 0 ? 1 : 0) + (q < 0 ? 1.2 : 0);
					if (d < out && y - q < ROOF + 6) {
						boolean lit = d > out - 1.5 && (band == 4 || band == 5) && q > 0 && Math.floorMod((int) Math.round(a * rad * 0.7), 2) == 0;
						c.set(wx, y - q, wz, band == 0 ? COPPER : lit ? WINDOW : dark ? BRICKS : ROCK_BRICKS);
					}
				}
			}
		}
		c.fill(x, y - len - 3, z, x, y - len, z, CHAIN);
		c.fill(x, y - len - 5, z, x, y - len - 4, z, HEART);
	}

	/** A caged ember on a long chain. */
	static void chandelier(Canvas c, int x, int top, int z, int y) {
		c.fill(x, y + 4, z, x, top + 2, z, CHAIN);
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				for (int q = -4; q <= 4; q++) {
					double d = Math.sqrt(dx * dx + dz * dz + q * q);
					if (d < 2.6) {
						c.set(x + dx, y + q, z + dz, HEART);
					} else if (d >= 3.4 && d < 4.4 && (dx == 0 || dz == 0 || q == 0)) {
						c.set(x + dx, y + q, z + dz, COPPER);
					}
				}
			}
		}
	}
}
