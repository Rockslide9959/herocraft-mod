package com.projecthero.mod.client.ironman.nano;

import java.util.ArrayList;
import java.util.List;

/**
 * v0.18.11 nanotech: the player's body as the suits are laid over it, no drawing. Works in model pixels on the in-game boxes (player model:
 * head, body, arms, legs; base layer 0.05 px out, outer layer 0.25 px, helmet 0.5 px).
 *
 *   CELLS  : the body's surface in half-texel squares
 *   PLATES : rectangles of the suit's own texels, the pieces the Mk XX is made of
 *
 * Axes: +x = the wearer's right, +y up, -z forward. Face letters R F L B T D. (u, v) = texels on that face, as in the skin texture.
 */
final class NanoRig {
	static final int SUB = 2;
	static final int R = 0, F = 1, L = 2, B = 3, T = 4, D = 5;
	static final int HEAD = 0, BODY = 1, RARM = 2, LARM = 3, RLEG = 4, LLEG = 5;

	/** name, texture origin of base and outer layer, size, box centre, pivot, how far the wearer's own outer layer stands off */
	record Part(int id, int bu, int bv, int ou, int ov, int w, int h, int d, double cx, double cy, double cz, double px, double py, double pz, double outer) {
		/** The same part on slim arms: one pixel narrower on the outer side, the texels squeezed. */
		Part slim() { return id != RARM && id != LARM ? this : new Part(id, bu, bv, ou, ov, w, h, d, cx - Math.signum(cx) * .5, cy, cz, px, py, pz, outer); }
		int fw(int f) { return f == R || f == L ? d : w; }
		int fh(int f) { return f >= T ? d : h; }
		int texU(int f, boolean o) { int u = o ? ou : bu; return switch (f) { case R -> u; case F -> u + d; case L -> u + d + w; case B -> u + 2 * d + w; case T -> u + d; default -> u + d + w; }; }
		int texV(int f, boolean o) { return (o ? ov : bv) + (f >= T ? 0 : d); }
	}
	static final Part[] PARTS = {
		new Part(HEAD, 0, 0, 32, 0, 8, 8, 8, 0, 28, 0, 0, 24, 0, .5),
		new Part(BODY, 16, 16, 16, 32, 8, 12, 4, 0, 18, 0, 0, 24, 0, .25),
		new Part(RARM, 40, 16, 40, 32, 4, 12, 4, 6, 18, 0, 5, 22, 0, .25),
		new Part(LARM, 32, 48, 48, 48, 4, 12, 4, -6, 18, 0, -5, 22, 0, .25),
		new Part(RLEG, 0, 16, 0, 32, 4, 12, 4, 2, 6, 0, 1.9, 12, 0, .25),
		new Part(LLEG, 16, 48, 0, 48, 4, 12, 4, -2, 6, 0, -1.9, 12, 0, .25) };

	/** A point standing h off a face, exactly where a layer inflated by h puts it. */
	static double[] pos(Part p, int f, double u, double v, double h) {
		double x, y, z, a = 1 - 2 * u / p.fw(f), b = 1 - 2 * v / p.fh(f);
		switch (f) { case R -> { x = 1; y = b; z = a; } case F -> { x = a; y = b; z = -1; } case L -> { x = -1; y = b; z = -a; } case B -> { x = -a; y = b; z = 1; } case T -> { x = a; y = 1; z = b; } default -> { x = a; y = -1; z = b; } }
		return new double[] { p.cx + x * (p.w / 2. + h), p.cy + y * (p.h / 2. + h), p.cz + z * (p.d / 2. + h) };
	}

	static double cl(double x) { return x < 0 ? 0 : x > 1 ? 1 : x; }
	static double sm(double x) { x = cl(x); return x * x * (3 - 2 * x); }
	static double out(double x) { x = 1 - cl(x); return 1 - x * x * x; }
	static double hash(int a, int b, int c, int d) { int h = a * 374761393 + b * 668265263 + c * 1274126177 + d * 1103515245; h = (h ^ (h >>> 13)) * 1274126177; h ^= h >>> 16; return (h & 0xffffff) / (double) 0x1000000; }

