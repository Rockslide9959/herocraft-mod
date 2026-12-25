package com.projecthero.mod.ironman.suit.flight;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.phys.Vec3;

/** v0.18.11 suit flight: a way to fly, point by point. It only ever grows at the end; a change of plan makes a new one. */
final class FlightRoute {
	/** The point is in the open sky, well clear of everything: no need to look before flying on to the next one. */
	static final int FREE = 1;
	/** The point's cell holds something soft to break or a door to open. */
	static final int BREAK = 2;

	final List<Vec3> pts = new ArrayList<>();
	private final List<Integer> flags = new ArrayList<>();
	/** The end is the player: their own steps are added as they take them. */
	boolean complete;
	/** The end is as near as there is a way to: outside whatever shuts the player in. */
	boolean waiting;

	int size() {
		return pts.size();
	}

	Vec3 tail() {
		return pts.get(pts.size() - 1);
	}

	Vec3 at(int i) {
		return pts.get(i);
	}

	boolean is(int i, int flag) {
		return (flags.get(i) & flag) != 0;
	}

	void add(Vec3 p, int flag) {
		int n = pts.size();
		if (n > 0 && pts.get(n - 1).distanceToSqr(p) < 1.0e-4) {
			flags.set(n - 1, flags.get(n - 1) | flag & BREAK);
			return;
		}
		pts.add(p);
		flags.add(flag);
	}

	/** This way up to and including point {@code k}, to be continued differently. */
	FlightRoute cut(int k) {
		FlightRoute r = new FlightRoute();
		for (int i = 0; i <= Math.min(k, size() - 1); i++) {
			r.pts.add(pts.get(i));
			r.flags.add(flags.get(i));
		}
		return r;
	}

	/** Flying distance from point {@code i} to the end. */
	double left(int i) {
		double d = 0;
		for (int k = Math.max(0, i); k + 1 < size(); k++) {
			d += pts.get(k).distanceTo(pts.get(k + 1));
		}
		return d;
	}
}
