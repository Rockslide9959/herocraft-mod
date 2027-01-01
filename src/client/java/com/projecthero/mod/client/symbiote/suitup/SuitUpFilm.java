package com.projecthero.mod.client.symbiote.suitup;

import com.projecthero.mod.symbiote.SymbioteSuitUps;

/**
 * v0.18.12: one of the three Symbiote suit-ups, as a plain function of its film time (seconds), so the suit-down is the same film run
 * backwards. {@link #field} says how high the goo stands on each square of the body and how far it has already turned into the suit.
 */
abstract class SuitUpFilm {
	static final class Out {
		/** Goo height (px), how far it has become the suit (0..1), how dark the bare skin under it is (0..1). */
		float h, s, v;
	}

	/** A drop of goo thrown off square {@code cell} at {@code t}: speeds off the skin and up (px a second), and its size (px). */
	record Drop(int cell, float t, float out, float up, float size) {
	}

	/** A sound at film time {@code t}; {@code off}: also on the way off. */
	record Beat(float t, net.minecraft.sounds.SoundEvent sound, float volume, float pitch, boolean off) {
	}

	final GooCells c = GooCells.get();
	final int style;
	final float length, eyes, jaw;
	/** When each square is covered, and when it has become the suit for good. */
	final float[] cover = new float[c.n], done = new float[c.n];
	/** When all of a body part is covered (the wearer's own outer skin layer on it can go). */
	final float[] covered = new float[6];
	Drop[] drops = {};
	Beat[] beats = {};

	SuitUpFilm(int style) {
		this.style = style;
		length = SymbioteSuitUps.seconds(style);
		eyes = SymbioteSuitUps.eyesAt(style);
		jaw = SymbioteSuitUps.jawAt(style);
	}

	void finish() {
		for (int k = 0; k < c.n; k++) {
			covered[c.part[k]] = Math.max(covered[c.part[k]], cover[k] + .08f);
		}
	}

	boolean isFace(int k) {
		return c.part[k] == GooCells.HEAD && c.face[k] == 3;
	}

	/** Only asked while {@code t < done[k]}; {@code o} comes in cleared. */
	abstract void field(int k, float t, Out o);

	/** Strands and everything else that is not on the skin. */
	abstract void extra(GooPen pen, GooRig rig, float t, Ground ground);

	/** Degrees: 0 torso lean, 1 head, 2 right arm, 3 left arm, 4 right leg, 5 left leg, each x / y / z. */
	abstract void pose(float t, float[][] p);

	/** How high the ground is (px over the wearer's feet) at a spot in body space, or NaN when there is none near. */
	interface Ground {
		float at(float x, float z);
	}

	static void set(float[] p, float x, float y, float z) {
		p[0] = x;
		p[1] = y;
		p[2] = z;
	}

	private static SuitUpFilm[] films;
	private static java.util.concurrent.Future<SuitUpFilm[]> making;

	/** Starts working the films out on another thread (a fraction of a second, once). */
	static synchronized void prepare() {
		if (films == null && making == null) {
			making = net.minecraft.Util.backgroundExecutor().submit(() -> new SuitUpFilm[] { new CrawlFilm(), new SwallowFilm(), new InsideFilm() });
		}
	}

	static SuitUpFilm get(int style) {
		if (films == null) {
			prepare();
			try {
				films = making.get();
			} catch (InterruptedException | java.util.concurrent.ExecutionException e) {
				throw new IllegalStateException("Symbiote suit-ups", e);
			}
		}
		return films[style];
	}
}
