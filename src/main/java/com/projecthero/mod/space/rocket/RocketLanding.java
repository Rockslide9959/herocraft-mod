package com.projecthero.mod.space.rocket;

import java.util.UUID;

import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.worldgen.MoonRegions;
import com.projecthero.mod.space.worldgen.PlanetChunkGenerator;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** v0.18.2: where a rocket sets down: its own pad, or the nearest level, open, solid ground that isn't somebody's village, base or pit. */
public final class RocketLanding {
	private static final int HALF = 2;
	/** v0.18.2: how far inside a world border a landing spot must be (the rocket's 5 x 5 and a step out). */
	private static final int BORDER_MARGIN = 6;

	private RocketLanding() {
	}

	/** Nothing above the 5 x 5 the rocket stands on (or comes down through). */
	public static boolean openSky(Level level, BlockPos base) {
		for (int x = -HALF; x <= HALF; x++) {
			for (int z = -HALF; z <= HALF; z++) {
				if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, base.getX() + x, base.getZ() + z) > base.getY() + 1) {
					return false;
				}
			}
		}
		return true;
	}

	/** Level, solid, dry ground under an open sky. {@code step}: how uneven it may be. */
	public static boolean good(ServerLevel level, BlockPos base, int step, boolean natural) {
		for (int x = -HALF; x <= HALF; x++) {
			for (int z = -HALF; z <= HALF; z++) {
				int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, base.getX() + x, base.getZ() + z);
				if (top > base.getY() || top < base.getY() - step) {
					return false;
				}
				BlockPos under = new BlockPos(base.getX() + x, top - 1, base.getZ() + z);
				BlockState s = level.getBlockState(under);
				if (!s.getFluidState().isEmpty() || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || !s.isFaceSturdy(level, under, Direction.UP)
						|| !level.getFluidState(under.above()).isEmpty() || s.hasBlockEntity()) {
					return false;
				}
				if (natural && !(s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SNOW) || s.is(BlockTags.TERRACOTTA))) {
					return false;
				}
			}
		}
		return true;
	}

	/** Any structure within about {@code reach} blocks (villages, bases, ruins, the crashed ship, the Maw). */
	public static boolean structureNear(ServerLevel level, BlockPos at, int reach) {
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				if (!level.structureManager().getAllStructuresAt(at.offset(x * reach, 0, z * reach)).isEmpty()) {
					return true;
				}
			}
		}
		return false;
	}

	/** The landing spot for {@code r} on {@code to}, or null. */
	public static BlockPos find(ServerLevel level, RocketMath.Place to, RocketData.Record r, RocketData data) {
		return to == RocketMath.Place.EARTH ? earth(level, r, data) : planet(level, r.last[to.ordinal()], r.id, data);
	}

	/** v0.18.2 (user): a spot (or a place to start looking) inside this world's border. */
	private static boolean inBorder(ServerLevel level, BlockPos b) {
		return com.projecthero.mod.server.HeroBorders.inside(level, b, BORDER_MARGIN);
	}

	private static BlockPos earth(ServerLevel level, RocketData.Record r, RocketData data) {
		BlockPos home = r.home != null && inBorder(level, r.home) ? r.home : null;
		if (home != null) {
			level.getChunk(home);
			top(level, home, HALF);
			if (LaunchPadBlock.complete(level, home) && openSky(level, home) && !data.taken(Level.OVERWORLD, home, r.id)) {
				return home;
			}
		}
		BlockPos from = com.projecthero.mod.server.HeroBorders.clampInside(level, home != null ? home : level.getSharedSpawnPos(), BORDER_MARGIN + 64);
		for (int pass = 0; pass < 2; pass++) {
			for (int d = 8; d <= 64; d += 4) {
				BlockPos b = circle(level, from, d, pass, pass == 0, r.id, data);
				if (b != null) {
					return b;
				}
			}
		}
		// an ocean or a jungle: straight down on top of whatever is highest there
		return top(level, com.projecthero.mod.server.HeroBorders.clampInside(level, from.offset(9, 0, 0), BORDER_MARGIN), HALF);
	}

	private static BlockPos circle(ServerLevel level, BlockPos from, int d, int step, boolean natural, UUID id, RocketData data) {
		int n = Math.max(8, d);
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n;
			BlockPos b = top(level, from.offset((int) Math.round(Math.cos(a) * d), 0, (int) Math.round(Math.sin(a) * d)), HALF);
			if (inBorder(level, b) && good(level, b, step, natural) && !data.taken(level.dimension(), b, id)) {
				return b;
			}
		}
		return null;
	}

	/** The highest ground of a square, its chunks loaded. */
	private static BlockPos top(ServerLevel level, BlockPos at, int half) {
		int y = level.getMinBuildHeight();
		for (int x = -half; x <= half; x++) {
			for (int z = -half; z <= half; z++) {
				level.getChunk(SectionPos.blockToSectionCoord(at.getX() + x), SectionPos.blockToSectionCoord(at.getZ() + z));
				y = Math.max(y, level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX() + x, at.getZ() + z));
			}
		}
		return new BlockPos(at.getX(), y, at.getZ());
	}

	/** Near where it last stood there, else near the middle. The terrain is asked first (no chunks), then the real blocks. */
	private static BlockPos planet(ServerLevel level, BlockPos last, UUID id, RocketData data) {
		if (last != null && !inBorder(level, last)) {
			last = com.projecthero.mod.server.HeroBorders.clampInside(level, last, BORDER_MARGIN + 32); // v0.18.2: the border moved in
		}
		if (last != null) {
			BlockPos b = top(level, last, HALF);
			if ((good(level, b, 1, false) || LaunchPadBlock.complete(level, last) && openSky(level, last)) && !data.taken(level.dimension(), b, id)) {
				return LaunchPadBlock.complete(level, last) ? last : b;
			}
		}
		BlockPos from = com.projecthero.mod.server.HeroBorders.clampInside(level, last != null ? last : new BlockPos(40, 0, 40), BORDER_MARGIN + 32);
		var random = level.getChunkSource().randomState();
		PlanetTerrain t = level.getChunkSource().getGenerator() instanceof PlanetChunkGenerator g ? g.terrain(random) : null;
		long seed = t != null && level.dimension() == SpaceDimensions.MOON ? MoonRegions.terrainSeed(random, PlanetTerrain.Planet.byId("moon")) : 0;
		for (int step = 0; step < 2; step++) {
			int tried = 0;
			for (int d = 0; d <= 480 && tried < 40; d += 6) {
				int n = Math.max(1, d / 2);
				for (int i = 0; i < n && tried < 40; i++) {
					double a = i * Math.PI * 2 / n;
					int x = from.getX() + (int) Math.round(Math.cos(a) * d), z = from.getZ() + (int) Math.round(Math.sin(a) * d);
					if (t != null && !flat(t, x, z, step) || seed != 0 && MoonRegions.mawDistance(seed, x, z) < MoonRegions.MAW_CLEAR + 20) {
						continue;
					}
					tried++;
					BlockPos b = top(level, new BlockPos(x, 0, z), HALF);
					if (inBorder(level, b) && good(level, b, step, false) && !data.taken(level.dimension(), b, id) && !structureNear(level, b, 32)) {
						return b;
					}
				}
			}
		}
		return null;
	}

	private static boolean flat(PlanetTerrain t, int x, int z, int step) {
		int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
		for (int i = -4; i <= 4; i += 2) {
			for (int k = -4; k <= 4; k += 2) {
				PlanetTerrain.Column c = t.column(x + i, z + k);
				if (c.maw != null || c.vent || c.spike > 0 || c.spire > 0 || c.glass > 0 || c.canyon > 0.5 || c.crevasse > 0.5 || c.shadow > 0.1 || c.field > 0.3) {
					return false;
				}
				if (Math.abs(i) <= 2 && Math.abs(k) <= 2) {
					lo = Math.min(lo, c.top());
					hi = Math.max(hi, c.top());
				}
			}
		}
		return hi - lo <= step;
	}
}
