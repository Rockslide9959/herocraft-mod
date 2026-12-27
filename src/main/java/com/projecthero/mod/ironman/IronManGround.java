package com.projecthero.mod.ironman;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.11 (user: "if the user touches the ground at all the iron man flight should stop"): when an Iron Man flight is down. Any contact with
 * the ground ends it, whichever way the flier is moving, in every suit, a lent one too. Only a take-off from the ground needs a moment:
 * nothing counts before the flier has been off it once, or {@link #LIFT_TICKS} have gone by and they are still standing there. On a slow
 * line the jump is over before their game even hears that they fly ({@link #heardOf}); it lifts them off again by itself then
 * ({@code DirectionalFlight}).
 *
 * <p>What counts is what the flier's own client says in its movement packets ({@link #heard}, every one of them), never
 * {@code onGround()} at the end of a tick: the server moves a player along by itself in between and then forgets that they stand on
 * something, a client that stands still says so only once a second, and a touch between two packets of the same tick would be missed.
 * The other heroes keep {@code flight.FlightLanding}.
 */
public final class IronManGround {
	public static final int LIFT_TICKS = 10;

	private static final class Flight {
		final long since, known;
		boolean up, down;

		Flight(long since, long known, boolean up) {
			this.since = since;
			this.known = known;
			this.up = up;
		}
	}

	/** What each client last said: true = on the ground. */
	private static final Map<UUID, Boolean> SAID = new ConcurrentHashMap<>();
	private static final Map<UUID, Flight> FLIGHTS = new ConcurrentHashMap<>();

	private IronManGround() {
	}

	/** A movement packet of {@code p}'s (server thread). */
	public static void heard(ServerPlayer p, boolean ground) {
		SAID.put(p.getUUID(), ground);
		Flight f = FLIGHTS.get(p.getUUID());
		if (f != null && p.level().getGameTime() >= f.known) {
			f.down |= ground && f.up;
			f.up |= !ground;
		}
	}

	/** Is {@code p} standing on something, by their own client's account? (Nobody has heard from a gametest's player.) */
	public static boolean standing(ServerPlayer p) {
		Boolean said = SAID.get(p.getUUID());
		return said != null ? said : p.onGround();
	}

	static void started(ServerPlayer p) {
		long now = p.level().getGameTime(), known = now + heardOf(p.connection == null ? 0 : p.connection.latency());
		FLIGHTS.put(p.getUUID(), new Flight(now, known, known == now && !standing(p)));
	}

	/** Ticks until a flier's own game can have answered a take-off, by their ping. */
	public static int heardOf(int ping) {
		return ping < 40 ? 0 : Math.min(LIFT_TICKS, ping / 50 + 2);
	}

	static void ended(ServerPlayer p) {
		FLIGHTS.remove(p.getUUID());
	}

	/** Has {@code p}, flying, touched the ground? */
	public static boolean touched(ServerPlayer p) {
		long now = p.level().getGameTime();
		Flight f = FLIGHTS.computeIfAbsent(p.getUUID(), k -> new Flight(now, now, true)); // flying since before the world was opened
		if (now < f.known) {
			return false;
		}
		if (!standing(p)) {
			f.up = true;
			return f.down;
		}
		return f.down || f.up || now - f.since >= LIFT_TICKS;
	}

	public static void forget(UUID id) {
		SAID.remove(id);
		FLIGHTS.remove(id);
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		SAID.clear();
		FLIGHTS.clear();
	}
}
