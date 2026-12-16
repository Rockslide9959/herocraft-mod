package com.projecthero.mod.coraltemple.worldgen;

import java.util.Optional;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * v0.18.7: the Coral Temple of the Tide ({@code "type": "projecthero:coral_temple"}). One {@link CoralTemplePiece} at the
 * chunk centre, its floor laid on the sea bed, in a random rotation -- only where the sea is at least
 * {@value #MIN_DEPTH} deep (so even the top shrine stays under water). Biomes and spacing are datapack JSON.
 */
public class CoralTempleStructure extends Structure {
	public static final MapCodec<CoralTempleStructure> CODEC = simpleCodec(CoralTempleStructure::new);
	public static final int MIN_DEPTH = 13;

	public CoralTempleStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		ChunkPos chunk = context.chunkPos();
		int x = chunk.getMiddleBlockX();
		int z = chunk.getMiddleBlockZ();
		int sea = context.chunkGenerator().getSeaLevel();
		int floor = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
		int surface = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
		if (surface < sea - 1 || floor > sea - MIN_DEPTH) {
			return Optional.empty(); // not open sea, or too shallow
		}
		BlockPos origin = new BlockPos(x, floor - 1, z);
		Rotation rot = Rotation.getRandom(context.random());
		return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new CoralTemplePiece(origin, rot))));
	}

	@Override
	public StructureType<?> type() {
		return CoralTempleWorldgen.TYPE;
	}
}
