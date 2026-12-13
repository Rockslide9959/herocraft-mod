package com.projecthero.mod.titan;

import java.util.Optional;

import com.projecthero.mod.titan.entity.TitanEntity;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the Titan boss's bounding box -- small to the world, its posed body to anything that hits it. The same trick as Way Big's
 * {@code AlienHitBody.Box} and Tusk's crawl body: {@code TitanBodyBoxMixin} stores the Titan's box as one of these. Its min/max fields
 * are the 4.4 x 18 movement box, and blocks, collision, suffocation and terrain only read those. Its {@code clip}, {@code intersects}
 * and {@code distanceToSqr}, which hit tests ask, also test the 14 posed body boxes ({@link TitanEntity#bodyBoxes}): the crosshair,
 * the server's reach check, arrows and other projectiles, and every power's own beam / melee / box check (they all go through
 * {@code getBoundingBox().inflate(r).clip(...)} or {@code .intersects(...)}, and {@link #inflate} keeps the body). The
 * {@code BigHitboxes} broadphase finds it when a search is near a fist or the head but far from its feet.
 *
 * <p>{@code contains} stays the movement box (as Way Big's does), so a ray that starts inside an arm passes through to what it was
 * aimed at. It is still one entity in one query, so nothing hits it twice. Nothing is stored but the owner.
 */
public final class TitanBodyBox extends AABB {
	private final TitanEntity owner;
	private final double grow;

	public TitanBodyBox(TitanEntity owner, AABB box) {
		this(owner, box, 0.0);
	}

	private TitanBodyBox(TitanEntity owner, AABB b, double grow) {
		super(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
		this.owner = owner;
		this.grow = grow;
	}

	private TitanBody.Box[] body() {
		return owner.bodyBoxes();
	}

	@Override
	public AABB inflate(double x, double y, double z) {
		// a body box grows by the largest of the three (searches and rays grow evenly, or nearly)
		return new TitanBodyBox(owner, super.inflate(x, y, z), grow + Math.max(x, Math.max(y, z)));
	}

	@Override
	public boolean intersects(double x0, double y0, double z0, double x1, double y1, double z1) {
		if (super.intersects(x0, y0, z0, x1, y1, z1)) {
			return true;
		}
		TitanBody.Box[] boxes = body();
		if (boxes != null) {
			for (TitanBody.Box b : boxes) {
				if (b.intersects(x0, y0, z0, x1, y1, z1, grow)) {
					return true;
				}
			}
		}
		return false;
	}

	@Override
	public Optional<Vec3> clip(Vec3 from, Vec3 to) {
		Optional<Vec3> best = super.clip(from, to);
		TitanBody.Box[] boxes = body();
		if (boxes == null) {
			return best;
		}
		for (TitanBody.Box b : boxes) {
			Optional<Vec3> hit = b.clip(from, to, grow);
			if (hit.isPresent() && (best.isEmpty() || from.distanceToSqr(hit.get()) < from.distanceToSqr(best.get()))) {
				best = hit;
			}
		}
		return best;
	}

	@Override
	public double distanceToSqr(Vec3 v) {
		double d = super.distanceToSqr(v);
		TitanBody.Box[] boxes = body();
		if (boxes != null) {
			for (TitanBody.Box b : boxes) {
				d = Math.min(d, b.distanceToSqr(v, grow));
			}
		}
		return d;
	}
}
