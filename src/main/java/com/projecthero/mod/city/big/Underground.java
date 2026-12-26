package com.projecthero.mod.city.big;

/** Sewers and metro. */
final class Underground {
	private Underground() {
	}

	static int lowest(CityPlan p) {
		return p.minLevel() - 40;
	}

	static void paint(CityPlan p, ChunkCanvas c) {
	}

	static void shafts(CityPlan p, ChunkCanvas c) {
	}
}
