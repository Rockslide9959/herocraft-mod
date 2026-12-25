package com.projecthero.mod.ironman.entity;

import java.util.function.Function;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "if the suit is in front of you it opens up in the bsck and equips that way but if its behind you it opens up in
 * front and equips that way"): which side of its owner a suit called out of Sentry Mode comes down on. In front of them it turns
 * its back to them and opens there, and they walk forward into it; behind them it opens at the front and they step back into it.
 * Both ways it ends up facing the way they looked.
 *
 * <p>Judged from where the suit really is while it comes in, against where they look, until it is {@link #SETTLE} blocks off:
 * from then on side and facing stay, so a glance round never makes it shut again and swap over.
 */
final class SentryCallSide {
	/** This close it opens, and the side is settled. */
	static final double SETTLE = 5.0;
	/** Side on (nearly) it stays with the side it had: cosine of the angle off their shoulders. */
	private static final double KEEP = 0.2;

	private boolean known, settled, front;
	private float yaw;

	/** Every tick of the last stretch: where the suit is, seen from an owner looking along {@code look}. */
	void watch(Vec3 suit, Vec3 owner, float look) {
		if (settled) {
			return;
		}
		yaw = look;
		Vec3 off = suit.subtract(owner).multiply(1, 0, 1);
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

	/** The way they looked: how it stands. */
	float yaw() {
		return yaw;
	}

	/** Has it (nearly) turned to stand that way? */
	boolean turned(float now) {
		return Math.abs(Mth.wrapDegrees(now - yaw)) < 20f;
	}

	/**
	 * Where it comes down: straight in front of / behind them, else a little beside that. No level ground on that side (a wall, a ledge):
	 * the other side, unless it is settled. {@code ground} finds the standing room at the first of the offsets that has any.
	 */
	Vec3 spot(Vec3 owner, Function<Vec3[], Vec3> ground) {
		Vec3 at = level(owner, ground.apply(tries(front)));
		if (at == null && !settled) {
			at = level(owner, ground.apply(tries(!front)));
			if (at != null) {
				front = !front;
			}
		}
		return at;
	}

	private static Vec3 level(Vec3 owner, Vec3 at) {
		return at == null || Math.abs(at.y - owner.y) > 1.1 ? null : at;
	}

	private Vec3[] tries(boolean ahead) {
		Vec3 way = Vec3.directionFromRotation(0f, yaw).scale(ahead ? 1.0 : -1.0), right = new Vec3(-way.z, 0, way.x);
		return new Vec3[] { way.scale(IronManSentryEntity.STEP_FRONT), way, right.scale(1.3).add(way.scale(0.8)), right.scale(-1.3).add(way.scale(0.8)) };
	}
}
