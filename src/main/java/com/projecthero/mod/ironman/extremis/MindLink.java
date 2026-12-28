package com.projecthero.mod.ironman.extremis;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.ExtremisArsenal;
import com.projecthero.mod.ironman.data.StarkSentryRegistry;
import com.projecthero.mod.ironman.drone.IronManDroneEntity;
import com.projecthero.mod.ironman.drone.IronManDrones;
import com.projecthero.mod.ironman.drone.RemoteEyes;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryDuty;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.HulkbusterInnerSuit;

import net.minecraft.core.BlockPos;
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

	/** Ticks the land of a suit that stands far away has to load. */
	private static final int REACH_TICKS = 160;

	/** A suit he reaches for whose land is not loaded yet. */
	private record Reach(UUID suit, BlockPos pos, long since) {
	}

	private static final Map<UUID, Reach> REACHING = new ConcurrentHashMap<>();

	private MindLink() {
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		REACHING.clear();
	}

	public static boolean reaching(ServerPlayer p) {
		return REACHING.containsKey(p.getUUID());
	}

	public static boolean linked(ServerPlayer p) {
		IronManDroneEntity d = IronManDrones.linkedDrone(p);
		return d != null && d.mind();
	}

	/** Into the suit he looks at, else the nearest one that stands free. One whose land is not loaded is reached for first: nothing is paid until he is in it. */
	public static boolean start(ServerPlayer p) {
		if (IronManDrones.droneOf(p) != null || reaching(p)) {
			return false;
		}
		if (!IronManSentryEntity.canLeave(p)) {
			Extremis.say(p, "land");
			return false;
		}
		double range = IronManDrones.MIND_RANGE - 4;
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		IronManSentryEntity best = null;
		double bestScore = Double.MAX_VALUE;
		for (IronManSentryEntity s : p.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class), s -> free(p, s))) {
			double far = s.distanceTo(p);
			if (far > range) {
				continue;
			}
			double score = score(s.position(), eye, look);
			if (score < bestScore) {
				bestScore = score;
				best = s;
			}
		}
		StarkSentryRegistry.Entry away = null;
		for (StarkSentryRegistry.Entry e : StarkSentryRegistry.get(p.getServer()).ownedBy(p.getUUID())) {
			Vec3 at = Vec3.atBottomCenterOf(e.pos());
			if (e.dimension() == p.level().dimension() && at.distanceTo(p.position()) <= range && p.serverLevel().getEntity(e.sentry()) == null
					&& !HulkbusterInnerSuit.outer(e.suitId()) && score(at, eye, look) < bestScore) {
				bestScore = score(at, eye, look);
				away = e;
			}
		}
		if (away != null) {
			REACHING.put(p.getUUID(), new Reach(away.sentry(), away.pos(), p.level().getGameTime()));
			SentryLend.ticket(p.serverLevel(), away.pos());
			Extremis.say(p, "mind_reach");
			return false;
		}
		if (best == null) {
			Extremis.say(p, "mind_none");
			return false;
		}
		return into(p, best);
	}

	private static double score(Vec3 suit, Vec3 eye, Vec3 look) {
		double far = suit.distanceTo(eye);
		return suit.add(0, 1, 0).subtract(eye).normalize().dot(look) >= LOOKED_AT ? far - 1000 : far;
	}

	private static boolean into(ServerPlayer p, IronManSentryEntity best) {
		SentryDuty after = best.duty() != null ? best.duty().again() : SentryDuty.back(best.blockPosition(), best.getYRot(), best.mode());
		IronManDrones.mindLink(p, best, after);
		return true;
	}

	private static boolean free(ServerPlayer p, IronManSentryEntity s) {
		return s.isOwner(p) && !s.isRemoved() && s.phase() == IronManSentryEntity.PHASE_IDLE && s.pieceCount() == 4 && s.powered() && s.integrity() > 0f
				&& !s.crated() && !s.fallen() && !HulkbusterInnerSuit.outer(s.suitId()) && !s.lending() && !s.away() && !s.onPet() && !s.calledIn()
				&& (s.duty() == null || s.duty().job() == SentryDuty.Job.PLACE || s.duty().job() == SentryDuty.Job.PATROL);
	}

	/** A dampener or an EMP cuts it. (Hits, death, distance, logging out and other dimensions: {@link IronManDrones}.) */
	static void tick(ServerPlayer p) {
		if (linked(p) && !Extremis.active(p)) {
			IronManDrones.endLink(p, "message.projecthero.ironman.drone.cut");
		}
		RemoteEyes.tick(p);
		Reach r = REACHING.get(p.getUUID());
		if (r != null) {
			reach(p, r);
		}
	}

	private static void reach(ServerPlayer p, Reach r) {
		long waited = p.level().getGameTime() - r.since();
		boolean able = p.isAlive() && Extremis.active(p) && Extremis.SUIT.equals(IronManArmor.wornSuitId(p));
		if (able && p.serverLevel().getEntity(r.suit()) instanceof IronManSentryEntity s) {
			REACHING.remove(p.getUUID());
			if (!free(p, s) || s.distanceTo(p) > IronManDrones.MIND_RANGE - 4) {
				Extremis.say(p, "mind_none");
			} else if (!IronManSentryEntity.canLeave(p)) {
				Extremis.say(p, "land");
			} else {
				ExtremisArsenal.payForMind(p, () -> IronManDrones.droneOf(p) == null && into(p, s));
			}
		} else if (!able || waited > REACH_TICKS || waited < 0) {
			REACHING.remove(p.getUUID());
			if (able) {
				Extremis.say(p, "mind_none");
			}
		} else if (waited % 40 == 39) {
			SentryLend.ticket(p.serverLevel(), r.pos());
		}
	}

	/** Logged out. */
	public static void forget(ServerPlayer p) {
		REACHING.remove(p.getUUID());
	}
}
