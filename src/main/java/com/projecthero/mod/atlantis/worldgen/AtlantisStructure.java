package com.projecthero.mod.atlantis.worldgen;

import java.util.Optional;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * v0.18.7: the Sunken Atlantean City ({@code "type": "projecthero:sunken_city"}). One {@link AtlantisPiece} at the chunk
 * centre on the ocean floor, in a random rotation. It needs deep water: the city (its palace dome tops out
 * {@link AtlantisBuilder#maxY} above the floor) must stay {@link #HEADROOM} under the sea's surface. A floor too high is sunk
 * (dug into the seabed) by up to {@link #MAX_SINK}; beyond that, or where the seabed varies more than {@link #MAX_SLOPE} over
 * the city's corners, nothing is placed. Biomes and spacing are datapack JSON ({@code worldgen/structure(_set)/sunken_city.json}).
 */
public class AtlantisStructure extends Structure {
	public static final MapCodec<AtlantisStructure> CODEC = simpleCodec(AtlantisStructure::new);
	public static final int MAX_SLOPE = 14;
	public static final int MAX_SINK = 10;
	public static final int HEADROOM = 2;

	public AtlantisStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		ChunkPos chunk = context.chunkPos();
		int x = chunk.getMiddleBlockX();
		int z = chunk.getMiddleBlockZ();
		var gen = context.chunkGenerator();
		int sea = gen.getSeaLevel();
		int floor = gen.getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
		int lo = floor;
		int hi = floor;
		Rotation rot = Rotation.getRandom(context.random());
		// v0.18.7 Charybdis rework: the Maw south of the city is probed too (in the piece's rotation)
		AtlantisCanvas probe = new AtlantisCanvas(null, null, new BlockPos(x, floor, z), rot, 0L);
		int m = AtlantisBuilder.MAW_Z;
		for (int[] d : new int[][] { { -30, -30 }, { 30, -30 }, { -30, 30 }, { 30, 30 }, { 0, -40 }, { 0, 40 }, { -40, 0 }, { 40, 0 }, { -34, m },
				{ 34, m }, { 0, m + 36 }, { -24, m + 26 }, { 24, m + 26 } }) {
			BlockPos at = probe.at(d[0], 0, d[1]);
			int h = gen.getFirstOccupiedHeight(at.getX(), at.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
			lo = Math.min(lo, h);
			hi = Math.max(hi, h);
		}
		if (hi - lo > MAX_SLOPE) {
			return Optional.empty();
		}
		int ceiling = sea - HEADROOM - AtlantisBuilder.INSTANCE.maxY;
		int y = Math.min(floor, ceiling);
		if (floor - y > MAX_SINK || y + AtlantisBuilder.INSTANCE.minY < context.heightAccessor().getMinBuildHeight() + 4) {
			return Optional.empty();
		}
		BlockPos origin = new BlockPos(x, y, z);
		return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new AtlantisPiece(origin, rot))));
	}

	@Override
	public StructureType<?> type() {
		return AtlantisWorldgen.TYPE;
	}
}
