package com.projecthero.mod.abyssalrig.worldgen;

import java.util.Optional;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * v0.18.7: the Abyssal Research Rig ({@code "type": "projecthero:abyssal_rig"}). One {@link RigPiece} at the chunk
 * centre on the ocean floor, in a random rotation. Only where the sea is at least {@link #MIN_DEPTH} deep (the reactor
 * room must stay under water) and the floor round the complex is within {@link #MAX_HIGHER} above / {@link #MAX_LOWER}
 * below the centre (higher ground is carved away, lower gets pylons). Placement and biomes (the deep oceans) are datapack
 * JSON ({@code worldgen/structure(_set)/abyssal_rig.json}).
 */
public class RigStructure extends Structure {
	public static final MapCodec<RigStructure> CODEC = simpleCodec(RigStructure::new);
	public static final int MIN_DEPTH = 22;
	public static final int MAX_HIGHER = 8;
	public static final int MAX_LOWER = 12;

	public RigStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		ChunkPos chunk = context.chunkPos();
		int x = chunk.getMiddleBlockX();
		int z = chunk.getMiddleBlockZ();
		var gen = context.chunkGenerator();
		int floor = gen.getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
		int depth = gen.getSeaLevel() - floor;
		if (depth < MIN_DEPTH || floor < context.heightAccessor().getMinBuildHeight() + 16) {
			return Optional.empty();
		}
		for (int[] d : new int[][] { { -30, -26 }, { 40, -26 }, { -30, 30 }, { 40, 30 }, { 0, -40 } }) {
			int h = gen.getFirstOccupiedHeight(x + d[0], z + d[1], Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
			if (h > floor + MAX_HIGHER || h < floor - MAX_LOWER) {
				return Optional.empty();
			}
		}
		BlockPos origin = new BlockPos(x, floor, z);
		Rotation rot = Rotation.getRandom(context.random());
		return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new RigPiece(origin, rot, depth))));
	}

	@Override
	public StructureType<?> type() {
		return RigWorldgen.TYPE;
	}
}
