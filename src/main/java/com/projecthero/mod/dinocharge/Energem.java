package com.projecthero.mod.dinocharge;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity;

/**
 * v0.18.7: the five Dino Charge Energems -- each is its own Hero-Tier power ({@link #heroKey}). Until v0.18.7 these were five
 * extra {@code Kwami} entries riding the Miraculous core; they now have their own state ({@code RangerState}), core
 * ({@link Rangers}), kit registry ({@link RangerKits}), stats and HUD. {@link #id} is the old Kwami id, kept so saves,
 * lang keys and the item ids stay the same (see {@link Rangers#migrate}).
 */
public enum Energem {
	RED_ENERGEM("red_energem", "red_ranger", 0xFFD8202A, ZordStrikeEntity.Kind.TREX),
	BLACK_ENERGEM("black_energem", "black_ranger", 0xFF3A3A40, ZordStrikeEntity.Kind.PARA),
	BLUE_ENERGEM("blue_energem", "blue_ranger", 0xFF2A62D8, ZordStrikeEntity.Kind.STEGO),
	GREEN_ENERGEM("green_energem", "green_ranger", 0xFF2FAE3A, ZordStrikeEntity.Kind.RAPTOR),
	PINK_ENERGEM("pink_energem", "pink_ranger", 0xFFE860A8, ZordStrikeEntity.Kind.TRICERA);

	/** {@code red_energem}: the state's {@code energem} field, the item id, lang keys (and the old Kwami id). */
	public final String id;
	/** The Hero-Tier power key ({@code red_ranger}): HeroTiers, the commands, the guide, UniquePowers. */
	public final String heroKey;
	/** The Energem colour (ARGB): HUD accent, morph light, Zord glow. */
	public final int color;
	/** Which glowing Zord (and which rideable Zord) is this Ranger's. */
	public final ZordStrikeEntity.Kind zord;

	Energem(String id, String heroKey, int color, ZordStrikeEntity.Kind zord) {
		this.id = id;
		this.heroKey = heroKey;
		this.color = color;
		this.zord = zord;
	}

	/** Kept from the Kwami days so old call sites read the same: always true. */
	public boolean ranger() {
		return true;
	}

	/** The plain English Ranger name (command feedback). */
	public String rangerName() {
		return switch (this) {
			case RED_ENERGEM -> "Red Ranger";
			case BLACK_ENERGEM -> "Black Ranger";
			case BLUE_ENERGEM -> "Blue Ranger";
			case GREEN_ENERGEM -> "Green Ranger";
			case PINK_ENERGEM -> "Pink Ranger";
		};
	}

	/** The glow colour for effects (Black glows silver-grey so it can be seen). */
	public int glow() {
		return this == BLACK_ENERGEM ? 0xFFC8D0E0 : color;
	}

	public static @Nullable Energem byId(String id) {
		for (Energem e : values()) {
			if (e.id.equals(id)) {
				return e;
			}
		}
		return null;
	}

	public static @Nullable Energem byHeroKey(String key) {
		for (Energem e : values()) {
			if (e.heroKey.equals(key)) {
				return e;
			}
		}
		return null;
	}
}
