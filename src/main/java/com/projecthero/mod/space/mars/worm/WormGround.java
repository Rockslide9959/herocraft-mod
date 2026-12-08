package com.projecthero.mod.space.mars.worm;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.mars.surface.MarsSurface;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** v0.18.2: where the Sandworm can swim: the deep sand of the Crimson Dunes, and nowhere else (not under cities, ruins or bases). */
public final class WormGround {
	private WormGround() {
	}

	/** The top of the ground in this column (feet height). */
	public static int top(Level level, double x, double z) {
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
	}

	/** The lowest ground within 4 blocks: what hides something thick on the side of a dune. */
	public static int low(Level level, double x, double z) {
		int y = top(level, x, z);
		for (int i = 0; i < 8; i++) {
			y = Math.min(y, top(level, x + Math.cos(i * Math.PI / 4) * 4, z + Math.sin(i * Math.PI / 4) * 4));
		}
		return y;
	}

	public static boolean sand(BlockState s) {
		return s.is(SpaceBlocks.CRIMSON_SAND) || s.is(SpaceBlocks.MARTIAN_SAND);
	}

	/** Deep, open dune sand here? Only asked where chunks are loaded. Sand on top too, so not under anything built, nor on ground from before the dunes. */
	public static boolean deep(Level level, double x, double z) {
		if (level.dimension() != SpaceDimensions.MARS || !(level instanceof ServerLevel server)) {
			return false;
		}
		BlockPos p = new BlockPos((int) Math.floor(x), top(level, x, z) - 1, (int) Math.floor(z));
		return level.isLoaded(p) && sand(level.getBlockState(p)) && sand(level.getBlockState(p.below(3))) && MarsSurface.deepDunes(server, p.getX(), p.getZ());
	}
}
