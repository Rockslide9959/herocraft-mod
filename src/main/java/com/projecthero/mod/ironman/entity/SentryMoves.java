package com.projecthero.mod.ironman.entity;

import net.minecraft.util.Mth;

/**
 * v0.18.11 (user: the approved step-in and step-out films): how suit and wearer hold themselves through each of the six, as the films have it:
 * key poses on uneven times, and a smooth curve through them that never stops dead. Times are the films' own seconds; {@code IronManSentryEntity}
 * (the suit) and {@code IronManSentryClient} (the wearer) turn the game's ticks into them.
 *
 * <p>Angles in degrees. Limbs: forward, out to the side. Head: up, to the right. Lean: forward. Lift: pixels.
 */
public final class SentryMoves {
	/** Onto somebody from behind; into its open back; caught in the air; out at the front; out at the back; out of it on the move. */
	public static final int BEHIND = 0, WALK_IN = 1, AIR = 2, OUT_FRONT = 3, OUT_BACK = 4, STRIDE = 5;
	public static final int R_ARM = 0, L_ARM = 1, R_LEG = 2, L_LEG = 3, HEAD = 4, LEAN = 5, LIFT = 6;

	private static final float[] NONE = { 0f, 0f, 0f };

	/** [move][channel] = time, value(s), time, value(s)... */
	private static final float[][][] SUIT = {
			{ // BEHIND
					{ 0, -10, 14, .4f, -6, 24, .8f, 24, 48, 1.15f, 16, 70, 1.5f, -16, 66 },
					{ 0, -10, 14, .45f, -6, 24, .85f, 24, 48, 1.2f, 16, 70, 1.55f, -18, 64 },
					{ 0, -14, 3, .6f, -20, 5, .95f, 12, 6, 1.3f, 4, 6, 1.55f, 10, 5 },
					{ 0, -6, 3, .6f, -30, 5, .95f, 4, 6, 1.3f, -4, 6, 1.55f, -4, 5 },
					{ 0, 30, 0, .7f, -8, 0, 1.2f, 0, 0 },
					{ 0, 58, .4f, 34, .75f, -10, 1.05f, -8, 1.4f, 4, 1.6f, 10 },
					{ 0, 0 } },
			{ // WALK_IN: down in front of them, arms out, shut round them
					{ 0, -14, 18, .5f, -10, 32, .88f, 18, 50, 1.25f, 4, 50, 2.05f, 8, 42, 2.6f, -6, 36, 3.1f, 0, 20, 3.6f, 0, 5 },
					{ 0, -14, 18, .55f, -10, 32, .92f, 18, 50, 1.3f, 4, 50, 2.1f, 8, 42, 2.65f, -6, 36, 3.1f, 0, 20, 3.6f, 0, 5 },
					{ 0, -16, 3, .6f, 10, 6, .88f, 26, 8, 1.2f, 2, 8, 2, 0, 6, 3.2f, 0, 5 },
					{ 0, -6, 3, .6f, -12, 6, .88f, -14, 8, 1.2f, 0, 8, 2, 0, 6, 3.2f, 0, 5 },
					{ 0, 0, 0, .6f, 14, 0, .9f, 18, 0, 1.3f, -2, 0, 2.7f, -4, 0, 3.05f, 0, 0 },
					{ 0, 30, .35f, 14, .65f, 10, .88f, 16, 1.2f, -2, 1.6f, 4, 2.1f, 6, 2.6f, -4, 3.05f, 0 },
					{ 0, 0, .62f, 0, .86f, -1.4f, 1.1f, .3f, 1.4f, 0 } },
			{ // AIR: with them (the wearer's own poses), but coming in with its arms back
					{ 0, -8, 16, .4f, -8, 16, .8f, 10, 60, 1.2f, 12, 100, 1.45f, 4, 88, 2, 0, 64, 2.5f, -6, 34, 2.9f, 0, 12 },
					{ 0, -8, 16, .4f, -8, 16, .8f, 14, 60, 1.2f, 2, 100, 1.5f, 4, 86, 2.05f, 0, 64, 2.55f, -6, 34, 2.95f, 0, 12 },
					{ 0, -6, 3, .4f, -6, 3, 1.1f, -6, 18, 1.5f, -4, 16, 2.1f, 4, 10, 2.7f, 6, 6 },
					{ 0, -6, 3, .4f, -6, 3, 1.1f, 8, 18, 1.5f, -8, 16, 2.1f, -10, 10, 2.7f, -4, 6 },
					{ 0, 40, 0, .9f, 30, 0, 1.4f, 20, 0, 2.1f, 6, 0, 2.7f, 0, 0 },
					{ 0, 0 },
					{ 0, 0 } },
			{ // OUT_FRONT: it shuts itself and stands guard
					{ 0, 0, 9, 1.05f, 8, 26, 1.5f, -6, 30, 2.2f, 4, 18, 2.9f, -4, 13, 3.4f, 0, 9 },
					{ 0, 0, 9, 1.1f, 8, 26, 1.55f, -6, 30, 2.25f, 4, 18, 2.95f, -4, 13, 3.45f, 0, 9 },
					{ 0, 0, 5 }, { 0, 0, 5 },
					{ 0, 0, 0, 1.1f, 0, 0, 2.5f, -12, 0, 2.85f, -14, 0, 3.25f, 5, 0, 3.6f, 0, 0, 4, 0, 0, 4.5f, 0, 24, 5.2f, 0, 20 },
					{ 0, 0, 1.05f, -3, 1.4f, -5, 1.8f, 3, 2.3f, -1, 2.9f, 3, 3.3f, 0 },
					{ 0, 0 } },
			{ // OUT_BACK: and raises its palm at what is in front of it
					{ 0, 0, 9, 1, 4, 18, 1.5f, -6, 22, 2.2f, 4, 14, 2.95f, 0, 10, 3.2f, -12, 10, 3.55f, 96, 2, 3.8f, 87, 2, 4.1f, 89, 2 },
					{ 0, 0, 9, 1, 4, 18, 1.5f, -6, 22, 2.2f, 4, 14, 3, 0, 10, 3.55f, -14, 16, 4, -10, 14 },
					{ 0, 0, 5, 3.15f, 0, 5, 3.5f, -11, 6, 4, -10, 6 },
					{ 0, 0, 5, 3.15f, 0, 5, 3.5f, 13, 6, 4, 12, 6 },
					{ 0, 0, 0, 1, 4, 0, 1.8f, 14, 0, 2.7f, 12, 0, 3.05f, -4, 0, 3.4f, 0, 0, 4.1f, 0, 0 },
					{ 0, 0, 1, 3, 1.4f, 6, 1.85f, -2, 2.4f, 0, 3, 0, 3.3f, -4, 3.6f, 3, 4, 2 },
					{ 0, 0, 3.1f, 0, 3.45f, -.3f, 3.9f, -.3f } },
			{ // STRIDE: the last step, and it stands
					{ 0, 0, 14, 1.35f, 6, 22, 1.8f, -10, 30, 2.4f, 2, 18, 3, 0, 10 },
					{ 0, 0, 14, 1.35f, 6, 22, 1.8f, -10, 30, 2.4f, 2, 18, 3, 0, 10 },
					{ 0, 0, 4, 1.4f, 18, 4, 1.8f, 14, 5, 2.3f, 6, 5, 3.1f, 0, 5 },
					{ 0, 0, 4, 1.4f, -18, 4, 1.8f, -10, 5, 2.3f, -4, 5, 3.1f, 0, 5 },
					{ 0, 0, 0, 1.6f, 6, 0, 2.1f, -4, 0, 2.75f, -10, 0, 3.05f, 4, 0, 3.4f, 0, 0 },
					{ 0, 6, 1.35f, 7, 1.7f, 2, 2.05f, 10, 2.5f, -1, 3, 0 },
					{ 0, 0 } } };

