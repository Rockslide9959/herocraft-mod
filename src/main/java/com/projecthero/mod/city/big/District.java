package com.projecthero.mod.city.big;

/** The kinds of district a big City is made of. The order is saved in worlds: only add at the end. */
public enum District {
	DOWNTOWN, OLD_TOWN, MARKET, INDUSTRIAL, HOUSING, HILL, PARK, CAMPUS;

	private static final District[] ALL = values();

	public static District byId(int id) {
		return ALL[Math.floorMod(id, ALL.length)];
	}
}
