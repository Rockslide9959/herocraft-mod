package com.projecthero.mod.ghostrider;

import com.projecthero.mod.ghostrider.data.GhostRiderState;

/**
 * v0.18.11 (user: "add a chain model thats wrapped around his torso and make him grab it when he uses his chains moves and make it stay in his
 * hands for a bit after using them and after 3 seconds he wraps it back around his body"): where his one chain is. Worn, grabbed as a chain
 * move begins, in his hands while it runs and {@link #HOLD_TICKS} after it, then wound back on. Three synced fields of
 * {@link GhostRiderState} say it all, so every viewer sees the same chain; only their edges are sent. Looks only: no move waits for it.
 */
public final class GhostRiderChainWear {
	/** From his body into his fist (inside the wind-up of the move). */
	public static final int GRAB_TICKS = 3;
	/** It stays in his hands this long after the last chain move ends. */
	public static final int HOLD_TICKS = 60;
	public static final int WRAP_TICKS = 18;
	/** {@link GhostRiderState#chainHold}: a chain move is running. */
	public static final long IN_USE = -1L;

	private GhostRiderChainWear() {
	}

	/** How long a chain move's animation runs (0: not a chain move). */
	public static int moveTicks(int animId) {
		return switch (animId) {
			case GhostRiderState.ANIM_LASH_1, GhostRiderState.ANIM_LASH_2, GhostRiderState.ANIM_LASH_3 -> 11;
			case GhostRiderState.ANIM_RIDE_LASH_RIGHT, GhostRiderState.ANIM_RIDE_LASH_LEFT -> 11;
			case GhostRiderState.ANIM_LASH_4 -> 17;
			case GhostRiderState.ANIM_HOOK -> 9;
			case GhostRiderState.ANIM_HOOK_SLAM, GhostRiderState.ANIM_HOOK_THROW, GhostRiderState.ANIM_HOOK_ZIP, GhostRiderState.ANIM_CYCLONE_BURST -> 12;
			case GhostRiderState.ANIM_DEFLECT -> 8;
			default -> 0;
		};
	}

	/** Is a chain move running? (Judgement Day's chains come out of the ground: not his.) */
	public static boolean inUse(GhostRiderState s, long now) {
		return s.spinUntil > now || s.guardUntil > now || s.hookTarget != -1 || now >= s.animStart && now - s.animStart < moveTicks(s.animId);
	}

	/** How much of it is off his body, 0 (worn) to 1 (all in his hand). {@code time} = game time with the partial tick. */
	public static float out(GhostRiderState s, double time) {
		if (s.chainHold == 0L) {
			return 0f;
		}
		if (s.chainHold == IN_USE || time < s.chainHold) {
			return s.chainFrom + (1f - s.chainFrom) * smooth((float) (time - s.chainAt) / GRAB_TICKS);
		}
		return 1f - smooth((float) (time - s.chainHold) / WRAP_TICKS);
	}

	/** Ticks into winding it back on, or -1. */
	public static float wrapping(GhostRiderState s, double time) {
		return s.chainHold > 0L && time >= s.chainHold && time < s.chainHold + WRAP_TICKS ? (float) (time - s.chainHold) : -1f;
	}

	private static float smooth(float t) {
		t = Math.max(0f, Math.min(1f, t));
		return t * t * (3f - 2f * t);
	}

	/** On every save: a chain move that has just begun takes it off his body, from wherever it is by then. */
	static void onSave(GhostRiderState n, long now) {
		if (n.chainHold != IN_USE && n.hasPower && inUse(n, now)) {
			n.chainFrom = out(n, now);
			n.chainAt = now;
			n.chainHold = IN_USE;
		}
	}

	/** Once a tick: starts the three seconds as a move ends, and forgets it once it is back on. True if {@code s} should be changed. */
	static boolean due(GhostRiderState s, long now) {
		return s.chainHold == IN_USE && !inUse(s, now) || s.chainHold > 0L && (now >= s.chainHold + WRAP_TICKS || s.chainHold > now + HOLD_TICKS);
	}

	static void advance(GhostRiderState n, long now) {
		if (n.chainHold == IN_USE) {
			n.chainHold = now + HOLD_TICKS;
		} else {
			n.clearChain();
		}
	}
}
