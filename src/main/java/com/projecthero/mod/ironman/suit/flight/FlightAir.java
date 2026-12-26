package com.projecthero.mod.ironman.suit.flight;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.11 suit flight: what a flying part asks the real, current blocks every tick -- is this box free, is the straight way there free,
 * how far can I move. Server thread only. Never loads a chunk: an unloaded one counts as not free.
 */
final class FlightAir {
	/** Half the width and height of what flies. */
	final double HW, HH;
	private static final double EPS = 1.0e-5;
	/** Lava counts as something solid. */
	boolean hot;

	private final ServerLevel level;
	private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
	private int lastX = Integer.MIN_VALUE, lastZ;
	private LevelChunk last;
	private long lastTick = -1;

	FlightAir(ServerLevel level, FlightSize size) {
		this.HW = size.hw();
		this.HH = size.hh();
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

	/** Any lava touching the body here. */
	boolean inLava(Vec3 p) {
		for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(p.x - HW, p.y - HH, p.z - HW), BlockPos.containing(p.x + HW, p.y + HH, p.z + HW))) {
			LevelChunk c = chunk(q.getX() >> 4, q.getZ() >> 4);
			if (c != null && WorldSnapshot.kindOf(c.getBlockState(q)) == WorldSnapshot.K_LAVA) {
				return true;
			}
		}
		return false;
	}

	/** Higher than anything can be built: nothing to run into there, whatever the land below. */
	boolean over(double y) {
		return y - HH - 1 > level.getMaxBuildHeight();
	}

	boolean loaded(double x, double z) {
		return chunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4) != null;
	}

	AABB box(Vec3 p) {
		return new AABB(p.x - HW, p.y - HH, p.z - HW, p.x + HW, p.y + HH, p.z + HW);
	}

	boolean free(Vec3 p) {
		return free(p.x, p.y, p.z);
	}

	/** Nothing solid touches the body at this place (and its chunks are loaded, or it is over the top of the world). */
	boolean free(double px, double py, double pz) {
		double ax = px - HW + EPS, bx = px + HW - EPS, ay = py - HH + EPS, by = py + HH - EPS, az = pz - HW + EPS, bz = pz + HW - EPS;
		int x0 = Mth.floor(ax), x1 = Mth.floor(bx), y0 = Mth.floor(ay), y1 = Mth.floor(by), z0 = Mth.floor(az), z1 = Mth.floor(bz);
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				LevelChunk c = chunk(x >> 4, z >> 4);
				if (c == null) {
					if (over(py)) {
						continue;
					}
					return false;
				}
				for (int y = y0 - 1; y <= y1; y++) { // one lower: fences and walls stick up out of their block
					BlockState s = c.getBlockState(at.set(x, y, z));
					byte k = WorldSnapshot.kindOf(s);
					if (WorldSnapshot.thin(k) && !(hot && k == WorldSnapshot.K_LAVA)) {
						continue;
					}
					if (k == WorldSnapshot.K_FULL || k == WorldSnapshot.K_LAVA) {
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

	/** Is there surely something in the way from {@code a} to {@code b} (looking at most 48 blocks on)? Land that isn't loaded isn't known, so no. */
	boolean blocked(Vec3 a, Vec3 b) {
		Vec3 d = b.subtract(a);
		double len = d.length();
		int n = Math.max(1, Mth.ceil(len / 0.5)), end = Math.min(n, 96);
		for (int i = 1; i <= end; i++) {
			double f = (double) i / n, x = a.x + d.x * f, y = a.y + d.y * f, z = a.z + d.z * f;
			if (y - HH - 2 > top(Mth.floor(x), Mth.floor(z)) || over(y)) {
				if (free(x, y, z)) {
					continue;
				}
			}
			if (loaded(x - HW, z - HW) && loaded(x + HW, z + HW) && loaded(x - HW, z + HW) && loaded(x + HW, z - HW) && !free(x, y, z)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * How much of {@code d} the body can really move, axis by axis against the blocks' true shapes. (Not {@code Entity.collideBoundingBox}:
	 * that asks the level for its chunks, and one that is still being generated would hold up the whole server until it is done.)
	 */
	Vec3 move(Vec3 p, Vec3 d) {
		AABB box = box(p), way = box.expandTowards(d);
		List<VoxelShape> shapes = new ArrayList<>();
		int x0 = Mth.floor(way.minX - EPS), x1 = Mth.floor(way.maxX + EPS), y0 = Mth.floor(way.minY - EPS) - 1, y1 = Mth.floor(way.maxY + EPS),
				z0 = Mth.floor(way.minZ - EPS), z1 = Mth.floor(way.maxZ + EPS);
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				LevelChunk c = chunk(x >> 4, z >> 4);
				if (c == null) {
					shapes.add(Shapes.create(x, way.minY - 1, z, x + 1, way.maxY + 1, z + 1)); // not there yet: a wall
					continue;
				}
				for (int y = y0; y <= y1; y++) {
					BlockState s = c.getBlockState(at.set(x, y, z));
					if (WorldSnapshot.thin(WorldSnapshot.kindOf(s))) {
						continue;
					}
					VoxelShape shape = s.getCollisionShape(level, at);
					if (!shape.isEmpty()) {
						shapes.add(shape.move(x, y, z));
					}
				}
			}
		}
		if (shapes.isEmpty()) {
			return d;
		}
		double y = d.y == 0 ? 0 : Shapes.collide(Direction.Axis.Y, box, shapes, d.y);
		box = box.move(0, y, 0);
		boolean zFirst = Math.abs(d.x) < Math.abs(d.z);
		double x = 0, z = 0;
		if (zFirst && d.z != 0) {
			z = Shapes.collide(Direction.Axis.Z, box, shapes, d.z);
			box = box.move(0, 0, z);
		}
		if (d.x != 0) {
			x = Shapes.collide(Direction.Axis.X, box, shapes, d.x);
			box = box.move(x, 0, 0);
		}
		if (!zFirst && d.z != 0) {
			z = Shapes.collide(Direction.Axis.Z, box, shapes, d.z);
		}
		return new Vec3(x, y, z);
	}

	/** This chunk and the ones round it: a block may be broken here without the server having to fetch land for its neighbours. */
	boolean settled(int x, int z) {
		return loaded(x - 2, z - 2) && loaded(x + 2, z - 2) && loaded(x - 2, z + 2) && loaded(x + 2, z + 2);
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

	/** Is there something in this cell a part may break, or a shut door it may open ({@link SoftBlocks})? */
	boolean brittle(int x, int y, int z) {
		LevelChunk c = chunk(x >> 4, z >> 4);
		if (c == null) {
			return false;
		}
		return WorldSnapshot.special(c.getBlockState(at.set(x, y, z))) != 0;
	}

	boolean inWater(Vec3 p) {
		LevelChunk c = chunk(Mth.floor(p.x) >> 4, Mth.floor(p.z) >> 4);
		return c != null && WorldSnapshot.kindOf(c.getBlockState(at.set(p.x, p.y, p.z))) == WorldSnapshot.K_WATER;
	}
}
