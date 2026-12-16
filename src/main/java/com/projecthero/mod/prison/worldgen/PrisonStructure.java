package com.projecthero.mod.prison.worldgen;

import java.util.Optional;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * v0.18.7: the Supervillain Prison ({@code "type": "projecthero:supervillain_prison"}). One {@link PrisonPiece} at the
 * chunk centre in a random rotation. On land it sits on the ground (it flattens a terrace round itself); out at sea, or
 * where the ground is under water, it raises its own rock island to {@link PrisonBuilder#ISLAND_ABOVE_SEA} above sea
 * level. Placement and biomes (sea, stony shores, windswept cliffs) are datapack JSON.
 */
public class PrisonStructure extends Structure {
	public static final MapCodec<PrisonStructure> CODEC = simpleCodec(PrisonStructure::new);

	public PrisonStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		ChunkPos chunk = context.chunkPos();
		int x = chunk.getMiddleBlockX();
		int z = chunk.getMiddleBlockZ();
		int ground = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(),
				context.randomState());
		int sea = context.chunkGenerator().getSeaLevel();
		int floor = Math.max(ground, sea + PrisonBuilder.ISLAND_ABOVE_SEA - 1);
		if (floor > 190 || ground < sea - 40) {
			return Optional.empty(); // too high to build, or the sea is too deep for an island
		}
		BlockPos origin = new BlockPos(x, floor + 1, z);
		Rotation rot = Rotation.getRandom(context.random());
		return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new PrisonPiece(origin, rot))));
	}

	@Override
	public StructureType<?> type() {
		return PrisonWorldgen.TYPE;
	}
}
