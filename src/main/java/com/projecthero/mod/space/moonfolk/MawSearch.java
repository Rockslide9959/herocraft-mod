package com.projecthero.mod.space.moonfolk;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * v0.18.2: finds the nearest structure of a kind without stopping the server: it works out where one could be (no chunks needed),
 * nearest first, and checks one place a tick. No chunk is ever generated or loaded for it.
 */
public final class MawSearch {
	/** How many grid squares out it looks. */
	private static final int RINGS = 10;

	private record Place(ChunkPos chunk, Structure structure, RandomSpreadStructurePlacement placement) {
	}

	private record Search(ResourceKey<Level> dimension, List<Place> places, BiConsumer<ServerPlayer, BlockPos> done) {
	}

	/** Player id to their search (ids and chunk positions only; cleared in ServerStateReset). */
	private static final Map<UUID, Search> RUNNING = new HashMap<>();

	private MawSearch() {
	}

	public static void clear() {
		RUNNING.clear();
	}

	public static boolean running(ServerPlayer p) {
		return RUNNING.containsKey(p.getUUID());
	}

	/** Looks for {@code key} round {@code from}; {@code done} gets the middle of its chunk, or null if there is none about. */
	public static void start(ServerPlayer p, ResourceKey<Structure> key, BlockPos from, BiConsumer<ServerPlayer, BlockPos> done) {
		ServerLevel level = p.serverLevel();
		var state = level.getChunkSource().getGeneratorState();
		Structure s = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(key);
		List<Place> places = new ArrayList<>();
		ChunkPos c = new ChunkPos(from);
		for (Holder<StructureSet> set : state.possibleStructureSets()) {
			if (s != null && set.value().placement() instanceof RandomSpreadStructurePlacement rs && set.value().structures().stream().anyMatch(e -> e.structure().is(key))) {
				for (int i = -RINGS; i <= RINGS; i++) {
					for (int j = -RINGS; j <= RINGS; j++) {
						places.add(new Place(rs.getPotentialStructureChunk(state.getLevelSeed(), c.x + i * rs.spacing(), c.z + j * rs.spacing()), s, rs));
					}
				}
			}
		}
		places.sort(Comparator.comparingInt(q -> q.chunk.distanceSquared(c)));
		RUNNING.put(p.getUUID(), new Search(level.dimension(), places, done));
	}

	static void tick(MinecraftServer server) {
		if (RUNNING.isEmpty()) {
			return;
		}
		for (Map.Entry<UUID, Search> e : List.copyOf(RUNNING.entrySet())) {
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			Search s = e.getValue();
			ServerLevel level = server.getLevel(s.dimension);
			if (p == null || level == null) {
				RUNNING.remove(e.getKey());
				continue;
			}
			if (s.places.isEmpty()) {
				RUNNING.remove(e.getKey());
				s.done.accept(p, null);
				continue;
			}
			Place q = s.places.remove(0);
			// START_PRESENT: already made. CHUNK_LOAD_NEEDED: not made yet, but it will be there
			if (q.placement.isStructureChunk(level.getChunkSource().getGeneratorState(), q.chunk.x, q.chunk.z)
					&& level.structureManager().checkStructurePresence(q.chunk, q.structure, q.placement, false) != StructureCheckResult.START_NOT_PRESENT) {
				RUNNING.remove(e.getKey());
				s.done.accept(p, q.chunk.getMiddleBlockPosition(0));
			}
		}
	}
}
