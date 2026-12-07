package com.projecthero.mod.stand;

import java.util.Optional;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Tusk round 3 (user: "the players hitbox is small, make it a lying down regular player sized hitbox"): what can be hit of a
 * crawling Tusk user. Moving about he keeps the vanilla 0.6-block crawl box, so one-block gaps work as before; anything that tries to
 * HIT him (a sword, an arrow, our projectiles and beams, a blast's area) tests the whole lying body -- {@link #BODY}, 0.6 high, 0.6
 * wide and 1.8 long, turned with his body -- and the raised {@link #HEAD}.
 *
 * <p>How: {@code TuskBodyBoxMixin} stores his bounding box as a {@link Box}. Its min/max are the small box (collision only reads those);
 * its {@code intersects} / {@code clip} / {@code contains} / {@code distanceToSqr}, which every hit test asks, also look at the lying
 * body. He is still one entity in one query, so nothing hits him twice.
 */
public final class TuskBody {
	/** In his own space: x across, y up, z ahead along the body (feet at the back). */
	public static final AABB BODY = new AABB(-0.3, 0.0, -0.95, 0.3, 0.6, 0.85);
	public static final AABB HEAD = new AABB(-0.25, 0.5, 0.35, 0.25, 1.0, 0.9);
	private static final AABB[] PARTS = { BODY, HEAD };

	private TuskBody() {
	}

	/** A point in the world, in the body's own space. */
	static Vec3 local(Player p, Vec3 v) {
		float r = p.yBodyRot * Mth.DEG_TO_RAD;
		double s = Mth.sin(r), c = Mth.cos(r), x = v.x - p.getX(), z = v.z - p.getZ();
		return new Vec3(x * c + z * s, v.y - p.getY(), -x * s + z * c);
	}

	/** A point of the body in the world. */
	public static Vec3 world(Player p, Vec3 v) {
		float r = p.yBodyRot * Mth.DEG_TO_RAD;
		double s = Mth.sin(r), c = Mth.cos(r);
		return new Vec3(p.getX() + v.x * c - v.z * s, p.getY() + v.y, p.getZ() + v.x * s + v.z * c);
	}

	/** Does the lying body touch this box? (two boxes, one turned: separating axes) */
	public static boolean touches(Player p, double x0, double y0, double z0, double x1, double y1, double z1, double grow, double growY) {
		float r = p.yBodyRot * Mth.DEG_TO_RAD;
		double s = Mth.sin(r), c = Mth.cos(r), as = Math.abs(s), ac = Math.abs(c);
		double hx = (x1 - x0) / 2, hz = (z1 - z0) / 2;
		Vec3 m = local(p, new Vec3((x0 + x1) / 2, 0, (z0 + z1) / 2));
		for (AABB b : PARTS) {
			double bx = b.getXsize() / 2 + grow, bz = b.getZsize() / 2 + grow, mid = (b.minZ + b.maxZ) / 2;
			if (p.getY() + b.minY - growY >= y1 || p.getY() + b.maxY + growY <= y0) {
				continue;
			}
			double lx = m.x, lz = m.z - mid; // the other box's centre from this part's, in body space
			double wx = lx * c - lz * s, wz = lx * s + lz * c; // and in world axes
			if (Math.abs(lx) < bx + hx * ac + hz * as && Math.abs(lz) < bz + hx * as + hz * ac && Math.abs(wx) < hx + bx * ac + bz * as
					&& Math.abs(wz) < hz + bx * as + bz * ac) {
				return true;
			}
		}
		return false;
	}

	/** Is his box the lying one right now? */
	public static boolean lies(Player p) {
		return Tusk.crawls(p) && p.getBbHeight() < 1.0f;
	}

	/** A crawling Tusk user's bounding box: small to the world's blocks, a whole lying body to anything that hits. */
	public static final class Box extends AABB {
		private final Player owner;
		private final double ix, iy, iz;

		public Box(Player owner, AABB small) {
			this(owner, small, 0, 0, 0);
		}

		private Box(Player owner, AABB b, double ix, double iy, double iz) {
			super(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
			this.owner = owner;
			this.ix = ix;
			this.iy = iy;
			this.iz = iz;
		}

		private double grow() {
			return Math.max(ix, iz);
		}

		@Override
		public AABB inflate(double x, double y, double z) {
			return new Box(owner, super.inflate(x, y, z), ix + x, iy + y, iz + z);
		}

		@Override
		public boolean intersects(double x0, double y0, double z0, double x1, double y1, double z1) {
			return super.intersects(x0, y0, z0, x1, y1, z1) || lies(owner) && touches(owner, x0, y0, z0, x1, y1, z1, grow(), iy);
		}

		@Override
		public boolean contains(double x, double y, double z) {
			if (super.contains(x, y, z)) {
				return true;
			}
			if (lies(owner)) {
				Vec3 v = local(owner, new Vec3(x, y, z));
				for (AABB b : PARTS) {
					if (b.inflate(grow(), iy, grow()).contains(v.x, v.y, v.z)) {
						return true;
					}
				}
			}
			return false;
		}

		@Override
		public Optional<Vec3> clip(Vec3 from, Vec3 to) {
			Optional<Vec3> best = super.clip(from, to);
			if (lies(owner)) {
				Vec3 a = local(owner, from), b = local(owner, to);
				for (AABB part : PARTS) {
					Optional<Vec3> hit = part.inflate(grow(), iy, grow()).clip(a, b);
					if (hit.isPresent()) {
						Vec3 w = world(owner, hit.get());
						if (best.isEmpty() || from.distanceToSqr(w) < from.distanceToSqr(best.get())) {
							best = Optional.of(w);
						}
					}
				}
			}
			return best;
		}

		@Override
		public double distanceToSqr(Vec3 v) {
			double d = super.distanceToSqr(v);
			if (lies(owner)) {
				Vec3 l = local(owner, v);
				for (AABB part : PARTS) {
					d = Math.min(d, part.inflate(grow(), iy, grow()).distanceToSqr(l));
				}
			}
			return d;
		}
	}
}
