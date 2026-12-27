package com.projecthero.mod.incursion.latveria;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.city.big.CitySites;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/**
 * v0.18.11: where this world's one Latveria lies. Chosen when the world loads for the first time with it, before anybody can walk
 * anywhere: 6000 to 10000 blocks from the middle, only where no chunk has ever been made, inside the world's border and clear of the big
 * Cities. If there is no such place, Latveria is a dimension of its own ({@link Latveria#DIMENSION}) that only the green portal reaches.
 * That dimension always has the land at its middle, whether it is used or not.
 */
public final class LatveriaSite extends SavedData {
	private static final SavedData.Factory<LatveriaSite> FACTORY = new SavedData.Factory<>(LatveriaSite::new, LatveriaSite::load, DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);
	private static final int NEAR = 6000, FAR = 10000, HALF = LatveriaPlan.SIZE / 2;

	/** The land's north-west corner; both a chunk's. */
	public record Place(int x, int z) {
		public boolean holds(int bx, int bz) {
			return LatveriaPlan.in(bx - x, bz - z);
		}

		/** Does any of it come within {@code margin} chunks of this one? */
		public boolean near(int cx, int cz, int margin) {
			int a = cx - (x >> 4), b = cz - (z >> 4);
			return a >= -margin && b >= -margin && a < LatveriaPlan.CHUNKS + margin && b < LatveriaPlan.CHUNKS + margin;
		}

		public BlockPos middle() {
			return new BlockPos(x + HALF, 0, z + HALF);
		}
	}

	private static final Place OWN = new Place(-(HALF >> 4) * 16, -(HALF >> 4) * 16);
	/** Read by the world generation's threads. */
	private static final Map<Level, Place> PLACES = new ConcurrentHashMap<>();
	private static final Map<RandomState, Place> BY_RANDOM = new ConcurrentHashMap<>();

	private boolean decided, overworld;
	private int x, z;

	static void bind(ServerLevel level) {
		if (level.dimension() == Latveria.DIMENSION) {
			PLACES.put(level, OWN);
			BY_RANDOM.put(level.getChunkSource().randomState(), OWN);
		} else if (level.dimension() == Level.OVERWORLD) {
			LatveriaSite s = get(level);
			if (!s.decided) {
				s.decide(level);
				s.setDirty();
				level.getDataStorage().save();
			}
			s.publish(level);
		}
	}

	static void unbind(ServerLevel level) {
		PLACES.remove(level);
		BY_RANDOM.remove(level.getChunkSource().randomState());
	}

	static void clear() {
		PLACES.clear();
		BY_RANDOM.clear();
	}

	private void publish(ServerLevel level) {
		if (overworld) {
			Place p = new Place(x, z);
			PLACES.put(level, p);
			BY_RANDOM.put(level.getChunkSource().randomState(), p);
		} else {
			unbind(level);
		}
	}

	/** The land in this level, or null. */
	public static Place of(Level level) {
		return PLACES.isEmpty() ? null : PLACES.get(level);
	}

	static Place of(RandomState random) {
		return BY_RANDOM.get(random);
	}

	private static LatveriaSite get(ServerLevel overworld) {
		return overworld.getDataStorage().computeIfAbsent(FACTORY, "projecthero_latveria_site");
	}

	/** The level Latveria lies in. If a border has shut it out since, the one of its own. */
	public static ServerLevel home(MinecraftServer server) {
		ServerLevel over = server.overworld();
		Place p = of(over);
		if (p != null && inside(over.getWorldBorder(), p)) {
			return over;
		}
		return server.getLevel(Latveria.DIMENSION);
	}

	/** While the world loads its border isn't set yet; this is what it will be. */
	private static boolean inside(WorldBorder.Settings b, Place p) {
		double r = b.getSize() / 2, dx = p.x + HALF - b.getCenterX(), dz = p.z + HALF - b.getCenterZ();
		return Math.abs(dx) + HALF < r && Math.abs(dz) + HALF < r;
	}

	private static boolean inside(WorldBorder b, Place p) {
		return b.isWithinBounds(new BlockPos(p.x, 0, p.z)) && b.isWithinBounds(new BlockPos(p.x + LatveriaPlan.SIZE, 0, p.z + LatveriaPlan.SIZE));
	}

