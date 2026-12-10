package com.projecthero.mod.stand;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.stand.StandClips.Clip;
import com.projecthero.mod.stand.data.StandState;

import net.minecraft.util.Mth;

import static com.projecthero.mod.stand.StandClips.AIM_L;
import static com.projecthero.mod.stand.StandClips.AIM_R;
import static com.projecthero.mod.stand.StandClips.BODY;
import static com.projecthero.mod.stand.StandClips.FWD;
import static com.projecthero.mod.stand.StandClips.HEAD;
import static com.projecthero.mod.stand.StandClips.LA;
import static com.projecthero.mod.stand.StandClips.LEAN;
import static com.projecthero.mod.stand.StandClips.LL;
import static com.projecthero.mod.stand.StandClips.N;
import static com.projecthero.mod.stand.StandClips.RA;
import static com.projecthero.mod.stand.StandClips.RL;
import static com.projecthero.mod.stand.StandClips.ROLL;
import static com.projecthero.mod.stand.StandClips.SIDE;
import static com.projecthero.mod.stand.StandClips.TWIST;
import static com.projecthero.mod.stand.StandClips.UP;

/**
 * v0.18.2 (user: "act 4 is kinda fine but it needs to be animated better like the world and star platinum"): Tusk Act 4's body language,
 * in Star Platinum's own pose format ({@link StandClips}), put on his blocky mesh by the client's {@code Act4Render}. His head sits in his
 * chest and sticks out of it, so his fists work wider and further out than Star Platinum's ({@link #problem}).
 *
 * <p>Where a move lands its blow the clip has a key at that tick ({@code TuskAct4}'s timings), held for a couple of ticks: the hit pause.
 */
public final class TuskClips {
	/** When each move's blow lands, ticks after the press ({@code TuskAct4} uses the same numbers). */
	public static final int INFINITE_HIT = 8, RIPPER_HIT = 10, STORM_UP = 14, STORM_GAP = 3, HOLES_FIRST = 10, HOLES_GAP = 4, HOLES = 6, TEAR_GRAB = 16,
			COUNTER_TICKS = 20;

	/** Where he does it: at his user's side, right in front, or in front and a step aside (so his user sees past him). */
	public static final int BESIDE = 0, FRONT = 1, ASIDE = 2;

	private TuskClips() {
	}

	private static float[] pose(java.util.function.Consumer<Clip> fn) {
		Clip c = new Clip(new float[N]);
		fn.accept(c);
		return c.keys[0];
	}

	/** At his user's side: tall, arms hanging loose and wide, the weight on one leg. {@link #idle} moves it. */
	public static final float[] REST = pose(p -> {
		p.ra(-0.06f, 0f, 0.2f, 0.28f).la(-0.02f, 0f, -0.2f, 0.22f);
		p.rl(-0.16f, 0.05f, 0.05f, 0.3f).ll(0.05f, -0.04f, -0.05f, 0.12f);
	});

	/** In front, between blows: a boxer's guard, wide enough to clear his head, coiled low. */
	public static final float[] STANCE = pose(p -> {
		p.ra(-0.72f, -0.02f, 0.2f, 1.35f).la(-1.0f, 0.1f, -0.2f, 1.1f);
		p.rl(-0.35f, 0.1f, 0.1f, 0.85f).ll(0.3f, -0.1f, -0.1f, 0.5f);
		p.body(0.14f, 0.2f, 0f).lean(0.08f, 0f, 0f).go(0f, -0.06f, 0f);
	});

	/** A straight right off the back foot: cocked, snapped out, held a moment on the target, then the shoulder rolls through. */
	private static final Clip JAB_R = new Clip(STANCE)
			.at(1.4f).ra(-0.4f, -0.15f, 0.3f, 1.7f).la(-1.05f, 0f, -0.2f, 0.9f).body(0.06f, 0.55f, 0.05f).lean(0f, 0f, 0.1f).go(-0.08f, -0.08f, 0f)
			.at(3f).snap().ra(-1.64f, 0.62f, 0f, 0f).la(-0.35f, 0.2f, -0.3f, 1.6f).body(0.26f, -0.7f, -0.06f).head(0f, 0.35f)
			.rl(0.35f, 0.08f, 0.08f, 0.55f).ll(-0.5f, -0.08f, -0.08f, 0.85f).lean(0.24f, 0f, -0.12f).go(0.45f, -0.04f, 0f).aim(1f, 0f)
			.at(4.5f)
			.at(6f).ra(-1.2f, 0.75f, 0f, 0.35f).body(0.3f, -0.8f, -0.08f).go(0.4f, -0.06f, 0f)
			.at(10f, STANCE);

	private static final Clip JAB_L = StandClips.mirror(JAB_R);

