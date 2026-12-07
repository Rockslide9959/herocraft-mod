package com.projecthero.mod.space.village;

import java.util.Optional;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.space.worldgen.MoonRegions;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * v0.18.2: the underground Moon village ({@code projecthero:moon_village}). It picks how deep to go from the ground above: the cave
 * stays at least 8 blocks under the lowest of it, and the Air Veil 4 blocks under it.
 */
public final class MoonVillageStructure extends Structure {
	public static final MapCodec<MoonVillageStructure> CODEC = simpleCodec(MoonVillageStructure::new);
	/** The cave's usual floor, and how far below the lowest ground over it the floor must be. */
	public static final int FLOOR = 14, DEPTH = 47, LOWEST = -44, MAX_SLOPE = 48;
	/** No village over or beside a Maw. */
	public static final int MAW_DISTANCE = MoonRegions.MAW_CLEAR + 100;

	public MoonVillageStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
		int x0 = ctx.chunkPos().getMiddleBlockX() - VillageVolume.HALF, z0 = ctx.chunkPos().getMiddleBlockZ() - VillageVolume.HALF;
		if (MoonRegions.mawDistance(MoonRegions.terrainSeed(ctx.randomState(), PlanetTerrain.Planet.MOON), x0 + VillageVolume.HALF, z0 + VillageVolume.HALF) < MAW_DISTANCE) {
			return Optional.empty();
		}
		int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
		for (int x = 0; x <= VillageVolume.SIZE; x += 4) {
			for (int z = 0; z <= VillageVolume.SIZE; z += 4) {
				int h = height(ctx, x0 + x, z0 + z);
				min = Math.min(min, h);
				max = Math.max(max, h);
			}
			if (max - min > MAX_SLOPE) {
				return Optional.empty();
			}
		}
		int base = Math.min(FLOOR, min - DEPTH);
		if (base < LOWEST) {
			return Optional.empty();
		}
		// the crack goes where the ground is lowest of a few spots: a shorter climb, and easier to see into
		double entry = 0;
		int low = Integer.MAX_VALUE;
		for (int i = 0; i < 4; i++) {
			double a = ctx.random().nextDouble() * Math.PI * 2;
			int h = height(ctx, x0 + VillageVolume.HALF + (int) (Math.cos(a) * 48), z0 + VillageVolume.HALF + (int) (Math.sin(a) * 48));
			if (h < low) {
				low = h;
				entry = a;
			}
		}
		MoonVillagePiece piece = new MoonVillagePiece(ctx.random().nextLong(), x0, z0, base, min - 4, entry, max + 4);
		return Optional.of(new GenerationStub(new BlockPos(x0 + VillageVolume.HALF, base, z0 + VillageVolume.HALF), b -> b.addPiece(piece)));
	}

	private static int height(GenerationContext ctx, int x, int z) {
		return ctx.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState()) - 1;
	}

	@Override
	public StructureType<?> type() {
		return MoonVillages.TYPE;
	}
}