	/** The wearer: arms, head and lean; their legs walk as they always do. */
	private static final float[][][] WEARER = {
			{ // BEHIND: it takes them from behind, their arms go wide, and come down as the faceplate shuts
					{ 0, 0, 5, .7f, -8, 10, 1.1f, 14, 26, 1.5f, -16, 66, 2, -10, 72, 2.5f, -4, 54, 2.9f, 4, 20, 3.25f, 0, 6 },
					{ 0, 0, 5, .7f, 6, 8, 1.15f, 10, 24, 1.55f, -18, 64, 2.05f, -10, 74, 2.55f, -4, 54, 2.95f, 4, 20, 3.25f, 0, 6 },
					NONE, NONE,
					{ 0, 0, 0, 1.05f, 0, 0, 1.5f, 12, 0, 2, 6, 0, 2.6f, 0, 0, 2.85f, -9, 0, 3.05f, 6, 0, 3.25f, 0, 0 },
					{ 0, 0, 1.15f, -5, 1.5f, 10, 1.8f, 13, 2.3f, -3, 2.8f, 0 },
					{ 0, 0 } },
			{ // WALK_IN
					{ 0, 0, 5, 1, 0, 6, 1.55f, 16, 22, 2.05f, 8, 42, 2.6f, -6, 36, 3.1f, 0, 20, 3.6f, 0, 5 },
					{ 0, 0, 5, 1.05f, 0, 6, 1.6f, 10, 22, 2.1f, 8, 42, 2.65f, -6, 36, 3.1f, 0, 20, 3.6f, 0, 5 },
					NONE, NONE,
					{ 0, 0, 0, 1.8f, 3, 0, 2.7f, -4, 0, 3.05f, 0, 0 },
					{ 0, 0, 1, 3, 1.6f, 7, 2.1f, 6, 2.6f, -4, 3.05f, 0 },
					{ 0, 0 } },
			{ // AIR: grabbing at nothing, then into its sleeves
					{ 0, -40, 30, .3f, 60, 70, .6f, -30, 96, 1, 20, 108, 1.45f, 4, 88, 2, 0, 64, 2.5f, -6, 34, 2.9f, 0, 12 },
					{ 0, 50, 30, .3f, -40, 80, .65f, 40, 100, 1.05f, -10, 104, 1.5f, 4, 86, 2.05f, 0, 64, 2.55f, -6, 34, 2.95f, 0, 12 },
					{ 0, 40, 4, .35f, -34, 8, .7f, 30, 12, 1.1f, -6, 20, 1.5f, -4, 16, 2.1f, 4, 10, 2.7f, 6, 6 },
					{ 0, -40, 4, .4f, 30, 8, .75f, -26, 12, 1.1f, 8, 20, 1.5f, -8, 16, 2.1f, -10, 10, 2.7f, -4, 6 },
					{ 0, 4, 0, .6f, 20, -26, 1.1f, 30, 0, 1.8f, 16, 0, 2.5f, 0, 0 },
					{ 0, 0 },
					{ 0, 0 } },
			{ // OUT_FRONT
					{ 0, 0, 9, .6f, -4, 14, 1.05f, 8, 26, 1.4f, 22, 24, 1.9f, 0, 10, 2.6f, 0, 5 },
					{ 0, 0, 9, .65f, -4, 14, 1.1f, 8, 26, 1.45f, 18, 24, 1.95f, 0, 10, 2.6f, 0, 5 },
					NONE, NONE,
					{ 0, 0, 0, .45f, -8, 0, .8f, 2, 0, 1.2f, 10, 0, 1.8f, 0, 0 },
					{ 0, 0, 1.02f, -3, 1.35f, 9, 1.9f, 4, 2.5f, 0 },
					{ 0, 0 } },
			{ // OUT_BACK
					{ 0, 0, 9, .95f, 4, 18, 1.3f, 26, 24, 1.8f, 4, 10, 2.2f, 0, 5 },
					{ 0, 0, 9, 1, 4, 18, 1.35f, 24, 24, 1.85f, 4, 10, 2.2f, 0, 5 },
					NONE, NONE,
					{ 0, 0, 0, .7f, 4, 0, 1.2f, 12, 0, 1.8f, 0, 0 },
					{ 0, 0, .95f, 3, 1.3f, 10, 1.75f, 3, 2.1f, 0 },
					{ 0, 0 } },
			{ // STRIDE
					{ 0, 0, 14, 1, 0, 14, 1.5f, 6, 22, 2.1f, 0, 8, 2.5f, 0, 5 },
					{ 0, 0, 14, 1, 0, 14, 1.5f, 6, 22, 2.1f, 0, 8, 2.5f, 0, 5 },
					NONE, NONE,
					{ 0, 0, 0 },
					{ 0, 0, 1, 0, 1.35f, 7, 1.7f, 9, 2.1f, 0 },
					{ 0, 0 } } };

