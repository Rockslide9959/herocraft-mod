package com.projecthero.mod.incursion.other;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: where somebody on webs can go: a real block for the thread, a curve between two places with nothing in the way, and places to land on
 * or cling to. A curve runs from {@code a} to {@code b}, pulled towards {@code bow} (a quadratic Bezier). Remembers nothing.
 */
final class WebPaths {
	/** A place to stand on, or to cling to: then {@code wall} is the point on the wall behind him. */
	record Spot(Vec3 at, Vec3 wall) {
	}

	private static final double THREAD = 34;

	private WebPaths() {
	}

	static Vec3 on(Vec3 a, Vec3 bow, Vec3 b, double u) {
		double v = 1 - u;
		return a.scale(v * v).add(bow.scale(2 * u * v)).add(b.scale(u * u));
	}

	/** Slow at both ends and fast in the middle, as a pendulum. */
	static double pendulum(double u) {
		return u - Math.sin(u * Math.PI * 2) * 0.07;
	}

	private static BlockHitResult clip(ServerLevel level, Entity e, Vec3 a, Vec3 b) {
		return level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
	}

	static boolean sees(ServerLevel level, Entity e, Vec3 a, Vec3 b) {
		return clip(level, e, a, b).getType() == HitResult.Type.MISS;
	}

	static boolean fits(ServerLevel level, Entity e, Vec3 at) {
		return level.isLoaded(BlockPos.containing(at)) && level.noCollision(e, e.getDimensions(Pose.STANDING).makeBoundingBox(at).deflate(0.02));
	}

	/** Feet and head get along the curve. */
	static boolean clear(ServerLevel level, Entity e, Vec3 a, Vec3 bow, Vec3 b) {
		Vec3 last = a;
		int n = 7;
		for (int i = 1; i <= n; i++) {
			Vec3 p = on(a, bow, b, i / (double) n);
			if (!level.isLoaded(BlockPos.containing(p)) || !sees(level, e, last.add(0, 0.3, 0), p.add(0, 0.3, 0)) || !sees(level, e, last.add(0, 1.7, 0), p.add(0, 1.7, 0))) {
				return false;
			}
			last = p;
		}
		return true;
	}

	/** Which way to bend the curve so nothing is in the way: down and to a side if he comes from high up, else up and over, ever higher. Null: there is no way. */
	static Vec3 bow(ServerLevel level, Entity e, Vec3 a, Vec3 b, RandomSource r) {
		double d = a.distanceTo(b);
		Vec3 mid = a.lerp(b, 0.5), way = b.subtract(a).multiply(1, 0, 1);
		Vec3 side = (way.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : way.normalize()).yRot((float) Math.PI / 2).scale(d * (0.3 + r.nextDouble() * 0.25) * (r.nextBoolean() ? 1 : -1));
		double dip = Math.min(9, d * 0.45), over = Math.min(13, d * 0.55 + 4);
		Vec3[] tries = { mid.add(side).add(0, -dip, 0), mid.subtract(side).add(0, -dip, 0), mid.add(side).add(0, over, 0), mid.subtract(side).add(0, over, 0), mid.add(0, over, 0), mid.add(side).add(0, d * 0.2, 0), mid.subtract(side).add(0, d * 0.2, 0), mid.add(0, d * 0.4 + 9, 0), mid.add(0, d * 0.5 + 20, 0) };
		for (Vec3 t : tries) {
			if (clear(level, e, a, t, b)) {
				return t;
			}
		}
		return null;
	}

	/** A block over the way from {@code a} to {@code b} that carries a thread; null: only sky. */
	static Vec3 hook(ServerLevel level, Entity e, Vec3 a, Vec3 b) {
		Vec3 eye = a.add(0, 1.5, 0), way = b.subtract(a).multiply(1, 0, 1), best = null;
		way = way.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : way.normalize();
		double low = Math.max(a.y, b.y) + 2.5, most = -1e9;
		if (level.dimension() == OtherEarth.DIMENSION) { // the sign on his roof: it isn't made of blocks
			Vec3 sign = OtherPlan.of(OtherPlan.numberAt(a.x)).sign();
			if (sign.y > low && sign.distanceTo(eye) < THREAD && sign.subtract(a).multiply(1, 0, 1).dot(way) > -4) {
				best = sign;
				most = 0;
			}
		}
		for (int i = 0; i < 15; i++) {
			float turn = (i % 5 - 2) * 0.5f;
			double up = 0.5 + i / 5 * 0.55;
			Vec3 dir = way.yRot(turn).add(0, up, 0).normalize();
			BlockHitResult hit = clip(level, e, eye, eye.add(dir.scale(THREAD)));
			if (hit.getType() == HitResult.Type.MISS || hit.getLocation().y < low) {
				continue;
			}
			double score = -Math.abs(hit.getLocation().distanceTo(eye) - 15) - Math.abs(turn) * 6;
			if (score > most) {
				most = score;
				best = hit.getLocation();
			}
		}
		return best;
	}

