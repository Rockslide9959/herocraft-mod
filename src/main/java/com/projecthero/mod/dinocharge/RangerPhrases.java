package com.projecthero.mod.dinocharge;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.miraculous.MiraculousPhrases;

/**
 * v0.18.2 / v0.18.7: the Rangers' spoken phrases (lenient: case, punctuation and extra spaces don't matter). "Dino Charger,
 * ready! Energize!" (or just "Energize!") morphs, "Power down!" powers down, and v0.18.7 "Megazord Formation!" calls the
 * Megazord when three or more Zords are out.
 */
public final class RangerPhrases {
	public enum Spoken {
		TRANSFORM, DETRANSFORM, MEGAZORD
	}

	public static final String MORPH = "Dino Charger, ready! Energize!";
	public static final String POWER_DOWN = "Power down!";
	public static final String FORMATION = "Megazord Formation!";

	private RangerPhrases() {
	}

	public static @Nullable Spoken match(String message) {
		String m = MiraculousPhrases.normalize(message);
		String on = MiraculousPhrases.normalize(MORPH);
		if (m.equals(on) || m.equals("energize") || m.equals(on + " unleash the power") || m.equals("dino charger ready")) {
			return Spoken.TRANSFORM;
		}
		if (m.equals(MiraculousPhrases.normalize(POWER_DOWN))) {
			return Spoken.DETRANSFORM;
		}
		if (m.equals(MiraculousPhrases.normalize(FORMATION)) || m.equals("megazord formation go") || m.equals("dino charge megazord formation")) {
			return Spoken.MEGAZORD;
		}
		return null;
	}
}
