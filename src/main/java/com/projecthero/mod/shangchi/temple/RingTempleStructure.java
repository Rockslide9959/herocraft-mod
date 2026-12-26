package com.projecthero.mod.shangchi.temple;

import java.util.Optional;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** v0.18.11 Shang-Chi: the Temple of the Ten Rings, in bamboo jungles (spacing and biomes in {@code worldgen/structure[_set]/ten_rings_temple.json}). */
public class RingTempleStructure extends Structure {
	public static final MapCodec<RingTempleStructure> CODEC = simpleCodec(RingTempleStructure::new);

	public RingTempleStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		ChunkPos chunk = context.chunkPos();
		int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ(), low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, sum = 0;
		int[][] at = { { 0, 0 }, { -14, -14 }, { 14, -14 }, { -14, 14 }, { 14, 14 } };
		for (int[] a : at) {
			int h = context.chunkGenerator().getFirstOccupiedHeight(x + a[0], z + a[1], Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
			low = Math.min(low, h);
			high = Math.max(high, h);
			sum += h;
		}
		if (low < context.chunkGenerator().getSeaLevel() - 2 || high - low > 16) {
			return Optional.empty(); // half in a lake, or on a cliff
		}
		BlockPos origin = new BlockPos(x, Math.max(context.chunkGenerator().getSeaLevel(), (sum / at.length + high) / 2), z);
		Rotation rot = Rotation.getRandom(context.random());
		return Optional.of(new GenerationStub(origin, b -> b.addPiece(new RingTemplePiece(origin, rot))));
	}

	@Override
	public StructureType<?> type() {
		return RingTempleWorldgen.TYPE;
	}
}
