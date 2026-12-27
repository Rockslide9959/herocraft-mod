package com.projecthero.mod.city.big;

import java.util.Optional;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Vec3i;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/**
 * Tells the game which chunks belong to a big City. A structure start can only reach 8 chunks, and a City is 38 across, so
 * every chunk of it carries its own small start; for {@code /locate} and City Maps only the centre chunk counts, one per
 * cell of the map, which is why this looks like an ordinary random spread from outside.
 */
public final class BigCityPlacement extends RandomSpreadStructurePlacement {
	public static final MapCodec<BigCityPlacement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			ExtraCodecs.POSITIVE_INT.fieldOf("spacing").forGetter(RandomSpreadStructurePlacement::spacing),
			ExtraCodecs.NON_NEGATIVE_INT.fieldOf("salt").forGetter(p -> p.salt()))
			.apply(i, BigCityPlacement::new));

	public BigCityPlacement(int spacing, int salt) {
		super(Vec3i.ZERO, FrequencyReductionMethod.DEFAULT, 1, salt, Optional.empty(), spacing, 0, RandomSpreadType.LINEAR);
	}

	/** The search steps from cell to cell with this, so it has to match the real cells. */
	@Override
	public int spacing() {
		CitySites s = CitySites.main();
		return s == null ? super.spacing() : s.cellSize >> 4;
	}

	@Override
	public ChunkPos getPotentialStructureChunk(long seed, int chunkX, int chunkZ) {
		CitySites s = CitySites.main();
		int cell = spacing();
		int x = Math.floorDiv(chunkX, cell);
		int z = Math.floorDiv(chunkZ, cell);
		ChunkPos c = s == null ? null : s.centreIn(x, z);
		return c == null ? new ChunkPos(x * cell, z * cell) : c;
	}

	/** Asked by the search before it looks closer: only a real City centre is worth it. */
	@Override
	public boolean applyAdditionalChunkRestrictions(int chunkX, int chunkZ, long seed) {
		CitySites s = CitySites.main();
		return s != null && s.cityNear(chunkX, chunkZ, 0) != null;
	}

	@Override
	protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int chunkX, int chunkZ) {
		CitySites s = CitySites.of(state.randomState());
		return s != null && s.cityNear(chunkX, chunkZ, 0) != null;
	}

	@Override
	public StructurePlacementType<?> type() {
		return BigCities.PLACEMENT;
	}
}