	/** The third blow and the barrage's last: a long overhand right, the whole body thrown after it. */
	private static final Clip HEAVY = new Clip(STANCE)
			.at(3f).ra(0.75f, -0.2f, 0.6f, 1.6f).la(-1.35f, -0.35f, -0.15f, 0.35f).body(-0.1f, 0.85f, 0.1f).head(0f, -0.4f)
			.rl(0.3f, 0.1f, 0.12f, 0.9f).ll(-0.7f, -0.1f, -0.1f, 0.9f).lean(-0.16f, 0f, 0.25f).go(-0.25f, 0.08f, 0f)
			.at(5f).snap().ra(-1.82f, 0.85f, 0f, 0f).la(0.6f, 0.3f, -0.45f, 1.3f).body(0.36f, -0.9f, -0.1f).head(0f, 0.4f)
			.rl(0.75f, 0.06f, 0.1f, 0.35f).ll(-1.05f, -0.06f, -0.1f, 1.25f).lean(0.4f, 0f, -0.3f).go(0.85f, -0.1f, 0f).aim(1f, 0f)
			.at(7.5f)
			.at(10f).ra(-0.85f, 0.9f, 0f, 0.5f).body(0.5f, -1.05f, -0.12f).go(0.8f, -0.14f, 0f).aim(0.4f, 0f)
			.at(16f, STANCE);

	/** Infinite Punch: he sinks and coils right round his fist, trembles, then everything he has goes through it. */
	private static final Clip INFINITE = new Clip(STANCE)
			.at(4f).ra(0.9f, -0.45f, 0.5f, 1.75f).la(-1.35f, -0.65f, -0.1f, 0.25f).body(0.1f, 1.1f, 0.1f).head(0f, -0.6f)
			.rl(0.1f, 0.2f, 0.15f, 1.4f).ll(-1.0f, -0.15f, -0.12f, 1.35f).lean(-0.1f, 0f, 0.55f).go(-0.45f, -0.28f, 0f)
			.at(6.6f).ra(1.0f, -0.5f, 0.55f, 1.85f).body(0.12f, 1.2f, 0.12f).lean(-0.14f, 0f, 0.7f).go(-0.55f, -0.32f, 0f)
			.at(INFINITE_HIT).snap().ra(-1.9f, 1.0f, 0f, 0f).la(0.85f, 0.4f, -0.5f, 1.1f).body(0.34f, -1.05f, -0.1f).head(0f, 0.5f)
			.rl(0.95f, 0.05f, 0.12f, 0.15f).ll(-1.2f, -0.06f, -0.1f, 1.45f).lean(0.46f, 0f, -0.4f).go(1.2f, -0.12f, 0f).aim(1f, 0f)
			.at(12.5f)
			.at(15f).ra(-1.0f, 1.1f, 0f, 0.3f).la(0.6f, 0.3f, -0.6f, 0.9f).body(0.55f, -1.2f, -0.12f).lean(0.42f, 0f, -0.6f).go(1.15f, -0.2f, 0f).aim(0.3f, 0f)
			.at(24f, STANCE);

	/** Golden Ripper: up on his toes with the fist over his head, hangs there, then drops on one knee behind it. */
	private static final Clip RIPPER = new Clip(STANCE)
			.at(5f).ra(-2.75f, -0.1f, -0.4f, 0.9f).la(-1.25f, -0.2f, -0.25f, 0.3f).body(-0.28f, 0.45f, 0f).head(0.25f, -0.2f)
			.rl(0.2f, 0.05f, 0.06f, 0.9f).ll(0.05f, -0.05f, -0.06f, 0.4f).lean(-0.18f, 0f, 0f).go(-0.1f, 0.55f, 0f)
			.at(8f).ra(-2.9f, -0.1f, -0.4f, 1.15f).body(-0.34f, 0.55f, 0f).lean(-0.22f, 0f, 0f).go(-0.15f, 0.62f, 0f)
			.at(RIPPER_HIT).snap().ra(-0.12f, 0.5f, 0.05f, 0f).la(0.75f, 0.2f, -0.65f, 0.4f).body(0.95f, -0.6f, 0f).head(-0.45f, 0.2f)
			.rl(0.2f, 0.05f, 0.12f, 1.75f).ll(-1.5f, -0.1f, -0.12f, 1.5f).lean(0.2f, 0f, 0f).go(0.2f, -0.45f, 0f)
			.at(18f)
			.at(27f, STANCE);

	/** Ten-Nail Storm: he opens his arms over the ring of nails, then sends them off with a flick each. */
	private static final Clip STORM = new Clip(REST)
			.at(4f).ra(-0.4f, 0f, 0.35f, 1.3f).la(-0.4f, 0f, -0.35f, 1.3f).body(0.28f, 0f, 0f).head(0.2f, 0f).rl(-0.5f, 0.05f, 0.06f, 0.9f).ll(-0.2f, -0.05f, -0.06f, 0.6f)
			.go(0f, -0.15f, 0f)
			.at(STORM_UP - 4f).ra(-1.1f, 0f, 1.45f, 0.35f).la(-1.1f, 0f, -1.45f, 0.35f).body(-0.26f, 0f, 0f).head(-0.3f, 0f).rl(-0.3f, 0.06f, 0.1f, 0.7f)
			.ll(0.12f, -0.06f, -0.1f, 0.35f).lean(-0.06f, 0f, 0f).go(0f, 0.22f, 0f)
			.at(STORM_UP - 1f)
			.at(STORM_UP).snap().ra(-1.4f, 0.1f, 0.05f, 0.1f).la(-0.9f, 0f, -1.35f, 0.6f).body(0.1f, -0.35f, 0f).head(0f, 0.15f).lean(0.1f, 0f, 0f).go(0.1f, 0.16f, 0f).aim(1f, 0f)
			.at(STORM_UP + 10f * STORM_GAP)
			.at(STORM_UP + 10f * STORM_GAP + 8f, REST);