	private SentryMoves() {
	}

	/** The suit's {@code channel} at {@code time}; {@code part} 0 = the first value of it, 1 = the second. */
	public static float suit(int move, int channel, int part, float time) {
		return curve(SUIT[move][channel], channel < LEAN ? 2 : 1, part, time);
	}

	/** The wearer's. */
	public static float wearer(int move, int channel, int part, float time) {
		return curve(WEARER[move][channel], channel < LEAN ? 2 : 1, part, time);
	}

	/** Through every point without stopping at any (Catmull-Rom over uneven times). */
	private static float curve(float[] k, int values, int part, float t) {
		int step = values + 1, n = k.length / step;
		if (n == 1 || t <= k[0]) {
			return k[1 + part];
		}
		if (t >= k[(n - 1) * step]) {
			return k[(n - 1) * step + 1 + part];
		}
		int i = 0;
		while (k[(i + 1) * step] < t) {
			i++;
		}
		int a = Math.max(0, i - 1) * step, b = i * step, c = (i + 1) * step, d = Math.min(n - 1, i + 2) * step, v = 1 + part;
		float h = k[c] - k[b], u = (t - k[b]) / h, u2 = u * u, u3 = u2 * u;
		float in = a == b ? 0f : (k[c + v] - k[a + v]) / (k[c] - k[a]) * h;
		float out = d == c ? 0f : (k[d + v] - k[b + v]) / (k[d] - k[b]) * h;
		return (2f * u3 - 3f * u2 + 1f) * k[b + v] + (u3 - 2f * u2 + u) * in + (3f * u2 - 2f * u3) * k[c + v] + (u3 - u2) * out;
	}