	// ================================================================ choosing

	private void decide(ServerLevel level) {
		decided = true;
		RandomSource r = RandomSource.create(level.getSeed() * 31 + 0x1A7E51A);
		Path regions = DimensionType.getStorageFolder(level.dimension(), level.getServer().getWorldPath(LevelResource.ROOT)).resolve("region");
		WorldBorder.Settings border = level.getServer().getWorldData().overworldData().getWorldBorder();
		double best = Double.MAX_VALUE;
		int looked = 0;
		for (int i = 0; i < 240; i++) {
			// 160 looks in the ring, then further and further out
			double most = i < 160 ? FAR : FAR + (i - 160) * 120, d = NEAR + r.nextDouble() * (most - NEAR), a = r.nextDouble() * Math.PI * 2;
			Place p = new Place((int) (Math.cos(a) * d) - HALF >> 4 << 4, (int) (Math.sin(a) * d) - HALF >> 4 << 4);
			if (i >= 160 && overworld) {
				break;
			}
			if (!inside(border, p) || explored(regions, p)) {
				continue;
			}
			double fault = fault(level, p);
			if (fault >= best || nearCity(level, p)) {
				continue;
			}
			best = fault;
			overworld = true;
			x = p.x;
			z = p.z;
			if (fault < 0.12 || ++looked >= 24) {
				break;
			}
		}
		ProjectHeroMod.LOGGER.info("[ProjectHero] Latveria lies {}", overworld ? "around " + (x + HALF) + " " + (z + HALF) : "in a dimension of its own");
	}

	/** How badly the land suits: the share of deep water, and a little for hills that would tower over its edge. */
	private static double fault(ServerLevel level, Place p) {
		if (!(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator)) {
			return 0;
		}
		DensityFunction depth = level.getChunkSource().randomState().router().depth();
		double sum = 0;
		int n = 0;
		for (int i = 0; i <= 8; i++) {
			for (int j = 0; j <= 8; j++) {
				double h = 128 * depth.compute(new DensityFunction.SinglePointContext(p.x + i * LatveriaPlan.SIZE / 8, 0, p.z + j * LatveriaPlan.SIZE / 8)) + 1.9;
				boolean rim = i == 0 || j == 0 || i == 8 || j == 8;
				sum += h < 60 ? rim ? 1.5 : 0.7 : h > 130 && rim ? 0.6 : 0;
				n++;
			}
		}
		return sum / n;
	}

	private static boolean nearCity(ServerLevel level, Place p) {
		CitySites cities = CitySites.of(level);
		if (cities == null) {
			return false;
		}
		int c = LatveriaPlan.CHUNKS;
		for (int i = 0; i <= c; i += c / 3) {
			for (int j = 0; j <= c; j += c / 3) {
				if (cities.cityNear((p.x >> 4) + i, (p.z >> 4) + j, 14) != null) {
					return true;
				}
			}
		}
		return false;
	}

	/** Is any chunk under it, or up to eight beside it, already in the world's files? */
	private static boolean explored(Path regions, Place p) {
		int x0 = (p.x >> 4) - 8, x1 = (p.x >> 4) + LatveriaPlan.CHUNKS + 8, z0 = (p.z >> 4) - 8, z1 = (p.z >> 4) + LatveriaPlan.CHUNKS + 8;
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

	/** Tests and the film: lay the land here, whatever is there. Only chunks made from now on show it. */
	public static void put(ServerLevel level, int x, int z) {
		LatveriaSite s = get(level);
		s.decided = s.overworld = true;
		s.x = x >> 4 << 4;
		s.z = z >> 4 << 4;
		s.setDirty();
		s.publish(level);
	}

	// ================================================================ saving

	private static LatveriaSite load(CompoundTag t, HolderLookup.Provider r) {
		LatveriaSite s = new LatveriaSite();
		s.decided = true;
		s.overworld = t.getBoolean("Overworld");
		s.x = t.getInt("X");
		s.z = t.getInt("Z");
		return s;
	}

	@Override
	public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
		t.putBoolean("Overworld", overworld);
		t.putInt("X", x);
		t.putInt("Z", z);
		return t;
	}
}
