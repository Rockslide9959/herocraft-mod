package com.projecthero.mod.space.mars.city;

/** Small shared maths of the city plans. */
final class CityMath {
	private CityMath() {
	}

	static double smooth(double e0, double e1, double x) {
		double t = Math.max(0, Math.min(1, (x - e0) / (e1 - e0)));
		return t * t * (3 - 2 * t);
	}
}