	static double dist(double[] a, double[] b) { return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2])); }

	// ================================================================ the scales
	static final class Cell { int id, part, f, iu, iv, plate = -1; double u, v; }
	static final List<Cell> CELLS = new ArrayList<>();
	static final int[][][][] AT = new int[6][6][][];

	private static void buildCells() {
		for (Part p : PARTS) for (int f = 0; f < 6; f++) {
			AT[p.id][f] = new int[p.fw(f) * SUB][p.fh(f) * SUB];
			for (int i = 0; i < p.fw(f) * SUB; i++) for (int j = 0; j < p.fh(f) * SUB; j++) { Cell c = new Cell(); c.id = CELLS.size(); c.part = p.id; c.f = f; c.iu = i; c.iv = j; c.u = (i + .5) / SUB; c.v = (j + .5) / SUB; AT[p.id][f][i][j] = c.id; CELLS.add(c); }
		}
	}

	// ================================================================ the plates
	/** A rectangle of the suit's texels. */
	record Plate(int id, int part, int f, int u0, int v0, int u1, int v1) {
	}
	static final List<Plate> PLATES = new ArrayList<>();
	private static void plate(int part, int f, int u0, int v0, int u1, int v1) { PLATES.add(new Plate(PLATES.size(), part, f, u0, v0, u1, v1)); }
	/** both sides of the body at once: (part, face) on the wearer's right, mirrored on the left */
	private static void pair(int part, int f, int u0, int v0, int u1, int v1) {
		plate(part, f, u0, v0, u1, v1); Part p = PARTS[part]; int w = p.fw(f), op = part >= RARM ? part + 1 : part, of = f == R ? L : f == L ? R : f; plate(op, of, w - u1, v0, w - u0, v1);
	}

	private static void buildPlates() {
		// chest, out from the unit; the two middle columns are the reactor strip
		pair(BODY, F, 1, 1, 3, 5); pair(BODY, F, 3, 0, 4, 2); pair(BODY, F, 0, 0, 3, 1); pair(BODY, F, 0, 1, 1, 5);
		pair(BODY, F, 3, 2, 4, 7); pair(BODY, F, 1, 5, 3, 7); pair(BODY, F, 0, 5, 1, 9); pair(BODY, F, 1, 7, 4, 9); pair(BODY, F, 0, 9, 4, 12);
		pair(BODY, T, 0, 2, 4, 4); pair(BODY, T, 0, 0, 4, 2);
		pair(BODY, R, 0, 0, 4, 4); pair(BODY, R, 0, 4, 4, 8); pair(BODY, R, 0, 8, 4, 12);
		pair(BODY, B, 4, 0, 8, 3); pair(BODY, B, 4, 3, 6, 7); pair(BODY, B, 6, 3, 8, 7); pair(BODY, B, 4, 7, 8, 9); pair(BODY, B, 4, 9, 8, 12); plateD(BODY);
		// arms, shoulder to wrist, then the hands
		pair(RARM, T, 0, 0, 4, 4);
		int[] rows = { 0, 3, 6, 9 };
		for (int k = 0; k < 3; k++) { pair(RARM, F, 0, rows[k], 4, rows[k + 1]); pair(RARM, R, 0, rows[k], 4, rows[k + 1]); pair(RARM, B, 0, rows[k], 4, rows[k + 1]); pair(RARM, L, 0, rows[k], 4, rows[k + 1]); }
		for (int k = 0; k < 2; k++) { pair(RARM, F, k * 2, 9, k * 2 + 2, 12); pair(RARM, B, k * 2, 9, k * 2 + 2, 12); } pair(RARM, R, 0, 9, 4, 12); pair(RARM, L, 0, 9, 4, 12); pair(RARM, D, 0, 0, 4, 4);
		// legs, hip to ankle, then the boots
		int[] lr = { 0, 3, 6, 9 };
		for (int k = 0; k < 3; k++) { pair(RLEG, F, 0, lr[k], 4, lr[k + 1]); pair(RLEG, R, 0, lr[k], 4, lr[k + 1]); pair(RLEG, B, 0, lr[k], 4, lr[k + 1]); pair(RLEG, L, 0, lr[k], 4, lr[k + 1]); }
		pair(RLEG, T, 0, 0, 4, 4);
		pair(RLEG, F, 0, 9, 2, 12); pair(RLEG, F, 2, 9, 4, 12); pair(RLEG, R, 0, 9, 4, 12); pair(RLEG, L, 0, 9, 4, 12); pair(RLEG, B, 0, 9, 4, 12); pair(RLEG, D, 0, 0, 4, 4);
		// helmet
		plate(HEAD, D, 0, 0, 8, 8);
		pair(HEAD, B, 4, 5, 8, 8); pair(HEAD, B, 4, 2, 8, 5); pair(HEAD, B, 4, 0, 8, 2);
		pair(HEAD, R, 0, 4, 4, 8); pair(HEAD, R, 0, 0, 4, 4); pair(HEAD, R, 4, 5, 8, 8); pair(HEAD, R, 4, 2, 8, 5); pair(HEAD, R, 4, 0, 8, 2);
		pair(HEAD, T, 0, 0, 4, 3); pair(HEAD, T, 0, 3, 4, 6); pair(HEAD, T, 0, 6, 4, 8);
		pair(HEAD, F, 0, 0, 4, 2); pair(HEAD, F, 0, 6, 4, 8); pair(HEAD, F, 0, 2, 2, 6); pair(HEAD, F, 2, 2, 4, 6);
		for (Plate p : PLATES) for (int i = p.u0 * SUB; i < p.u1 * SUB; i++) for (int j = p.v0 * SUB; j < p.v1 * SUB; j++) { Cell c = CELLS.get(AT[p.part][p.f][i][j]); if (c.plate >= 0) throw new IllegalStateException("two plates on a texel: " + p + " / " + PLATES.get(c.plate)); c.plate = p.id; }
		for (Cell c : CELLS) if (c.plate < 0) throw new IllegalStateException("no plate: part " + c.part + " face " + c.f + " " + c.u + "," + c.v);
	}
	private static void plateD(int part) { plate(part, D, 0, 0, 8, 4); }

	static { buildCells(); buildPlates(); }

	/** Builds the tables: called off the render thread when the game starts. */
	static void load() {
	}
}
