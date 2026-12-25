package com.projecthero.mod.ironman.entity;

import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.flight.SuitFlight;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "it cant return to the player through blocks it must find an open path similar to the micro repeaters"): one trip of a
 * whole Sentry Mode suit through the world, to somebody or to a place, along the open way {@link SuitFlight} finds. No way in: it waits as
 * near as it can get ({@link #waited}). Kept by its suit only while it is ticked every tick.
 */
final class SentryTrip {
	private final IronManSentryEntity suit;
	/** Who it goes to; for a place, a marker that is in no world. */
	private final Entity to;
	private final boolean place;
	private SuitFlight flight;
	private int shut, waited, knocks;
	/** The suit's tick count at the last {@link #tick}. */
	int last;

	SentryTrip(IronManSentryEntity suit, Entity who, Vec3 spot) {
		this.suit = suit;
		this.place = who == null;
		this.to = place ? new Marker(EntityType.MARKER, suit.level()) : who;
		if (place) {
			to.setPos(spot);
		}
	}

	/** Is it a trip to {@code who} (null = to a place)? */
	boolean fits(Entity who) {
		return who == null ? place : to == who;
	}

	/** One tick; true once it is at {@code spot} (feet), or as near to them as there is room. */
	boolean tick(Vec3 spot) {
		if (place) {
			to.setPos(spot);
		}
		if (flight != null && flight.feet().distanceToSqr(suit.position()) > 0.6 * 0.6) {
			flight = null; // something else moved it
		}
		if (flight == null) {
			flight = SuitFlight.whole(to, suit.position(), suit.getYRot());
			knocks = 0;
			if (flight == null) {
				shut++;
				return false;
			}
		}
		double dist = suit.distanceTo(to);
		boolean there = flight.tickWhole(to, dist < 24 ? spot : null);
		suit.carry(flight.feet());
		shut = flight.shutIn() ? shut + 1 : 0;
		waited = flight.waiting() ? waited + 1 : 0;
		if (flight.knocks() != knocks) {
			knocks = flight.knocks();
			suit.bumped();
		}
		if (suit.level() instanceof ServerLevel) {
			EraThreeCall.escort(suit);
		}
		if (there && suit.position().distanceTo(spot) < 0.6) {
			suit.setPos(spot.x, spot.y, spot.z);
		}
		return there;
	}

	/** Can't get out of where it stood. */
	boolean shutIn() {
		return shut > 100;
	}

	/** Ticks it has waited outside with no way in. */
	int waited() {
		return waited;
	}

	boolean waiting() {
		return waited > 0 || shut > 20;
	}
}
