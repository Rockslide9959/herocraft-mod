package com.projecthero.mod.city.big;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;

import com.projecthero.mod.city.CityLayout.Kind;
import com.projecthero.mod.city.CityLayout.Part;

import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What belongs in the City's chunks, ready to be asked about. Drawing a chunk takes a few milliseconds, too long for a
 * blast that hits a dozen of them in one tick, so a chunk is drawn on its own thread as soon as it loads and the small
 * form of it is kept until it unloads.
 */
public final class Drawings {
	/** One chunk's parts: per 16 rows a table of the different parts and one number per cell. */
	public static final class Drawn {
		public final int minY;
		public final int height;
		private final Part[][] tables;
		/** Null for 16 rows with nothing in them. */
		private final char[][] wide;
		private final byte[][] narrow;

		Drawn(ChunkCanvas c) {
			minY = c.minY;
			height = c.height;
			int n = (height + 15) >> 4;
			tables = new Part[n][];
			wide = new char[n][];
			narrow = new byte[n][];
			char[] cells = new char[4096];
			for (int s = 0; s < n; s++) {
				Map<Part, Character> seen = new HashMap<>();
				seen.put(null, (char) 0);
				Arrays.fill(cells, (char) 0);
				int from = s << 12;
				int to = Math.min(c.cells.length, from + 4096);
				BlockState last = null;
				byte lastKind = -1;
				char lastId = 0;
				for (int i = from; i < to; i++) {
					BlockState b = c.cells[i];
					if (b != last || c.kinds[i] != lastKind) {
						last = b;
						lastKind = c.kinds[i];
						Part p = part(b, lastKind);
						Character id = seen.get(p);
						if (id == null) {
							id = (char) seen.size();
							seen.put(p, id);
						}
						lastId = id;
					}
					cells[i - from] = lastId;
				}
				if (seen.size() == 1) {
					continue;
				}
				Part[] table = new Part[seen.size()];
				seen.forEach((p, id) -> table[id] = p);
				tables[s] = table;
				if (table.length <= 256) {
					byte[] small = new byte[4096];
					for (int i = 0; i < 4096; i++) {
						small[i] = (byte) cells[i];
					}
					narrow[s] = small;
				} else {
					wide[s] = cells.clone();
				}
			}
		}

		/** The part in this row (from {@link #minY}) and column (x + z * 16), or null. */
		public Part at(int row, int column) {
			if (row < 0 || row >= height || tables[row >> 4] == null) {
				return null;
			}
			int s = row >> 4;
			int i = ((row & 15) << 8) | column;
			return tables[s][narrow[s] != null ? narrow[s][i] & 255 : wide[s][i]];
		}

		/** True if nothing belongs in the 16 rows this row is one of. */
		boolean blank(int row) {
			return tables[row >> 4] == null;
		}

		/** Roughly how much memory it takes. */
		public int bytes() {
			int n = 0;
			for (int s = 0; s < tables.length; s++) {
				n += tables[s] == null ? 0 : (narrow[s] != null ? 4096 : 8192) + tables[s].length * 28;
			}
			return n;
		}

		private static Part part(BlockState s, byte kind) {
			if (s == null || s.isAir() || s.getBlock() instanceof LiquidBlock) {
				return null;
			}
			return new Part(s, switch (kind) {
				case ChunkCanvas.GROUND -> Kind.GROUND;
				case ChunkCanvas.ROAD -> Kind.ROAD;
				default -> Kind.BUILDING;
			});
		}
	}

	private record Key(CityPlan plan, long chunk) {
	}

	private static final int SPARE = 48;
	private static final Map<Key, FutureTask<Drawn>> LOADED = new ConcurrentHashMap<>();
	/** Chunks that aren't loaded (or were never announced), for a while. */
	private static final Map<Key, FutureTask<Drawn>> RECENT = new LinkedHashMap<>(64, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Key, FutureTask<Drawn>> eldest) {
			return size() > SPARE;
		}
	};
	private static final ExecutorService PEN = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Project Hero City drawings");
		t.setDaemon(true);
		t.setPriority(Thread.NORM_PRIORITY - 2);
		return t;
	});

	private Drawings() {
	}

	private static FutureTask<Drawn> task(CityPlan plan, int chunkX, int chunkZ, int[] natural) {
		return new FutureTask<>(() -> new Drawn(CityPainter.paint(plan, chunkX, chunkZ, natural)));
	}

	/** A chunk of the City has loaded: have it drawn in the background. */
	static void loaded(CityPlan plan, int chunkX, int chunkZ, int[] natural) {
		Key k = new Key(plan, net.minecraft.world.level.ChunkPos.asLong(chunkX, chunkZ));
		FutureTask<Drawn> known;
		synchronized (RECENT) {
			known = RECENT.remove(k);
		}
		FutureTask<Drawn> t = known != null ? known : task(plan, chunkX, chunkZ, natural);
		if (LOADED.putIfAbsent(k, t) == null && !t.isDone()) {
			PEN.execute(() -> {
				if (LOADED.get(k) == t) { // (it may have unloaded while it waited its turn)
					t.run();
				}
			});
		}
	}

	/** Something else to draw, when the loaded chunks are done. */
	static void later(Runnable r) {
		PEN.execute(r);
	}

	static void unloaded(CityPlan plan, int chunkX, int chunkZ) {
		Key k = new Key(plan, net.minecraft.world.level.ChunkPos.asLong(chunkX, chunkZ));
		FutureTask<Drawn> t = LOADED.remove(k);
		if (t != null && t.isDone()) {
			synchronized (RECENT) {
				RECENT.put(k, t);
			}
		}
	}

	/** The chunk's drawing. If its turn hasn't come yet it is drawn right here, so nobody ever waits for the queue. */
	public static Drawn get(CityPlan plan, int chunkX, int chunkZ, int[] natural) {
		Key k = new Key(plan, net.minecraft.world.level.ChunkPos.asLong(chunkX, chunkZ));
		FutureTask<Drawn> t = LOADED.get(k);
		if (t == null) {
			synchronized (RECENT) {
				t = RECENT.computeIfAbsent(k, x -> task(plan, chunkX, chunkZ, natural));
			}
		}
		t.run(); // does nothing if it is done or being drawn
		try {
			return t.get();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return new Drawn(CityPainter.paint(plan, chunkX, chunkZ, natural));
		} catch (ExecutionException e) {
			throw new IllegalStateException("Drawing City chunk " + chunkX + ", " + chunkZ, e.getCause());
		}
	}

	/** How many loaded chunks are drawn, and how many still wait. */
	public static int[] progress() {
		int done = 0;
		int all = 0;
		for (FutureTask<Drawn> t : LOADED.values()) {
			all++;
			done += t.isDone() ? 1 : 0;
		}
		return new int[] {done, all - done};
	}

	static void clear() {
		LOADED.clear();
		synchronized (RECENT) {
			RECENT.clear();
		}
	}
}
