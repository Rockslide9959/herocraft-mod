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

	private CapeFabrics() {
	}
}
