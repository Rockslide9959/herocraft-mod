package com.projecthero.mod.client.luffy;

import static com.projecthero.mod.client.mutation.MutationPose.AIM;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.client.mutation.MutationPose;

/**
 * v0.18.7 rework (user: "the animations for all the moves suck for luffy"): Luffy's move poses, in the shared mutation pose library
 * (the server plays {@code luffy.<id>} through {@code MutationVisuals.play}, so every viewer sees the same frames on the game clock).
 * Each blow reads in four beats: the <b>wind-up</b> (the arm drawn back, the body turned away; Gear 3 blows the limb up first), the
 * <b>extend</b> (the arm marked {@link MutationPose#AIM}; once the limb is out the Elasticity renderer points it at the exact point it
 * hits), the <b>impact</b> held a beat, and the <b>snap-back</b> to rest. Punches and palms come in one variant per wind-up length
 * ({@code .w2} .. {@code .w10}), matching {@code LuffyKit.windOf}, so the strike frame lands on the server's hit tick.
 *
 * <p>Channels: {rArmX, rArmY, rArmZ, lArmX, lArmY, lArmZ, bodyX, bodyY, rLegX, lLegX, headX}.
 */
public final class LuffyPoses {
	private static final float[] Z = new float[11];

	private LuffyPoses() {
	}

	private static float[] p(float rX, float rY, float rZ, float lX, float lY, float lZ, float bX, float bY, float rL, float lL, float h) {
		return new float[] { rX, rY, rZ, lX, lY, lZ, bX, bY, rL, lL, h };
	}

	private static float[] at(float tick, float[] pose) {
		float[] f = new float[12];
		f[0] = tick;
		System.arraycopy(pose, 0, f, 1, 11);
		return f;
	}

	private static void one(String id, float[]... frames) {
		MutationPose.register("luffy." + id, frames);
	}

	/** wind-up -> strike: rest, the wind-up pose held to {@code w}, the strike at {@code w + 2}, held, back to rest. */
	private static void blow(String id, int w, float[] wind, float[] strike, int hold) {
		one(id + ".w" + w, at(0, Z), at(Math.max(1, w - 1), wind), at(w, wind), at(w + 2, strike), at(w + 2 + hold, strike), at(w + 8 + hold, Z));
	}

