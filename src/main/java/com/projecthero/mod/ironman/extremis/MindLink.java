package com.projecthero.mod.ironman.extremis;

import com.projecthero.mod.ironman.drone.IronManDroneEntity;
import com.projecthero.mod.ironman.drone.IronManDrones;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryDuty;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Mind Link (docs/EXTREMIS_PLAN.md, the wheel's tenth): with the virus he sees through one of his standing suits and fights with it,
 * his own body left where it stands with nothing but the armour it wears. The camera, the keys and the ways a link breaks are the old Remote
 * Pilot's ({@link IronManDrones}): the standing suit becomes that drone for as long as the link holds and stands up as itself again afterwards.
 */
public final class MindLink {
	public static final int COOLDOWN_TICKS = 30 * 20;
	public static final float ENERGY = 40f;
	/** The suit he looks at (within this half angle, as a cosine) comes before the nearest one. */
	private static final double LOOKED_AT = 0.96;

	private MindLink() {
	}

	public static boolean linked(ServerPlayer p) {
		IronManDroneEntity d = IronManDrones.linkedDrone(p);
		return d != null && d.mind();
	}

	/** Into the suit he looks at, else the nearest one that stands free. */
	public static boolean start(ServerPlayer p) {
		if (IronManDrones.droneOf(p) != null) {
			return false;
		}
		if (!IronManSentryEntity.canLeave(p)) {
			Extremis.say(p, "land");
			return false;
		}
		double range = IronManDrones.effectiveRange(p.serverLevel()) - 4;
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		IronManSentryEntity best = null;
		double bestScore = Double.MAX_VALUE;
		for (IronManSentryEntity s : p.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class), s -> free(p, s))) {
			double far = s.distanceTo(p);
			if (far > range) {
				continue;
			}
			double score = s.position().add(0, 1, 0).subtract(eye).normalize().dot(look) >= LOOKED_AT ? far - 1000 : far;
			if (score < bestScore) {
				bestScore = score;
				best = s;
			}
		}
		if (best == null) {
			Extremis.say(p, "mind_none");
			return false;
		}
		SentryDuty after = best.duty() != null ? best.duty().again() : SentryDuty.back(best.blockPosition(), best.getYRot(), best.mode());
		IronManDrones.mindLink(p, best, after);
		return true;
	}

	private static boolean free(ServerPlayer p, IronManSentryEntity s) {
		return s.isOwner(p) && !s.isRemoved() && s.phase() == IronManSentryEntity.PHASE_IDLE && s.pieceCount() == 4 && s.powered() && s.integrity() > 0f
				&& !s.crated() && !s.fallen() && !s.hulkbuster() && !s.lending() && !s.away() && !s.onPet() && !s.calledIn()
				&& (s.duty() == null || s.duty().job() == SentryDuty.Job.PLACE || s.duty().job() == SentryDuty.Job.PATROL);
	}

	/** A dampener or an EMP cuts it. (Hits, death, distance, logging out and other dimensions: {@link IronManDrones}.) */
	static void tick(ServerPlayer p) {
		if (linked(p) && !Extremis.active(p)) {
			IronManDrones.endLink(p, "message.projecthero.ironman.drone.cut");
		}
	}
}