	/** Wormhole Barrage: both fists drawn back, then six punches into the holes in front of him, the last the longest. */
	private static final Clip HOLE_FISTS = holeFists();

	private static Clip holeFists() {
		Clip c = new Clip(STANCE)
				.at(5f).ra(0.5f, -0.2f, 0.45f, 1.8f).la(0.5f, 0.2f, -0.45f, 1.8f).body(-0.16f, 0f, 0f).head(0.1f, 0f).rl(-0.5f, 0.1f, 0.12f, 1.0f)
				.ll(0.1f, -0.1f, -0.12f, 0.6f).lean(-0.12f, 0f, 0f).go(-0.15f, 0.05f, 0f)
				.at(HOLES_FIRST - 2f);
		for (int i = 0; i < HOLES; i++) {
			float s = i % 2 == 0 ? 1f : -1f, big = i == HOLES - 1 ? 1.4f : 1f;
			float[] in = { -1.62f, 0.5f * s, 0f, 0f }, back = { 0.1f, 0.15f * s, -0.4f * s, 1.75f };
			c.at(HOLES_FIRST + i * HOLES_GAP).snap().set(s > 0 ? RA : LA, in).set(s > 0 ? LA : RA, back).body(0.24f * big, -0.62f * s * big, -0.05f * s)
					.head(0f, 0.3f * s).lean(0.18f * big, 0f, -0.1f * s).go(0.28f * big, 0f, 0f)
					.rl(s > 0 ? 0.35f : -0.45f, 0.08f, 0.1f, 0.7f).ll(s > 0 ? -0.45f : 0.35f, -0.08f, -0.1f, 0.7f);
			c.at(HOLES_FIRST + i * HOLES_GAP + (i == HOLES - 1 ? 5f : 1.6f));
		}
		return c.at(HOLES_FIRST + HOLES * HOLES_GAP + 9f, STANCE);
	}

	/** Dimension Tear: fingers into thin air, ripped apart; an arm through up to the shoulder; and the whole body hauls it back out. */
	private static final Clip TEAR = new Clip(STANCE)
			.at(4f).ra(-1.5f, -0.1f, 0f, 0.35f).la(-1.5f, 0.1f, 0f, 0.35f).body(0.2f, 0f, 0f).lean(0.12f, 0f, 0f).go(0.12f, 0f, 0f).head(0f, 0f)
			.at(6f).ra(-1.6f, -0.14f, 0f, 0.2f).la(-1.6f, 0.14f, 0f, 0.2f).body(0.24f, 0f, 0f)
			.at(9f).snap().ra(-1.25f, 0.2f, 1.3f, 0.75f).la(-1.25f, -0.2f, -1.3f, 0.75f).body(-0.3f, 0f, 0f).head(-0.15f, 0f).rl(-0.5f, 0.1f, 0.16f, 0.9f)
			.ll(0.25f, -0.1f, -0.16f, 0.5f).lean(-0.1f, 0f, 0f).go(-0.05f, 0.1f, 0f)
			.at(11f)
			.at(13f).snap().ra(-1.78f, 0.9f, 0f, 0f).la(-0.2f, -0.1f, -1.0f, 0.7f).body(0.34f, -0.95f, 0f).head(0f, 0.45f).rl(0.6f, 0.06f, 0.1f, 0.4f)
			.ll(-0.9f, -0.06f, -0.1f, 1.1f).lean(0.32f, 0f, -0.25f).go(0.6f, -0.05f, 0f)
			.at(TEAR_GRAB - 1f)
			.at(TEAR_GRAB + 2f).snap().ra(0.35f, -0.3f, 0.55f, 1.5f).la(-1.0f, 0f, -0.5f, 0.7f).body(-0.3f, 0.95f, 0.08f).head(0.05f, -0.4f)
			.rl(-0.2f, 0.12f, 0.14f, 0.9f).ll(-0.55f, -0.1f, -0.12f, 0.6f).lean(-0.28f, 0f, 0.55f).go(-0.45f, -0.06f, 0f)
			.at(TEAR_GRAB + 6f)
			.at(TEAR_GRAB + 13f, STANCE);

	/** Spin Counter: both fists thrown out in front of him like a wall, knees bent. */
	public static final float[] GUARD = pose(p -> {
		p.ra(-1.38f, 0f, 0.12f, 0.42f).la(-1.62f, 0f, -0.12f, 0.2f).rl(-0.65f, 0.14f, 0.14f, 1.15f).ll(0.1f, -0.14f, -0.14f, 0.75f);
		p.body(0.2f, 0f, 0f).lean(0.06f, 0f, 0f).go(0f, -0.16f, 0f);
	});

