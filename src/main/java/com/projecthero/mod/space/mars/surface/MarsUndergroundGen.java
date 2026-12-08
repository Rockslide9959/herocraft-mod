package com.projecthero.mod.space.mars.surface;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.2 Mars update: the hook for whatever lies under Mars (the cities and their tunnels). Called by {@code PlanetChunkGenerator} on the
 * world generation threads, so it must be a pure function of position. See {@link MarsMap} for the space that is kept free.
 */
@FunctionalInterface
public interface MarsUndergroundGen {
	List<MarsUndergroundGen> ALL = new CopyOnWriteArrayList<>();

	static void register(MarsUndergroundGen gen) {
		ALL.add(gen);
	}

	/** What to carve in a chunk, or null for nothing. */
	ColumnCarver forChunk(PlanetTerrain terrain, int chunkX, int chunkZ);

	/** Receives the block entities of blocks put into the column. */
	@FunctionalInterface
	interface BlockEntities {
		/** {@code nbt} null: an empty block entity of the block's own kind. Otherwise include its "id". */
		void add(int x, int y, int z, CompoundTag nbt);
	}

	@FunctionalInterface
	interface ColumnCarver {
		/** {@code out[y - minY]} is the block at y (null = air), for the whole build height; {@code top} is the ground's top block. */
		void carve(int x, int z, PlanetTerrain.Column column, int minY, int top, BlockState[] out, BlockEntities blockEntities);
	}
}
