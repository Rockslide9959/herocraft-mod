package com.projecthero.mod.ironman.suit.flight;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.11 suit flight: what a flying part asks the real, current blocks every tick -- is this box free, is the straight way there free,
 * how far can I move. Server thread only. Never loads a chunk: an unloaded one counts as not free.
 */
final class FlightAir {
	static final double HW = WorldSnapshot.HALF_W, HH = WorldSnapshot.HALF_H;
	private static final double EPS = 1.0e-5;

	private final ServerLevel level;
	private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
	private int lastX = Integer.MIN_VALUE, lastZ;
	private LevelChunk last;
	private long lastTick = -1;

	FlightAir(ServerLevel level) {
		this.level = level;
	}

	private LevelChunk chunk(int cx, int cz) {
		long now = level.getGameTime();
		if (cx != lastX || cz != lastZ || now != lastTick) {
			lastX = cx;
			lastZ = cz;
			lastTick = now;
			last = level.getChunkSource().getChunkNow(cx, cz);
		}
		return last;
	}

	/** Drop the chunk kept for this tick (so nothing holds on to it). */
	void rest() {
		last = null;
		lastX = Integer.MIN_VALUE;
	}

	boolean loaded(double x, double z) {
		return chunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4) != null;
	}

	static AABB box(Vec3 p) {
		return new AABB(p.x - HW, p.y - HH, p.z - HW, p.x + HW, p.y + HH, p.z + HW);
	}

	boolean free(Vec3 p) {
		return free(p.x, p.y, p.z);
	}

	/** Nothing solid touches the body at this place (and its chunks are loaded). */
	boolean free(double px, double py, double pz) {
		double ax = px - HW + EPS, bx = px + HW - EPS, ay = py - HH + EPS, by = py + HH - EPS, az = pz - HW + EPS, bz = pz + HW - EPS;
		int x0 = Mth.floor(ax), x1 = Mth.floor(bx), y0 = Mth.floor(ay), y1 = Mth.floor(by), z0 = Mth.floor(az), z1 = Mth.floor(bz);
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				LevelChunk c = chunk(x >> 4, z >> 4);
				if (c == null) {
					return false;
				}
				for (int y = y0 - 1; y <= y1; y++) { // one lower: fences and walls stick up out of their block
					BlockState s = c.getBlockState(at.set(x, y, z));
					byte k = WorldSnapshot.kindOf(s);
					if (WorldSnapshot.thin(k)) {
						continue;
					}
					if (k == WorldSnapshot.K_FULL) {
						if (y >= y0) {
							return false;
						}
						continue;
					}
					VoxelShape shape = s.getCollisionShape(level, at);
					if (shape.isEmpty()) {
						continue;
					}
					for (AABB b : shape.toAabbs()) {
						if (b.maxX + x > ax && b.minX + x < bx && b.maxY + y > ay && b.minY + y < by && b.maxZ + z > az && b.minZ + z < bz) {
							return false;
						}
					}
				}
			}
		}
		return true;
	}

	/** Can the body go straight from {@code a} to {@code b}? */
	boolean sweep(Vec3 a, Vec3 b) {
		double dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z, len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		int n = Math.max(1, Mth.ceil(len / 0.24));
		for (int i = n; i >= 1; i--) { // the far end first: that is where it fails
			double f = (double) i / n;
			if (!free(a.x + dx * f, a.y + dy * f, a.z + dz * f)) {
				return false;
			}
		}
		return true;
	}

	/** How much of {@code d} the body can really move, axis by axis against the blocks' true shapes. */
	Vec3 move(Vec3 p, Vec3 d) {
		return Entity.collideBoundingBox(null, d, box(p), level, List.of());
	}

	/** First free height over the ground / water / leaves at a column, or MIN_VALUE when its chunk isn't loaded. */
	int top(int x, int z) {
		LevelChunk c = chunk(x >> 4, z >> 4);
		return c == null ? Integer.MIN_VALUE : c.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) + 1;
	}

	boolean underSky(Vec3 p) {
		int t = top(Mth.floor(p.x), Mth.floor(p.z));
		return t != Integer.MIN_VALUE && p.y >= t;
	}

	/** The block a part may smash at this cell: leaves or glass. */
	boolean brittle(int x, int y, int z) {
		LevelChunk c = chunk(x >> 4, z >> 4);
		if (c == null) {
			return false;
		}
		byte k = WorldSnapshot.kindOf(c.getBlockState(at.set(x, y, z)));
		return k == WorldSnapshot.K_LEAF || k == WorldSnapshot.K_GLASS;
	}

	boolean inWater(Vec3 p) {
		LevelChunk c = chunk(Mth.floor(p.x) >> 4, Mth.floor(p.z) >> 4);
		return c != null && WorldSnapshot.kindOf(c.getBlockState(at.set(p.x, p.y, p.z))) == WorldSnapshot.K_WATER;
	}
}