	private static final Clip COUNTER = new Clip(STANCE)
			.at(2.5f, GUARD).snap()
			.at(COUNTER_TICKS)
			.at(COUNTER_TICKS + 7f, STANCE);

	/** It worked: once right round on his heel, the back of his fist leading. */
	private static final Clip COUNTER_HIT = new Clip(GUARD)
			.at(1.5f).ra(-1.4f, 0.3f, 0.1f, 0.4f).body(0.15f, -0.7f, 0f).lean(0.05f, 0f, -0.3f)
			.at(9f).snap().ra(-1.4f, 0.2f, 1.35f, 0.05f).la(0.3f, 0.1f, -0.8f, 0.9f).body(0.1f, 0.5f, 0f).rl(0.25f, 0.1f, 0.25f, 0.5f).ll(-0.35f, -0.1f, -0.12f, 0.7f)
			.lean(0.05f, 0.1f, -Mth.TWO_PI).go(0.3f, 0f, 0f)
			.at(12f)
			.at(19f, STANCE).lean(0.08f, 0f, -Mth.TWO_PI);

	/** A nail leaves his user's finger: he points with it. */
	private static final Clip POINT = new Clip(REST)
			.at(2f).snap().ra(-1.45f, 0.1f, 0.02f, 0.02f).la(0.1f, 0f, -0.25f, 0.5f).body(0.04f, -0.25f, 0f).head(0f, 0.12f).aim(1f, 0f)
			.at(3f).ra(-1.62f, 0.1f, 0.02f, 0.3f).body(-0.04f, -0.2f, 0f)
			.at(7f).ra(-1.45f, 0.1f, 0.02f, 0.06f)
			.at(14f, REST);

	/** Golden Spin: he winds up his whole body behind the nail and lets it go with him. */
	private static final Clip SPIN = new Clip(REST)
			.at(5f).ra(0.2f, -0.2f, 0.5f, 1.7f).la(-1.3f, -0.3f, -0.1f, 0.2f).body(-0.1f, 0.8f, 0f).head(0f, -0.4f).rl(-0.4f, 0.1f, 0.1f, 0.8f).ll(0.2f, -0.1f, -0.1f, 0.4f)
			.lean(-0.1f, 0f, 0.2f).go(-0.1f, 0.1f, 0f).aim(0f, 1f)
			.at(TuskMoves.FOCUS_CHARGE - 0.5f)
			.at(TuskMoves.FOCUS_CHARGE + 1f).snap().ra(-1.45f, 0.55f, 0f, 0f).la(0.5f, 0.2f, -0.4f, 1.0f).body(0.22f, -0.6f, 0f).head(0f, 0.3f).lean(0.22f, 0f, 0f).go(0.25f, 0.05f, 0f).aim(1f, 0f)
			.at(16f)
			.at(24f, REST);

	/** Out of his user: unrolls from a ball, throws his arms open so the dress flies, and settles. */
	private static final Clip SUMMON = new Clip(REST)
			.ra(-0.8f, 0f, 0.4f, 1.0f).la(-0.8f, 0f, -0.4f, 1.0f).rl(-1.5f, 0.08f, 0.1f, 2.0f).ll(-1.5f, -0.08f, -0.1f, 2.0f).body(0.7f, 0f, 0f).head(0.3f, 0f).go(0f, -0.35f, 0f)
			.at(8f).snap().ra(-0.5f, 0f, 1.25f, 0.2f).la(-0.5f, 0f, -1.25f, 0.2f).rl(-0.45f, 0.05f, 0.1f, 0.8f).ll(0.15f, -0.05f, -0.1f, 0.2f).body(-0.28f, 0f, 0f).head(-0.3f, 0f)
			.go(0f, 0.28f, 0f)
			.at(11f)
			.at(17f).ra(-0.1f, 0f, 0.3f, 0.5f).la(-0.1f, 0f, -0.3f, 0.5f).rl(-0.4f, 0.05f, 0.06f, 0.75f).ll(-0.25f, -0.04f, -0.05f, 0.6f).body(0.12f, 0f, 0f).head(0.1f, 0f).go(0f, -0.08f, 0f)
			.at(23f, REST);

	private static final Clip DISMISS = new Clip(REST)
			.at(3f).ra(-0.3f, 0f, 0.7f, 0.3f).la(-0.3f, 0f, -0.7f, 0.3f).body(-0.12f, 0f, 0f).go(0f, 0.1f, 0f)
			.at(10f).ra(-0.8f, 0f, 0.4f, 1.0f).la(-0.8f, 0f, -0.4f, 1.0f).rl(-1.5f, 0.08f, 0.1f, 2.0f).ll(-1.5f, -0.08f, -0.1f, 2.0f).body(0.7f, 0f, 0f).head(0.3f, 0f).go(0f, -0.35f, 0f);

	// ---------------------------------------------------------------- v0.18.3 Infinite Rotation (keyed on the scene clock, TuskFinaleLook)

