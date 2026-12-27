package com.projecthero.mod.viltrumite;

/**
 * v0.18.7: every kind of Viltrumite, with its numbers. The regular soldier and the eight named ones (the scout, the five invasion
 * bosses -- Lucan and Vidor are a pair -- and Thragg). None of them wears any armour (v0.18.11, user: "remove all armour values from the
 * viltrumites"), and a soldier is between a ravager (100 health, 12 damage) and what it was (250, 24).
 *
 * <p>{@code health} is the base max health (Thragg's grows with the number of fighters), {@code punch} one combo hit before the target's armour (every move is a share of it),
 * {@code speed} the base flight speed in blocks a tick (v0.18.7: it cruises at 70% of it and chases at up to 130%, see
 * {@link ViltrumiteEntity#CRUISE}; Dash Strike / Flyby bursts are a flat {@link ViltrumiteEntity#DASH_SPEED}), {@code hitCap} the most one hit can
 * take off as a share of max health (bosses only: no one-shot cheese from the mod's heaviest hitters), {@code slim} the slim model.
 */
public enum ViltrumKind {
	REGULAR("viltrumite", 150, 16, 0.55, 0f, false, -1),
	SCOUT("viltrumite_scout", 600, 24, 0.58, 0.10f, false, -1),
	ANISSA("anissa", 1200, 26, 0.64, 0.07f, true, 5),
	LUCAN("lucan", 900, 26, 0.6, 0.08f, false, 10),
	VIDOR("vidor", 900, 26, 0.6, 0.08f, false, 10),
	KREGG("kregg", 1800, 32, 0.5, 0.06f, true, 15), // v0.18.8: slim because his PlanetMinecraft skin has slim arms
	THULA("thula", 1300, 24, 0.72, 0.07f, true, 18),
	CONQUEST("conquest", 2200, 34, 0.6, 0.06f, false, 22), // v0.18.11: 2600 and Thragg 3200 before (user: "Lower both please"); one blow still takes about 130
	THRAGG("thragg", 2600, 38, 0.66, 0.05f, false, -1);

	public final String id;
	public final double health, punch, speed;
	public final float hitCap;
	public final boolean slim;
	/** The invasion day the boss lands on (-1: not on the schedule). */
	public final int day;

	ViltrumKind(String id, double health, double punch, double speed, float hitCap, boolean slim, int day) {
		this.id = id;
		this.health = health;
		this.punch = punch;
		this.speed = speed;
		this.hitCap = hitCap;
		this.slim = slim;
		this.day = day;
	}

	public boolean boss() {
		return this != REGULAR;
	}

	/** v0.18.8: how much bigger than a player the named one's model is (Thragg is massive, Kregg and Conquest big men). */
	public float scale() {
		return switch (this) {
			case THRAGG -> 1.55f;
			case KREGG -> 1.15f;
			case CONQUEST -> 1.12f;
			default -> 1.0f;
		};
	}

	/** The hit box, from {@link #scale}. */
	public float width() {
		return this == THRAGG ? 0.95f : 0.6f * Math.min(1.2f, scale());
	}

	public float height() {
		return 1.8f * scale();
	}

	/** One of the five scheduled invasion bosses (Lucan and Vidor count as one fight). */
	public boolean scheduled() {
		return day > 0;
	}

	public String langKey() {
		return "entity.projecthero." + id;
	}

	public static ViltrumKind byId(String id) {
		for (ViltrumKind k : values()) {
			if (k.id.equals(id) || k.name().equalsIgnoreCase(id)) {
				return k;
			}
		}
		return null;
	}
}
