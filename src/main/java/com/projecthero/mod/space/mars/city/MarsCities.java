package com.projecthero.mod.space.mars.city;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.mars.api.MarsUnderground;
import com.projecthero.mod.space.mars.surface.MarsMap;
import com.projecthero.mod.space.worldgen.PlanetChunkGenerator;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * v0.18.2 Mars: the underground cities and their people (docs/MARS_CITY_REFERENCE.md).
 *
 * <pre>
 *   MarsCities.cityAt(level, pos)     the city whose cavern (and 3 blocks of its rock) holds this spot, or null
 *   MarsCities.hasAir(level, x,y,z)   cities, gate halls and the deep half of the wells have air
 *   MarsCities.surfaceAbove(...)      a safe spot on the ground above
 *   MarsCities.nearest(level, pos)    the nearest city's plan
 * </pre>
 * One city stands in every {@link #CELL} x {@link #CELL} square of Mars. Where, and what it looks like, is pure maths of the terrain seed.
 */
public final class MarsCities {
	public static final int CELL = 1_400, JITTER = 300;
	/** Nothing of a city (its tunnels included) is further from its centre. */
	public static final int REACH = 560;
	private static final int KEEP = 16;

	public static StructureType<MartianCityStructure> STRUCTURE;

	private record Key(long seed, long i, long j) {
	}

	/** Plans being made or kept, oldest use first. They hold block positions, not worlds. */
	private static final Map<Key, CompletableFuture<CityPlan>> PLANS = new LinkedHashMap<>(16, 0.75f, true);

	private MarsCities() {
	}

	public static void initialize() {
		MarsCityBlocks.initialize();
		MarsCityBlocks.ITEMS.forEach(com.projecthero.mod.space.SpaceItems.ALL::add); // the Space tab
		MarsCityBlocks.ALL.forEach(b -> com.projecthero.mod.space.SpaceItems.ALL.add(b.asItem()));
		STRUCTURE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, ProjectHeroMod.id("martian_city"), () -> MartianCityStructure.CODEC);
		CityLife.initialize();
		com.projecthero.mod.space.oxygen.SpaceOxygen.registerCabin(p -> hasAir(p.serverLevel(), p.getX(), p.getY(), p.getZ()));
		MarsUnderground.register("martian_city", (level, pos) -> forbidden(level, pos), (level, pos) -> approach(level, pos));
	}

	/** Called by {@code ServerStateReset} when the server stops: clear anything holding worlds, entities or block states. */
	public static void clearSessionState() {
		synchronized (PLANS) {
			PLANS.clear();
		}
		CityLife.clear();
	}

	// ------------------------------------------------------------------ where

	private static double hash(long seed, long i, long j, int salt) {
		long h = i * 0x9E3779B97F4A7C15L ^ j * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L ^ seed * 0x2545F4914F6CDD1DL;
		h = (h ^ (h >>> 31)) * 0x7FB5D329728EA185L;
		h = (h ^ (h >>> 27)) * 0x81DADEF4BC2DD44DL;
		h ^= h >>> 33;
		return (h >>> 11) * 0x1.0p-53;
	}

	/** The city plateau the surface has in cell (i, j), or null. One of {@link MarsMap}'s cells is exactly two of these wide. */
	static MarsMap.Spot plateau(PlanetTerrain t, long i, long j) {
		if (j != 0 && j != -1) {
			return null;
		}
		MarsMap.Spot s = t.mars().map().city(Math.floorDiv(i + 1, 2));
		return s != null && Math.floorDiv(s.x(), CELL) == i && Math.floorDiv(s.z(), CELL) == j ? s : null;
	}

	/** The centre of the city in cell (i, j): under the surface's plateau if there is one. */
	public static int[] centre(PlanetTerrain t, long i, long j) {
		MarsMap.Spot s = plateau(t, i, j);
		if (s != null) {
			return new int[] { s.x(), s.z() };
		}
		long seed = t.seed();
		return new int[] { (int) (i * CELL + CELL / 2 + (hash(seed, i, j, 1) * 2 - 1) * JITTER), (int) (j * CELL + CELL / 2 + (hash(seed, i, j, 2) * 2 - 1) * JITTER) };
	}

	/** Neighbouring cities never look the same. */
	public static CityPlan.Style style(long seed, long i, long j) {
		return CityPlan.Style.values()[(int) Math.floorMod(i + j + (long) (hash(seed, 0, 0, 3) * 3), 3L)];
	}

	/** No tomb here: a volcano, a canyon, the worms' dunes, another city's plateau, a hatch, or ground from before the update. */
	static boolean reserved(PlanetTerrain t, int x, int z) {
		for (int k = 0; k < 9; k++) {
			PlanetTerrain.Column c = t.column(x + (k % 3 - 1) * 18, z + (k / 3 - 1) * 18);
			if (c.olympus > 0 || c.crystal > 0 || c.duneSea > 0.5 || c.plateau > 0 || c.canyon > 0.2 || c.fresh < 1) {
				return true;
			}
		}
		return t.mars().map().reserved(x, z, 21);
	}

	static CityPlan plan(PlanetTerrain t, long i, long j) {
		CompletableFuture<CityPlan> f;
		boolean mine = false;
		synchronized (PLANS) {
			Key k = new Key(t.seed(), i, j);
			f = PLANS.get(k);
			if (f == null) {
				mine = true;
				f = new CompletableFuture<>();
				PLANS.put(k, f);
				if (PLANS.size() > KEEP) {
					PLANS.remove(PLANS.keySet().iterator().next());
				}
			}
		}
		if (mine) {
			try {
				int[] c = centre(t, i, j);
				f.complete(new CityPlan(t, c[0], c[1], style(t.seed(), i, j), (long) (hash(t.seed(), i, j, 4) * Long.MAX_VALUE)));
			} catch (RuntimeException e) {
				f.completeExceptionally(e);
				throw e;
			}
		}
		return f.join();
	}

	/** The plans whose city, wells or tunnels could reach this column. */
	static List<CityPlan> near(PlanetTerrain t, int x, int z, int margin) {
		List<CityPlan> out = new ArrayList<>(2);
		long i = Math.floorDiv(x, CELL), j = Math.floorDiv(z, CELL);
		for (long a = i - 1; a <= i + 1; a++) {
			for (long b = j - 1; b <= j + 1; b++) {
				int[] c = centre(t, a, b);
				if (Math.max(Math.abs(c[0] - x), Math.abs(c[1] - z)) <= REACH + margin) {
					out.add(plan(t, a, b));
				}
			}
		}
		return out;
	}

	/** The Mars terrain of this world, or null. */
	public static PlanetTerrain terrain(ServerLevel level) {
		return level.dimension() == SpaceDimensions.MARS && level.getMinBuildHeight() <= MarsDeep.BOTTOM && level.getChunkSource().getGenerator() instanceof PlanetChunkGenerator g
				? g.terrain(level.getChunkSource().randomState()) : null;
	}

	// ------------------------------------------------------------------ questions

	/** The city whose cavern holds this spot, its outer 3 blocks of rock included, or null. */
	public static CityPlan cityAt(ServerLevel level, BlockPos pos) {
		return cityAt(level, pos, 3);
	}

	static CityPlan cityAt(ServerLevel level, BlockPos pos, int rim) {
		if (pos.getY() > CityPlan.ROOF + 8) {
			return null;
		}
		PlanetTerrain t = terrain(level);
		if (t == null) {
			return null;
		}
		long i = Math.floorDiv(pos.getX(), CELL), j = Math.floorDiv(pos.getZ(), CELL);
		int[] c = centre(t, i, j);
		if (Math.max(Math.abs(c[0] - pos.getX()), Math.abs(c[1] - pos.getZ())) > CityPlan.HALF) {
			return null; // a city lies wholly inside its own cell
		}
		CityPlan p = plan(t, i, j);
		return p.cavern(pos.getX(), pos.getY(), pos.getZ(), rim) ? p : null;
	}

	static boolean forbidden(ServerLevel level, BlockPos pos) {
		return pos.getY() <= CityWays.UNDER + 9 && (cityAt(level, pos) != null || inside(level, pos, true)) || hatch(level, pos, true);
	}

	/** In the vault under one of the plains' hatches ({@code secret}), or in its shaft. */
	private static boolean hatch(ServerLevel level, BlockPos pos, boolean secret) {
		if (pos.getY() < CityWays.HATCH || pos.getY() > (secret ? CityWays.HATCH + 9 : 40)) {
			return false;
		}
		PlanetTerrain t = terrain(level);
		if (t != null) {
			for (MarsMap.Shaft s : hatches(t, pos.getX(), pos.getZ(), 24)) {
				if (secret ? CityWays.hatchVault(s).has(pos.getX(), pos.getY(), pos.getZ()) : Math.max(Math.abs(pos.getX() - s.x()), Math.abs(pos.getZ() - s.z())) <= 2) {
					return true;
				}
			}
		}
		return false;
	}

	static List<MarsMap.Shaft> hatches(PlanetTerrain t, int x, int z, int reach) {
		List<MarsMap.Shaft> out = new ArrayList<>(1);
		for (long k = MarsMap.cell(x - reach); Math.abs(z) < 800 && k <= MarsMap.cell(x + reach); k++) {
			for (MarsMap.Shaft s : t.mars().map().shafts(k)) {
				if (Math.max(Math.abs(s.x() - x), Math.abs(s.z() - z)) <= reach) {
					out.add(s);
				}
			}
		}
		return out;
	}

	static boolean approach(ServerLevel level, BlockPos pos) {
		return pos.getY() < 160 && inside(level, pos, false) || hatch(level, pos, false);
	}

	private static boolean inside(ServerLevel level, BlockPos pos, boolean secret) {
		PlanetTerrain t = terrain(level);
		if (t != null) {
			for (CityPlan p : near(t, pos.getX(), pos.getZ(), 0)) {
				for (CityPlan.Box b : secret ? p.secret : p.approach) {
					if (b.has(pos.getX(), pos.getY(), pos.getZ())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/** Breathable: the cities, their gate halls, and everything else of theirs below the old bottom of Mars. */
	public static boolean hasAir(ServerLevel level, double x, double y, double z) {
		if (y > MarsDeep.TOP || level.dimension() != SpaceDimensions.MARS) {
			return false;
		}
		BlockPos pos = BlockPos.containing(x, y, z);
		return cityAt(level, pos) != null || inside(level, pos, false) || inside(level, pos, true);
	}

	/** The nearest city to a spot (pure maths, loads no chunks), or null off Mars. */
	public static CityPlan nearest(ServerLevel level, BlockPos pos) {
		PlanetTerrain t = terrain(level);
		if (t == null) {
			return null;
		}
		long i = Math.floorDiv(pos.getX(), CELL), j = Math.floorDiv(pos.getZ(), CELL), bi = i, bj = j;
		double best = Double.MAX_VALUE;
		for (long a = i - 1; a <= i + 1; a++) {
			for (long b = j - 1; b <= j + 1; b++) {
				int[] c = centre(t, a, b);
				double d = Math.hypot(c[0] - pos.getX(), c[1] - pos.getZ());
				if (d < best) {
					best = d;
					bi = a;
					bj = b;
				}
			}
		}
		return plan(t, bi, bj);
	}

	/** Solid ground under the sky above (or near) a spot. */
	public static BlockPos surfaceAbove(ServerLevel level, BlockPos pos) {
		for (int r = 0; r < 40; r += 4) {
			for (int s = 0; s < (r == 0 ? 1 : 8); s++) {
				int x = pos.getX() + (int) Math.round(r * Math.cos(s * Math.PI / 4)), z = pos.getZ() + (int) Math.round(r * Math.sin(s * Math.PI / 4));
				level.getChunk(x >> 4, z >> 4);
				int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				BlockPos at = new BlockPos(x, y, z);
				if (y > 0 && level.getFluidState(at.below()).isEmpty() && level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
					return at;
				}
			}
		}
		return pos.atY(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()));
	}
}