	public static void register() {
		// ---- punches (R / G / tap Z...): the right arm drawn back, the body turned away, then a lunge as it shoots out
		float[] pistolWind = p(0.9f, 0.5f, 0.15f, -1.1f, 0.3f, 0f, 0.05f, 0.65f, 0.2f, -0.2f, 0f);
		float[] pistol = p(AIM, AIM, 0f, 0.5f, 0.2f, -0.15f, 0.15f, -0.5f, -0.45f, 0.35f, 0f);
		// the Rifle: the arm twisted round and round first
		float[] rifleWind = p(1.25f, 0.9f, 0.7f, -0.9f, 0.3f, 0f, 0.05f, 1.05f, 0.2f, -0.2f, 0f);
		float[] rifle = p(AIM, AIM, 0f, 0.55f, 0.25f, -0.2f, 0.2f, -0.75f, -0.5f, 0.4f, 0f);
		// a kick: the knee comes up, arms out for balance (the stretched leg is aimed at its target by the renderer)
		float[] kickWind = p(-0.3f, 0f, 0.6f, -0.3f, 0f, -0.6f, -0.15f, 0f, -1.2f, 0.1f, 0f);
		float[] kick = p(0.3f, 0f, 0.5f, 0.3f, 0f, -0.5f, -0.25f, 0f, -1.4f, 0.15f, 0f);
		float[] stampWind = p(-0.5f, 0f, 0.7f, -0.5f, 0f, -0.7f, -0.3f, 0f, -1.5f, 0.2f, -0.1f);
		float[] stamp = p(0.2f, 0f, 0.6f, 0.2f, 0f, -0.6f, -0.35f, 0f, -1.4f, 0.25f, -0.1f);
		// Gear 3: the thumb bitten and the arm blown up (a breath into it), then drawn back high
		for (int w : new int[] { 2, 3, 5, 7 }) {
			blow("pistol", w, pistolWind, pistol, 8);
			blow("rifle", w, rifleWind, rifle, 8);
			blow("kick", w, kickWind, kick, 8);
			blow("stamp", w, stampWind, stamp, 8);
		}
		float[] blowUp = p(-2.1f, -0.6f, 0.3f, -0.6f, 0.2f, -0.2f, 0.1f, 0.3f, 0.1f, -0.1f, 0.15f);
		float[] giantWind = p(1.0f, 0.4f, 0.3f, -1.0f, 0.2f, 0f, -0.1f, 0.6f, 0.3f, -0.3f, -0.1f);
		float[] giant = p(AIM, AIM, 0f, 0.6f, 0.2f, -0.3f, 0.3f, -0.55f, -0.6f, 0.5f, 0f);
		for (int w : new int[] { 2, 3, 5, 7 }) {
			one("giant_punch.w" + w, at(0, Z), at(Math.max(1, w - 4), blowUp), at(Math.max(1.5f, w - 1), giantWind), at(w, giantWind),
					at(w + 2, giant), at(w + 12, giant), at(w + 19, Z));
		}

		// ---- both palms (hold G): both arms thrown far back behind him, then a forward lunge with both
		float[] bazookaWind = p(1.4f, -0.45f, 0.3f, 1.4f, 0.45f, -0.3f, -0.2f, 0f, 0.3f, -0.3f, 0f);
		float[] bazooka = p(AIM, AIM, 0f, AIM, AIM, 0f, 0.35f, 0f, -0.55f, 0.5f, 0f);
		for (int w : new int[] { 5, 6, 8, 10 }) {
			blow("bazooka", w, bazookaWind, bazooka, 8);
		}
		one("bazooka_hit", at(0, Z), at(2, bazooka), at(10, bazooka), at(15, Z));

		// ---- the gatlings: fists drawn back, then the two arms pump out of step (the renderer jabs each to a point)
		List<float[]> gat = new ArrayList<>();
		gat.add(at(0, Z));
		gat.add(at(3, p(0.9f, 0.3f, 0.1f, 0.9f, -0.3f, -0.1f, 0.1f, 0f, -0.3f, 0.3f, 0f)));
		for (int t = 4; t <= 16; t += 2) {
			boolean a = (t / 2) % 2 == 0;
			gat.add(at(t, a ? p(AIM, AIM, 0f, -1.2f, 0.3f, 0f, 0.2f, -0.35f, -0.3f, 0.3f, 0f)
					: p(-1.2f, -0.3f, 0f, AIM, AIM, 0f, 0.2f, 0.35f, 0.3f, -0.3f, 0f)));
		}
		gat.add(at(21, Z));
		one("gatling", gat.toArray(new float[0][]));
		List<float[]> gk = new ArrayList<>();
		gk.add(at(0, Z));
		gk.add(at(3, kickWind));
		for (int t = 4; t <= 16; t += 2) {
			gk.add(at(t, p(-0.3f, 0f, 0.6f, -0.3f, 0f, -0.6f, -0.3f, 0f, (t / 2) % 2 == 0 ? -1.5f : -0.4f, 0.15f, 0f)));
		}
		gk.add(at(21, Z));
		one("gatling_kick", gk.toArray(new float[0][]));
		List<float[]> storm = new ArrayList<>();
		storm.add(at(0, Z));
		storm.add(at(2, p(0.9f, 0.3f, 0.1f, 0.9f, -0.3f, -0.1f, 0.1f, 0f, -0.4f, 0.4f, 0f)));
		for (int t = 3; t <= 34; t++) {
			boolean a = t % 2 == 0;
			storm.add(at(t, a ? p(AIM, AIM, 0f, -1.0f, 0.3f, 0f, 0.25f, -0.3f, -0.4f, 0.4f, 0f)
					: p(-1.0f, -0.3f, 0f, AIM, AIM, 0f, 0.25f, 0.3f, -0.4f, 0.4f, 0f)));
		}
		storm.add(at(39, Z));
		one("storm", storm.toArray(new float[0][]));

		// ---- the Whip: arms out wide, the body swung round with the leg
		one("whip", at(0, Z), at(2, p(-0.2f, 0f, 1.0f, -0.2f, 0f, -1.0f, -0.1f, 0.9f, 0f, 0.2f, 0f)),
				at(8, p(-0.2f, 0f, 1.0f, -0.2f, 0f, -1.0f, -0.1f, -1.2f, 0f, 0.2f, 0f)), at(14, Z));

		// ---- the slams: the limb up high through the wind-up (held there by the renderer), the body arched back, then down
		for (int w : new int[] { 10, 13, 16, 19 }) {
			float[] up = p(0f, 0f, 0f, -0.6f, 0.2f, -0.3f, -0.3f, 0.2f, 0.2f, -0.2f, -0.35f);
			float[] down = p(AIM, AIM, 0f, 0.5f, 0.2f, -0.3f, 0.45f, -0.2f, -0.5f, 0.5f, 0.2f);
			one("slam.w" + w, at(0, Z), at(3, up), at(w - 1, up), at(w + 1, down), at(w + 8, down), at(w + 14, Z));
			float[] legUp = p(0.6f, 0f, 0.5f, 0.6f, 0f, -0.5f, -0.3f, 0f, 0f, 0.15f, -0.2f);
			float[] legDown = p(-0.4f, 0f, 0.4f, -0.4f, 0f, -0.4f, 0.35f, 0f, 0f, 0.3f, 0.2f);
			one("axe.w" + w, at(0, Z), at(3, legUp), at(w - 1, legUp), at(w + 1, legDown), at(w + 8, legDown), at(w + 14, Z));
		}

		// ---- grabs and movement
		float[] grab = p(AIM, AIM, 0f, AIM, AIM, 0f, 0.15f, 0f, -0.2f, 0.2f, 0f);
		one("rocket", at(0, Z), at(2, p(0.7f, 0.2f, 0f, 0.7f, -0.2f, 0f, -0.1f, 0f, 0.2f, -0.2f, 0f)), at(4, grab), at(14, p(AIM, AIM, 0f, AIM, AIM, 0f,
				0.5f, 0f, 0.4f, 0.6f, 0f)), at(20, Z));
		one("swing", at(0, Z), at(2, p(AIM, AIM, 0f, -0.4f, 0f, -0.8f, 0.1f, 0f, -0.6f, -0.9f, 0f)),
				at(16, p(AIM, AIM, 0f, -0.4f, 0f, -0.8f, 0.1f, 0f, -0.6f, -0.9f, 0f)), at(21, Z));
		one("blink", at(0, Z), at(1, p(0.8f, 0f, 0.2f, 0.8f, 0f, -0.2f, 0.55f, 0f, -0.7f, 0.5f, 0.2f)),
				at(5, p(0.8f, 0f, 0.2f, 0.8f, 0f, -0.2f, 0.55f, 0f, -0.7f, 0.5f, 0.2f)), at(9, Z));
		float[] crouch = p(0.5f, 0f, 0.3f, 0.5f, 0f, -0.3f, 0.4f, 0f, -0.8f, -0.8f, 0.2f);
		float[] reach = p(-2.8f, 0f, 0.3f, -2.8f, 0f, -0.3f, -0.1f, 0f, 0.3f, 0.3f, -0.2f);
		one("leap", at(0, Z), at(2, crouch), at(5, reach), at(18, reach), at(24, Z));
		float[] tuck = p(-1.2f, 0f, 0.3f, -1.2f, 0f, -0.3f, 0.6f, 0f, -1.0f, -1.0f, 0.4f);
		one("roll", at(0, Z), at(2, tuck), at(15, tuck), at(19, Z));
		float[] slither = p(-1.5f, 0f, 0.1f, -1.5f, 0f, -0.1f, 0.6f, 0f, 0.2f, -0.2f, 0.3f);
		one("slither", at(0, Z), at(2, slither), at(12, slither), at(16, Z));
		one("dodge_right", at(0, Z), at(2, p(-0.4f, 0f, 0.9f, 0.3f, 0f, -0.2f, 0.25f, 0.6f, -0.3f, 0.4f, 0f)),
				at(10, p(-0.4f, 0f, 0.9f, 0.3f, 0f, -0.2f, 0.25f, 0.6f, -0.3f, 0.4f, 0f)), at(15, Z));
		one("dodge_left", at(0, Z), at(2, p(0.3f, 0f, 0.2f, -0.4f, 0f, -0.9f, 0.25f, -0.6f, 0.4f, -0.3f, 0f)),
				at(10, p(0.3f, 0f, 0.2f, -0.4f, 0f, -0.9f, 0.25f, -0.6f, 0.4f, -0.3f, 0f)), at(15, Z));

		// ---- stances (as long as they last)
		float[] balloon = p(-0.3f, 0f, 1.3f, -0.3f, 0f, -1.3f, -0.12f, 0f, -0.25f, 0.25f, -0.1f);
		one("balloon", at(0, Z), at(3, balloon), at(80, balloon), at(84, Z));
		float[] absorb = p(-0.9f, -0.6f, 0f, -0.9f, 0.6f, 0f, 0.1f, 0f, 0f, 0f, 0.1f);
		one("absorb", at(0, Z), at(3, absorb), at(80, absorb), at(84, Z));
		float[] brace = p(-0.3f, 0f, 0.5f, -0.3f, 0f, -0.5f, 0.2f, 0f, -0.4f, 0.4f, 0.1f);
		one("brace", at(0, Z), at(3, brace), at(100, brace), at(104, Z));

		// ---- Gear 5
		float[] dig = p(AIM, AIM, 0f, AIM, AIM, 0f, 0.7f, 0f, -0.3f, 0.3f, 0.3f);
		float[] heave = p(AIM, AIM, 0f, AIM, AIM, 0f, -0.3f, 0f, -0.3f, 0.3f, -0.3f);
		float[] fling = p(AIM, AIM, 0f, AIM, AIM, 0f, 0.5f, 0f, -0.5f, 0.5f, 0.2f);
		one("ground_grab", at(0, Z), at(3, dig), at(8, dig), at(12, heave), at(19, heave), at(21, fling), at(26, fling), at(31, Z));
		float[] catchBolt = p(AIM, AIM, 0f, -0.4f, 0f, -0.7f, -0.2f, 0.3f, 0.2f, -0.2f, -0.4f);
		float[] throwBolt = p(AIM, AIM, 0f, 0.5f, 0.2f, -0.3f, 0.3f, -0.6f, -0.5f, 0.4f, 0f);
		one("lightning_grab", at(0, Z), at(3, catchBolt), at(9, catchBolt), at(11, throwBolt), at(20, throwBolt), at(26, Z));
	}
}
