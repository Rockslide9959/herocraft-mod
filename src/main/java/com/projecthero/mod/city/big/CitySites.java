package com.projecthero.mod.city.big;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Where the big Cities of one world are. The map is split into square cells and each cell has at most one City, at the best
 * spot in it ({@link SiteFinder}).
 *
 * <p><b>Why this is safe to ask from any chunk, in any order.</b> A cell is decided the first time anything asks about it,
 * which is before any chunk inside it can generate, and the decision (with the whole plan) is written to
 * {@code data/projecthero_big_cities/} at once. Everything after that reads the same answer. So whatever was already
 * explored when a cell is decided was explored before big Cities existed, and a spot touching any of it is passed over:
 * a City is never cut off by old land.
 */
public final class CitySites {
	public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ProjectHeroMod.id("city_biomes"));
	private static final Map<ServerLevel, CitySites> BY_LEVEL = new ConcurrentHashMap<>();
	private static final Map<RandomState, CitySites> BY_RANDOM = new ConcurrentHashMap<>();
	/** The Overworld's: a structure placement is asked for its spots without being told the dimension. */
	private static volatile CitySites main;

	/** One cell's decision. */
	private static final class Cell {
		boolean decided;
		int x;
		int z;
		boolean city;
		volatile CityPlan plan;
	}

	public final ServerLevel level;
	private final RandomState random;
	private final long seed;
	private final Path folder;
	private final Path regions;
	/** Blocks along one side of a cell. */
	public final int cellSize;
	private final int size;
	private final Map<Long, Cell> cells = new ConcurrentHashMap<>();
	/** Cities put down by command (and by tests), by centre chunk. */
	private final Map<Long, CityPlan> placed = new ConcurrentHashMap<>();
	private volatile HolderSet<Biome> biomes;

	private CitySites(ServerLevel level) {
		this.level = level;
		this.random = level.getChunkSource().randomState();
		this.seed = level.getSeed();
		Path root = DimensionType.getStorageFolder(level.dimension(), level.getServer().getWorldPath(LevelResource.ROOT));
		this.folder = root.resolve("data").resolve("projecthero_big_cities");
		this.regions = root.resolve("region");
		this.size = BigCities.size();
		this.cellSize = Math.max(size + 640, BigCities.spacing());
		loadPlaced();
	}

	// ---------------------------------------------------------------- one per world

	static void bind(ServerLevel level) {
		CitySites s = new CitySites(level);
		BY_LEVEL.put(level, s);
		BY_RANDOM.put(s.random, s);
		if (level.dimension() == Level.OVERWORLD) {
			main = s;
		}
	}

	static void unbind(ServerLevel level) {
		CitySites s = BY_LEVEL.remove(level);
		if (s != null) {
			BY_RANDOM.remove(s.random);
			if (main == s) {
				main = null;
			}
		}
	}

	static void clearAll() {
		BY_LEVEL.clear();
		BY_RANDOM.clear();
		main = null;
	}

	/** The Cities of a level, or null. */
	public static CitySites of(ServerLevel level) {
		return BY_LEVEL.get(level);
	}

	static CitySites of(RandomState random) {
		return BY_RANDOM.get(random);
	}

	static CitySites main() {
		return main;
	}

	// ---------------------------------------------------------------- questions

	/** Natural Cities only grow in the Overworld, with structures on and the feature on. */
	private boolean natural() {
		return level.dimension() == Level.OVERWORLD && BigCities.enabled() && level.getServer().getWorldData().worldGenOptions().generateStructures();
	}

	/** The City whose land reaches into a chunk (or within {@code margin} chunks of it), or null. */
	public CityPlan cityNear(int chunkX, int chunkZ, int margin) {
		for (CityPlan p : placed.values()) {
			if (p.covers(chunkX, chunkZ, margin)) {
				return p;
			}
		}
		if (!natural()) {
			return null;
		}
		Cell c = cell(Math.floorDiv(chunkX << 4, cellSize), Math.floorDiv(chunkZ << 4, cellSize));
		if (!c.city) {
			return null;
		}
		int half = size / 2;
		int m = margin + 1;
		if ((c.x - half >> 4) - m > chunkX || (c.x + half >> 4) + m < chunkX || (c.z - half >> 4) - m > chunkZ || (c.z + half >> 4) + m < chunkZ) {
			return null;
		}
		CityPlan p = plan(c);
		return p.covers(chunkX, chunkZ, margin) ? p : null;
	}

	/** The City with this id (its centre chunk), or null. */
	public CityPlan byId(long id) {
		CityPlan p = placed.get(id);
		if (p != null) {
			return p;
		}
		p = cityNear(ChunkPos.getX(id), ChunkPos.getZ(id), 0);
		return p != null && p.id() == id ? p : null;
	}

	/** The centre chunk of a cell's City, or null if the cell has none. Doesn't lay the City out yet. */
	ChunkPos centreIn(int cellX, int cellZ) {
		if (!natural()) {
			return null;
		}
		Cell c = cell(cellX, cellZ);
		return c.city ? new ChunkPos(c.x >> 4, c.z >> 4) : null;
	}

	// ---------------------------------------------------------------- deciding

	private Cell cell(int cellX, int cellZ) {
		Cell c = cells.computeIfAbsent(ChunkPos.asLong(cellX, cellZ), k -> new Cell());
		synchronized (c) {
			if (!c.decided) {
				decide(c, cellX, cellZ);
				c.decided = true;
			}
		}
		return c;
	}

	private Path file(int cellX, int cellZ) {
		return folder.resolve("cell" + cellSize + "_" + cellX + "_" + cellZ + ".nbt");
	}

	private void decide(Cell c, int cellX, int cellZ) {
		CompoundTag t = read(file(cellX, cellZ));
		if (t != null) {
			c.city = t.getBoolean("City");
			if (c.city) {
				c.plan = CityPlan.load(t.getCompound("Plan"));
				c.x = c.plan.cx;
				c.z = c.plan.cz;
			}
			return;
		}
		// the City and a margin around it stay inside the cell, so no two can ever meet
		int inset = size / 2 + 64;
		for (SiteFinder.Site s : SiteFinder.search(seed, cellX * cellSize + inset, cellZ * cellSize + inset, cellSize - 2 * inset, size, this::biomeFits, this::height)) {
			if (!explored(s.x(), s.z())) {
				c.city = true;
				c.x = s.x();
				c.z = s.z();
				break;
			}
		}
		CompoundTag out = new CompoundTag();
		out.putBoolean("City", c.city);
		if (c.city) {
			out.put("Plan", plan(c).save());
		}
		write(file(cellX, cellZ), out);
	}

	private CityPlan plan(Cell c) {
		CityPlan p = c.plan;
		if (p == null) {
			synchronized (c) {
				p = c.plan;
				if (p == null) {
					p = layOut(c.x, c.z);
					c.plan = p;
				}
			}
		}
		return p;
	}

	private CityPlan layOut(int x, int z) {
		long t = System.nanoTime();
		CityPlan p = CityPlanner.create(x, z, seed, size, Terrain.sample(this::height, x, z, CityPlanner.terrainReach(size)));
		ProjectHeroMod.LOGGER.debug("Laid out a City at {} {} in {} ms", x, z, (System.nanoTime() - t) / 1000000);
		return p;
	}

	private boolean biomeFits(int x, int z) {
		HolderSet<Biome> b = biomes;
		if (b == null) {
			b = level.registryAccess().registryOrThrow(Registries.BIOME).getTag(BIOMES).map(n -> (HolderSet<Biome>) n).orElse(HolderSet.direct());
			biomes = b;
		}
		Holder<Biome> h = level.getChunkSource().getGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(64), QuartPos.fromBlock(z), random.sampler());
		return b.contains(h);
	}

	/**
	 * The ground's height, from the terrain's depth function alone. In the Overworld it is a couple of blocks off on
	 * average, and some 300 times quicker than asking the generator. Worlds whose generator has no such function (superflat)
	 * answer the direct question quickly.
	 */
	private double height(int x, int z) {
		if (level.getChunkSource().getGenerator() instanceof net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator) {
			return 128 * random.router().depth().compute(new DensityFunction.SinglePointContext(x, 0, z)) + 1.9;
		}
		return level.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random) - 1;
	}

	/** True if any chunk under (or right next to) a City here is already in the world's files. */
	private boolean explored(int x, int z) {
		int x0 = (x - size / 2 >> 4) - 1;
		int x1 = (x + size / 2 >> 4) + 1;
		int z0 = (z - size / 2 >> 4) - 1;
		int z1 = (z + size / 2 >> 4) + 1;
		for (int rx = x0 >> 5; rx <= x1 >> 5; rx++) {
			for (int rz = z0 >> 5; rz <= z1 >> 5; rz++) {
				Path f = regions.resolve("r." + rx + "." + rz + ".mca");
				if (!Files.exists(f)) {
					continue;
				}
				byte[] head = new byte[4096];
				try (RandomAccessFile in = new RandomAccessFile(f.toFile(), "r")) {
					if (in.length() < 4096) {
						continue;
					}
					in.readFully(head);
				} catch (IOException e) {
					return true; // can't tell: leave it alone
				}
				for (int cz = Math.max(z0, rz << 5); cz <= Math.min(z1, (rz << 5) + 31); cz++) {
					for (int cx = Math.max(x0, rx << 5); cx <= Math.min(x1, (rx << 5) + 31); cx++) {
						int i = 4 * ((cx & 31) + (cz & 31) * 32);
						if ((head[i] | head[i + 1] | head[i + 2] | head[i + 3]) != 0) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	// ---------------------------------------------------------------- put down by hand

	/** Plans a City centred on a chunk, whatever the land, and remembers it with the world. */
	CityPlan placeAt(ChunkPos centre) {
		CityPlan p = layOut(centre.getMinBlockX(), centre.getMinBlockZ());
		placed.put(p.id(), p);
		CompoundTag t = new CompoundTag();
		t.put("Plan", p.save());
		write(folder.resolve("placed_" + centre.x + "_" + centre.z + ".nbt"), t);
		return p;
	}

	/** Tests: forget a City put down by hand. */
	void forget(CityPlan p) {
		placed.remove(p.id());
		try {
			Files.deleteIfExists(folder.resolve("placed_" + (p.cx >> 4) + "_" + (p.cz >> 4) + ".nbt"));
		} catch (IOException e) {
			ProjectHeroMod.LOGGER.warn("Can't delete a City's plan", e);
		}
	}

	private void loadPlaced() {
		if (!Files.isDirectory(folder)) {
			return;
		}
		List<Path> found = new ArrayList<>();
		try (var list = Files.newDirectoryStream(folder, "placed_*.nbt")) {
			list.forEach(found::add);
		} catch (IOException e) {
			ProjectHeroMod.LOGGER.warn("Can't list the City plans in {}", folder, e);
		}
		for (Path f : found) {
			CompoundTag t = read(f);
			if (t != null) {
				CityPlan p = CityPlan.load(t.getCompound("Plan"));
				placed.put(p.id(), p);
			}
		}
	}

	// ---------------------------------------------------------------- files

	private static CompoundTag read(Path f) {
		if (!Files.exists(f)) {
			return null;
		}
		try {
			return NbtIo.readCompressed(f, NbtAccounter.unlimitedHeap());
		} catch (IOException | RuntimeException e) {
			ProjectHeroMod.LOGGER.error("Can't read the City plan {}; planning it again", f, e);
			return null;
		}
	}

	private static void write(Path f, CompoundTag t) {
		try {
			Files.createDirectories(f.getParent());
			Path tmp = f.resolveSibling(f.getFileName() + ".new");
			NbtIo.writeCompressed(t, tmp);
			Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			ProjectHeroMod.LOGGER.error("Can't save the City plan {}", f, e);
		}
	}

	/** Every City planned or loaded so far. */
	public List<CityPlan> known() {
		List<CityPlan> out = new ArrayList<>(placed.values());
		for (Cell c : cells.values()) {
			if (c.plan != null) {
				out.add(c.plan);
			}
		}
		return out;
	}

	/** The nearest natural City within {@code cellsOut} cells, or null. */
	public BlockPos nearest(BlockPos from, int cellsOut) {
		int cx = Math.floorDiv(from.getX(), cellSize);
		int cz = Math.floorDiv(from.getZ(), cellSize);
		BlockPos best = null;
		for (int r = 0; r <= cellsOut; r++) {
			for (int j = -r; j <= r; j++) {
				for (int i = -r; i <= r; i++) {
					ChunkPos c = Math.max(Math.abs(i), Math.abs(j)) == r ? centreIn(cx + i, cz + j) : null;
					if (c != null) {
						BlockPos p = new BlockPos(c.getMinBlockX(), from.getY(), c.getMinBlockZ());
						if (best == null || p.distSqr(from) < best.distSqr(from)) {
							best = p;
						}
					}
				}
			}
			if (best != null && r > 0) {
				break;
			}
		}
		return best;
	}
}
