package com.projecthero.mod.gametest;

import java.util.EnumMap;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.worldgen.MoonMaw;
import com.projecthero.mod.space.worldgen.MoonRegions;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.2 Moon update: the four regions, the Maw, the powder, the three quest drops and the three mobs. */
public class MoonGameTests implements FabricGameTest {
	private static final long SEED = 20261207L;
	private static final int MIN_Y = -64, TOP = 200;

	private static BlockState[] fill(PlanetTerrain moon, int x, int z) {
		BlockState[] out = new BlockState[TOP - MIN_Y];
		moon.fillColumn(x, z, moon.column(x, z), MIN_Y, TOP, out);
		return out;
	}

	private static boolean open(BlockState s) {
		return s == null || s.isAir() || s.is(SpaceBlocks.SHADOW_VEIL) || s.is(SpaceBlocks.MOON_MAW_MARKER);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void moonHasFourRegionsAllEasyToFind(GameTestHelper h) {
		PlanetTerrain moon = new PlanetTerrain(PlanetTerrain.Planet.MOON, SEED);
		Map<PlanetTerrain.Variant, Integer> count = new EnumMap<>(PlanetTerrain.Variant.class);
		int n = 0;
		for (int x = -5000; x <= 5000; x += 50) {
			for (int z = -5000; z <= 5000; z += 50) {
				count.merge(moon.variant(x, z), 1, Integer::sum);
				n++;
			}
		}
		for (PlanetTerrain.Variant v : new PlanetTerrain.Variant[] { PlanetTerrain.Variant.MOON_HIGHLANDS, PlanetTerrain.Variant.MOON_DUNES,
				PlanetTerrain.Variant.MOON_MARIA, PlanetTerrain.Variant.MOON_SHADOW }) {
			h.assertTrue(count.getOrDefault(v, 0) > n * 0.06, v + " covers a fair share of the Moon: " + count + " of " + n);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void moonMawIsOpenAndDarkWithAMarker(GameTestHelper h) {
		PlanetTerrain moon = new PlanetTerrain(PlanetTerrain.Planet.MOON, SEED);
		int[] m = MoonRegions.nearestMaw(moon.seed(), 0, 0);
		h.assertTrue(Math.hypot(m[0], m[1]) < 5500, "a Maw is never further than a long walk: " + m[0] + ", " + m[1]);
		h.assertTrue(moon.variant(m[0], m[1]) == PlanetTerrain.Variant.MOON_SHADOW, "it is in the Shadow Craters");
		h.assertTrue(MoonMaw.CLEAR_RADIUS >= 35, "at least 70 blocks across");
		int floor = MoonRegions.MAW_FLOOR;
		for (int dx = -40; dx <= 40; dx += 5) {
			for (int dz = -40; dz <= 40; dz += 5) {
				if (dx * dx + dz * dz > 40 * 40) {
					continue;
				}
				BlockState[] col = fill(moon, m[0] + dx, m[1] + dz);
				h.assertTrue(!open(col[floor - MIN_Y]), "a floor at " + dx + ", " + dz);
				for (int y = floor + 1; y <= floor + 48; y++) {
					h.assertTrue(open(col[y - MIN_Y]), "open above the floor at " + dx + ", " + y + ", " + dz + ": " + col[y - MIN_Y]);
				}
				h.assertTrue(col[PlanetTerrain.VEIL_Y - MIN_Y] != null && col[PlanetTerrain.VEIL_Y - MIN_Y].is(SpaceBlocks.SHADOW_VEIL), "the veil keeps the sun out");
			}
		}
		h.assertTrue(MoonRegions.mawDistance(moon.seed(), m[0] + 30, m[1]) == 30, "distance to the Maw");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void moonQuestItemsRegistered(GameTestHelper h) {
		for (String id : new String[] { "lurker_claw", "astronaut_log", "hollow_mask", "blue_moon_shard" }) {
			h.assertTrue(BuiltInRegistries.ITEM.containsKey(ProjectHeroMod.id(id)), id);
		}
		h.assertFalse(SpaceBlocks.MOON_POWDER.defaultBlockState().isSuffocating(h.getLevel(), h.absolutePos(net.minecraft.core.BlockPos.ZERO)), "powder never suffocates");
		h.succeed();
	}
}
