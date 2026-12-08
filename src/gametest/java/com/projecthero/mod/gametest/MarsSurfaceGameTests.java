package com.projecthero.mod.gametest;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.mars.surface.MarsFinds;
import com.projecthero.mod.space.mars.surface.MarsGround;
import com.projecthero.mod.space.mars.surface.MarsMap;
import com.projecthero.mod.space.mars.surface.MarsOldGround;
import com.projecthero.mod.space.worldgen.PlanetTerrain;
import com.projecthero.mod.space.worldgen.PlanetTerrain.Variant;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.2 Mars update: the new regions, their contents and the old ground, as plain terrain maths (no Mars world needed). */
public class MarsSurfaceGameTests implements FabricGameTest {
	private static final long SEED = 90210L;

	private static BlockState[] fill(PlanetTerrain t, int x, int z) {
		BlockState[] col = new BlockState[384];
		PlanetTerrain.Column c = t.column(x, z);
		t.fillColumn(x, z, c, -64, c.top(), col);
		return col;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void marsPlacesKeepApart(GameTestHelper helper) {
		PlanetTerrain t = new PlanetTerrain(PlanetTerrain.Planet.MARS, SEED);
		MarsMap m = t.mars().map();
		for (long k = -4; k <= 4; k++) {
			MarsMap.Layout a = m.layout(k), b = m.layout(k + 1);
			MarsMap.Spot[] s = { a.olympus(), a.dunes(), a.crystal(), a.city(), b.olympus(), b.dunes(), b.crystal(), b.city() };
			for (int i = 0; i < s.length; i++) {
				for (int j = 0; j < i; j++) {
					helper.assertTrue(s[i].distance(s[j].x(), s[j].z()) > 1000, "places keep 1000 apart in cell " + k);
				}
			}
			helper.assertTrue(t.variant(a.olympus().x(), a.olympus().z()) == Variant.MARS_OLYMPUS, "Olympus biome");
			helper.assertTrue(t.variant(a.dunes().x(), a.dunes().z()) == Variant.MARS_DUNES, "dunes biome");
			helper.assertTrue(t.variant(a.crystal().x(), a.crystal().z()) == Variant.MARS_CRYSTAL, "crystal biome");
			for (int i = 0; i < 64; i++) {
				double ang = i * 0.39, r = MarsMap.CITY_RADIUS * ((i % 8) + 1) / 8.0;
				int h = t.surfaceHeight((int) (a.city().x() + Math.cos(ang) * r), (int) (a.city().z() + Math.sin(ang) * r));
				helper.assertTrue(h >= MarsMap.PLATEAU_MIN, "the plateau covers the city: " + h);
			}
			for (MarsMap.Entrance e : m.entrances(k)) {
				for (int out = 1; out < 100; out += 9) {
					int h = t.surfaceHeight(e.x() + e.facing().getStepX() * out, e.z() + e.facing().getStepZ() * out);
					helper.assertTrue(h == MarsMap.DOOR_Y, "a level way to the door: " + h);
				}
			}
			helper.assertTrue(m.shafts(k).size() > 0, "hatches in cell " + k);
			helper.assertTrue(m.noShaft(a.olympus().x() + 300, a.olympus().z()) && m.noShaft(a.dunes().x(), a.dunes().z()) && m.noShaft(a.crystal().x(), a.crystal().z())
					&& !m.noShaft(a.city().x(), a.city().z()), "where the cities' wells may open");
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void marsOlympusHoldsItsLava(GameTestHelper helper) {
		PlanetTerrain t = new PlanetTerrain(PlanetTerrain.Planet.MARS, SEED);
		MarsMap.Spot o = t.mars().map().layout(0).olympus();
		int n = 116, size = n * 2 + 1, lava = 0, crimsonite = 0, high = 0;
		BlockState[][] cols = new BlockState[size * size][];
		for (int x = -n; x <= n; x++) {
			for (int z = -n; z <= n; z++) {
				cols[(x + n) * size + z + n] = fill(t, o.x() + x, o.z() + z);
				high = Math.max(high, t.surfaceHeight(o.x() + x, o.z() + z));
			}
		}
		for (int x = 1; x < size - 1; x++) {
			for (int z = 1; z < size - 1; z++) {
				BlockState[] c = cols[x * size + z];
				for (int y = 100; y < 380; y++) {
					if (c[y] == null) {
						continue;
					}
					crimsonite += c[y].is(SpaceBlocks.CRIMSONITE_ORE) ? 1 : 0;
					if (c[y].is(Blocks.LAVA)) {
						lava++;
						for (BlockState s : new BlockState[] { c[y - 1], cols[(x - 1) * size + z][y], cols[(x + 1) * size + z][y], cols[x * size + z - 1][y], cols[x * size + z + 1][y] }) {
							helper.assertTrue(s != null && !s.isAir(), "lava at Y " + (y - 64) + " would run out");
						}
					}
				}
			}
		}
		helper.assertTrue(high > 255 && high < 300, "Olympus's height: " + high);
		helper.assertTrue(lava > 20_000 && crimsonite > 60, "lava " + lava + ", Crimsonite " + crimsonite);
		helper.assertTrue(t.mars().tubeMouths(0).size() == 3, "three tube mouths");
		for (int i = 0; i < 4; i++) {
			for (double[] w : t.mars().tubeWay(0, i)) {
				BlockState s = fill(t, (int) Math.floor(w[0]), (int) Math.floor(w[2]))[(int) Math.floor(w[1]) + 64];
				helper.assertTrue(s == null || s.isAir(), "lava tube " + i + " is shut at " + (int) w[0] + " " + (int) w[1] + " " + (int) w[2] + ": " + s);
			}
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void marsDunesAndCanyonsAreMadeOfTheRightThings(GameTestHelper helper) {
		PlanetTerrain t = new PlanetTerrain(PlanetTerrain.Planet.MARS, SEED);
		MarsMap.Layout l = t.mars().map().layout(0);
		int low = 999, high = 0, crystal = 0, ore = 0, floor = 999;
		for (int x = -200; x <= 200; x += 8) {
			for (int z = -200; z <= 200; z += 8) {
				int wx = l.dunes().x() + x, wz = l.dunes().z() + z, h = t.surfaceHeight(wx, wz);
				low = Math.min(low, h);
				high = Math.max(high, h);
				BlockState[] c = fill(t, wx, wz);
				for (int y = h; y > h - 14; y--) {
					helper.assertTrue(c[y + 64] != null && c[y + 64].is(SpaceBlocks.CRIMSON_SAND), "deep sand at depth " + (h - y));
				}
				wx = l.crystal().x() + x;
				wz = l.crystal().z() + z;
				floor = Math.min(floor, t.surfaceHeight(wx, wz));
				for (BlockState s : fill(t, wx, wz)) {
					crystal += s != null && (s.is(SpaceBlocks.CANYON_CRYSTAL) || s.is(SpaceBlocks.BRIGHT_CANYON_CRYSTAL)) ? 1 : 0;
					ore += s != null && s.is(SpaceBlocks.CRIMSONITE_ORE) ? 1 : 0;
				}
			}
		}
		helper.assertTrue(high - low > 25 && low - MarsGround.DUNE_FLOOR >= 15, "giant dunes: " + low + " to " + high);
		helper.assertTrue(floor > MarsMap.DEEP && floor < 30, "deep crystal canyons: " + floor);
		helper.assertTrue(crystal > 2000 && ore > 3, "crystal " + crystal + ", Crimsonite " + ore);
		int[] kinds = new int[MarsFinds.Kind.values().length];
		for (long i = -32; i <= 32; i++) {
			for (long j = -9; j <= 9; j++) {
				MarsFinds.Site s = MarsFinds.site(t, i, j);
				if (s != null) {
					kinds[s.kind().ordinal()]++;
				}
			}
		}
		for (MarsFinds.Kind k : MarsFinds.Kind.values()) {
			helper.assertTrue(kinds[k.ordinal()] > 3, "finds: " + k + " " + kinds[k.ordinal()]);
		}
		helper.succeed();
	}

	/** Chunks from before the update keep their ground, the places move off them, and the new land meets them without a cliff. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void marsOldGroundStays(GameTestHelper helper) {
		PlanetTerrain free = new PlanetTerrain(PlanetTerrain.Planet.MARS, SEED);
		MarsMap.Spot was = free.mars().map().layout(0).olympus();
		LongOpenHashSet set = new LongOpenHashSet();
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				set.add(ChunkPos.asLong((was.x() >> 4) + x, (was.z() >> 4) + z));
			}
		}
		MarsOldGround old = new MarsOldGround(set);
		PlanetTerrain t = new PlanetTerrain(PlanetTerrain.Planet.MARS, SEED, old);
		helper.assertTrue(old.fresh(was.x(), was.z()) == 0 && old.fresh(was.x() + 400, was.z()) == 1, "old ground is known");
		MarsMap.Spot now = t.mars().map().layout(0).olympus();
		helper.assertTrue(now == null || now.distance(was.x(), was.z()) > 500, "Olympus moved off the old chunks");
		int worst = 0;
		for (int x = was.x() - 180; x < was.x() + 180; x++) {
			PlanetTerrain.Column a = t.column(x, was.z()), b = t.column(x + 1, was.z());
			if (old.fresh(x, was.z()) == 0) {
				helper.assertTrue(MarsGround.taken(a) == 0, "an old column keeps its old shape");
			} else if (a.canyon == 0 && b.canyon == 0 && a.mesa == 0 && b.mesa == 0 && a.crystal == 0 && b.crystal == 0) {
				worst = Math.max(worst, Math.abs(a.top() - b.top()));
			}
		}
		helper.assertTrue(worst <= 8, "no cliff round the old ground: " + worst);
		helper.succeed();
	}
}
