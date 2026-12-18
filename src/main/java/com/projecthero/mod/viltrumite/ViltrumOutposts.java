package com.projecthero.mod.viltrumite;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * v0.18.7: the Viltrumite Outposts, built in code. A <b>pod</b> (an octagon platform with four pillars, a crown and a spire over the
 * {@link ViltrumiteMod#CORE core}) or, for Kregg and Conquest, a <b>fortified</b> one (a wider platform, a broken wall and four
 * towers). Only the outposts' own three blocks are ever placed, and only into air or replaceable plants/snow with no fluid and no block
 * entity: they <b>never break or replace a player's block</b>. Every placed block is recorded; collapsing removes only recorded
 * positions that still hold one of those three blocks.
 *
 * <p>Sites are chosen on clear natural ground only (dirt, grass, sand, stone, snow, terracotta, gravel; no water; flat within 2), at
 * least 16 blocks from any block entity (a chest, a furnace: someone's base), in loaded chunks; nothing is ever loaded to look.
 */
public final class ViltrumOutposts {
	/** One planned block of an outpost. */
	public record Planned(BlockPos pos, Block block) {
	}

	private ViltrumOutposts() {
	}

	// ---------------------------------------------------------------- the plan

	/** The whole build, bottom up. {@code c} is the core (one above the platform). */
	public static List<Planned> plan(BlockPos c, boolean fortified) {
		List<Planned> out = new ArrayList<>();
		int r = fortified ? 5 : 3;
		int y0 = c.getY() - 1; // the platform
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				if (Math.abs(dx) + Math.abs(dz) > r + r / 2 + 1) {
					continue; // an octagon
				}
				boolean ring = Math.abs(dx) + Math.abs(dz) == r + r / 2 + 1 || Math.abs(dx) == r || Math.abs(dz) == r;
				out.add(new Planned(new BlockPos(c.getX() + dx, y0, c.getZ() + dz),
						ring && (dx + dz) % 2 == 0 ? ViltrumiteMod.HULL_LIT : ViltrumiteMod.HULL));
			}
		}
		out.add(new Planned(c, ViltrumiteMod.CORE));
		int pr = fortified ? 3 : 2;
		int[][] pillars = { { pr, 0 }, { -pr, 0 }, { 0, pr }, { 0, -pr } };
		for (int[] p : pillars) {
			for (int y = 0; y < 6; y++) {
				// v0.18.8: the lit band at mid height is a Shield Pylon (same slot in the plan, so old outposts still line up)
				out.add(new Planned(c.offset(p[0], y, p[1]), y == 3 ? ViltrumiteMod.PYLON : ViltrumiteMod.HULL));
			}
		}
		// the crown over the core, and the spire
		for (int dx = -pr; dx <= pr; dx++) {
			for (int dz = -pr; dz <= pr; dz++) {
				if (Math.abs(dx) == pr || Math.abs(dz) == pr) {
					out.add(new Planned(c.offset(dx, 6, dz), (dx == 0 || dz == 0) ? ViltrumiteMod.HULL_LIT : ViltrumiteMod.HULL));
				}
			}
		}
		for (int y = 6; y < 12; y++) {
			out.add(new Planned(c.offset(0, y, 0), y == 11 ? ViltrumiteMod.HULL_LIT : ViltrumiteMod.HULL));
		}
		if (fortified) {
			// a broken wall round the edge (gaps at the middle of each side) and a tower at each corner
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					boolean edge = Math.abs(dx) == r || Math.abs(dz) == r;
					boolean gap = Math.abs(dx) <= 1 || Math.abs(dz) <= 1;
					if (!edge || gap || Math.abs(dx) + Math.abs(dz) > r + r / 2 + 1) {
						continue;
					}
					for (int y = 0; y < 3; y++) {
						out.add(new Planned(c.offset(dx, y, dz), y == 2 ? ViltrumiteMod.HULL_LIT : ViltrumiteMod.HULL));
					}
				}
			}
			int t = 3;
			for (int[] s : new int[][] { { t, t }, { -t, t }, { t, -t }, { -t, -t } }) {
				for (int y = 0; y < 9; y++) {
					out.add(new Planned(c.offset(s[0], y, s[1]), y == 8 ? ViltrumiteMod.PYLON : ViltrumiteMod.HULL));
				}
			}
		}
		return out;
	}

	// ---------------------------------------------------------------- building

	/** May an outpost put a block at {@code p}: air or a replaceable plant/snow, no fluid, no block entity. Never anything else. */
	public static boolean free(ServerLevel level, BlockPos p) {
		BlockState s = level.getBlockState(p);
		if (level.getBlockEntity(p) != null || !s.getFluidState().isEmpty()) {
			return false;
		}
		return s.isAir() || s.canBeReplaced() && !s.is(BlockTags.FLOWERS);
	}

	/** Places up to {@code max} more of the plan; returns how many it placed. */
	public static int buildSome(ServerLevel level, ViltrumState.Outpost o, int max) {
		List<Planned> plan = plan(o.core, o.fortified);
		int placed = 0;
		while (o.built < plan.size() && placed < max) {
			Planned pl = plan.get(o.built++);
			if (!level.isLoaded(pl.pos())) {
				o.built--;
				break;
			}
			if (free(level, pl.pos())) {
				level.setBlock(pl.pos(), pl.block().defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
				o.placed.add(pl.pos().asLong());
				placed++;
				if (pl.block() == ViltrumiteMod.CORE || placed % 8 == 0) {
					level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pl.pos().getX() + 0.5, pl.pos().getY() + 0.5, pl.pos().getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.05);
				}
			}
		}
		return placed;
	}

	public static boolean built(ViltrumState.Outpost o) {
		return o.built >= plan(o.core, o.fortified).size();
	}

	/** Takes down up to {@code max} of its own blocks (newest first); true when nothing of it is left. */
	public static boolean collapseSome(ServerLevel level, ViltrumState.Outpost o, int max) {
		int n = 0;
		while (!o.placed.isEmpty() && n < max) {
			BlockPos p = BlockPos.of(o.placed.get(o.placed.size() - 1));
			if (!level.isLoaded(p)) {
				return false; // waits for its chunk
			}
			o.placed.remove(o.placed.size() - 1);
			if (ViltrumiteMod.ours(level.getBlockState(p).getBlock())) {
				level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
				if (n % 6 == 0) {
					level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.02);
				}
			}
			n++;
		}
		return o.placed.isEmpty();
	}

	// ---------------------------------------------------------------- sites

	/** A clear site 90..200 blocks from {@code near}, or null. Loaded chunks only. */
	public static BlockPos findSite(ServerLevel level, BlockPos near, boolean fortified, RandomSource random, List<ViltrumState.Outpost> others) {
		for (int i = 0; i < 16; i++) {
			double a = random.nextDouble() * Math.PI * 2, d = 90 + random.nextDouble() * 110;
			int x = near.getX() + (int) (Math.cos(a) * d), z = near.getZ() + (int) (Math.sin(a) * d);
			BlockPos site = siteAt(level, x, z, fortified, others);
			if (site != null) {
				return site;
			}
		}
		return null;
	}

	/** The core spot for an outpost centred on (x, z) if that ground is clear, else null. */
	public static BlockPos siteAt(ServerLevel level, int x, int z, boolean fortified, List<ViltrumState.Outpost> others) {
		int r = fortified ? 6 : 4;
		for (int[] c : new int[][] { { -r, -r }, { r, -r }, { -r, r }, { r, r } }) {
			if (!level.hasChunkAt(new BlockPos(x + c[0], 64, z + c[1]))) {
				return null;
			}
		}
		for (ViltrumState.Outpost o : others) {
			if (o.core.distSqr(new BlockPos(x, o.core.getY(), z)) < 48 * 48) {
				return null;
			}
		}
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		if (y <= level.getMinBuildHeight() + 2 || y > level.getMaxBuildHeight() - 20) {
			return null;
		}
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz);
				if (Math.abs(h - y) > 2) {
					return null;
				}
				BlockState ground = level.getBlockState(new BlockPos(x + dx, h - 1, z + dz));
				if (!natural(ground)) {
					return null;
				}
			}
		}
		if (blockEntityNear(level, new BlockPos(x, y, z), 16)) {
			return null;
		}
		return new BlockPos(x, y + 1, z); // the platform sits on the ground's first air, the core above it
	}

	/** Natural ground an outpost may stand on. */
	public static boolean natural(BlockState s) {
		return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SNOW) || s.is(BlockTags.TERRACOTTA)
				|| s.is(Blocks.GRAVEL) || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.SANDSTONE) || s.is(Blocks.RED_SANDSTONE);
	}

	/** Any block entity (a chest, a furnace, a sign) within {@code r} blocks: someone lives here. Loaded chunks only. */
	public static boolean blockEntityNear(ServerLevel level, BlockPos at, int r) {
		ChunkPos c0 = new ChunkPos(at.offset(-r, 0, -r)), c1 = new ChunkPos(at.offset(r, 0, r));
		for (int cx = c0.x; cx <= c1.x; cx++) {
			for (int cz = c0.z; cz <= c1.z; cz++) {
				if (!level.hasChunk(cx, cz)) {
					continue;
				}
				LevelChunk chunk = level.getChunk(cx, cz);
				for (BlockPos p : chunk.getBlockEntities().keySet()) {
					if (Math.abs(p.getX() - at.getX()) <= r && Math.abs(p.getZ() - at.getZ()) <= r) {
						return true;
					}
				}
			}
		}
		return false;
	}

	// ---------------------------------------------------------------- territory

	/** Territory radius at the start, its growth a day, and its cap. */
	public static final int BASE_RADIUS = 16, BOSS_RADIUS = 24, GROW_PER_DAY = 6, MAX_RADIUS = 96;

	/** v0.18.8: blocks of radius pushed back by a Viltrumite killed inside the territory, and by a Shield Pylon broken. */
	public static final int KILL_PUSHBACK = 4, PYLON_PUSHBACK = 8;

	/**
	 * An outpost's territory radius on invasion day {@code day}: grows by {@link #GROW_PER_DAY} every whole day since it landed, less
	 * what the players have pushed it back by (v0.18.8), never below the starting radius.
	 */
	public static int radius(ViltrumState.Outpost o, double day) {
		int days = (int) Math.max(0, Math.floor(day - o.landedDay));
		int base = o.hasBoss() ? BOSS_RADIUS : BASE_RADIUS;
		return Math.max(base, Math.min(MAX_RADIUS, base + GROW_PER_DAY * days) - o.pushback);
	}

	// ---------------------------------------------------------------- v0.18.8: Shield Pylons

	/** How many Shield Pylons the plan has (4, fortified 8). */
	public static int pylonsPlanned(ViltrumState.Outpost o) {
		int n = 0;
		for (Planned p : plan(o.core, o.fortified)) {
			if (p.block() == ViltrumiteMod.PYLON) {
				n++;
			}
		}
		return n;
	}

	/** The pylons still standing (only ones it placed; a chunk not loaded counts as standing). */
	public static int pylonsLeft(ServerLevel level, ViltrumState.Outpost o) {
		int n = 0;
		for (Planned p : plan(o.core, o.fortified)) {
			if (p.block() != ViltrumiteMod.PYLON || !o.placed.contains(p.pos().asLong())) {
				continue;
			}
			if (!level.isLoaded(p.pos()) || level.getBlockState(p.pos()).is(ViltrumiteMod.PYLON)) {
				n++;
			}
		}
		return n;
	}

	/** The outpost that placed the block at {@code pos}, or null. */
	public static ViltrumState.Outpost owner(ViltrumState st, BlockPos pos) {
		long l = pos.asLong();
		for (ViltrumState.Outpost o : st.outposts) {
			if (!o.collapsing && o.placed.contains(l)) {
				return o;
			}
		}
		return null;
	}

	/** The live outpost whose territory {@code x, z} is in on day {@code day}, or null. */
	public static ViltrumState.Outpost territoryAt(ViltrumState st, double x, double z) {
		for (ViltrumState.Outpost o : st.outposts) {
			if (o.collapsing) {
				continue;
			}
			int r = radius(o, st.day);
			double dx = x - o.core.getX() - 0.5, dz = z - o.core.getZ() - 0.5;
			if (dx * dx + dz * dz <= (double) r * r) {
				return o;
			}
		}
		return null;
	}
}
