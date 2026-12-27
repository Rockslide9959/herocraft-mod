package com.projecthero.mod.city.big;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.projecthero.mod.city.CityLocator;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;

/** {@code /place structure projecthero:big_city}: builds a City into land that is already there, a few chunks a tick. */
public final class BigCityPlacer {
	private static final long BUDGET = 35_000_000L;

	private record Job(ServerLevel level, CityPlan plan, ArrayDeque<ChunkPos> left) {
	}

	private static final List<Job> JOBS = new ArrayList<>();

	private BigCityPlacer() {
	}

	static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (JOBS.isEmpty()) {
				return;
			}
			long end = System.nanoTime() + BUDGET;
			Job j = JOBS.get(0);
			while (System.nanoTime() < end && !j.left.isEmpty()) {
				chunk(j.level, j.plan, j.left.poll());
			}
			if (j.left.isEmpty()) {
				JOBS.remove(0);
			}
		});
	}

	/** Starts building a City around a chunk; the middle comes first. */
	public static CityPlan place(ServerLevel level, ChunkPos centre) {
		CityPlan p = CitySites.of(level).placeAt(centre);
		List<ChunkPos> all = chunks(p);
		all.sort(Comparator.comparingInt(c -> c.getChessboardDistance(centre)));
		JOBS.add(new Job(level, p, new ArrayDeque<>(all)));
		return p;
	}

	static List<ChunkPos> chunks(CityPlan p) {
		List<ChunkPos> all = new ArrayList<>();
		for (int z = p.cz - p.half >> 4; z <= p.cz + p.half - 1 >> 4; z++) {
			for (int x = p.cx - p.half >> 4; x <= p.cx + p.half - 1 >> 4; x++) {
				all.add(new ChunkPos(x, z));
			}
		}
		return all;
	}

	public static boolean busy() {
		return !JOBS.isEmpty();
	}

	/** Builds one chunk of a City into a finished chunk. */
	public static void chunk(ServerLevel level, CityPlan p, ChunkPos pos) {
		// the land around has to be there too: a scarecrow's pumpkin looks for a snow golem beside it and fails in unloaded land
		for (int i = 0; i < 9; i++) {
			level.getChunk(pos.x - 1 + i % 3, pos.z - 1 + i / 3);
		}
		LevelChunk c = level.getChunk(pos.x, pos.z);
		Structure s = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(BigCityStructure.KEY);
		BigCityPiece piece = new BigCityPiece(p, pos);
		piece.build(p, level, pos);
		if (s != null) {
			c.setStartForStructure(s, new StructureStart(s, pos, 0, new PiecesContainer(List.of(piece))));
			c.addReferenceForStructure(s, pos.toLong());
			c.setUnsaved(true);
		}
		CityLocator.chunkJoined(level, pos);
	}

	static void clear() {
		JOBS.clear();
	}

	static SectionPos section(ChunkPos c) {
		return SectionPos.of(c, 0);
	}
}
