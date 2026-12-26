package com.projecthero.mod.ironman.suit;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import com.projecthero.mod.mixin.SectionStorageAccessor;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;

/**
 * v0.18.11: the Nether portals round a place, nearest land first, a bit every tick. No chunk is loaded or made for it: loaded land is asked
 * directly, saved land from its points of interest on disk, read by the game's own IO thread. Land nobody has been to has no portal.
 */
final class PortalScan {
	/** Reads under way at once. */
	private static final int AT_ONCE = 160;
	private static final int PER_TICK = 700;
	private static final String PORTAL = "minecraft:nether_portal";

	private record Read(ChunkPos pos, CompletableFuture<Optional<CompoundTag>> data) {
	}

	private final ServerLevel level;
	private final BlockPos centre;
	private final int reach;
	private final Path dir;
	private final Map<Long, Boolean> files = new HashMap<>();
	private final ArrayDeque<Read> reads = new ArrayDeque<>();
	private final List<BlockPos> found = new ArrayList<>();
	private int ring, step;
	private final int rings;

	/** {@code reach}: blocks each way (a square, as the game's own portal search). */
	PortalScan(ServerLevel level, BlockPos centre, int reach) {
		this.level = level;
		this.centre = centre;
		this.reach = reach;
		this.rings = (reach >> 4) + 1;
		this.dir = DimensionType.getStorageFolder(level.dimension(), level.getServer().getWorldPath(LevelResource.ROOT)).resolve("poi");
	}

	/** One tick of looking. True when all of it has been looked at. */
	boolean tick() {
		while (!reads.isEmpty() && reads.peek().data().isDone()) {
			Read r = reads.poll();
			if (!r.data().isCompletedExceptionally()) {
				r.data().join().ifPresent(this::take);
			}
		}
		for (int n = 0; n < PER_TICK && reads.size() < AT_ONCE && ring <= rings; n++) {
			ChunkPos at = next();
			if (level.getChunkSource().getChunkNow(at.x, at.z) != null) {
				level.getPoiManager().getInChunk(t -> t.is(PoiTypes.NETHER_PORTAL), at, PoiManager.Occupancy.ANY).forEach(p -> add(p.getPos()));
			} else if (saved(at)) {
				reads.add(new Read(at, ((SectionStorageAccessor) level.getPoiManager()).projecthero$regionStorage().read(at)));
			}
		}
		return ring > rings && reads.isEmpty();
	}

	BlockPos centre() {
		return centre;
	}

	/** Everything nearer than this has been looked at. */
	double sure() {
		int done = ring - 1;
		ChunkPos mid = new ChunkPos(centre);
		for (Read r : reads) {
			done = Math.min(done, Math.max(Math.abs(r.pos().x - mid.x), Math.abs(r.pos().z - mid.z)) - 1);
		}
		return Math.max(0, done * 16.0);
	}

	/** Ring by ring round the middle. */
	private ChunkPos next() {
		ChunkPos mid = new ChunkPos(centre);
		if (ring == 0) {
			ring = 1;
			step = 0;
			return mid;
		}
		int side = step / (2 * ring), k = step % (2 * ring) - ring;
		ChunkPos out = switch (side) {
			case 0 -> new ChunkPos(mid.x + k, mid.z - ring);
			case 1 -> new ChunkPos(mid.x + ring, mid.z + k);
			case 2 -> new ChunkPos(mid.x - k, mid.z + ring);
			default -> new ChunkPos(mid.x - ring, mid.z - k);
		};
		if (++step >= 8 * ring) {
			step = 0;
			ring++;
		}
		return out;
	}

	private boolean saved(ChunkPos p) {
		return files.computeIfAbsent(ChunkPos.asLong(p.getRegionX(), p.getRegionZ()),
				k -> Files.isRegularFile(dir.resolve("r." + p.getRegionX() + "." + p.getRegionZ() + ".mca")));
	}

	private void take(CompoundTag tag) {
		CompoundTag sections = tag.getCompound("Sections");
		for (String y : sections.getAllKeys()) {
			ListTag records = sections.getCompound(y).getList("Records", Tag.TAG_COMPOUND);
			for (int i = 0; i < records.size(); i++) {
				CompoundTag r = records.getCompound(i);
				int[] at = r.getIntArray("pos");
				if (at.length == 3 && PORTAL.equals(r.getString("type"))) {
					add(new BlockPos(at[0], at[1], at[2]));
				}
			}
		}
	}

	private void add(BlockPos p) {
		if (Math.abs(p.getX() - centre.getX()) <= reach && Math.abs(p.getZ() - centre.getZ()) <= reach && level.getWorldBorder().isWithinBounds(p)) {
			found.add(p.immutable());
		}
	}

	/** The nearest portal block (the lower of two as near, as the game chooses), or null. */
	BlockPos nearest(Collection<BlockPos> but) {
		BlockPos best = null;
		for (BlockPos p : found) {
			if (but.stream().anyMatch(b -> b.closerThan(p, 6))) {
				continue;
			}
			double d = best == null ? 0 : p.distSqr(centre) - best.distSqr(centre);
			if (best == null || d < 0 || d == 0 && p.getY() < best.getY()) {
				best = p;
			}
		}
		return best;
	}

	/** The bottom of the portal {@code p} is part of. */
	BlockPos foot(BlockPos p) {
		BlockPos at = p;
		while (found.contains(at.below())) {
			at = at.below();
		}
		return at;
	}
}
