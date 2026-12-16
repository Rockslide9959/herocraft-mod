package com.projecthero.mod.leviathan.worldgen;

import java.util.Optional;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * v0.18.7: Leviathan's Graveyard ({@code "type": "projecthero:leviathan_graveyard"}). One {@link GraveyardPiece} at the
 * chunk centre on the deep-ocean floor, in a random rotation. Only where the water over the floor is at least
 * {@link #MIN_DEPTH} deep (the skeleton's crown stays well under the surface), the floor varies no more than
 * {@link #MAX_SLOPE} over the skeleton's length, and the Heart Cavern stays above {@code minBuildHeight + 8}. Placement
 * and biomes are datapack JSON ({@code worldgen/structure(_set)/leviathan_graveyard.json}, deep oceans only).
 */
public class GraveyardStructure extends Structure {
	public static final MapCodec<GraveyardStructure> CODEC = simpleCodec(GraveyardStructure::new);
	public static final int MIN_DEPTH = 22;
	public static final int MAX_SLOPE = 9;
	/** Local z of the skeleton's middle (put on the chunk centre). */
	public static final int CENTRE_Z = 54;

	public GraveyardStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		ChunkPos chunk = context.chunkPos();
		int x = chunk.getMiddleBlockX();
		int z = chunk.getMiddleBlockZ();
		var gen = context.chunkGenerator();
		int floor = gen.getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState()) - 1;
		if (gen.getSeaLevel() - floor < MIN_DEPTH) {
			return Optional.empty();
		}
		Rotation rot = Rotation.getRandom(context.random());
		int lo = floor, hi = floor;
		// the skeleton's middle sits on the chunk centre (it reaches about 65 blocks each way: inside the 8-chunk reference range)
		BlockPos origin = new GraveCanvas(null, null, new BlockPos(x, floor, z), rot, 0L).at(0, 0, -CENTRE_Z);
		GraveCanvas probe = new GraveCanvas(null, null, origin, rot, 0L);
		for (int[] d : new int[][] { { -14, 0 }, { 14, 0 }, { 0, 40 }, { -12, 77 }, { 12, 77 }, { 0, 110 }, { 0, -8 } }) {
			BlockPos p = probe.at(d[0], 0, d[1]);
			int h = gen.getFirstOccupiedHeight(p.getX(), p.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState()) - 1;
			lo = Math.min(lo, h);
			hi = Math.max(hi, h);
		}
		if (hi - lo > MAX_SLOPE) {
			return Optional.empty();
		}
		if (floor + GraveyardBuilder.INSTANCE.minY < context.heightAccessor().getMinBuildHeight() + 8) {
			return Optional.empty();
		}
		return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new GraveyardPiece(origin, rot))));
	}

	@Override
	public StructureType<?> type() {
		return GraveyardWorldgen.TYPE;
	}
}
