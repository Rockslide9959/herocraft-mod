package com.projecthero.mod.titan;

import java.util.function.Predicate;

import com.projecthero.mod.titan.entity.TitanEntity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: ray tests against the Titan boss's posed body boxes ({@link TitanEntity#bodyBoxes}) instead of its vanilla
 * box. {@code TitanBodyRayMixin} wraps both of vanilla's {@code ProjectileUtil.getEntityHitResult} searches -- the
 * crosshair pick, every arrow/trident/thrown item, and every power that aims through {@code ProjectileUtil} -- so
 * that vanilla's own loop skips Titans ({@link SkipTitans}) and {@link #pick} then tests them here, part by part. The
 * hit is still the Titan itself (a living entity), so damage, armour, Smite, threat and every power's
 * "is it alive" check work unchanged.
 *
 * <p>The Titans are looked up around the search box grown by {@link TitanEntity#BODY_REACH_MARGIN}, so a ray that
 * only crosses a fist or the head (outside the vanilla box) still finds it. No state is kept.
 */
public final class TitanBodyRays {
	/** Vanilla's filter, minus Titans (they are tested against their body boxes afterwards). */
	public record SkipTitans(Predicate<Entity> original) implements Predicate<Entity> {
		@Override
		public boolean test(Entity e) {
			return !(e instanceof TitanEntity && TitanBody.available()) && original.test(e);
		}
	}

	public static Predicate<Entity> wrap(Predicate<Entity> filter) {
		return filter instanceof SkipTitans || filter == null ? filter : new SkipTitans(filter);
	}

	/**
	 * Re-run the search for Titans: returns a hit on the nearest body box if it is nearer than {@code vanilla}
	 * (vanilla's result among everything else), else {@code vanilla}.
	 *
	 * @param limitSq     a Titan hit must be nearer than this (squared), as vanilla's crosshair search requires
	 * @param startInside a segment starting inside a body box hits at its start (the crosshair search does this)
	 */
	public static EntityHitResult pick(Level level, Entity shooter, Vec3 from, Vec3 to, AABB box, Predicate<Entity> filter,
			double inflate, boolean startInside, double limitSq, EntityHitResult vanilla) {
		if (level == null || !(filter instanceof SkipTitans skip) || !TitanBody.available()) {
			return vanilla;
		}
		var titans = level.getEntitiesOfClass(TitanEntity.class, box.inflate(TitanEntity.BODY_REACH_MARGIN),
				t -> t != shooter && skip.original().test(t));
		if (titans.isEmpty()) {
			return vanilla;
		}
		double best = limitSq;
		if (vanilla != null) {
			Entity v = vanilla.getEntity();
			best = startInside && v.getBoundingBox().inflate(v.getPickRadius()).contains(from)
					? 0.0 : from.distanceToSqr(vanilla.getLocation());
		}
		EntityHitResult out = vanilla;
		for (TitanEntity t : titans) {
			TitanEntity.BodyHit hit = t.clipBody(from, to, inflate, startInside);
			if (hit == null) {
				continue;
			}
			boolean nearer = hit.distanceSqr() < best || (out == null && hit.distanceSqr() == 0.0 && best >= 0.0);
			if (nearer) {
				best = hit.distanceSqr();
				out = new EntityHitResult(t, hit.location());
			}
		}
		return out;
	}

	private TitanBodyRays() {
	}
}
