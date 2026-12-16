package com.projecthero.mod.subpen.worldgen;

import java.util.Optional;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * v0.18.7: the Sunken Submarine Pen ({@code "type": "projecthero:sub_pen"}). One {@link SubPenPiece} at the chunk
 * centre on the <b>ocean floor</b>, in a random rotation. Only where the water is {@link #MIN_DEPTH}-{@link #MAX_DEPTH}
 * deep (a coastal shelf: the ridge it is cut into must stay under water, and the open deep sea is skipped) and where
 * the bunker still clears {@code minBuildHeight + 8}. Biomes and spacing are datapack JSON.
 */
public class SubPenStructure extends Structure {
	public static final MapCodec<SubPenStructure> CODEC = simpleCodec(SubPenStructure::new);
	public static final int MIN_DEPTH = 15;
	public static final int MAX_DEPTH = 34;

	public SubPenStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		ChunkPos chunk = context.chunkPos();
		int x = chunk.getMiddleBlockX();
		int z = chunk.getMiddleBlockZ();
		int floor = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
				context.heightAccessor(), context.randomState());
		int sea = context.chunkGenerator().getSeaLevel();
		int depth = sea - floor;
		if (depth < MIN_DEPTH || depth > MAX_DEPTH) {
			return Optional.empty();
		}
		if (floor + SubPenBuilder.MIN_Y < context.heightAccessor().getMinBuildHeight() + 8) {
			return Optional.empty();
		}
		BlockPos origin = new BlockPos(x, floor, z);
		Rotation rot = Rotation.getRandom(context.random());
		return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new SubPenPiece(origin, rot))));
	}

	@Override
	public StructureType<?> type() {
		return SubPenWorldgen.TYPE;
	}
}