	/** Flying at the victim: fist first, the body laid out behind it. */
	private static final float[] FLIGHT = pose(p -> p.ra(-2.75f, 0.05f, 0.1f, 0.05f).la(0.4f, 0f, -0.2f, 0.3f).rl(0.3f, 0.05f, 0.05f, 0.3f).ll(0.12f, -0.05f, -0.05f, 0.75f)
			.body(0.05f, 0f, 0f).head(-0.55f, 0f).lean(1.2f, 0f, 0f));
	/** The throat in his right hand, bent over it, the left fist cocked, staring down into its face. */
	private static final float[] GRIP = pose(p -> p.ra(-1.15f, 0.28f, 0f, 0.25f).la(-0.55f, -0.3f, -0.4f, 1.75f).rl(-0.45f, 0.1f, 0.1f, 0.8f).ll(0.35f, -0.1f, -0.1f, 0.45f)
			.body(0.3f, 0.15f, 0f).head(0.5f, 0f).lean(0.42f, 0f, 0f).go(0f, -0.18f, 0f));
	/** Down on his haunches with it, ready to heave. */
	private static final float[] CROUCH = pose(p -> p.ra(-0.75f, 0.2f, 0.1f, 0.6f).la(-0.8f, -0.2f, -0.1f, 0.7f).rl(-0.9f, 0.1f, 0.1f, 1.6f).ll(-0.6f, -0.1f, -0.1f, 1.5f)
			.body(0.45f, 0f, 0f).head(0.2f, 0f).lean(0.35f, 0f, 0f).go(0f, -0.45f, 0f));
	/** Both arms flung up: it goes into the sky. */
	private static final float[] HEAVE = pose(p -> p.ra(-2.95f, 0.1f, -0.25f, 0.1f).la(-2.75f, -0.1f, 0.25f, 0.15f).rl(0.15f, 0.05f, 0.05f, 0.2f).ll(-0.25f, -0.05f, -0.05f, 0.35f)
			.body(-0.32f, 0f, 0f).head(-0.55f, 0f).lean(-0.22f, 0f, 0f).go(0f, 0.25f, 0f));
	/** Diving after it, both fists down. */
	private static final float[] DIVE = pose(p -> p.ra(-2.6f, 0.15f, 0.05f, 0.3f).la(-2.6f, -0.15f, -0.05f, 0.3f).rl(0.35f, 0.05f, 0.05f, 0.5f).ll(0.25f, -0.05f, -0.05f, 0.8f)
			.body(0.2f, 0f, 0f).head(-0.3f, 0f).lean(1.55f, 0f, 0f));
	/** The last wind-up: coiled right round his fist over the crater. */
	private static final float[] REAR = pose(p -> p.ra(0.9f, -0.45f, 0.5f, 1.75f).la(-1.35f, -0.65f, -0.1f, 0.25f).rl(0.1f, 0.2f, 0.15f, 1.4f).ll(-1.0f, -0.15f, -0.12f, 1.35f)
			.body(0.1f, 1.1f, 0.1f).head(0.3f, -0.6f).lean(0.35f, 0f, 0.55f).go(-0.45f, -0.1f, 0f));
	/** And through it, straight down. */
	private static final float[] STRIKE = pose(p -> p.ra(-1.9f, 1.0f, 0f, 0f).la(0.85f, 0.4f, -0.5f, 1.1f).rl(0.95f, 0.05f, 0.12f, 0.15f).ll(-1.2f, -0.06f, -0.1f, 1.45f)
			.body(0.34f, -1.05f, -0.1f).head(0.4f, 0.5f).lean(1.0f, 0f, -0.4f).go(0.9f, -0.12f, 0f).aim(1f, 0f));

	private static final Clip FINALE = new Clip(FLIGHT)
			.at(com.projecthero.mod.stand.data.TuskFinaleLook.FLY - 3f, FLIGHT)
			.at(com.projecthero.mod.stand.data.TuskFinaleLook.FLY + 1f, GRIP).snap()
			.at(com.projecthero.mod.stand.data.TuskFinaleLook.THROW, GRIP)
			.at(com.projecthero.mod.stand.data.TuskFinaleLook.THROW + 4f, CROUCH)
			.at(com.projecthero.mod.stand.data.TuskFinaleLook.THROW + 8f, HEAVE).snap()
			.at(com.projecthero.mod.stand.data.TuskFinaleLook.AIR, HEAVE)
			.at(com.projecthero.mod.stand.data.TuskFinaleLook.AIR_END + 2f, DIVE).snap()
			.at(com.projecthero.mod.stand.data.TuskFinaleLook.LAND, DIVE)
			.at(com.projecthero.mod.stand.data.TuskFinaleLook.GROUND_END + 8f, REAR)
			.at(com.projecthero.mod.stand.data.TuskFinaleLook.FINAL - 1f, REAR).set(RA, 1.05f, -0.5f, 0.55f, 1.85f).set(LEAN, 0.45f, 0f, 0.7f)
			.at(com.projecthero.mod.stand.data.TuskFinaleLook.FINAL, STRIKE).snap()
			.at(com.projecthero.mod.stand.data.TuskFinaleLook.FINAL + 10f, STRIKE)
			.at(com.projecthero.mod.stand.data.TuskFinaleLook.END, STANCE);

