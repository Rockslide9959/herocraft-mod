package com.projecthero.mod.city.big;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.feature.ScatteredOreFeature;
import net.minecraft.world.level.levelgen.feature.SnowAndFreezeFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.Structure;

/** Keeps the rest of world generation out of a big City's land. */
public final class BigCityGuard {
	/** Places on the surface keep this many chunks away. */
	private static final int PLACES = 8;

	/** How far the biggest pocket reaches from its middle. */
	private static final int ORE_REACH = 18;

	private BigCityGuard() {
	}

	public static boolean blocksStructure(RandomState random, Structure s, ChunkPos chunk) {
		GenerationStep.Decoration step = s.step();
		// (v0.18.11: our craters and other late places come in the last step, so everything counts but the deep steps)
		if (s instanceof BigCityStructure || step == GenerationStep.Decoration.STRONGHOLDS || step == GenerationStep.Decoration.UNDERGROUND_DECORATION
				|| step == GenerationStep.Decoration.UNDERGROUND_ORES) {
			return false;
		}
		// deep places (ancient cities, trial chambers) are underground structures too, but far below the metro
		CitySites sites = CitySites.of(random);
		boolean deep = step == GenerationStep.Decoration.UNDERGROUND_STRUCTURES;
		return !(deep && isDeep(s)) && BigCities.keepsOut(sites, chunk.x, chunk.z, deep ? 1 : PLACES);
	}

	private static boolean isDeep(Structure s) {
		return s instanceof net.minecraft.world.level.levelgen.structure.structures.JigsawStructure && s.terrainAdaptation() == net.minecraft.world.level.levelgen.structure.TerrainAdjustment.ENCAPSULATE
				|| s.spawnOverrides().containsKey(net.minecraft.world.entity.MobCategory.MONSTER);
	}

	/** Ores and snow may stay; trees, flowers, lakes, springs, geodes and dungeons may not. */
	public static boolean blocksFeature(WorldGenLevel level, PlacedFeature f, BlockPos pos) {
		CitySites sites = CitySites.of(level.getLevel());
		if (sites == null || !BigCities.keepsOut(sites, pos.getX() >> 4, pos.getZ() >> 4, 1)) {
			return false;
		}
		return f.getFeatures().noneMatch(c -> c.feature() instanceof OreFeature || c.feature() instanceof ScatteredOreFeature || c.feature() instanceof SnowAndFreezeFeature);
	}

	/**
	 * A pocket of ore or gravel at the height of the City's streets, cellars and tunnels? It would show in the pavement, and
	 * one that reaches over from the next chunk would make the City depend on which chunk came first.
	 */
	public static boolean blocksOre(WorldGenLevel level, BlockPos pos) {
		CitySites sites = CitySites.of(level.getLevel());
		CityPlan p = sites == null ? null : sites.cityNear(pos.getX() >> 4, pos.getZ() >> 4, 1);
		return p != null && pos.getY() > Underground.lowest(p) - ORE_REACH;
	}

	public static boolean covers(ServerLevel level, ChunkPos chunk) {
		return BigCities.keepsOut(CitySites.of(level), chunk.x, chunk.z, 0);
	}
}
