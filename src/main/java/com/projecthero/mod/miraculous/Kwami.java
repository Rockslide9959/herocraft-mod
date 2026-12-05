package com.projecthero.mod.miraculous;

import org.jetbrains.annotations.Nullable;

/**
 * v0.16.6: the three Miraculous Kwamis. Each is its own Hero-Tier power (its {@link #heroKey}), but all three share one
 * state attachment ({@code MiraculousState}), the box / jewel / Kwami entity / transformation / Shift+Z countdown core
 * ({@link Miraculous}), and differ only in their {@link KwamiKit} (the six keys).
 */
public enum Kwami {
	/** Ladybug: the Earrings, the Yo-yo, cookies. */
	TIKKI("tikki", "ladybug", "earrings", 0xFFE0242C),
	/** Cat Noir: the Ring, the Baton, Camembert. */
	PLAGG("plagg", "cat_noir", "ring", 0xFF7EE23A),
	/** Rena Rouge: the Necklace, the Flute, macarons. */
	TRIXX("trixx", "rena_rouge", "necklace", 0xFFEE7C24),
	/** Hawk Moth (v0.16.6): the Brooch, the Cane, honey. */
	NOOROO("nooroo", "hawk_moth", "brooch", 0xFF9A5CD6),
	/** Carapace (v0.16.6): the Turtle Bracelet, the Shield, dried kelp. */
	WAYZZ("wayzz", "carapace", "bracelet", 0xFF3FAE5A),
	/** Pegasus (v0.16.6): the Horseshoe Glasses, the Horseshoe, sugar. */
	KAALKI("kaalki", "pegasus", "glasses", 0xFFE6C276),
	/** Viperion (v0.16.7): the Snake Bracelet, the Lyre, eggs. */
	SASS("sass", "viperion", "snake_bracelet", 0xFF2FB7B0),
	/** Multimouse (v0.17.1): the Mouse Pendant, the jump rope, the Cheese Wedge. */
	MULLO("mullo", "multimouse", "mouse_pendant", 0xFFE0559E),
	/** Queen Bee (v0.17.2): the Bee Comb, the spinning top, honeycomb. */
	POLLEN("pollen", "queen_bee", "bee_comb", 0xFFF5C518),
	/** Ryuko (v0.17.3): the Dragon Choker, the sword, cooked salmon. */
	LONGG("longg", "ryuko", "dragon_choker", 0xFFD22A28),
	// v0.18.2: the five Dino Charge Rangers ride the Miraculous core -- the Energem is the jewel, no Kwami companion, a 90 s
	// Charger recharge instead of food (see com.projecthero.mod.dinocharge.DinoCharge and docs/DINO_CHARGE_DESIGN.md)
	RED_ENERGEM("red_energem", "red_ranger", "energem", 0xFFD8202A),
	BLACK_ENERGEM("black_energem", "black_ranger", "energem", 0xFF3A3A40),
	BLUE_ENERGEM("blue_energem", "blue_ranger", "energem", 0xFF2A62D8),
	GREEN_ENERGEM("green_energem", "green_ranger", "energem", 0xFF2FAE3A),
	PINK_ENERGEM("pink_energem", "pink_ranger", "energem", 0xFFE860A8);

	/** The Kwami's own id ({@code tikki}): the entity variant, the state's {@code kwami} field, lang keys. */
	public final String id;
	/** The Hero-Tier power key ({@code ladybug}): HeroTiers, the commands, the guide, UniquePowers. */
	public final String heroKey;
	/** Which jewel: earrings / ring / necklace. */
	public final String jewel;
	/** The hero's signature colour (ARGB): HUD accent, transformation light. */
	public final int color;

	Kwami(String id, String heroKey, String jewel, int color) {
		this.id = id;
		this.heroKey = heroKey;
		this.jewel = jewel;
		this.color = color;
	}

	/** v0.18.2: a Dino Charge Ranger (an Energem), not a Kwami: no companion entity, no food, no N. */
	public boolean ranger() {
		return "energem".equals(jewel);
	}

	public static @Nullable Kwami byId(String id) {
		for (Kwami k : values()) {
			if (k.id.equals(id)) {
				return k;
			}
		}
		return null;
	}

	public static @Nullable Kwami byHeroKey(String key) {
		for (Kwami k : values()) {
			if (k.heroKey.equals(key)) {
				return k;
			}
		}
		return null;
	}
}
