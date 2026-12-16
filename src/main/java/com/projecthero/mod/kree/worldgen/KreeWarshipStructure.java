package com.projecthero.mod.kree.worldgen;

import java.util.Optional;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.hideout.worldgen.HideoutCanvas;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * v0.18.7: the Kree Warship ({@code "type": "projecthero:kree_warship"}), on the End's outer islands. One
 * {@link KreeWarshipPiece} at the chunk centre on the island's surface, in a random rotation -- only where solid island lies
 * under the whole length of the ship ({@link #SAMPLES} along it, each at least {@link #MIN_SURFACE} high, no void gaps) and
 * the surface varies no more than {@link #MAX_SLOPE} along it. Placement and biomes are datapack JSON
 * ({@code worldgen/structure(_set)/kree_warship.json}).
 */
public class KreeWarshipStructure extends Structure {
	public static final MapCodec<KreeWarshipStructure> CODEC = simpleCodec(KreeWarshipStructure::new);
	public static final int MAX_SLOPE = 14;
	public static final int MIN_SURFACE = 30;
	/** Local (x, z) points under the ship that must be solid island. */
	public static final int[][] SAMPLES = { { 0, -12 }, { -14, 10 }, { 14, 10 }, { 0, 30 }, { -14, 55 }, { 14, 55 }, { 0, 80 }, { -12, 100 },
			{ 12, 100 }, { 0, 112 } };

	public KreeWarshipStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		ChunkPos chunk = context.chunkPos();
		int x = chunk.getMiddleBlockX();
		int z = chunk.getMiddleBlockZ();
		var gen = context.chunkGenerator();
		Rotation rot = Rotation.getRandom(context.random());
		HideoutCanvas probe = new HideoutCanvas(null, null, new BlockPos(x, 0, z), rot, 0L, null);
		int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
		for (int[] s : SAMPLES) {
			BlockPos w = probe.at(s[0], 0, s[1]);
			int h = gen.getFirstOccupiedHeight(w.getX(), w.getZ(), Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
			if (h < MIN_SURFACE) {
				return Optional.empty();
			}
			lo = Math.min(lo, h);
			hi = Math.max(hi, h);
		}
		if (hi - lo > MAX_SLOPE) {
			return Optional.empty();
		}
		int surface = gen.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
		BlockPos origin = new BlockPos(x, surface, z);
		return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new KreeWarshipPiece(origin, rot))));
	}

	@Override
	public StructureType<?> type() {
		return KreeWorldgen.TYPE;
	}
}
