package com.projecthero.mod.city.big;

import java.util.List;

/** A tiny seeded random (splitmix64) whose results never depend on a Java or Minecraft version: a City is laid out with it. */
public final class Rng {
	private long state;

	public Rng(long seed) {
		this.state = seed;
	}

	/** A generator for one thing (a district, a lot...) that doesn't depend on how often any other was used. */
	public static Rng of(long seed, long a, long b) {
		return new Rng(mix(mix(seed ^ a * 0x9E3779B97F4A7C15L) ^ b * 0xC2B2AE3D27D4EB4FL));
	}

	public static long mix(long z) {
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	public long next() {
		state += 0x9E3779B97F4A7C15L;
		return mix(state);
	}

	/** 0 (inclusive) to n (exclusive). */
	public int below(int n) {
		return n <= 1 ? 0 : (int) Math.floorMod(next() >>> 16, (long) n);
	}

	/** lo to hi, both inclusive. */
	public int range(int lo, int hi) {
		return hi <= lo ? lo : lo + below(hi - lo + 1);
	}

	public boolean chance(double p) {
		return (next() >>> 11) * 0x1.0p-53 < p;
	}

	@SafeVarargs
	public final <T> T pick(T... options) {
		return options[below(options.length)];
	}

	public <T> T pick(List<T> options) {
		return options.get(below(options.size()));
	}

	public <T> void shuffle(List<T> list) {
		for (int i = list.size() - 1; i > 0; i--) {
			int j = below(i + 1);
			T t = list.get(i);
			list.set(i, list.get(j));
			list.set(j, t);
		}
	}
}
