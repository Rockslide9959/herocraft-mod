package com.projecthero.mod.ironman.entity;

import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "if the suit is in front of you it opens up in the bsck and equips that way but if its behind you it opens up in
 * front and equips that way"): which side of its wearer a called or sent suit goes on from. In front of them it turns its back to them
 * and opens there; behind them it opens at the front. Both ways it ends up facing the way they look, round them ({@link SentryFlyOn}).
 *
 * <p>Judged from where the suit really is while it comes in, against where they look, until it starts on to them: from then on it keeps
 * its side, so a glance round never makes it shut again and swap over.
 */
final class SentryCallSide {
	/** Side on (nearly) it stays with the side it had: cosine of the angle off their shoulders. */
	private static final double KEEP = 0.2;

	private boolean known, settled, front;

	/** Every tick of the last stretch: where the suit is, seen from a wearer looking along {@code look}. */
	void watch(Vec3 suit, Vec3 wearer, float look) {
		if (settled) {
			return;
		}
		Vec3 off = suit.subtract(wearer).multiply(1, 0, 1);
		double len = off.length();
		if (known && len < 1.0) {
			return; // right overhead: the side it came from
		}
		double ahead = len < 0.05 ? 0.0 : off.scale(1.0 / len).dot(Vec3.directionFromRotation(0f, look));
		front = known ? front ? ahead > -KEEP : ahead > KEEP : ahead > -0.05; // exactly beside them: the back opens
		known = true;
	}

	void settle() {
		settled = true;
	}

	/** It is in front of them: the back opens. */
	boolean front() {
		return front;
	}
}
