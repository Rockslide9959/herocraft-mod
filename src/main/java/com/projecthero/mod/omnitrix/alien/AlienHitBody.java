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
	 * {@code turns} moves with his head (a crest): turned with its yaw and tipped with its pitch round his neck, {@code pivotY} up from
	 * his feet. One that doesn't must be square, since it doesn't turn with him.
	 */
	public record Part(AABB box, boolean turns, double pivotY) {
		public Part(AABB box) {
			this(box, false, 0);
		}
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

		private double pitch() {
			return owner.getXRot() * Mth.DEG_TO_RAD;
		}

		/**
		 * A point in the world, in a head part's own space (as if he looked straight ahead: +z forward, y up from his feet). The head turns
		 * by its yaw, then tips down by its pitch round the neck ({@code pivotY}).
		 */
		private Vec3 local(Part part, Vec3 v) {
			double r = yaw(), s = Math.sin(r), c = Math.cos(r), x = v.x - cx(), y = v.y - cy() - part.pivotY(), z = v.z - cz();
			double lx = x * c + z * s, lz = -x * s + z * c; // turned back
			double t = pitch(), ps = Math.sin(t), pc = Math.cos(t);
			return new Vec3(lx, y * pc + lz * ps + part.pivotY(), lz * pc - y * ps); // tipped back up
		}

		private Vec3 world(Part part, Vec3 v) {
			double t = pitch(), ps = Math.sin(t), pc = Math.cos(t), y = v.y - part.pivotY();
			double ly = y * pc - v.z * ps, lz = v.z * pc + y * ps; // tipped down
			double r = yaw(), s = Math.sin(r), c = Math.cos(r);
			return new Vec3(cx() + v.x * c - lz * s, cy() + part.pivotY() + ly, cz() + v.x * s + lz * c);
		}

		/** A part's box in the world: exact for a square part, the box round its turned and tipped corners for a head part. */
		private AABB bounds(Part part, AABB b) {
			if (!part.turns()) {
				return b.move(cx(), cy(), cz());
			}
			double x0 = Double.MAX_VALUE, y0 = x0, z0 = x0, x1 = -x0, y1 = -x0, z1 = -x0;
			for (int i = 0; i < 8; i++) {
				Vec3 w = world(part, new Vec3((i & 1) == 0 ? b.minX : b.maxX, (i & 2) == 0 ? b.minY : b.maxY, (i & 4) == 0 ? b.minZ : b.maxZ));
				x0 = Math.min(x0, w.x);
				y0 = Math.min(y0, w.y);
				z0 = Math.min(z0, w.z);
				x1 = Math.max(x1, w.x);
				y1 = Math.max(y1, w.y);
				z1 = Math.max(z1, w.z);
			}
			return new AABB(x0, y0, z0, x1, y1, z1);
		}

		/** Where the segment {@code from -> to} first meets {@code part} (already grown), exactly. */
		private Optional<Vec3> clip(Part part, AABB b, Vec3 from, Vec3 to) {
			return part.turns() ? b.clip(local(part, from), local(part, to)).map(v -> world(part, v)) : b.move(cx(), cy(), cz()).clip(from, to);
		}

		/** v0.18.5 (Way Big's fin): where the segment {@code from -> to} first meets this one part, grown by {@code grow} (empty if it misses). */
		public Optional<Vec3> clipPart(Part part, Vec3 from, Vec3 to, double grow) {
			return clip(part, grown(part).inflate(grow), from, to);
		}

		/**
		 * v0.18.5: does this one part, grown by {@code grow}, meet the world box {@code box}? A head part answers for the box round its turned
		 * corners (a little generous), or exactly when {@code box} is a point inside it.
		 */
		public boolean touchesPart(Part part, AABB box, double grow) {
			AABB b = grown(part).inflate(grow);
			return bounds(part, b).intersects(box) && (!part.turns() || box.getSize() > 0 || b.contains(local(part, box.getCenter())));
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
				if (bounds(part, grown(part)).intersects(x0, y0, z0, x1, y1, z1)) {
					return true;
				}
			}
			return false;
		}

		@Override
		public Optional<Vec3> clip(Vec3 from, Vec3 to) {
			Optional<Vec3> best = super.clip(from, to);
			List<Part> parts = parts(owner);
			if (parts == null) {
				return best;
			}
			for (Part part : parts) {
				Optional<Vec3> hit = clip(part, grown(part), from, to);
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
					d = Math.min(d, part.turns() ? b.distanceToSqr(local(part, v)) : b.move(cx(), cy(), cz()).distanceToSqr(v));
				}
			}
			return d;
		}
	}
}