	/**
	 * A place {@code min} to {@code max} blocks from {@code about}, on something solid or against a wall, from which {@code about} can be seen and to
	 * which a curve leads. {@code high}: they are in the air, and the higher the better. Null: nothing found.
	 */
	static Spot spot(ServerLevel level, Entity e, Vec3 about, double min, double max, boolean high, RandomSource r) {
		Spot best = null;
		double most = -1e9;
		for (int i = 0; i < 14; i++) {
			double a = r.nextDouble() * Math.PI * 2, d = min + r.nextDouble() * (max - min);
			Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
			Spot s = i % 2 == 0 ? wall(level, e, about.add(0, high ? -2 - r.nextDouble() * 8 : 2.5 + r.nextDouble() * 5, 0), dir, max) : ground(level, e, about.add(dir.scale(d)), about.y, high);
			if (s == null || s.at.distanceToSqr(e.position()) < 16 || s.at.distanceToSqr(about) < 9) {
				continue;
			}
			double score = r.nextDouble() * 6 + (s.wall != null ? 4 : 0) + (high ? (s.at.y - about.y) * 0.5 : 0) - Math.max(0, s.at.distanceTo(e.position()) - 26);
			if (score > most && sees(level, e, s.at.add(0, 1.5, 0), about.add(0, 1.2, 0))) {
				most = score;
				best = s;
			}
		}
		return best;
	}

	/** A place in the air to come down on {@code about} from, out of the swing. Null: no room. */
	static Vec3 over(ServerLevel level, Entity e, Vec3 about, RandomSource r) {
		for (int i = 0; i < 10; i++) {
			double a = r.nextDouble() * Math.PI * 2, d = 6 + r.nextDouble() * 5;
			Vec3 at = about.add(Math.cos(a) * d, 4 + r.nextDouble() * 4, Math.sin(a) * d);
			if (at.distanceToSqr(e.position()) > 25 && fits(level, e, at) && sees(level, e, at.add(0, 1, 0), about.add(0, 1.2, 0))) {
				return at;
			}
		}
		return null;
	}

	private static Spot wall(ServerLevel level, Entity e, Vec3 from, Vec3 dir, double max) {
		Vec3 to = from.add(dir.scale(max));
		if (!level.isLoaded(BlockPos.containing(from)) || !level.isLoaded(BlockPos.containing(to))) {
			return null;
		}
		BlockHitResult hit = clip(level, e, from, to);
		if (hit.getType() == HitResult.Type.MISS || hit.isInside() || hit.getDirection().getAxis() == Direction.Axis.Y) {
			return null;
		}
		Vec3 out = Vec3.atLowerCornerOf(hit.getDirection().getNormal()), at = hit.getLocation().add(out.scale(0.42)).add(0, -0.95, 0);
		return fits(level, e, at) && fits(level, e, at.add(0, -1, 0)) ? new Spot(at, hit.getLocation()) : null;
	}

	private static Spot ground(ServerLevel level, Entity e, Vec3 at, double y, boolean high) {
		if (!level.isLoaded(BlockPos.containing(at))) {
			return null;
		}
		double top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(at.x), (int) Math.floor(at.z));
		if (top > y + 14 || top < y - (high ? 90 : 14) || top <= level.getMinBuildHeight()) {
			return null;
		}
		Vec3 p = new Vec3(Math.floor(at.x) + 0.5, top, Math.floor(at.z) + 0.5);
		return fits(level, e, p) && level.getFluidState(BlockPos.containing(p).below()).isEmpty() ? new Spot(p, null) : null;
	}
}