	/** The fists are a blur in this part of the scene (the barrage arms are drawn). */
	public static boolean finaleRush(float t) {
		return t >= com.projecthero.mod.stand.data.TuskFinaleLook.AIR + 2f && t < com.projecthero.mod.stand.data.TuskFinaleLook.AIR_END
				|| t >= com.projecthero.mod.stand.data.TuskFinaleLook.LAND + 1f && t < com.projecthero.mod.stand.data.TuskFinaleLook.GROUND_END;
	}

	/** Tusk Act 4's pose {@code t} ticks into Infinite Rotation; {@code clock} a running clock in ticks. */
	public static void finale(float t, float clock, float[] out) {
		FINALE.sample(t, out);
		boolean air = t >= com.projecthero.mod.stand.data.TuskFinaleLook.AIR && t < com.projecthero.mod.stand.data.TuskFinaleLook.AIR_END;
		boolean ground = t >= com.projecthero.mod.stand.data.TuskFinaleLook.LAND && t < com.projecthero.mod.stand.data.TuskFinaleLook.GROUND_END;
		if (air || ground) {
			float[] rush = new float[N];
			StandClips.rushing(clock, rush);
			rush[RA + 1] += 0.06f;
			rush[LA + 1] -= 0.06f;
			rush[BODY + 1] *= 1.5f;
			rush[ROLL] = 0.05f * Mth.sin(clock * 1.2f);
			if (ground) { // over it, driving down
				rush[LEAN] = 0.95f;
				rush[BODY] += 0.2f;
				rush[HEAD] = 0.45f;
				rush[FWD] = 0.05f;
			}
			float in = Mth.clamp((t - (air ? com.projecthero.mod.stand.data.TuskFinaleLook.AIR : com.projecthero.mod.stand.data.TuskFinaleLook.LAND)) / 3f, 0f, 1f);
			for (int i = 0; i < N; i++) {
				out[i] = Mth.lerp(in, out[i], rush[i]);
			}
		} else if (t > com.projecthero.mod.stand.data.TuskFinaleLook.GROUND_END + 6f && t < com.projecthero.mod.stand.data.TuskFinaleLook.FINAL) {
			out[RA] += 0.05f * Mth.sin(clock * 5.1f); // the power shaking in his arm
			out[BODY + 1] += 0.03f * Mth.sin(clock * 4.3f);
		} else if (t > com.projecthero.mod.stand.data.TuskFinaleLook.FLY + 8f && t < com.projecthero.mod.stand.data.TuskFinaleLook.THROW) {
			out[HEAD] += 0.04f * Mth.sin(clock * 0.15f); // the stare
			out[UP] += 0.015f * Mth.sin(clock * 0.2f);
		}
	}

	static Clip clip(int animId) {
		return switch (animId) {
			case StandState.ANIM_SUMMON -> SUMMON;
			case StandState.ANIM_DISMISS -> DISMISS;
			case StandState.ANIM_PUNCH_R -> JAB_R;
			case StandState.ANIM_PUNCH_L -> JAB_L;
			case StandState.ANIM_PUNCH_HEAVY, StandState.ANIM_RUSH_FINISH -> HEAVY;
			case StandState.ANIM_TUSK_INFINITE -> INFINITE;
			case StandState.ANIM_TUSK_RIPPER -> RIPPER;
			case StandState.ANIM_TUSK_STORM -> STORM;
			case StandState.ANIM_TUSK_HOLES -> HOLE_FISTS;
			case StandState.ANIM_TUSK_TEAR -> TEAR;
			case StandState.ANIM_TUSK_COUNTER -> COUNTER;
			case StandState.ANIM_TUSK_COUNTER_HIT -> COUNTER_HIT;
			case StandState.ANIM_TUSK_SPIN -> SPIN;
			case StandState.ANIM_FLICK -> POINT;
			default -> null;
		};
	}

	public static float length(int animId) {
		Clip c = clip(animId);
		return c == null ? 0f : c.length();
	}

	/** After a punch he stays out in front this long, fists up, in case another follows. */
	public static final float LINGER = 9f;

	private static float until(int animId) {
		boolean punch = animId == StandState.ANIM_PUNCH_R || animId == StandState.ANIM_PUNCH_L || animId == StandState.ANIM_PUNCH_HEAVY;
		return length(animId) + (punch ? LINGER : 0f);
	}

	/** Where he does what he is doing ({@link #BESIDE}, {@link #FRONT}, {@link #ASIDE}). */
	public static int place(StandState s, float age) {
		if (s.rushing) {
			return FRONT;
		}
		if (age < 0f || age >= until(s.animId)) {
			return BESIDE;
		}
		return switch (s.animId) {
			case StandState.ANIM_PUNCH_R, StandState.ANIM_PUNCH_L, StandState.ANIM_PUNCH_HEAVY, StandState.ANIM_RUSH_FINISH, StandState.ANIM_TUSK_INFINITE,
					StandState.ANIM_TUSK_RIPPER, StandState.ANIM_TUSK_COUNTER, StandState.ANIM_TUSK_COUNTER_HIT -> FRONT;
			case StandState.ANIM_TUSK_HOLES, StandState.ANIM_TUSK_TEAR -> ASIDE;
			default -> BESIDE;
		};
	}

