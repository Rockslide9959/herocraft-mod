package com.projecthero.mod.ironman.entity;

/**
 * v0.18.11 (user: "the armour flies above the pet and then descend and opens up and closes and folds around the pet"): the clock of a whole suit
 * coming down on an animal, shared by the server (sounds, holding the animal, handing over) and the client's drawing of it
 * ({@code PetAboveRig}). Ticks from hovering over it.
 */
public final class PetAbove {
	/** The jets go out, it lies on the animal, the visor drops, the last plate is home, the eyes light. */
	public static final float JETS_OUT = 44f, LANDED = 47f, FACE = 74f, TICKS = 86f, EYES = 85f;
	/** All of it, with the eyes coming on. */
	public static final int ON_TICKS = 88;
	/** It hovers this long first (the clock starts below 0). */
	public static final int START = -8;
	/** Called back half way: it goes backwards, this much faster. */
	public static final float BACK_SPEED = 2.2f;

	private PetAbove() {
	}

	private static float smooth(float x) {
		x = Math.max(0f, Math.min(1f, x));
		return x * x * (3f - 2f * x);
	}

	/** How bright the armour's eyes are: they flicker on once it is shut. */
	public static float eyes(float t) {
		float u = t - EYES;
		return u < 0f ? 0f : u < 1.5f ? 0.7f : u < 2.5f ? 0.15f : Math.min(1f, 0.15f + (u - 2.5f) / 3f);
	}

	/** The suit's own eyes go out as its face opens. */
	public static float suitEyes(float t) {
		return 1f - smooth((t - 8f) / 5f);
	}

	public static float jets(float t) {
		return 1f - smooth((t - JETS_OUT + 5f) / 5f);
	}

	/** How far up the animal looks at what comes down on it (degrees). */
	public static float lookUp(float t) {
		return 24f * smooth((t + 14f) / 12f) * (1f - smooth((t - 12f) / 18f));
	}
}
