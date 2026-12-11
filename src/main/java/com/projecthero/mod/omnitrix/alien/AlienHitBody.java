package com.projecthero.mod.omnitrix.alien;

import java.util.List;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 (Way Big, user: "make Way Big's hitbox as big as his player model, right now it's small and in between his legs"): a giant
 * alien moves with a small box (a 100-block box could never walk through the world: every cave, tree and overhang would stop or
 * suffocate him) but is HIT as the body drawn on screen ({@link AlienKit#hitBody}).
 *
 * <p>How (the Tusk crawl body's trick, {@code stand/TuskBody}): {@code OmnitrixAlienHitBodyMixin} stores his bounding box as a
 * {@link Box}. Its min/max fields are the small box, and blocks, fluids, collision, suffocation, block placing and explosions' ray
 * counts only read those. Its {@code intersects} / {@code clip} / {@code distanceToSqr}, which hit tests ask, also test the body:
 * the crosshair, a sword's reach check on the server, arrows and other projectiles, beams, and every area search (the
 * {@code BigHitboxes} broadphase finds him when the search is near his body but far from his feet). A mob's reach reads the corners
 * instead, so {@code OmnitrixAlienHitBodyMeleeMixin} asks the body too.
 *
 * <p>{@code contains} stays the small box, so a ray that STARTS inside the body (a friend punching a zombie between his feet, an arrow
 * shot from under him) is not caught by it -- it passes through to whatever it was aimed at. He is still one entity in one query, so
 * nothing hits him twice. The body is read live from the synced state, so turning back (or Size Shift) changes it at once with no
 * state to clear.
 */
public final class AlienHitBody {
	private AlienHitBody() {
	}

	/**
	 * One box of a hit body, relative to his feet (x / z centred on him, y up from his feet, +z the way he faces). A part that
	 * {@code turns} turns with his head (a crest); one that doesn't must be square, since it doesn't turn with him.
	 */
	public record Part(AABB box, boolean turns) {
	}

	/** The hit body of {@code p} right now, or null when his box is his body. */
	@Nullable
	public static List<Part> parts(Player p) {
		AlienKit k = AlienKit.activeKit(p);
		List<Part> parts = k == null ? null : k.hitBody(p);
		return parts == null || parts.isEmpty() ? null : parts;
	}

	/** The main (first) box of the hit body of {@code p} in the world right now (his own box when he has none). */
	public static AABB world(Player p) {
		List<Part> parts = parts(p);
		AABB b = p.getBoundingBox();
		if (parts == null) {
			return b;
		}
		AABB l = parts.get(0).box();
		return l.move(p.getX(), p.getY(), p.getZ());
	}

	/** A giant's bounding box: small to the world's blocks, the whole drawn body to anything that hits. */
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

		// his feet: the small box's bottom centre (minY moved down by the growth, so back up)
		private double cx() {
			return (minX + maxX) / 2;
		}

		private double cy() {
			return minY + iy;
		}

		private double cz() {
			return (minZ + maxZ) / 2;
		}

		/** A part grown like this box was: a turned part grows the same on both horizontal sides. */
		private AABB grown(Part part) {
			if (part.turns()) {
				double g = Math.max(ix, iz);
				return part.box().inflate(g, iy, g);
			}
			return part.box().inflate(ix, iy, iz);
		}

		private double yaw() {
			return owner.getYHeadRot() * Mth.DEG_TO_RAD;
		}

		/** A point in the world, in his head-turned space (+z the way he looks). */
		private Vec3 local(Vec3 v) {
			double r = yaw(), s = Math.sin(r), c = Math.cos(r), x = v.x - cx(), z = v.z - cz();
			return new Vec3(x * c + z * s, v.y - cy(), -x * s + z * c);
		}

		private Vec3 world(Vec3 v) {
			double r = yaw(), s = Math.sin(r), c = Math.cos(r);
			return new Vec3(cx() + v.x * c - v.z * s, cy() + v.y, cz() + v.x * s + v.z * c);
		}

		@Override
		public AABB inflate(double x, double y, double z) {
			return new Box(owner, super.inflate(x, y, z), ix + x, iy + y, iz + z);
		}

		@Override
		public boolean intersects(double x0, double y0, double z0, double x1, double y1, double z1) {
			if (super.intersects(x0, y0, z0, x1, y1, z1)) {
				return true;
			}
			List<Part> parts = parts(owner);
			if (parts == null) {
				return false;
			}
			for (Part part : parts) {
				AABB b = grown(part);
				if (!part.turns()) {
					if (b.move(cx(), cy(), cz()).intersects(x0, y0, z0, x1, y1, z1)) {
						return true;
					}
				} else if (turnedTouches(b, x0, y0, z0, x1, y1, z1)) {
					return true;
				}
			}
			return false;
		}

		/** A part turned with his head against a world box (separating axes, as {@code TuskBody.touches}). */
		private boolean turnedTouches(AABB b, double x0, double y0, double z0, double x1, double y1, double z1) {
			if (cy() + b.minY >= y1 || cy() + b.maxY <= y0) {
				return false;
			}
			double r = yaw(), s = Math.sin(r), c = Math.cos(r), as = Math.abs(s), ac = Math.abs(c);
			double hx = (x1 - x0) / 2, hz = (z1 - z0) / 2, bx = b.getXsize() / 2, bz = b.getZsize() / 2;
			Vec3 m = local(new Vec3((x0 + x1) / 2, 0, (z0 + z1) / 2));
			double lx = m.x - (b.minX + b.maxX) / 2, lz = m.z - (b.minZ + b.maxZ) / 2; // the other box's centre from the part's, his space
			double wx = lx * c - lz * s, wz = lx * s + lz * c; // and in world axes
			return Math.abs(lx) < bx + hx * ac + hz * as && Math.abs(lz) < bz + hx * as + hz * ac && Math.abs(wx) < hx + bx * ac + bz * as
					&& Math.abs(wz) < hz + bx * as + bz * ac;
		}

		@Override
		public Optional<Vec3> clip(Vec3 from, Vec3 to) {
			Optional<Vec3> best = super.clip(from, to);
			List<Part> parts = parts(owner);
			if (parts == null) {
				return best;
			}
			for (Part part : parts) {
				AABB b = grown(part);
				Optional<Vec3> hit;
				if (!part.turns()) {
					hit = b.move(cx(), cy(), cz()).clip(from, to);
				} else {
					hit = b.clip(local(from), local(to)).map(this::world);
				}
				if (hit.isPresent() && (best.isEmpty() || from.distanceToSqr(hit.get()) < from.distanceToSqr(best.get()))) {
					best = hit;
				}
			}
			return best;
		}

		@Override
		public double distanceToSqr(Vec3 v) {
			double d = super.distanceToSqr(v);
			List<Part> parts = parts(owner);
			if (parts != null) {
				for (Part part : parts) {
					AABB b = grown(part);
					d = Math.min(d, part.turns() ? b.distanceToSqr(local(v)) : b.move(cx(), cy(), cz()).distanceToSqr(v));
				}
			}
			return d;
		}
	}
}
