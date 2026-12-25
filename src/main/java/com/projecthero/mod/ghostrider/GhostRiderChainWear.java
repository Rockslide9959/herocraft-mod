package com.projecthero.mod.ghostrider;

import com.projecthero.mod.ghostrider.data.GhostRiderState;

/**
 * v0.18.11 (user: "add a chain model thats wrapped around his torso and make him grab it when he uses his chains moves and make it stay in his
 * hands for a bit after using them and after 3 seconds he wraps it back around his body"): where his one chain is. Worn, grabbed as a chain
 * move begins, in his hands while it runs and {@link #HOLD_TICKS} after it, then wound back on. Three synced fields of
 * {@link GhostRiderState} say it all, so every viewer sees the same chain; only their edges are sent. Looks only: no move waits for it.
 *
 * <p>User: "players with the ghost rider powers shouldnt have the chains when not transformed". The chain is the Spirit's: {@link #there} says
 * how much of it exists. It forges itself round him during the change, burns away with the last flames as he turns back, and a human has none:
 * its moves need all of it ({@link #ready}; user: "Only transformed"). Everything that draws, poses or sounds the chain goes through here.
 */
public final class GhostRiderChainWear {
	/** From his body into his fist (inside the wind-up of the move). */
	public static final int GRAB_TICKS = 3;
	/** It stays in his hands this long after the last chain move ends. */
	public static final int HOLD_TICKS = 60;
	public static final int WRAP_TICKS = 18;
	/** {@link GhostRiderState#chainHold}: a chain move is running. */
	public static final long IN_USE = -1L;
	/** It closes round him from here to there in the change ({@link GhostRiderConfig#changeAge}): on the wrapped leather, before the burst. */
	private static final int FORGE_START = 40, FORGE_END = 88;
	/** And burns away over these ticks of turning back. */
	private static final int BURN_START = 6, BURN_END = GhostRiderConfig.REVERT_TICKS - 2;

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

	/** How much of the chain there is, 0 (a human) to 1 (either Spirit). {@code time} = game time with the partial tick. */
	public static float there(GhostRiderState s, double time) {
		if (!s.hasPower) {
			return 0f;
		}
		double since = time - s.formChangeAt;
		if (s.formChangeAt <= 0L || since < -40) { // (nothing under way, or the clock went back)
			return s.transformed ? 1f : 0f;
		}
		since = Math.max(0, since);
		if (s.transformed) {
			float from = changedWith(s, 0f);
			return s.halfShift ? 1f : from + (1f - from) * smooth((GhostRiderConfig.changeAge(s.half, (float) since) - FORGE_START) / (FORGE_END - FORGE_START));
		}
		return since >= BURN_END ? 0f : changedWith(s, 1f) * (1f - smooth((float) (since - BURN_START) / (BURN_END - BURN_START)));
	}

	/** A Spirit with the whole chain on him: its moves can start. Client-safe. */
	public static boolean ready(GhostRiderState s, long now) {
		return s.transformed && there(s, now) >= 1f;
	}

	/** How much there was as the change began: another one may still have been under way ({@link #change}). */
	private static float changedWith(GhostRiderState s, float usual) {
		return s.chainAt == s.formChangeAt ? s.chainFrom : usual;
	}

	/** He begins to change, either way: it goes on from as much of the chain as {@code before} had, in his hand if it is there. */
	static void change(GhostRiderState n, GhostRiderState before, long now) {
		if (before.chainHold == IN_USE || before.chainHold > now) {
			n.chainHold = now + HOLD_TICKS;
		}
		n.chainAt = now;
		n.chainFrom = there(before, now);
	}

	/** How much of it is off his body, 0 (worn) to 1 (all in his hand). {@code time} = game time with the partial tick. */
	public static float out(GhostRiderState s, double time) {
		if (s.chainHold == 0L) {
			return 0f;
		}
		if (s.chainHold == IN_USE || time < s.chainHold) {
			return s.chainAt == s.formChangeAt ? 1f : s.chainFrom + (1f - s.chainFrom) * smooth((float) (time - s.chainAt) / GRAB_TICKS);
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
		if (n.chainHold != IN_USE && inUse(n, now)) {
			n.chainFrom = out(n, now);
			n.chainAt = now;
			n.chainHold = IN_USE;
		}
	}

	/** Once a tick: starts the three seconds as a move ends, and forgets it once it is back on. True if {@code s} should be changed. */
	static boolean due(GhostRiderState s, long now) {
		return s.chainHold != 0L && there(s, now) <= 0f || s.chainHold == IN_USE && !inUse(s, now) || s.chainHold > 0L && (now >= s.chainHold + WRAP_TICKS || s.chainHold > now + HOLD_TICKS);
	}

	static void advance(GhostRiderState n, long now) {
		if (n.chainHold == IN_USE && there(n, now) > 0f) {
			n.chainHold = now + HOLD_TICKS;
		} else if (n.chainAt == n.formChangeAt) {
			n.chainHold = 0L; // (how much there was as he began to change still counts)
		} else {
			n.clearChain();
		}
	}
}
