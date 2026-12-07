package com.projecthero.mod.spin.quest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.datafixers.util.Pair;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBiomeTags;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: picks the race course -- {@link QuestConfig#RACE_LEGS} legs over dry, fairly flat desert, turning at most 60 degrees at a
 * gate and never crossing itself. It asks the world generator for heights and biomes, so no chunk is loaded and it runs off the main
 * thread ({@link SpinRace} waits for the answer).
 */
public final class RaceCourse {
	/** What the planner needs to know about a spot (the tests give their own). */
	public interface Ground {
		/** Surface height, or {@link Integer#MIN_VALUE} where no horse should run (water, not desert). */
		int height(int x, int z);

		/** A building may stand here (a pyramid, a village, one of the mod's sites): ride round it if there is another way. */
		default boolean built(int x, int z) {
			return false;
		}

		/** Ground lower than this may have a river or a pool in it: above it if there is another way. */
		default int lowest() {
			return Integer.MIN_VALUE;
		}
	}

	/** The size of a looked-up spot. A leg is judged every second spot first, then every one. */
	private static final int STEP = 4;
	private static final int MAX_LEGS_TRIED = 300;

	private final Ground ground;
	private final int steepest;
	private final boolean roundBuildings;
	private final Map<Long, Integer> seen;
	private final Map<Long, Boolean> built = new HashMap<>();
	private int tried;

	private RaceCourse(Ground ground, int steepest, boolean roundBuildings, Map<Long, Integer> seen) {
		this.ground = ground;
		this.roundBuildings = roundBuildings;
		this.seen = seen;
		this.steepest = steepest;
	}

	public static boolean isDesert(Holder<Biome> b) {
		return b.is(Biomes.DESERT) || b.is(ConventionalBiomeTags.IS_DESERT) || b.is(BiomeTags.HAS_VILLAGE_DESERT) || b.is(BiomeTags.HAS_DESERT_PYRAMID);
	}

	public static Ground ground(ServerLevel level) {
		ChunkGenerator gen = level.getChunkSource().getGenerator();
		RandomState random = level.getChunkSource().randomState();
		ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
		Map<Holder<StructureSet>, Integer> near = new HashMap<>(); // surface structures a desert can have, and how far they reach in chunks
		for (Holder<StructureSet> set : state.possibleStructureSets()) {
			if (set.value().placement() instanceof RandomSpreadStructurePlacement spread && set.value().structures().stream()
					.map(e -> e.structure().value()).anyMatch(s -> s.step() == GenerationStep.Decoration.SURFACE_STRUCTURES
							&& s.biomes().stream().anyMatch(RaceCourse::isDesert))) {
				near.put(set, set.is(BuiltinStructureSets.VILLAGES) ? 5 : spread.spacing() < 24 ? 1 : 2);
			}
		}
		return new Ground() {
			@Override
			public boolean built(int x, int z) {
				return near.entrySet().stream().anyMatch(e -> state.hasStructureChunkInRange(e.getKey(), x >> 4, z >> 4, e.getValue()));
			}

			@Override
			public int lowest() {
				return level.getSeaLevel() + 4;
			}

			@Override
			public int height(int x, int z) {
				// cheapest first: the biome, one height, and the sea floor only where there can be water
				if (!isDesert(gen.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(level.getSeaLevel() + 8),
						QuartPos.fromBlock(z), random.sampler()))) {
					return Integer.MIN_VALUE;
				}
				int top = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random);
				return top >= lowest() || gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random) == top ? top : Integer.MIN_VALUE;
			}
		};
	}

	/** The nearest desert to ride to, or null. Slow: off the main thread. */
	static BlockPos nearestDesert(ServerLevel level, BlockPos from) {
		Pair<BlockPos, Holder<Biome>> hit = level.getChunkSource().getGenerator().getBiomeSource().findClosestBiome3d(from, 3200, 64, 128,
				RaceCourse::isDesert, level.getChunkSource().randomState().sampler(), level);
		return hit == null ? null : hit.getFirst();
	}

	/** The gates (start line first, finish last), starting here or up to ~90 blocks away. Null: no good ground. */
	public static List<Vec3> plan(Ground ground, double x, double z) {
		Map<Long, Integer> seen = new HashMap<>();
		for (int pass = 0; pass < 3; pass++) { // flat and clear; hillier but clear; anything a horse can do
			RaceCourse c = new RaceCourse(ground, pass == 0 ? 3 : 5, pass < 2, seen);
			for (double r : new double[] { 0, 40, 90 }) {
				for (int k = 0; k < (r == 0 ? 1 : 8); k++) {
					double a = k * Math.PI / 4;
					c.tried = 0;
					List<Vec3> gates = c.from(x + Math.cos(a) * r, z + Math.sin(a) * r);
					if (gates != null) {
						return gates;
					}
				}
			}
		}
		return null;
	}

	private int height(double x, double z) {
		int cx = Math.floorDiv((int) Math.floor(x), STEP), cz = Math.floorDiv((int) Math.floor(z), STEP);
		if (roundBuildings && built.computeIfAbsent(((long) (cx >> 2) << 32) ^ ((cz >> 2) & 0xFFFFFFFFL), k -> ground.built(cx * STEP, cz * STEP))) {
			return Integer.MIN_VALUE;
		}
		int h = seen.computeIfAbsent(((long) cx << 32) ^ (cz & 0xFFFFFFFFL), k -> ground.height(cx * STEP + STEP / 2, cz * STEP + STEP / 2));
		return roundBuildings && h < ground.lowest() ? Integer.MIN_VALUE : h;
	}

	private List<Vec3> from(double x, double z) {
		int h = height(x, z);
		if (h == Integer.MIN_VALUE) {
			return null;
		}
		List<Vec3> gates = new ArrayList<>();
		gates.add(new Vec3(x, h, z));
		return extend(gates, Double.NaN) ? gates : null;
	}

	private record Leg(Vec3 end, double heading, double cost) {
	}

	private boolean extend(List<Vec3> gates, double heading) {
		if (gates.size() > QuestConfig.RACE_LEGS) {
			return true;
		}
		Vec3 at = gates.get(gates.size() - 1);
		List<Leg> legs = new ArrayList<>();
		int n = Double.isNaN(heading) ? 12 : 7;
		for (int i = 0; i < n; i++) {
			double turn = Double.isNaN(heading) ? i * Math.PI / 6 : (i - 3) * Math.PI / 9;
			double dir = Double.isNaN(heading) ? turn : heading + turn;
			Leg leg = leg(gates, at, dir);
			if (leg != null) {
				legs.add(Double.isNaN(heading) ? leg : new Leg(leg.end, dir, leg.cost + Math.abs(turn) * 3));
			}
		}
		legs.sort(Comparator.comparingDouble(Leg::cost));
		for (Leg leg : legs) {
			if (tried > MAX_LEGS_TRIED) {
				return false;
			}
			gates.add(leg.end);
			if (extend(gates, leg.heading)) {
				return true;
			}
			gates.remove(gates.size() - 1);
		}
		return false;
	}

	/** One leg: dry desert all the way and no steep step. Cost = how bumpy it is. */
	private Leg leg(List<Vec3> gates, Vec3 at, double dir) {
		tried++;
		double dx = Math.cos(dir), dz = Math.sin(dir);
		int last = 0;
		double cost = 0;
		for (int step = STEP * 2; step >= STEP; step -= STEP) {
			last = (int) at.y;
			cost = 0;
			for (double d = step; d < QuestConfig.LEG_LENGTH + step; d += step) {
				double along = Math.min(d, QuestConfig.LEG_LENGTH);
				int h = height(at.x + dx * along, at.z + dz * along);
				if (h == Integer.MIN_VALUE || Math.abs(h - last) > steepest) {
					return null;
				}
				cost += Math.abs(h - last);
				last = h;
			}
		}
		Vec3 end = new Vec3(at.x + dx * QuestConfig.LEG_LENGTH, last, at.z + dz * QuestConfig.LEG_LENGTH);
		for (int i = 0; i < gates.size() - 1; i++) {
			if (gates.get(i).subtract(end).horizontalDistance() < QuestConfig.LEG_LENGTH * 0.9) {
				return null;
			}
		}
		return new Leg(end, dir, cost);
	}
}
