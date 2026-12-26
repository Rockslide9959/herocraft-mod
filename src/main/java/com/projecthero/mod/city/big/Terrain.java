package com.projecthero.mod.city.big;

/** The land a City is planned on: an estimate of the natural ground height, sampled every {@link #STEP} blocks. */
public final class Terrain {
	public static final int STEP = 16;
	/** The sea level the City's rivers and docks are filled to. */
	public static final int SEA = 62;

	/** Height of the natural ground at a world column (top block of the ground, not the water). */
	@FunctionalInterface
	public interface Heights {
		double at(int x, int z);
	}

	public final int half;
	public final int n;
	/** Tenths of a block, row by row (z first). */
	public final short[] tenths;

	public Terrain(int half, short[] tenths) {
		this.half = half;
		this.n = half * 2 / STEP + 1;
		if (tenths.length != n * n) {
			throw new IllegalArgumentException("a City terrain of " + half + " needs " + n * n + " samples, got " + tenths.length);
		}
		this.tenths = tenths;
	}

	/** Samples {@code h} around {@code (cx, cz)}, out to at least {@code reach} blocks. */
	public static Terrain sample(Heights h, int cx, int cz, int reach) {
		int half = (reach + STEP - 1) / STEP * STEP;
		int n = half * 2 / STEP + 1;
		short[] t = new short[n * n];
		for (int j = 0; j < n; j++) {
			for (int i = 0; i < n; i++) {
				t[j * n + i] = (short) Math.round(10 * h.at(cx - half + i * STEP, cz - half + j * STEP));
			}
		}
		return new Terrain(half, t);
	}

	/** The estimate at a plan position, smooth between the samples. */
	public double at(int u, int v) {
		double x = Math.max(0, Math.min(n - 1.001, (u + half) / (double) STEP));
		double z = Math.max(0, Math.min(n - 1.001, (v + half) / (double) STEP));
		int i = (int) x;
		int j = (int) z;
		double fx = x - i;
		double fz = z - j;
		fx = fx * fx * (3 - 2 * fx);
		fz = fz * fz * (3 - 2 * fz);
		double a = tenths[j * n + i] * (1 - fx) + tenths[j * n + i + 1] * fx;
		double b = tenths[(j + 1) * n + i] * (1 - fx) + tenths[(j + 1) * n + i + 1] * fx;
		return (a * (1 - fz) + b * fz) / 10;
	}
}