	/** The wanted pose this frame into {@code out}. {@code beating}: off on his own, Golden Spin's fists. {@code t}: a running clock in ticks. */
	public static void target(StandState s, float age, float t, boolean beating, float[] out) {
		Clip one = clip(s.animId);
		if (beating || s.rushing) {
			StandClips.rushing(t, out);
			out[RA + 1] += 0.06f;
			out[LA + 1] -= 0.06f;
			out[BODY + 1] *= 1.5f;
			out[ROLL] = 0.05f * Mth.sin(t * 1.2f);
			return;
		}
		if (one == null || age < 0f || age >= until(s.animId)) {
			idle(t, out);
			return;
		}
		one.sample(Math.min(age, one.length() - 0.01f), out);
		switch (s.animId) {
			case StandState.ANIM_TUSK_INFINITE -> {
				if (age > 3f && age < INFINITE_HIT - 1f) { // the power shaking in his arm
					out[RA] += 0.05f * Mth.sin(t * 5.1f);
					out[BODY + 1] += 0.03f * Mth.sin(t * 4.3f);
				} else if (age >= INFINITE_HIT && age < 12f) { // and through it into the target
					out[FWD] += 0.02f * Mth.sin(t * 7f);
					out[ROLL] += 0.02f * Mth.sin(t * 6.1f);
				}
			}
			case StandState.ANIM_TUSK_RIPPER -> {
				if (age >= RIPPER_HIT && age < 18f) {
					out[UP] += 0.02f * (1f - (age - RIPPER_HIT) / 8f) * Mth.sin(t * 6.3f);
				}
			}
			case StandState.ANIM_TUSK_STORM -> {
				float shot = age - STORM_UP;
				if (shot >= 0f && shot < 10f * STORM_GAP) { // a flick of the hand for each nail
					float x = 1f - (shot % STORM_GAP) / STORM_GAP;
					out[RA] -= 0.28f * x * x;
					out[RA + 3] += 0.45f * x * x;
					out[BODY] -= 0.05f * x * x;
				}
			}
			case StandState.ANIM_TUSK_COUNTER -> {
				if (age < COUNTER_TICKS) {
					float b = Mth.sin(t * 0.55f); // braced, rocking on his knees, the fists turning over each other
					out[RA] += 0.1f * b;
					out[LA] -= 0.1f * b;
					out[BODY + 1] += 0.07f * b;
					out[UP] += 0.02f * Mth.sin(t * 1.1f);
				}
			}
			default -> {
			}
		}
	}

	/**
	 * Nothing to do, but never still: deep slow breaths, the weight going from one leg to the other, the shoulders following, and every
	 * thirteen seconds he lifts a fist, closes it and lets it drop.
	 */
	static void idle(float t, float[] out) {
		System.arraycopy(REST, 0, out, 0, N);
		float b = Mth.sin(t * 0.075f), late = Mth.sin(t * 0.075f - 0.7f);
		out[BODY] += -0.035f * b;
		out[HEAD] += 0.05f * late;
		out[RA + 2] += 0.045f * b;
		out[LA + 2] -= 0.045f * b;
		out[RA + 3] += 0.07f * late;
		out[LA + 3] += 0.07f * Mth.sin(t * 0.075f - 1.1f);
		out[UP] += 0.02f * b;
		// the weight: rests on one side, then over to the other
		float w = Mth.clamp(Mth.sin(t * 0.027f) * 2.2f, -1f, 1f);
		out[SIDE] += 0.05f * w;
		out[ROLL] += 0.035f * w;
		out[BODY + 2] -= 0.06f * w;
		out[BODY + 1] += 0.1f * w;
		out[TWIST] += 0.08f * w;
		float r = 0.5f + 0.5f * w;
		StandClips.lerpTo(out, RL, r, 0.05f, 0.05f, 0.06f, 0.12f);
		StandClips.lerpTo(out, LL, r, -0.2f, -0.05f, -0.06f, 0.36f);
		out[RA] += 0.06f * w;
		out[LA] -= 0.06f * w;
		// the fist
		float f = t % 260f;
		if (f > 190f && f < 246f) {
			float e = Mth.clamp((f - 190f) / 14f, 0f, 1f) * Mth.clamp((246f - f) / 16f, 0f, 1f);
			e = e * e * (3f - 2f * e);
			float squeeze = Mth.clamp((f - 206f) / 6f, 0f, 1f);
			StandClips.lerpTo(out, RA, e, -0.05f, 0f, 0.5f, 1.25f + 0.3f * squeeze);
			out[BODY + 1] += -0.12f * e;
			out[HEAD] += 0.2f * e;
			out[HEAD + 1] += 0.25f * e;
		}
	}

