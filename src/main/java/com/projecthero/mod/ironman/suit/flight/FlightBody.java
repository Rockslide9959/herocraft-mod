package com.projecthero.mod.ironman.suit.flight;

import java.util.concurrent.CompletableFuture;

import net.minecraft.world.phys.Vec3;

/** v0.18.11 suit flight: one flying part. Only a body in the air: the real armour stays with the player's call the whole time. */
final class FlightBody {
	/** HELD: still on the suit (its place is the suit's). BURST: coming off the suit. FOLLOW: on the way. ORBIT: there, waiting its turn. DOCK: going on. LANDED: on the player. */
	static final int BURST = 0, FOLLOW = 1, ORBIT = 2, DOCK = 3, LANDED = 4, HELD = 5;

	final int index;
	/** 1 = a gauntlet; the chest is heavier, the faceplate lighter. */
	final double mass;
	Vec3 pos;
	Vec3 vel = Vec3.ZERO;
	int state = HELD;
	/** Ticks in this state. */
	int age;

	FlightRoute route;
	/** The point of the route it is flying to. */
	int aim;
	/** It sees the player: no route needed. */
	boolean direct;
	/** Ticks left of creeping exactly along the route (after getting stuck). */
	int rail;
	int stuck, blocked;
	private Vec3 mark = Vec3.ZERO;
	/** Ticks since a knock: it tumbles and can't push hard. */
	int stun;
	/** Bumps so far, only ever counted up (the client plays one for every change). */
	int bumps;
	/** Ticks with no way of its own. */
	int lost;
	/** Ticks since it was last getting on along the others' way, and how far along it that was. */
	/** The route {@link #reached} counts on. */
	FlightRoute on;
	int away, reached;
	/** How often it swung out of its line since it last got further. */
	int swung;
	/** Searches of its own that led straight back to where it was. */
	int loops;
	CompletableFuture<PathSearch.Result> search;
	WorldSnapshot searchSnap;
	/** The next one may break things. */
	boolean dig;
	/** Its own last look found no way back to the others. */
	boolean cutOff;
	/** The last resort: on its way straight through what is in the way. */
	boolean gliding;
	/** A rescue part: flies as fast as it can. */
	boolean fast;
	/** The point it turns at on its way onto the body (from its place there; null = straight on), and whether it has. */
	Vec3 turn;
	boolean turned;

	FlightBody(int index, double mass, Vec3 pos, FlightRoute route) {
		this.index = index;
		this.mass = mass;
		this.pos = pos;
		this.route = route;
	}

	void to(int s) {
		if (state != s) {
			state = s;
			age = 0;
			turned = false;
		}
	}

	/** True once every {@code ticks} ticks if it has hardly moved since the last time. */
	boolean still(int ticks) {
		if (++stuck < ticks) {
			return false;
		}
		stuck = 0;
		boolean s = pos.distanceToSqr(mark) < 0.5 * 0.5;
		mark = pos;
		return s;
	}
}
