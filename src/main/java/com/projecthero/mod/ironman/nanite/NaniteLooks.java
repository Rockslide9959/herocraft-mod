package com.projecthero.mod.ironman.nanite;

import com.projecthero.mod.ironman.suit.EraFour;

/** v0.18.11 Era IV: the colours of what a suit's nanites build: plate, darker plate, light (RGB). */
public final class NaniteLooks {
	public record Look(int plate, int dark, int glow) {
	}

	private static final Look EXTREMIS = new Look(0xC9A24A, 0x3A3436, 0xFFB050);
	private static final Look BLEEDING_EDGE = new Look(0x9A1A16, 0x4A4A52, 0x7FE4FF);
	private static final Look ENDO_SYM = new Look(0xC4D2E0, 0x343A44, 0xE8FBFF);
	private static final Look MODEL_PRIME = new Look(0xE0AC50, 0x7A1430, 0x35E8FF);
	private static final Look GODKILLER = new Look(0x3A3A40, 0x18181C, 0xFFD020);

	private NaniteLooks() {
	}

	public static Look of(String suit) {
		return switch (suit == null ? "" : suit) {
			case EraFour.BLEEDING_EDGE -> BLEEDING_EDGE;
			case EraFour.ENDO_SYM -> ENDO_SYM;
			case EraFour.MODEL_PRIME -> MODEL_PRIME;
			case EraFour.GODKILLER -> GODKILLER;
			default -> EXTREMIS;
		};
	}
}
