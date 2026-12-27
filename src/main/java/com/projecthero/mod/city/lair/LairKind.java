package com.projecthero.mod.city.lair;

/** City v2 part 6: where a hidden base can be, what it looks like and who runs it. */
public enum LairKind {
	/** Under the floor of a warehouse or factory. */
	WAREHOUSE(Look.RED, LairBoss.Kind.VARGA, 3),
	/** Under the cellar of a tower. */
	CELLAR(Look.PURPLE, LairBoss.Kind.ONYX, 2),
	/** Behind the wall of a side chamber of the sewers. */
	SEWER(Look.MOSS, LairBoss.Kind.GUTTER, 2),
	/** Behind the wall of a forgotten metro platform. */
	METRO(Look.MOSS, LairBoss.Kind.GUTTER, 2),
	/** Under a laboratory, the observatory or the power plant. */
	LAB(Look.GREEN, LairBoss.Kind.VEX, 2),
	/** The top floor of a skyscraper: no hall below, the flat itself. */
	PENTHOUSE(Look.PURPLE, LairBoss.Kind.ONYX, 2);

	public enum Look {
		RED, GREEN, MOSS, PURPLE
	}

	public final Look look;
	public final LairBoss.Kind boss;
	/** How often it is picked next to the others. */
	public final int weight;

	LairKind(Look look, LairBoss.Kind boss, int weight) {
		this.look = look;
		this.boss = boss;
		this.weight = weight;
	}

	public String key() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}

	/** Its way in is a wall that opens, not a floor. */
	public boolean door() {
		return this == SEWER || this == METRO;
	}

	public static LairKind of(String key) {
		for (LairKind k : values()) {
			if (k.key().equals(key)) {
				return k;
			}
		}
		return WAREHOUSE;
	}
}
