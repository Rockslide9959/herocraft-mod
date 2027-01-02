package com.projecthero.mod.client.ironman;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import com.mojang.blaze3d.vertex.VertexConsumer;

import com.projecthero.mod.ironman.gantry.SuitFilm;
import com.projecthero.mod.ironman.gantry.SuitFilm.Piece;
import com.projecthero.mod.ironman.gantry.SuitFilm.Place;

import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

/**
 * v0.18.11: draws a worn suit in the solid pieces of a suit-up film ({@link SuitFilm}). Every quad of the armour is cut along the
 * pieces' boxes, so each keeps its own skin whatever Mark it is; one that is off the body also has steel behind its skin. The boxes
 * share out the whole of a part, and a piece that is home is drawn exactly where the plain armour is, so nothing jumps as a film ends.
 */
final class SuitFilmPlates {
	private SuitFilmPlates() {
	}

	/**
	 * A film as a choreography of {@link IronManPlates}. {@code rest} (may be null) moves, plate by plate, the parts the film has no solid
	 * pieces for: the helmet, which goes on the way it did before the film.
	 */
	record Solid(SuitFilm.Frame frame, IronManPlates.Choreo rest) implements IronManPlates.Choreo {
		@Override
		public void plate(int part, int face, int row, int rows, int col, int cols, IronManPlates.Plate p) {
			if (rest != null) {
				rest.plate(part, face, row, rows, col, cols, p);
			}
		}
	}

	/** The steel edge a plate that runs down his limb goes ahead with (pixels: how far proud of him, how high). */
	private static final float LIP = 0.34f, LIP_HIGH = 0.28f;
	private static final int STEEL = 0x59606B, EDGE = 0x8E95A2;
	private static final Place AT = new Place();
	private static final Matrix4f M = new Matrix4f();
	private static final Vector3f OFF = new Vector3f(), N = new Vector3f();
	private static final Vector4f OUT = new Vector4f();
	private static final float[] X = new float[4], Y = new float[4], Z = new float[4], U = new float[4], V = new float[4];

	/** The steel behind the pieces of {@code part} that are away: once for each bone, in texels of {@code skin}. */
	static void backs(SuitFilm.Frame frame, int part, GeoQuad skin, Matrix4f base, Matrix4f limb, VertexConsumer buffer, int light, int overlay, int colour) {
		Piece[] pieces = part == SuitFilm.DOME ? null : frame.pieces(part);
		if (pieces == null) {
			return;
		}
		GeoVertex[] v = skin.vertices();
		float u = (v[0].texU() + v[2].texU()) / 2, w = (v[0].texV() + v[2].texV()) / 2;
		for (Piece p : pieces) {
			frame.place(p, AT);
			if (AT.home || AT.hidden) {
				continue;
			}
			matrix(base, limb);
			float in = 0.12f / 16f;
			if (AT.top < p.hi[1]) { // running down: nothing of it above the edge it comes out from
				if (AT.top - p.lo[1] < 0.02f) {
					continue;
				}
				float e = LIP / 16f;
				steel(p.lo[0] / 16f - (p.cutLo[0] < -99f ? e : 0f), p.hi[0] / 16f + (p.cutHi[0] > 99f ? e : 0f), p.lo[1] / 16f - 0.002f, Math.min(AT.top, p.lo[1] + LIP_HIGH) / 16f,
						p.lo[2] / 16f - (p.cutLo[2] < -99f ? e : 0f), p.hi[2] / 16f + (p.cutHi[2] > 99f ? e : 0f), u, w, buffer, light, overlay, colour, EDGE);
				continue;
			}
			steel(p.lo[0] / 16f + in, p.hi[0] / 16f - in, p.lo[1] / 16f + in, p.hi[1] / 16f - in, p.lo[2] / 16f + in, p.hi[2] / 16f - in, u, w, buffer, light, overlay, colour, STEEL);
		}
	}

	/** A box of steel. */
	private static void steel(float x0, float x1, float y0, float y1, float z0, float z1, float u, float w, VertexConsumer buffer, int light, int overlay, int colour, int sides) {
		for (int f = 0; f < 6; f++) {
			boolean far = (f & 1) == 1;
			float a = far ? 1f : -1f, nx = f < 2 ? a : 0f, ny = f / 2 == 1 ? a : 0f, nz = f > 3 ? a : 0f;
			for (int i = 0; i < 4; i++) {
				boolean s = i == 1 || i == 2, t = i > 1;
				if (far) {
					s = !s;
				}
				float x = f < 2 ? far ? x1 : x0 : s ? x1 : x0;
				float y = f / 2 == 1 ? far ? y1 : y0 : f < 2 ? s ? y1 : y0 : t ? y1 : y0;
				float z = f > 3 ? far ? z1 : z0 : t ? z1 : z0;
				vertex(x, y, z, u, w, nx, ny, nz, buffer, light, overlay, IronManPlates.tint(colour, f / 2 == 1 ? EDGE : sides));
			}
		}
	}

