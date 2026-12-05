package com.projecthero.mod.miraculous;

import java.util.Locale;

import org.jetbrains.annotations.Nullable;

/**
 * v0.16.6 (user): the transformation is SPOKEN -- the holder types the phrase in chat (v0.16.7, user: it goes out as
 * the HERO saying it, {@code <Ladybug> Spots on!}, never under the player's name -- {@code MiraculousShowExtras.speakPhrase}). Matching is lenient: case, punctuation, extra spaces and curly vs straight apostrophes don't matter,
 * and the Kwami's name is optional in both phrases (v0.16.7, user: "Spots on!" alone transforms). Only the holder's own Kwami's phrases count.
 * <pre>
 *   (Tikki,) spots on!   Spots off!    (Tikki, spots off!)
 *   Plagg, claws out!    Claws in!     (Plagg, claws in!)
 *   Trixx, let's pounce! Let's rest!   (Trixx, let's rest!)
 *   Nooroo, dark wings rise!  Dark wings fall!  (Nooroo, dark wings fall!)
 * </pre>
 */
public final class MiraculousPhrases {
	public enum Spoken {
		TRANSFORM, DETRANSFORM,
		/** v0.17.1 (user): the full phrase with the Kwami's name -- the hero's long, show-style sequence ({@link MiraculousSequence}). */
		TRANSFORM_LONG
	}

	private MiraculousPhrases() {
	}

	/** The hero's plain English name (command feedback; players see the lang key {@code projecthero.hero_tier.<key>}). */
	public static String heroName(Kwami k) {
		return switch (k) {
			case TIKKI -> "Ladybug";
			case PLAGG -> "Cat Noir";
			case TRIXX -> "Rena Rouge";
			case NOOROO -> "Hawk Moth";
			case WAYZZ -> "Carapace";
			case KAALKI -> "Pegasus";
			case SASS -> "Viperion";
			case MULLO -> "Multimouse"; // v0.17.1
			case POLLEN -> "Queen Bee"; // v0.17.2
			case LONGG -> "Ryuko"; // v0.17.3
			case RED_ENERGEM -> "Red Ranger"; // v0.18.2
			case BLACK_ENERGEM -> "Black Ranger";
			case BLUE_ENERGEM -> "Blue Ranger";
			case GREEN_ENERGEM -> "Green Ranger";
			case PINK_ENERGEM -> "Pink Ranger";
		};
	}

	/** The transformation phrase, as shown to players (guide, HUD hint, intro). */
	public static String transformPhrase(Kwami k) {
		return switch (k) {
			case TIKKI -> "Tikki, spots on!";
			case PLAGG -> "Plagg, claws out!";
			case TRIXX -> "Trixx, let's pounce!";
			case NOOROO -> "Nooroo, dark wings rise!";
			case WAYZZ -> "Wayzz, shell on!";
			case KAALKI -> "Kaalki, full gallop!";
			case SASS -> "Sass, scales slither!";
			case MULLO -> "Mullo, multiply!";
			case POLLEN -> "Pollen, buzz on!";
			case LONGG -> "Longg, bring the storm!";
			case RED_ENERGEM, BLACK_ENERGEM, BLUE_ENERGEM, GREEN_ENERGEM, PINK_ENERGEM -> "Dino Charger, ready! Energize!"; // v0.18.2
		};
	}

	/** The detransformation phrase, as shown to players. */
	public static String detransformPhrase(Kwami k) {
		return switch (k) {
			case TIKKI -> "Spots off!";
			case PLAGG -> "Claws in!";
			case TRIXX -> "Let's rest!";
			case NOOROO -> "Dark wings fall!";
			case WAYZZ -> "Shell off!";
			case KAALKI -> "Dismount!";
			case SASS -> "Scales rest!";
			case MULLO -> "Divide!";
			case POLLEN -> "Buzz off!";
			case LONGG -> "Calm the storm!";
			case RED_ENERGEM, BLACK_ENERGEM, BLUE_ENERGEM, GREEN_ENERGEM, PINK_ENERGEM -> "Power down!"; // v0.18.2
		};
	}

	/** Lower case, curly quotes straightened, then only letters / digits / single spaces (apostrophes dropped too). */
	public static String normalize(String raw) {
		String s = raw.toLowerCase(Locale.ROOT).replace('\u2019', '\'').replace('\u2018', '\'').replace('\u02BC', '\'');
		StringBuilder b = new StringBuilder(s.length());
		boolean space = false;
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
				if (space && b.length() > 0) {
					b.append(' ');
				}
				space = false;
				b.append(c);
			} else if (c != '\'') {
				space = true;
			}
		}
		return b.toString();
	}

	/** What {@code message} says for this Kwami's holder, or null for anything else. */
	public static @Nullable Spoken match(Kwami k, String message) {
		String m = normalize(message);
		String on = normalize(transformPhrase(k));
		// v0.16.7 (user): the Kwami's name is optional ("Spots on!" works as well as "Tikki, spots on!")
		String prefix = k.id + " ";
		if (k.ranger()) {
			// v0.18.2: "Dino Charger, ready! Energize!" -- or just "Energize!" -- and "Power down!"
			if (m.equals(on) || m.equals("energize") || m.equals(on + " unleash the power") || m.equals("dino charger ready")) {
				return Spoken.TRANSFORM;
			}
			return m.equals(normalize(detransformPhrase(k))) ? Spoken.DETRANSFORM : null;
		}
		// v0.17.1 (user): "Tikki, spots on!" in full plays the long sequence; "Spots on!" alone is the quick one -- and the
		// same for every hero ("Plagg, claws out!" long, "Claws out!" quick)
		if (m.equals(on) && MiraculousSequence.of(k) != null) {
			return Spoken.TRANSFORM_LONG;
		}
		if (m.equals(on) || (on.startsWith(prefix) && m.equals(on.substring(prefix.length())))) {
			return Spoken.TRANSFORM;
		}
		String off = normalize(detransformPhrase(k));
		if (m.equals(off) || m.equals(k.id + " " + off)) {
			return Spoken.DETRANSFORM;
		}
		return null;
	}
}
