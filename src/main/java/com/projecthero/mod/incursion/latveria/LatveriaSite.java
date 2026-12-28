package com.projecthero.mod.incursion.latveria;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.city.big.CitySites;
import com.projecthero.mod.incursion.IncursionState;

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
 * v0.18.11: where Latveria lies in a world. Chosen when the world loads for the first time with it, before anybody can walk anywhere: 6000 to
 * 10000 blocks from the middle, only where no chunk has ever been made, inside the world's border and clear of the big Cities. If there is no
 * such place, Latveria is a dimension of its own ({@link Latveria#DIMENSION}) that only the green portal reaches; there it always lies at the
 * same spot, whether it is used or not.
 *
 * <p>Worlds from before Doomstadt was built have the first Latveria. The new one is laid in untouched ground as in every other world, once, and
 * the shard, its portal and the whole story move there. The old land stays as it is, and what of it hasn't been made yet still is when somebody
 * comes near, but it is only a place now: nobody fights for it and nothing grows back. If nobody ever saw it, it is forgotten. An Incursion
 * that is running keeps to the old one until it is over.
 */
public final class LatveriaSite extends SavedData {
	private static final SavedData.Factory<LatveriaSite> FACTORY = new SavedData.Factory<>(LatveriaSite::new, LatveriaSite::load, DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);
	private static final int NEAR = 6000, FAR = 10000, SIZE = 1104, HALF = SIZE / 2, FORMAT = 2;

	/** The land's north-west corner, both a chunk's; {@code first}: it is the first Latveria. */
	public record Place(int x, int z, boolean first) {
		public LatveriaPlan plan() {
			return first ? LatveriaPlan.first() : LatveriaPlan.get();
		}

		int size() {
			return first ? 816 : SIZE;
		}

		public boolean holds(int bx, int bz) {
			return bx >= x && bz >= z && bx < x + size() && bz < z + size();
		}

		/** Does any of it come within {@code margin} chunks of this one? */
		public boolean near(int cx, int cz, int margin) {
			int a = cx - (x >> 4), b = cz - (z >> 4), n = (size() >> 4) + margin;
			return a >= -margin && b >= -margin && a < n && b < n;
		}

		public BlockPos middle() {
			return new BlockPos(x + size() / 2, 0, z + size() / 2);
		}
	}

	/** In the dimension of its own: the first one's place, and today's, well clear of it. */
	private static final Place OWN_FIRST = new Place(-400, -400, true), OWN = new Place(2048, -544, false);
	/** Where the story happens, and every land there is. Read by the world generation's threads. */
	private static final Map<Level, Place> PLACES = new ConcurrentHashMap<>();
	private static final Map<Level, List<Place>> ALL = new ConcurrentHashMap<>();
	private static final Map<RandomState, List<Place>> BY_RANDOM = new ConcurrentHashMap<>();

	/** Today's land and the first one, if there are such here. {@code finishing}: an Incursion that began in the first one still runs. */
	private Place now, old;
	private boolean decided, finishing;

	static void bind(ServerLevel level) {
		if (level.dimension() != Latveria.DIMENSION && level.dimension() != Level.OVERWORLD) {
			return;
		}
		LatveriaSite s = get(level);
		if (!s.decided) {
			s.decide(level);
			s.setDirty();
			level.getDataStorage().save();
		}
		s.publish(level);
	}

	static void unbind(ServerLevel level) {
		PLACES.remove(level);
		ALL.remove(level);
		BY_RANDOM.remove(level.getChunkSource().randomState());
	}

	static void clear() {
		PLACES.clear();
		ALL.clear();
		BY_RANDOM.clear();
	}

	private void publish(ServerLevel level) {
		unbind(level);
		Place active = finishing && old != null ? old : now;
		if (active != null) {
			PLACES.put(level, active);
		}
		List<Place> all = Stream.of(now, old).filter(Objects::nonNull).toList();
		if (!all.isEmpty()) {
			ALL.put(level, all);
			BY_RANDOM.put(level.getChunkSource().randomState(), all);
		}
	}

	/** The Incursion that began in the first Latveria is over: from now on it is today's. */
	static void tick(MinecraftServer server) {
		if (server.getTickCount() % 20 != 0 || IncursionState.get(server).phase != IncursionState.Phase.NONE) {
			return;
		}
		for (ServerLevel level : new ServerLevel[] { server.overworld(), server.getLevel(Latveria.DIMENSION) }) {
			if (level != null && of(level) instanceof Place p && p.first()) {
				LatveriaSite s = get(level);
				s.finishing = false;
				s.setDirty();
				s.publish(level);
			}
		}
	}

	/** The Latveria in this level that the story is about, or null. */
	public static Place of(Level level) {
		return PLACES.isEmpty() ? null : PLACES.get(level);
	}

	/** Every Latveria in this level: today's, and the first one of an older world. */
	public static List<Place> all(Level level) {
		return ALL.isEmpty() ? List.of() : ALL.getOrDefault(level, List.of());
	}

	static List<Place> all(RandomState random) {
		return BY_RANDOM.getOrDefault(random, List.of());
	}

	private static LatveriaSite get(ServerLevel overworld) {
		return overworld.getDataStorage().computeIfAbsent(FACTORY, "projecthero_latveria_site");
	}

	/** The level Latveria lies in. If a border has shut it out since, the one of its own. */
	public static ServerLevel home(MinecraftServer server) {
		ServerLevel over = server.overworld();
		ServerLevel own = server.getLevel(Latveria.DIMENSION);
		if (own != null && of(own) instanceof Place q && q.first()) {
			return own; // the Incursion that began there isn't over
		}
		Place p = of(over);
		if (p != null && inside(over.getWorldBorder(), p)) {
			return over;
		}
		return own;
	}

	/** While the world loads its border isn't set yet; this is what it will be. */
	private static boolean inside(WorldBorder.Settings b, Place p) {
		double r = b.getSize() / 2, half = p.size() / 2.0, dx = p.x + half - b.getCenterX(), dz = p.z + half - b.getCenterZ();
		return Math.abs(dx) + half < r && Math.abs(dz) + half < r;
	}

	private static boolean inside(WorldBorder b, Place p) {
		return b.isWithinBounds(new BlockPos(p.x, 0, p.z)) && b.isWithinBounds(new BlockPos(p.x + p.size(), 0, p.z + p.size()));
	}

	// ================================================================ choosing

	private void decide(ServerLevel level) {
		decided = true;
		Path regions = DimensionType.getStorageFolder(level.dimension(), level.getServer().getWorldPath(LevelResource.ROOT)).resolve("region");
		if (level.dimension() == Latveria.DIMENSION) {
			old = explored(regions, OWN_FIRST) ? OWN_FIRST : null;
			now = OWN;
			finishing = old != null && running(level);
			return;
		}
		if (old != null && !explored(regions, old)) {
			old = null;
		}
		finishing = old != null && running(level);
		RandomSource r = RandomSource.create(level.getSeed() * 31 + 0x1A7E51A);
		WorldBorder.Settings border = level.getServer().getWorldData().overworldData().getWorldBorder();
		double best = Double.MAX_VALUE;
		int looked = 0;
		for (int i = 0; i < 240; i++) {
			// 160 looks in the ring, then further and further out
			double most = i < 160 ? FAR : FAR + (i - 160) * 120, d = NEAR + r.nextDouble() * (most - NEAR), a = r.nextDouble() * Math.PI * 2;
			Place p = new Place((int) (Math.cos(a) * d) - HALF >> 4 << 4, (int) (Math.sin(a) * d) - HALF >> 4 << 4, false);
			if (i >= 160 && now != null) {
				break;
			}
			if (!inside(border, p) || explored(regions, p) || old != null && old.middle().distSqr(p.middle()) < 2000.0 * 2000) {
				continue;
			}
			double fault = fault(level, p);
			if (fault >= best || nearCity(level, p)) {
				continue;
			}
			best = fault;
			now = p;
			if (fault < 0.12 || ++looked >= 24) {
				break;
			}
		}
		ProjectHeroMod.LOGGER.info("[ProjectHero] Latveria lies {}{}", now != null ? "around " + (now.x + HALF) + " " + (now.z + HALF) : "in a dimension of its own", old == null ? "" : "; the first one stays around " + (old.x + 408) + " " + (old.z + 408));
	}

	private static boolean running(ServerLevel level) {
		return IncursionState.get(level.getServer()).phase != IncursionState.Phase.NONE;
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
				double h = 128 * depth.compute(new DensityFunction.SinglePointContext(p.x + i * SIZE / 8, 0, p.z + j * SIZE / 8)) + 1.9;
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
		int c = SIZE >> 4;
		for (int i = 0; i <= c; i += c / 4) {
			for (int j = 0; j <= c; j += c / 4) {
				if (cities.cityNear((p.x >> 4) + i, (p.z >> 4) + j, 14) != null) {
					return true;
				}
			}
		}
		return false;
	}

	/** Is any chunk under it, or up to eight beside it, already in the world's files? */
	private static boolean explored(Path regions, Place p) {
		int x0 = (p.x >> 4) - 8, x1 = (p.x + p.size() >> 4) + 8, z0 = (p.z >> 4) - 8, z1 = (p.z + p.size() >> 4) + 8;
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
		s.decided = true;
		s.finishing = false;
		s.old = null;
		s.now = new Place(x >> 4 << 4, z >> 4 << 4, false);
		s.setDirty();
		s.publish(level);
	}

	/** Tests: what a world from before Doomstadt, whose Latveria lies here, has after its next start: {today's, the first one}. Changes nothing. */
	public static Place[] after(ServerLevel level, int x, int z) {
		CompoundTag t = new CompoundTag();
		t.putBoolean("Overworld", true);
		t.putInt("X", x >> 4 << 4);
		t.putInt("Z", z >> 4 << 4);
		LatveriaSite s = load(t, null);
		s.decide(level);
		LatveriaSite again = load(s.save(new CompoundTag(), null), null);
		return new Place[] { again.now, again.old };
	}

	// ================================================================ saving

	private static LatveriaSite load(CompoundTag t, HolderLookup.Provider r) {
		LatveriaSite s = new LatveriaSite();
		if (t.getInt("Format") < FORMAT) { // from before Doomstadt: what it had is the first one, and today's isn't decided yet
			s.old = t.getBoolean("Overworld") ? new Place(t.getInt("X"), t.getInt("Z"), true) : null;
			return s;
		}
		s.decided = true;
		s.finishing = t.getBoolean("Finishing");
		s.now = t.contains("X") ? new Place(t.getInt("X"), t.getInt("Z"), false) : null;
		s.old = t.contains("OldX") ? new Place(t.getInt("OldX"), t.getInt("OldZ"), true) : null;
		return s;
	}

	@Override
	public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
		t.putInt("Format", FORMAT);
		t.putBoolean("Finishing", finishing);
		if (now != null) {
			t.putInt("X", now.x);
			t.putInt("Z", now.z);
		}
		if (old != null) {
			t.putInt("OldX", old.x);
			t.putInt("OldZ", old.z);
		}
		return t;
	}
}