	/** One quad of {@code part}'s armour, piece by piece. False: all of them are home, draw it the ordinary way. */
	static boolean quad(SuitFilm.Frame frame, int part, GeoQuad quad, float nx, float ny, float nz, Matrix4f base, Matrix4f limb, VertexConsumer buffer,
			int light, int overlay, int colour) {
		Piece[] pieces = frame.pieces(part);
		if (pieces == null || frame.home(part)) {
			return false;
		}
		GeoVertex[] v = quad.vertices();
		for (Piece p : pieces) {
			frame.place(p, AT);
			if (AT.hidden || !cut(v, p, nx, ny, nz, part == SuitFilm.FACE)) {
				continue;
			}
			matrix(base, limb);
			for (int i = 0; i < 4; i++) {
				vertex(X[i], Y[i], Z[i], U[i], V[i], nx, ny, nz, buffer, light, overlay, colour);
			}
		}
		return true;
	}

	private static void matrix(Matrix4f base, Matrix4f limb) {
		M.set(AT.loose ? base : limb).mul(AT.m);
		base.transformDirection(OFF.set(AT.off));
	}

	/** Cuts the quad (its sides run along the axes) to the piece's box; false = none of it is in there. */
	private static boolean cut(GeoVertex[] v, Piece p, float nx, float ny, float nz, boolean whole) {
		Vector3f o = v[0].position(), a = v[1].position(), b = v[3].position();
		if (!whole) {
			float mx = (o.x() + v[2].position().x()) * 8f, my = (o.y() + v[2].position().y()) * 8f, mz = (o.z() + v[2].position().z()) * 8f;
			// the way it faces it has to lie in the box itself
			if (nx != 0f && (mx < p.cutLo[0] || mx >= p.cutHi[0]) || ny != 0f && (my < p.cutLo[1] || my >= Math.min(p.cutHi[1], AT.top))
					|| nz != 0f && (mz < p.cutLo[2] || mz >= p.cutHi[2])) {
				return false;
			}
		}
		float x0 = 9f, x1 = -9f, y0 = 9f, y1 = -9f, z0 = 9f, z1 = -9f;
		for (int i = 0; i < 4; i++) {
			Vector3f q = v[i].position();
			X[i] = q.x();
			Y[i] = q.y();
			Z[i] = q.z();
			if (!whole) {
				X[i] = clamp(X[i], p.cutLo[0], p.cutHi[0]);
				Y[i] = clamp(Y[i], p.cutLo[1], Math.min(p.cutHi[1], AT.top));
				Z[i] = clamp(Z[i], p.cutLo[2], p.cutHi[2]);
			}
			x0 = Math.min(x0, X[i]);
			x1 = Math.max(x1, X[i]);
			y0 = Math.min(y0, Y[i]);
			y1 = Math.max(y1, Y[i]);
			z0 = Math.min(z0, Z[i]);
			z1 = Math.max(z1, Z[i]);
			float s = along(o, a, X[i], Y[i], Z[i]), t = along(o, b, X[i], Y[i], Z[i]);
			U[i] = v[0].texU() + (v[1].texU() - v[0].texU()) * s + (v[3].texU() - v[0].texU()) * t;
			V[i] = v[0].texV() + (v[1].texV() - v[0].texV()) * s + (v[3].texV() - v[0].texV()) * t;
		}
		float e = 1.0e-5f;
		return (nx != 0f || x1 - x0 > e) && (ny != 0f || y1 - y0 > e) && (nz != 0f || z1 - z0 > e);
	}

	private static float clamp(float v, float lo, float hi) {
		return Math.max(lo / 16f, Math.min(hi / 16f, v));
	}

	private static float along(Vector3f o, Vector3f e, float x, float y, float z) {
		float ex = e.x() - o.x(), ey = e.y() - o.y(), ez = e.z() - o.z(), l = ex * ex + ey * ey + ez * ez;
		return l < 1.0e-9f ? 0f : ((x - o.x()) * ex + (y - o.y()) * ey + (z - o.z()) * ez) / l;
	}

	private static void vertex(float x, float y, float z, float u, float v, float nx, float ny, float nz, VertexConsumer buffer, int light, int overlay, int colour) {
		M.transform(OUT.set(x, y, z, 1f));
		M.transformDirection(N.set(nx, ny, nz)).normalize();
		buffer.addVertex(OUT.x + OFF.x, OUT.y + OFF.y, OUT.z + OFF.z, colour, u, v, overlay, light, N.x, N.y, N.z);
	}
}
