package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.city.CityDamageTracker;
import com.projecthero.mod.city.CitySavedData;
import com.projecthero.mod.city.lair.Lairs;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Brings Cities that stand already up to what new ones look like, chunk by chunk, once. A chunk remembers which {@link CityLook} it
 * was built with. When an older one loads, it is drawn both ways in the background, and where the two drawings differ the new block
 * goes in, but only if the old drawing's own block is still there. Whatever a player built, dug or changed stays as it is.
 */
public final class CityRenewal {
	/** One cell that differs: what the City put there, and what belongs there now (null: nothing in particular, so air). */
	record Change(int x, int y, int z, BlockState was, boolean open, BlockState now, CompoundTag data) {
	}

	private record Work(ResourceKey<Level> level, CityPlan plan, ChunkPos chunk, List<Change> changes) {
	}

	private static final long BUDGET = 2_000_000L;
	private static final ConcurrentLinkedQueue<Work> READY = new ConcurrentLinkedQueue<>();

	private CityRenewal() {
	}

	static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			long end = System.nanoTime() + BUDGET;
			Work w;
			while (System.nanoTime() < end && (w = READY.poll()) != null) {
				ServerLevel level = server.getLevel(w.level);
				if (level != null) {
					apply(level, w);
				}
			}
		});
	}

	static BigCityPiece piece(ServerLevel level, LevelChunk c) {
		StructureStart s = c.getStartForStructure(level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(BigCityStructure.KEY));
		return s != null && s.isValid() && s.getPieces().get(0) instanceof BigCityPiece p ? p : null;
	}

	static void chunkLoaded(CityPlan plan, ServerLevel level, LevelChunk c) {
		BigCityPiece piece = piece(level, c);
		if (piece == null || piece.look() >= CityLook.NOW) {
			return;
		}
		int[] natural = piece.natural();
		int look = piece.look();
		if (natural == null && BigCityPiece.wild(plan, c.getPos())) {
			return;
		}
		ChunkPos at = c.getPos();
		ResourceKey<Level> dim = level.dimension();
		Drawings.later(() -> {
			try {
				READY.add(new Work(dim, plan, at, changes(plan, at, natural, look)));
			} catch (RuntimeException e) {
				ProjectHeroMod.LOGGER.error("City chunk {} can't be renewed", at, e);
			}
		});
	}

	/** What is different between the City as it was drawn at {@code look} and now. */
	private static List<Change> changes(CityPlan plan, ChunkPos at, int[] natural, int look) {
		return changes(plan, at, natural, look, CityLook.NOW);
	}

	static List<Change> changes(CityPlan plan, ChunkPos at, int[] natural, int look, int to) {
		ChunkCanvas old = CityLook.as(look, () -> CityPainter.paint(plan, at.x, at.z, natural));
		BlockState[] now = old.cells.clone();
		ChunkCanvas before = old;
		for (int v = look + 1; v <= to; v++) {
			ChunkCanvas next = v == CityLook.NOW ? CityPainter.paint(plan, at.x, at.z, natural) : CityLook.as(v, () -> CityPainter.paint(plan, at.x, at.z, natural));
			for (int i = 0; i < now.length; i++) {
				if (before.cells[i] != next.cells[i] && (v > CityLook.DOORS || clearsDoor(before.cells[i], next.cells[i]))) {
					now[i] = next.cells[i];
				}
			}
			before = next;
		}
		List<Change> out = new ArrayList<>();
		for (int i = 0; i < now.length; i++) {
			BlockState a = old.cells[i];
			BlockState b = now[i];
			int y = (i >> 8) + old.minY;
			boolean open = y > old.clearAbove[i & 255];
			if (a != b && !(a == null && open && b.isAir())) {
				out.add(new Change((at.x << 4) + (i & 15), y, (at.z << 4) + (i >> 4 & 15), a, open, b, b == before.cells[i] ? before.data.get(i) : null));
			}
		}
		return out;
	}

	/** With the doors, only what stood in the way goes and doors move: nobody finds a new bed in the house they live in. */
	private static boolean clearsDoor(BlockState was, BlockState now) {
		return now == null || now.isAir() || now.getBlock() instanceof DoorBlock || was != null && was.getBlock() instanceof DoorBlock;
	}

	private static boolean untouched(BlockState there, Change c) {
		if (c.was != null) {
			return c.was.isAir() ? there.isAir() : there.is(c.was.getBlock());
		}
		return c.open ? there.isAir() : CityDamageTracker.isGround(there) || CityDamageTracker.airish(there);
	}

	private static void apply(ServerLevel level, Work w) {
		LevelChunk chunk = level.getChunkSource().getChunkNow(w.chunk.x, w.chunk.z);
		BigCityPiece piece = chunk == null ? null : piece(level, chunk);
		if (piece == null || piece.look() >= CityLook.NOW) {
			return; // (gone again: next time it loads)
		}
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (Change c : w.changes) {
			if (Lairs.covers(level, p.set(c.x, c.y, c.z))) {
				return; // a hidden base is in here for now, and puts back what it found: later
			}
		}
		CitySavedData data = CitySavedData.get(level);
		long city = w.plan.id();
		CityDamageTracker.suppressed(() -> {
			for (Change c : w.changes) {
				p.set(c.x, c.y, c.z);
				if (data.isByHand(city, p) || !untouched(chunk.getBlockState(p), c)) {
					continue;
				}
				BlockState s = c.now == null ? Kit.AIR : c.now;
				level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
				if (c.data != null) {
					BlockEntity be = level.getBlockEntity(p);
					if (be != null) {
						be.loadWithComponents(c.data, level.registryAccess());
					}
				}
				if (s.isAir()) {
					data.removeDamage(city, p.immutable());
				}
			}
		});
		piece.look(CityLook.NOW);
		chunk.setUnsaved(true);
	}

	/** Chunks waiting to be changed. */
	public static int waiting() {
		return READY.size();
	}

	/** Brings one loaded chunk up to date right away (tests). */
	static void now(ServerLevel level, CityPlan plan, LevelChunk c) {
		BigCityPiece piece = piece(level, c);
		if (piece != null && piece.look() < CityLook.NOW) {
			apply(level, new Work(level.dimension(), plan, c.getPos(), changes(plan, c.getPos(), piece.natural(), piece.look())));
		}
	}

	static void clear() {
		READY.clear();
	}
}
