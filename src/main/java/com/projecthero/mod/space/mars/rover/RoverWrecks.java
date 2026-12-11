package com.projecthero.mod.space.mars.rover;

import com.projecthero.mod.space.SpaceDimensions;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the rover wrecks on Mars: one in every {@link #CELL}-block cell, at a spot that only depends on the world seed. The wreck itself
 * appears the first time somebody comes near, once ever per cell, so chunks from before the update have them too. Nothing to place in the
 * generator; {@link #site} says where they are, for anyone who wants to put scrap around one.
 * <p>
 * v0.18.5 (replayable for every team): a cell's wreck remembers its site. When it has been repaired and driven more than {@link #LEAVE} blocks
 * away (or taken off Mars, or destroyed), the site re-arms: one Minecraft day ({@link #REARM_TICKS}) later a new wreck lies there, placed while
 * its chunks are up but nobody is within {@link #REARM_QUIET} blocks of the spot. Rovers people already have are never touched. Sites used before
 * 0.18.5 are matched once to the unrepaired wreck still near them; a site whose wreck is gone starts its day then.
 */
public final class RoverWrecks {
	public static final int CELL = 640;
	private static final int NEAR = 110;
	/** v0.18.5 */
	public static final int REARM_TICKS = 24_000, LEAVE = 64, REARM_QUIET = 64;

	private RoverWrecks() {
	}

	/** Pure: where cell ({@code i}, {@code k})'s wreck lies (its first choice; a steep spot moves it up to 48 blocks). Y is 0. */
	public static BlockPos site(long seed, int i, int k) {
		RandomSource r = RandomSource.create(seed ^ i * 341873128712L ^ k * 132897987541L ^ 0x524F564552L);
		r.nextInt();
		return new BlockPos(i * CELL + 60 + r.nextInt(CELL - 120), 0, k * CELL + 60 + r.nextInt(CELL - 120));
	}

	static void tick(MinecraftServer server) {
		ServerLevel mars = server.getLevel(SpaceDimensions.MARS);
		if (mars == null) {
			return;
		}
		RoverData data = RoverData.get(server);
		long now = mars.getGameTime();
		if (!data.sitesLinked) {
			linkOldSites(mars, data, now);
		}
		for (RoverData.Record r : java.util.List.copyOf(data.all())) {
			if (r.site != null && (r.dim != SpaceDimensions.MARS || r.running() && Math.hypot(r.pos.x - r.sitePos.getX(), r.pos.z - r.sitePos.getZ()) > LEAVE)) {
				data.release(r, now);
			}
		}
		for (ServerPlayer p : mars.players()) {
			int ci = Math.floorDiv(p.getBlockX(), CELL), ck = Math.floorDiv(p.getBlockZ(), CELL);
			for (int i = ci - 1; i <= ci + 1; i++) {
				for (int k = ck - 1; k <= ck + 1; k++) {
					long key = ChunkPos.asLong(i, k);
					if (!data.claimed(key)) {
						BlockPos at = site(mars.getSeed(), i, k);
						if (Math.hypot(at.getX() - p.getX(), at.getZ() - p.getZ()) < NEAR && mars.isPositionEntityTicking(at)) {
							place(mars, data, key, at, false);
						}
					} else if (data.rearmReady(key, now)) {
						BlockPos at = site(mars.getSeed(), i, k);
						if (mars.isPositionEntityTicking(at)) {
							place(mars, data, key, at, true);
						}
					}
				}
			}
		}
	}

	private static void place(ServerLevel mars, RoverData data, long key, BlockPos site, boolean quietly) {
		RandomSource r = RandomSource.create(key);
		for (int n = 0; n < 60; n++) {
			int x = site.getX() + (n == 0 ? 0 : r.nextInt(97) - 48), z = site.getZ() + (n == 0 ? 0 : r.nextInt(97) - 48);
			if (!mars.isPositionEntityTicking(new BlockPos(x, 0, z))) {
				continue;
			}
			BlockPos top = flat(mars, x, z);
			if (top != null && (!quietly || !playerWithin(mars, top, REARM_QUIET))) {
				data.claim(key);
				MarsRoverEntity wreck = Rovers.wreck(mars, Vec3.atBottomCenterOf(top), r.nextFloat() * 360);
				RoverData.Record rec = wreck == null ? null : data.get(wreck.getUUID());
				if (rec != null) {
					rec.site = key;
					rec.sitePos = top;
					data.setDirty();
				}
				return;
			}
		}
		// nowhere flat among the chunks that are up: try again in a second, from wherever the player is then
	}

	static boolean playerWithin(ServerLevel level, BlockPos at, double r) {
		for (ServerPlayer p : level.players()) {
			if (!p.isSpectator() && Math.hypot(p.getX() - at.getX(), p.getZ() - at.getZ()) < r) {
				return true;
			}
		}
		return false;
	}

	/** v0.18.5, once per world: sites used before the update get their unrepaired wreck back as theirs, or start their day now. */
	private static void linkOldSites(ServerLevel mars, RoverData data, long now) {
		data.sitesLinked = true;
		data.setDirty();
		java.util.Set<Long> linked = new java.util.HashSet<>();
		for (RoverData.Record r : data.all()) {
			if (r.site != null) {
				linked.add(r.site);
			}
		}
		for (long key : java.util.List.copyOf(data.sites())) {
			if (linked.contains(key)) {
				continue;
			}
			BlockPos at = site(mars.getSeed(), ChunkPos.getX(key), ChunkPos.getZ(key));
			RoverData.Record found = null;
			for (RoverData.Record r : data.all()) {
				if (r.site == null && !r.running() && r.dim == SpaceDimensions.MARS && Math.hypot(r.pos.x - at.getX(), r.pos.z - at.getZ()) < 64) {
					found = r;
					break;
				}
			}
			if (found != null) {
				found.site = key;
				found.sitePos = BlockPos.containing(found.pos);
				linked.add(key);
			} else {
				data.waitFor(key, now + REARM_TICKS);
			}
		}
	}

	/** Dry ground no steeper than a block across the rover's width. Null if it isn't. */
	private static BlockPos flat(ServerLevel mars, int x, int z) {
		int y = mars.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), top = y;
		for (int i = -2; i <= 2; i += 2) {
			for (int k = -2; k <= 2; k += 2) {
				int h = mars.getHeight(Heightmap.Types.MOTION_BLOCKING, x + i, z + k);
				BlockPos under = new BlockPos(x + i, h - 1, z + k);
				if (Math.abs(h - y) > 1 || !mars.getBlockState(under).isSolidRender(mars, under)) {
					return null;
				}
				top = Math.max(top, h);
			}
		}
		return new BlockPos(x, top, z);
	}
}