	/** On the move: he leans into it, arms and legs trailing. {@code run} 0-1 forward, {@code rise} -1 falling .. 1 going up. */
	public static void drift(float[] out, float run, float rise, float t) {
		float a = Math.abs(run), k = 0.06f * Mth.sin(t * 0.4f);
		out[LEAN] += 0.42f * run;
		out[HEAD] -= 0.3f * run;
		StandClips.lerpTo(out, RL, a * 0.85f, 0.4f + k, 0.05f, 0.06f, 0.75f);
		StandClips.lerpTo(out, LL, a * 0.85f, 0.2f - k, -0.04f, -0.06f, 0.4f);
		StandClips.lerpTo(out, RA, a * 0.8f, 0.5f * run + k, 0f, 0.26f, 0.5f);
		StandClips.lerpTo(out, LA, a * 0.8f, 0.42f * run - k, 0f, -0.26f, 0.4f);
		float up = Math.max(0f, rise), down = Math.max(0f, -rise);
		out[RL] -= 0.6f * down;
		out[RL + 3] += 0.8f * down;
		out[LL] -= 0.3f * down;
		out[LL + 3] += 0.5f * down;
		out[RA + 2] += 0.7f * down - 0.08f * up;
		out[LA + 2] -= 0.7f * down - 0.08f * up;
	}

	// ---------------------------------------------------------------- nothing through his face

	/** His head (px, y up from his feet, z forward): it sits in his chest and sticks out of it. */
	private static final float HEAD_X = 3f, HEAD_LOW = 17.5f, HEAD_TOP = 26f, HEAD_FRONT = 5.2f;

	/** What is wrong with one pose: a forearm or fist in his head, or (a fist) in his chest; null if nothing. */
	public static String problem(float[] p) {
		for (int side = 0; side < 2; side++) {
			for (float down = 5f; down <= 10f; down += 1f) {
				float[] h = arm(p, side == 0, down);
				if (Math.abs(h[0]) < HEAD_X + 1.6f && h[1] > HEAD_LOW - 1.6f && h[1] < HEAD_TOP + 1.6f && h[2] > 0f && h[2] < HEAD_FRONT + 1.6f
						|| Math.abs(h[0]) < 4f + 1.4f && h[1] > 12f && h[1] < 24f && Math.abs(h[2]) < 2f + 1.4f) {
					return (side == 0 ? "right" : "left") + " arm in him at " + String.format(java.util.Locale.ROOT, "(%.1f, %.1f, %.1f), %.0f px down", h[0], h[1], h[2], down);
				}
			}
		}
		return null;
	}

	/** A point on the middle of an arm, {@code down} px below the shoulder along it, in his chest's own frame (px, y up, z forward). */
	private static float[] arm(float[] p, boolean right, float down) {
		float s = right ? -1f : 1f;
		int a = right ? RA : LA;
		float e = p[a + 3], l = down - 4f;
		// the limb's own frame as on a player's model: y down, forward is -z
		float x = s, y = 4f + l * Mth.cos(e), z = -l * Mth.sin(e);
		float rx = p[a], ry = p[a + 1] + p[BODY + 1], rz = p[a + 2];
		float y1 = y * Mth.cos(rx) - z * Mth.sin(rx), z1 = y * Mth.sin(rx) + z * Mth.cos(rx);
		float x2 = x * Mth.cos(ry) + z1 * Mth.sin(ry), z2 = -x * Mth.sin(ry) + z1 * Mth.cos(ry);
		float x3 = x2 * Mth.cos(rz) - y1 * Mth.sin(rz), y3 = x2 * Mth.sin(rz) + y1 * Mth.cos(rz);
		// y up, z forward; back out of the chest's turn (pitch about the waist, then yaw): the shoulder itself sits still in that frame
		float u = -y3, f = -z2;
		float yaw = p[BODY + 1], pitch = p[BODY], roll = p[BODY + 2];
		float xa = x3 * Mth.cos(roll) - u * Mth.sin(roll), ua = u * Mth.cos(roll) + x3 * Mth.sin(roll);
		float xb = xa * Mth.cos(yaw) + f * Mth.sin(yaw), fb = f * Mth.cos(yaw) - xa * Mth.sin(yaw);
		float uc = ua * Mth.cos(pitch) + fb * Mth.sin(pitch), fc = fb * Mth.cos(pitch) - ua * Mth.sin(pitch);
		return new float[] { s * 5f + xb, 22f + uc, fc };
	}

	/** Every clip a quarter tick at a time, the barrage and the idle: one line per thing wrong. */
	public static List<String> clearanceProblems() {
		List<String> out = new ArrayList<>();
		float[] p = new float[N];
		StandState s = new StandState();
		for (int id = 1; id <= StandState.ANIM_TUSK_SPIN; id++) {
			s.animId = id;
			for (float t = 0f; t < length(id); t += 0.25f) {
				target(s, t, t, false, p);
				String bad = problem(p);
				if (bad != null) {
					out.add("anim " + id + " @" + t + ": " + bad);
				}
			}
		}
		for (float t = 0f; t < 520f; t += 0.37f) {
			idle(t, p);
			String bad = problem(p);
			if (bad == null) {
				drift(p, 1f, 0f, t);
				bad = problem(p);
			}
			if (bad == null) {
				target(s, 0f, t, true, p);
				bad = problem(p);
			}
			if (bad != null) {
				out.add("idle / run / barrage @" + t + ": " + bad);
			}
		}
		return out;
	}
}
