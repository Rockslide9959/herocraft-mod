package com.projecthero.mod.client.saiyan.aura;

import com.projecthero.mod.saiyan.SaiyanLook;

/**
 * v0.18.2: how each {@link SaiyanLook}'s aura burns ({@link SaiyanFlame} draws it). Distances in blocks, times in ticks.
 *
 * @param shapes   which painted tongues it uses (scratchpad/saiyan_aura_v2/FlameTex): fire 0 and 1, heavy fire 2, spike 3, wisp 4
 * @param edge     the flame's outer colour, then {@code body}, then the {@code hot} core
 * @param count    tongues alight at full power
 * @param radius   how far from the body it stands (1 = close round it)
 * @param width    a tongue's half width
 * @param span     how long the fire burns as it climbs: longer = a taller aura
 * @param rise     how fast it climbs
 * @param sway     how far the tongues whip sideways
 * @param whip     how quickly they do
 * @param converge 1 = sweeps in to one point over the head (the classic aura), 0 = burns straight up, loose like a fire
 * @param solid    opacity
 * @param idle     its power standing idle (charging is 1)
 * @param bolts    lightning arcs
 * @param embers   sparks
 */
record SaiyanAuraStyle(int[] shapes, int edge, int body, int hot, int count, float radius, float width, float span, float rise, float sway, float whip,
		float converge, float solid, float idle, int bolts, int embers) {
	private static final int[] FIRE = { 0, 1, 2 }, HEAVY = { 2, 0, 2 }, SPIKE = { 3, 3, 3, 1 }, PURE_SPIKE = { 3 }, FIERCE = { 3, 1, 0 }, WISP = { 4, 4, 1 };

	private static final SaiyanAuraStyle BASE = new SaiyanAuraStyle(SPIKE, 0x8FAEE8, 0xDCE8FF, 0xFFFFFF, 60, 1.0f, 0.36f, 7.5f, 0.2f, 0.08f, 0.5f, 0.85f, 0.7f, 0f,
			0, 6);
	private static final SaiyanAuraStyle KAIOKEN_1 = new SaiyanAuraStyle(FIERCE, 0xA8061A, 0xFF2A24, 0xFFC2A8, 66, 1.0f, 0.36f, 8f, 0.21f, 0.14f, 0.75f, 0.6f,
			0.8f, 0.55f, 0, 8);
	private static final SaiyanAuraStyle KAIOKEN_2 = new SaiyanAuraStyle(FIERCE, 0xA80014, 0xFF2018, 0xFFB89A, 82, 1.1f, 0.38f, 8f, 0.25f, 0.18f, 0.9f, 0.55f,
			0.85f, 0.65f, 0, 14);
	private static final SaiyanAuraStyle KAIOKEN_3 = new SaiyanAuraStyle(FIERCE, 0x9C000E, 0xFF140E, 0xFFD2B0, 100, 1.22f, 0.42f, 8f, 0.29f, 0.24f, 1.05f, 0.5f,
			0.9f, 0.78f, 2, 22);
	private static final SaiyanAuraStyle SSJ = new SaiyanAuraStyle(SPIKE, 0xF08C00, 0xFFD02A, 0xFFF8CC, 70, 1.0f, 0.38f, 7.5f, 0.22f, 0.09f, 0.55f, 0.85f, 0.8f,
			0.55f, 0, 8);
	private static final SaiyanAuraStyle SSJ_FULL_POWER = new SaiyanAuraStyle(SPIKE, 0xE8AC3C, 0xFFE48A, 0xFFFDEA, 60, 0.94f, 0.4f, 8.5f, 0.15f, 0.06f, 0.3f,
			0.8f, 0.72f, 0.58f, 0, 5);
	private static final SaiyanAuraStyle SSJ2 = new SaiyanAuraStyle(PURE_SPIKE, 0xF59A00, 0xFFE01E, 0xFFFFE0, 92, 1.04f, 0.29f, 7f, 0.28f, 0.06f, 0.9f, 0.8f,
			0.85f, 0.6f, 3, 10);
	private static final SaiyanAuraStyle SSJ3 = new SaiyanAuraStyle(SPIKE, 0xE87C00, 0xFFC61C, 0xFFF6C0, 108, 1.25f, 0.4f, 8.5f, 0.28f, 0.1f, 0.8f, 0.7f, 0.85f,
			0.68f, 5, 14);
	private static final SaiyanAuraStyle SSJ4 = new SaiyanAuraStyle(HEAVY, 0x7A0618, 0xD21A28, 0xFFB93C, 72, 1.12f, 0.5f, 8.5f, 0.18f, 0.15f, 0.5f, 0.5f, 0.88f,
			0.6f, 0, 14);
	private static final SaiyanAuraStyle SSG = new SaiyanAuraStyle(FIRE, 0xB80A30, 0xFF3B32, 0xFFD090, 96, 1.04f, 0.42f, 10f, 0.145f, 0.24f, 0.5f, 0.28f, 0.88f,
			0.66f, 0, 18);
	private static final SaiyanAuraStyle SSB = new SaiyanAuraStyle(FIRE, 0x0B50D8, 0x22A6FF, 0xD2FAFF, 104, 1.08f, 0.42f, 9.5f, 0.165f, 0.23f, 0.58f, 0.3f, 0.88f,
			0.7f, 0, 18);
	private static final SaiyanAuraStyle UI_SIGN = new SaiyanAuraStyle(WISP, 0x3F5CB0, 0x8FB0F4, 0xF2F8FF, 72, 1.06f, 0.42f, 10f, 0.13f, 0.17f, 0.32f, 0.5f,
			0.75f, 0.65f, 0, 10);
	private static final SaiyanAuraStyle UI_MASTERED = new SaiyanAuraStyle(WISP, 0x8FA0DC, 0xE0E9FF, 0xFFFFFF, 84, 1.14f, 0.45f, 11.5f, 0.125f, 0.14f, 0.24f, 0.55f,
			0.82f, 0.7f, 0, 20);

	/** v0.18.7 Vegeta path: Blue Evolved -- a darker, deeper blue than Blue, bigger and rougher, with crackling arcs. */
	private static final SaiyanAuraStyle SSB_EVOLVED = new SaiyanAuraStyle(HEAVY, 0x061C8A, 0x1C46D8, 0x9CC8FF, 126, 1.2f, 0.47f, 10.5f, 0.2f, 0.27f, 0.7f, 0.3f,
			0.92f, 0.78f, 3, 24);
	/** v0.18.7 Vegeta path: Ultra Ego -- a heavy violet fire that burns loose and straight up (destroyer Ki). */
	private static final SaiyanAuraStyle ULTRA_EGO = new SaiyanAuraStyle(HEAVY, 0x3A0C78, 0x9A3CFF, 0xF2C8FF, 118, 1.16f, 0.48f, 10.5f, 0.17f, 0.2f, 0.55f, 0.18f,
			0.9f, 0.75f, 0, 26);

	/** v0.18.5: the Blue awakening's strain -- God's Ki forced past its limit burns the green of the user's reference clip. */
	static final SaiyanAuraStyle STRAIN_GREEN = new SaiyanAuraStyle(FIRE, 0x1A8A2A, 0x5CF040, 0xEAFFB4, 112, 1.1f, 0.44f, 10f, 0.2f, 0.26f, 0.7f, 0.3f, 0.9f,
			0.75f, 2, 22);

	/** How long a tongue is for its half width. */
	float stretch() {
		return shapes[0] == 3 ? 4.6f : shapes[0] == 4 ? 5.2f : 3.5f;
	}

	/** v0.18.5: a style part way from {@code a} to {@code b} (colours and numbers blended; shapes and counts from the nearer one). */
	static SaiyanAuraStyle lerp(SaiyanAuraStyle a, SaiyanAuraStyle b, float k) {
		if (k <= 0f) {
			return a;
		}
		if (k >= 1f) {
			return b;
		}
		SaiyanAuraStyle n = k < 0.5f ? a : b;
		return new SaiyanAuraStyle(n.shapes, mix(a.edge, b.edge, k), mix(a.body, b.body, k), mix(a.hot, b.hot, k), Math.round(a.count + (b.count - a.count) * k),
				a.radius + (b.radius - a.radius) * k, a.width + (b.width - a.width) * k, a.span + (b.span - a.span) * k, a.rise + (b.rise - a.rise) * k,
				a.sway + (b.sway - a.sway) * k, a.whip + (b.whip - a.whip) * k, a.converge + (b.converge - a.converge) * k, a.solid + (b.solid - a.solid) * k,
				a.idle + (b.idle - a.idle) * k, n.bolts, Math.round(a.embers + (b.embers - a.embers) * k));
	}

	private static int mix(int a, int b, float k) {
		int r = Math.round(((a >> 16) & 0xFF) + ((((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * k));
		int g = Math.round(((a >> 8) & 0xFF) + ((((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * k));
		int bl = Math.round((a & 0xFF) + (((b & 0xFF) - (a & 0xFF)) * k));
		return (r << 16) | (g << 8) | bl;
	}

	static SaiyanAuraStyle of(SaiyanLook look) {
		return switch (look) {
			case BASE -> BASE;
			case KAIOKEN_1 -> KAIOKEN_1;
			case KAIOKEN_2 -> KAIOKEN_2;
			case KAIOKEN_3 -> KAIOKEN_3;
			case SSJ -> SSJ;
			case SSJ_FULL_POWER -> SSJ_FULL_POWER;
			case SSJ2 -> SSJ2;
			case SSJ3 -> SSJ3;
			case SSJ4 -> SSJ4;
			case SSG -> SSG;
			case SSB, SSB_KAIOKEN -> SSB;
			case UI_SIGN -> UI_SIGN;
			case UI_MASTERED -> UI_MASTERED;
			case SSB_EVOLVED -> SSB_EVOLVED;
			case ULTRA_EGO -> ULTRA_EGO;
		};
	}

	/** The second flame a look always wears outside its own, or null. */
	static SaiyanLook outer(SaiyanLook look) {
		return look == SaiyanLook.SSB_KAIOKEN ? SaiyanLook.KAIOKEN_3 : null;
	}
}
