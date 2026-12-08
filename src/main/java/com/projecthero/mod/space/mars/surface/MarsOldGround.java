package com.projecthero.mod.space.mars.surface;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import com.projecthero.mod.ProjectHeroMod;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;

/**
 * v0.18.2 Mars update: the Mars chunks a world already had before the update. They keep their old ground, {@link MarsMap} places the new
 * regions away from them, and the new land slopes into them over {@link #BLEND} blocks, so there is no cliff at their edge.
 *
 * <p>The list is made once per world, the first time it starts with the update, from the headers of Mars's region files (unfinished
 * chunks count too: they finish with the old ground). It is kept next to them as {@code projecthero_old_ground.bin}.
 */
public final class MarsOldGround {
	public static final int BLEND = 96;
	public static final MarsOldGround NONE = new MarsOldGround(new LongOpenHashSet());
	private static final int REACH = BLEND / 16 + 1;

	private static volatile MarsOldGround current = NONE;

	private final LongOpenHashSet chunks;
	/** 8 x 8 chunk squares within reach of an old chunk (a quick no). */
	private final LongOpenHashSet near = new LongOpenHashSet();

	public MarsOldGround(LongOpenHashSet chunks) {
		this.chunks = chunks;
		for (LongIterator it = chunks.iterator(); it.hasNext();) {
			long c = it.nextLong();
			int x = ChunkPos.getX(c), z = ChunkPos.getZ(c);
			for (int a = x - REACH >> 3; a <= x + REACH >> 3; a++) {
				for (int b = z - REACH >> 3; b <= z + REACH >> 3; b++) {
					near.add(ChunkPos.asLong(a, b));
				}
			}
		}
	}

	/** The running world's old chunks. */
	public static MarsOldGround current() {
		return current;
	}

	public static void clear() {
		current = NONE;
	}

	/** Before the worlds load. */
	static void load(MinecraftServer server) {
		Path dir = server.getWorldPath(LevelResource.ROOT).resolve("dimensions/projecthero/mars"), file = dir.resolve("projecthero_old_ground.bin");
		try {
			LongOpenHashSet set;
			if (Files.exists(file)) {
				set = read(file);
			} else {
				set = scan(dir.resolve("region"));
				Files.createDirectories(dir);
				write(file, set);
			}
			current = new MarsOldGround(set);
			if (!set.isEmpty()) {
				ProjectHeroMod.LOGGER.info("Mars: {} chunks keep the ground from before the update", set.size());
			}
		} catch (IOException e) {
			ProjectHeroMod.LOGGER.warn("Mars: could not read the old chunks", e);
			current = NONE;
		}
	}

	/** Every chunk stored in a folder of region files. */
	public static LongOpenHashSet scan(Path regions) throws IOException {
		LongOpenHashSet set = new LongOpenHashSet();
		if (!Files.isDirectory(regions)) {
			return set;
		}
		try (Stream<Path> files = Files.list(regions)) {
			for (Path p : (Iterable<Path>) files::iterator) {
				String[] n = p.getFileName().toString().split("\\.");
				if (n.length != 4 || !n[0].equals("r") || !n[3].equals("mca") || Files.size(p) < 4096) {
					continue;
				}
				int rx = Integer.parseInt(n[1]), rz = Integer.parseInt(n[2]);
				try (RandomAccessFile f = new RandomAccessFile(p.toFile(), "r")) {
					byte[] head = new byte[4096];
					f.readFully(head);
					for (int i = 0; i < 1024; i++) {
						if ((head[i * 4] | head[i * 4 + 1] | head[i * 4 + 2] | head[i * 4 + 3]) != 0) {
							set.add(ChunkPos.asLong(rx * 32 + (i & 31), rz * 32 + (i >> 5)));
						}
					}
				}
			}
		}
		return set;
	}

	private static LongOpenHashSet read(Path file) throws IOException {
		LongOpenHashSet set = new LongOpenHashSet();
		try (DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(Files.newInputStream(file)))) {
			for (int n = in.readInt(); n > 0; n--) {
				set.add(in.readLong());
			}
		}
		return set;
	}

	private static void write(Path file, LongOpenHashSet set) throws IOException {
		try (DataOutputStream out = new DataOutputStream(new java.io.BufferedOutputStream(Files.newOutputStream(file)))) {
			out.writeInt(set.size());
			for (LongIterator it = set.iterator(); it.hasNext();) {
				out.writeLong(it.nextLong());
			}
		}
	}

	public boolean isEmpty() {
		return chunks.isEmpty();
	}

	/** 0 on old ground, rising to 1 at {@link #BLEND} blocks from it. */
	public double fresh(int x, int z) {
		int cx = x >> 4, cz = z >> 4;
		if (chunks.isEmpty() || !near.contains(ChunkPos.asLong(cx >> 3, cz >> 3))) {
			return 1;
		}
		double best = BLEND * BLEND;
		for (int a = cx - REACH; a <= cx + REACH; a++) {
			for (int b = cz - REACH; b <= cz + REACH; b++) {
				if (chunks.contains(ChunkPos.asLong(a, b))) {
					double dx = Math.max(0, Math.max(a * 16 - x, x - a * 16 - 15)), dz = Math.max(0, Math.max(b * 16 - z, z - b * 16 - 15));
					best = Math.min(best, dx * dx + dz * dz);
				}
			}
		}
		double t = Math.sqrt(best) / BLEND;
		return t * t * (3 - 2 * t);
	}

	/** How many old chunks lie within {@code r} blocks of (x, z). */
	public int within(double x, double z, double r) {
		if (chunks.isEmpty()) {
			return 0;
		}
		int n = 0;
		for (LongIterator it = chunks.iterator(); it.hasNext();) {
			long c = it.nextLong();
			n += Math.hypot(ChunkPos.getX(c) * 16 + 8 - x, ChunkPos.getZ(c) * 16 + 8 - z) < r + 11 ? 1 : 0;
		}
		return n;
	}
}