	// ------------------------------------------------------------------ the game's ticks in the films' seconds

	private static final float FILM = 1f / 15f;

	/** Coming on to somebody, {@code age} ticks into it ({@link SentryFlyOn}). */
	public static float comeOn(boolean front, float age) {
		if (front) {
			return age < SentryFlyOn.COME_TICKS ? 0.3f + age * 0.8f / SentryFlyOn.COME_TICKS : 1.1f + (age - SentryFlyOn.COME_TICKS) * 0.9f / SentryFlyOn.GLIDE_TICKS;
		}
		return 0.42f + (age - 2f) * 1.13f / (SentryFlyOn.ON_TICKS - 2f);
	}

	/** Closing round somebody on the move. */
	public static float round(float age) {
		return 1.55f + age * FILM;
	}

	/** Walking into its open back, over {@code ticks}. */
	public static float walkIn(float age, float ticks) {
		return 1.2f + 0.82f * Mth.clamp(age / ticks, 0f, 1f);
	}

	/** Standing in it while it shuts. */
	public static float wrap(float age) {
		return 2.02f + age * FILM;
	}

	/** Getting out standing still, from the first plate on. */
	public static float out(float age) {
		return 0.3f + age * FILM;
	}

	/** Getting out on the move. */
	public static float stride(float age) {
		return age < SentryFlyOn.OFF_OPEN ? 0.92f + age * 0.05f
				: age < SentryFlyOn.OFF_TICKS ? 1.37f + (age - SentryFlyOn.OFF_OPEN) * 0.73f / (SentryFlyOn.OFF_TICKS - SentryFlyOn.OFF_OPEN)
						: 2.1f + (age - SentryFlyOn.OFF_TICKS) * FILM;
	}

	/** In a catch: the dive, then the closing. */
	public static float air(boolean closing, float age, float dive, float close) {
		return closing ? 1.42f + 1.5f * Mth.clamp(age / close, 0f, 1f) : 1.42f * Mth.clamp(age / dive, 0f, 1f);
	}

	/** The palm's light once it is up. */
	public static float palm(float time) {
		return SentryPlates.ramp(3.35f, 3.7f, time) * (1f - SentryPlates.ramp(5.2f, 5.6f, time));
	}

	/** When a suit that somebody got out of has finished shutting itself and standing guard. */
	public static float end(int move) {
		return move == OUT_BACK ? 5.6f : move == OUT_FRONT ? 5.2f : 3.4f;
	}
}
