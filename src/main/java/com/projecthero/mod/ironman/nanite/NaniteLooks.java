package com.projecthero.mod.ironman.nanite;

import com.projecthero.mod.ironman.suit.EraFour;

/** v0.18.11 Era IV: the colours of what a suit's nanites build: plate, darker plate, light (RGB). */
public final class NaniteLooks {
	public record Look(int plate, int dark, int glow) {
	}

	private static final Look EXTREMIS = new Look(0xC9A24A, 0x3A3436, 0xFFB050);
	private static final Look BLEEDING_EDGE = new Look(0x9F1B13, 0x4A4A52, 0x89CFFF);
	private static final Look ENDO_SYM = new Look(0xC4D2E0, 0x343A44, 0xE8FBFF);
	private static final Look MODEL_PRIME = new Look(0xE0AC50, 0x7A1430, 0x35E8FF);
	private static final Look GODKILLER = new Look(0xDC1F23, 0x333439, 0xFAD058);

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
