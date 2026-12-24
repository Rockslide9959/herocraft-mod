package com.projecthero.mod.client.render;

import com.projecthero.mod.cloth.ClothFabric;

/**
 * v0.18.11: every hero's cape cloth in one place: its cut (length, width, flare), its weight (gravity, then how it answers the wind),
 * its life (flutter at speed, breeze standing) and its hand (stiffness, wrinkle damping, damping, how much of his movement it feels).
 * What each number does: {@link ClothFabric}. All start from {@link ClothFabric#MEDIUM}, a plain wool cape.
 */
public final class CapeFabrics {
	private static final ClothFabric M = ClothFabric.MEDIUM;

	/** Superman: a broad, light, lively cape that loves the wind. */
	public static final ClothFabric SUPERMAN = M.weight(14f, 0.32f, 0.055f, 0.10f).life(2.7f, 1.0f).hand(13f, 9f, 0.8f, 0.9f);
	/** Thor: heavy Asgardian wool. Slow to lift, big rolling folds, swings a long time. */
	public static final ClothFabric THOR = M.weight(19f, 0.25f, 0.05f, 0.075f).life(2.0f, 0.7f).hand(24f, 13f, 0.65f, 0.95f);
	/** Shazam: a short, crisp cape to the belt. Little of it, so it snaps rather than rolls. */
	public static final ClothFabric SHAZAM = M.cut(0.79f, 0.86f, 0.2f).weight(15f, 0.32f, 0.055f, 0.10f).life(2.6f, 0.9f).hand(18f, 9f, 1.0f, 0.9f);
	/** Sentry: Superman's cut in a slightly thicker cloth. */
	public static final ClothFabric SENTRY = M.weight(15.5f, 0.30f, 0.055f, 0.09f).life(2.4f, 0.9f).hand(16f, 10f, 0.8f, 0.9f);
	/** The Void's black cape: thin as smoke, never quite still. */
	public static final ClothFabric SENTRY_VOID = M.weight(10f, 0.36f, 0.06f, 0.13f).life(3.0f, 2.0f).hand(9f, 7f, 0.9f, 0.85f);
	/** Vision: a smooth synthetic weave: light and even, long clean waves, few wrinkles. */
	public static final ClothFabric VISION = M.weight(12f, 0.32f, 0.06f, 0.11f).life(2.1f, 0.9f).hand(20f, 14f, 1.0f, 0.85f);
	/** Doctor Fate: a thick ceremonial cloak that rolls slowly. */
	public static final ClothFabric DOCTOR_FATE = M.weight(17f, 0.28f, 0.05f, 0.085f).life(2.0f, 1.1f).hand(20f, 12f, 0.7f, 0.9f);
	/** Raven: thin, soft and light; it drifts and takes its time coming down. */
	public static final ClothFabric RAVEN = M.weight(9.5f, 0.38f, 0.06f, 0.13f).life(2.9f, 1.6f).hand(8f, 7f, 1.0f, 0.85f);
	/** Black Panther: a dense royal weave: heavy, close to the back, quick to settle. */
	public static final ClothFabric BLACK_PANTHER = M.weight(17.5f, 0.27f, 0.05f, 0.075f).life(2.1f, 0.7f).hand(20f, 12f, 1.0f, 0.95f);
	/** Adam Warlock: fine cosmic silk, bright and airy. */
	public static final ClothFabric ADAM_WARLOCK = M.weight(11.5f, 0.35f, 0.06f, 0.12f).life(2.8f, 1.3f).hand(10f, 8f, 0.85f, 0.88f);
	/** Moon Knight: a wide, light cape cut for gliding; it catches air easily. */
	public static final ClothFabric MOON_KNIGHT = M.cut(1.25f, 0.88f, 0.26f).weight(12.5f, 0.35f, 0.055f, 0.11f).life(2.6f, 1.2f).hand(12f, 9f, 0.85f, 0.9f);
	/** Doctor Doom: thick, regal and heavy, with great slow folds; his magic is what makes it billow. */
	public static final ClothFabric DOCTOR_DOOM = M.weight(17.5f, 0.28f, 0.05f, 0.085f).life(2.1f, 1.1f).hand(21f, 12f, 0.7f, 0.92f);
	/** Gyro: a stiff little riding cape ending in two tails. */
	public static final ClothFabric GYRO = M.cut(1.125f, 0.68f, 0.3f).weight(15f, 0.32f, 0.055f, 0.09f).life(2.6f, 0.9f).hand(20f, 10f, 1.0f, 0.95f);
	/** Mephisto: a long, dead-heavy cloak to the ground. */
	public static final ClothFabric MEPHISTO = M.cut(1.42f, 0.78f, 0.24f).weight(17f, 0.28f, 0.05f, 0.08f).life(2.1f, 1.3f).hand(20f, 11f, 0.7f, 0.92f);

	private CapeFabrics() {
	}
}
