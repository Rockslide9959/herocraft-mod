package com.projecthero.mod.space.mars.worm;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.SpaceDimensions;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** v0.18.2: where the Sandworm can swim: the deep sand of the Crimson Dunes, and nowhere else (not under cities, ruins or bases). */
public final class WormGround {
	public static final ResourceKey<Biome> DUNES = ResourceKey.create(Registries.BIOME, ProjectHeroMod.id("mars_dunes"));

	private WormGround() {
	}

	/** The top of the ground in this column (feet height). */
	public static int top(Level level, double x, double z) {
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
	}

	public static boolean sand(BlockState s) {
		return s.is(SpaceBlocks.CRIMSON_SAND) || s.is(SpaceBlocks.MARTIAN_SAND);
	}

	/** Deep, open dune sand here? Only asked where chunks are loaded. */
	public static boolean deep(Level level, double x, double z) {
		if (level.dimension() != SpaceDimensions.MARS) {
			return false;
		}
		BlockPos p = new BlockPos((int) Math.floor(x), top(level, x, z) - 1, (int) Math.floor(z));
		return level.isLoaded(p) && sand(level.getBlockState(p)) && sand(level.getBlockState(p.below(3))) && level.getBiome(p).is(DUNES);
	}
}
