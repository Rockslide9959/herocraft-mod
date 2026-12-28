package com.projecthero.mod.client.ironman.nano;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.fpbody.CullingBufferSource;

import net.minecraft.util.Mth;

import org.joml.Matrix4f;

import java.util.Arrays;

/**
 * v0.18.11 Mk XII nanotech: one moment of the clip as finished flat pieces in the body parts' own space. {@link NanoPainter} works it out
 * off the render thread; drawing it only puts the parts' poses on it, so it can be drawn for as many frames and views as the moment lasts.
 */
class NanoMesh {
	/** The middle of the white patch in {@link NanoBody}'s pictures (a corner no body part of a skin uses): pieces that carry their whole colour themselves. */
	static final float WHITE_U = 60 / 64f, WHITE_V = .5f;

	/** The picture of this moment (128 x 128 ABGR, laid out like a skin at two pixels to one), if it has one of its own: the armour breaking up. */
	int[] pixels;
	boolean painted;

	/** How far the chest unit's light is up. */
	float unitLight;
	/** The colour of its light and of the glow round hot pieces. */
	int unitHue, haloHue;
	int quads, halos;
	private float[] at = new float[12 * 256], normal = new float[3 * 256], uv = new float[4 * 256], halo = new float[4 * 256];
	private int[] argb = new int[256];
	private byte[] part = new byte[256], haloPart = new byte[256];
	private short[] hot = new short[256];

	void clear() {
		quads = halos = 0;
		painted = false;
		unitLight = 0f;
	}

	/** Gives this moment a picture of its own, clear but for the white patch. */
	int[] paint() {
		if (pixels == null) {
			pixels = new int[128 * 128];
		}
		Arrays.fill(pixels, 0);
		for (int y = 60; y < 68; y++) {
			Arrays.fill(pixels, y * 128 + 116, y * 128 + 124, -1);
		}
		painted = true;
		return pixels;
	}

	/** Four corners out of scratch arrays, one colour; hot 0..240 = at least this much block light (over 96: full brightness whichever way it faces). */
	void quad(int p, float[] x, float[] y, float[] z, int a, int b, int c, int d, float nx, float ny, float nz, int colour, int light, float u0, float v0, float u1, float v1) {
		int i = quads++;
		if (i == argb.length) {
			int n = i * 2;
			at = Arrays.copyOf(at, n * 12);
			normal = Arrays.copyOf(normal, n * 3);
			uv = Arrays.copyOf(uv, n * 4);
			argb = Arrays.copyOf(argb, n);
			part = Arrays.copyOf(part, n);
			hot = Arrays.copyOf(hot, n);
		}
		int o = i * 12;
		at[o] = x[a];
		at[o + 1] = y[a];
		at[o + 2] = z[a];
		at[o + 3] = x[b];
		at[o + 4] = y[b];
		at[o + 5] = z[b];
		at[o + 6] = x[c];
		at[o + 7] = y[c];
		at[o + 8] = z[c];
		at[o + 9] = x[d];
		at[o + 10] = y[d];
		at[o + 11] = z[d];
		normal[i * 3] = nx;
		normal[i * 3 + 1] = ny;
		normal[i * 3 + 2] = nz;
		uv[i * 4] = u0;
		uv[i * 4 + 1] = v0;
		uv[i * 4 + 2] = u1;
		uv[i * 4 + 3] = v1;
		argb[i] = colour;
		part[i] = (byte) p;
		hot[i] = (short) light;
	}

	void light(int p, float x, float y, float z, float strength) {
		int i = halos++;
		if (i == haloPart.length) {
			halo = Arrays.copyOf(halo, i * 8);
			haloPart = Arrays.copyOf(haloPart, i * 2);
		}
		halo[i * 4] = x;
		halo[i * 4 + 1] = y;
		halo[i * 4 + 2] = z;
		halo[i * 4 + 3] = strength;
		haloPart[i] = (byte) p;
	}

	/** @param lens the view from inside: leave out what would sit over the wearer's own eyes */
	void draw(VertexConsumer out, Matrix4f[] pose, int light, int overlay, boolean lens) {
		int was = -1;
		float ax = 0, ay = 0, az = 0, bx = 0, by = 0, bz = 0, cx = 0, cy = 0, cz = 0, dx = 0, dy = 0, dz = 0, k = 1;
		int sky = light & 0xFFFF0000, block = light & 0xFFFF;
		for (int i = 0; i < quads; i++) {
			int p = part[i];
			if (lens && p == NanoRig.HEAD) {
				continue;
			}
			if (p != was) {
				was = p;
				Matrix4f m = pose[p];
				ax = m.m00();
				ay = m.m01();
				az = m.m02();
				bx = m.m10();
				by = m.m11();
				bz = m.m12();
				cx = m.m20();
				cy = m.m21();
				cz = m.m22();
				dx = m.m30();
				dy = m.m31();
				dz = m.m32();
				k = Mth.invSqrt(ax * ax + ay * ay + az * az);
			}
			int o = i * 12;
			float x0 = at[o], y0 = at[o + 1], z0 = at[o + 2], x1 = at[o + 3], y1 = at[o + 4], z1 = at[o + 5];
			float x2 = at[o + 6], y2 = at[o + 7], z2 = at[o + 8], x3 = at[o + 9], y3 = at[o + 10], z3 = at[o + 11];
			float px = ax * x0 + bx * y0 + cx * z0 + dx, py = ay * x0 + by * y0 + cy * z0 + dy, pz = az * x0 + bz * y0 + cz * z0 + dz;
			float qx = ax * x1 + bx * y1 + cx * z1 + dx, qy = ay * x1 + by * y1 + cy * z1 + dy, qz = az * x1 + bz * y1 + cz * z1 + dz;
			float rx = ax * x2 + bx * y2 + cx * z2 + dx, ry = ay * x2 + by * y2 + cy * z2 + dy, rz = az * x2 + bz * y2 + cz * z2 + dz;
			float sx = ax * x3 + bx * y3 + cx * z3 + dx, sy = ay * x3 + by * y3 + cy * z3 + dy, sz = az * x3 + bz * y3 + cz * z3 + dz;
			float n0 = normal[i * 3], n1 = normal[i * 3 + 1], n2 = normal[i * 3 + 2];
			float nx = (ax * n0 + bx * n1 + cx * n2) * k, ny = (ay * n0 + by * n1 + cy * n2) * k, nz = (az * n0 + bz * n1 + cz * n2) * k;
			int h = hot[i];
			if (h > 96) {
				nx = 0f;
				ny = 1f;
				nz = 0f;
			}
			if (lens && CullingBufferSource.hides((px + rx) * .5f, (py + ry) * .5f, (pz + rz) * .5f, nx, ny, nz)) {
				continue;
			}
			int lit = sky | Math.max(block, h), c = argb[i];
			float u0 = uv[i * 4], v0 = uv[i * 4 + 1], u1 = uv[i * 4 + 2], v1 = uv[i * 4 + 3];
			out.addVertex(px, py, pz, c, u0, v0, overlay, lit, nx, ny, nz);
			out.addVertex(qx, qy, qz, c, u1, v0, overlay, lit, nx, ny, nz);
			out.addVertex(rx, ry, rz, c, u1, v1, overlay, lit, nx, ny, nz);
			out.addVertex(sx, sy, sz, c, u0, v1, overlay, lit, nx, ny, nz);
		}
	}

	/** Era IV: once more every piece cut out of the picture, with the light that is painted beside it (half a picture to the right). */
	void drawLight(VertexConsumer add, Matrix4f[] pose, boolean lens) {
		for (int i = 0; i < quads; i++) {
			int p = part[i], o = i * 12;
			float u0 = uv[i * 4] + .5f, v0 = uv[i * 4 + 1], u1 = uv[i * 4 + 2] + .5f, v1 = uv[i * 4 + 3];
			if (u0 == u1 || lens && p == NanoRig.HEAD) {
				continue;
			}
			Matrix4f m = pose[p];
			if (lens) {
				float a = (at[o] + at[o + 6]) * .5f, b = (at[o + 1] + at[o + 7]) * .5f, c = (at[o + 2] + at[o + 8]) * .5f;
				float n0 = normal[i * 3], n1 = normal[i * 3 + 1], n2 = normal[i * 3 + 2], k = Mth.invSqrt(m.m00() * m.m00() + m.m01() * m.m01() + m.m02() * m.m02());
				if (CullingBufferSource.hides(m.m00() * a + m.m10() * b + m.m20() * c + m.m30(), m.m01() * a + m.m11() * b + m.m21() * c + m.m31(),
						m.m02() * a + m.m12() * b + m.m22() * c + m.m32(), (m.m00() * n0 + m.m10() * n1 + m.m20() * n2) * k,
						(m.m01() * n0 + m.m11() * n1 + m.m21() * n2) * k, (m.m02() * n0 + m.m12() * n1 + m.m22() * n2) * k)) {
					continue;
				}
			}
			// this kind of drawing leaves out what is seen from behind: the corners go round the way that faces the eye, as the normal does
			float ax = at[o + 3] - at[o], ay = at[o + 4] - at[o + 1], az = at[o + 5] - at[o + 2], bx = at[o + 6] - at[o], by = at[o + 7] - at[o + 1], bz = at[o + 8] - at[o + 2];
			boolean turned = (ay * bz - az * by) * normal[i * 3] + (az * bx - ax * bz) * normal[i * 3 + 1] + (ax * by - ay * bx) * normal[i * 3 + 2] < 0;
			for (int n = 0; n < 4; n++) {
				int j = turned ? 4 - n & 3 : n, q = o + j * 3; // (both begin at the same corner, so the square is cut in two along the same line)
				float a = at[q], b = at[q + 1], c = at[q + 2];
				add.addVertex(m.m00() * a + m.m10() * b + m.m20() * c + m.m30(), m.m01() * a + m.m11() * b + m.m21() * c + m.m31(),
						m.m02() * a + m.m12() * b + m.m22() * c + m.m32(), -1, j == 0 || j == 3 ? u0 : u1, j < 2 ? v0 : v1, 0, 0xF000F0, 0f, 1f, 0f);
			}
		}
	}

	private static final float HALO = 2.5f / 16f;

	private static void corner(VertexConsumer add, float x, float y, float z, int colour, float u, float v) {
		add.addVertex(x, y, z, colour, u, v, 0, 0xF000F0, 0f, 1f, 0f);
	}

	/** The glow: one round light facing the camera in front of each hot piece, added to what is behind it. */
	void halos(VertexConsumer add, Matrix4f[] pose, boolean lens) {
		int red = haloHue >> 16 & 255, green = haloHue >> 8 & 255, blue = haloHue & 255;
		for (int i = 0; i < halos; i++) {
			int p = haloPart[i];
			if (lens && p == NanoRig.HEAD) {
				continue;
			}
			Matrix4f m = pose[p];
			float a = halo[i * 4], b = halo[i * 4 + 1], c = halo[i * 4 + 2], s = Math.min(1f, halo[i * 4 + 3] * .9f);
			float x = m.m00() * a + m.m10() * b + m.m20() * c + m.m30(), y = m.m01() * a + m.m11() * b + m.m21() * c + m.m31(),
					z = m.m02() * a + m.m12() * b + m.m22() * c + m.m32();
			float flat = Mth.invSqrt(x * x + z * z + 1e-6f), len = Mth.invSqrt(x * x + y * y + z * z + 1e-6f);
			float rx = -z * flat * HALO, rz = x * flat * HALO; // to the side
			float ux = -x * y * flat * len * HALO, uy = len / flat * HALO, uz = -z * y * flat * len * HALO; // up the screen
			int colour = 0xFF000000 | (int) (red * s) << 16 | (int) (green * s + .5f) << 8 | (int) (blue * s + .5f);
			if (lens) { // in nine pieces: only what is too near the eye goes, not the whole glow
				for (int n = 0; n < 9; n++) {
					float u = n % 3 / 3f, v = n / 3 / 3f, a0 = u * 2 - 1, b0 = v * 2 - 1, a1 = a0 + 2 / 3f, b1 = b0 + 2 / 3f, am = a0 + 1 / 3f, bm = b0 + 1 / 3f;
					if (!CullingBufferSource.hides(x + rx * am + ux * bm, y + uy * bm, z + rz * am + uz * bm, 0f, 1f, 0f)) {
						corner(add, x + rx * a0 + ux * b0, y + uy * b0, z + rz * a0 + uz * b0, colour, u, 1 - v);
						corner(add, x + rx * a1 + ux * b0, y + uy * b0, z + rz * a1 + uz * b0, colour, u + 1 / 3f, 1 - v);
						corner(add, x + rx * a1 + ux * b1, y + uy * b1, z + rz * a1 + uz * b1, colour, u + 1 / 3f, 2 / 3f - v);
						corner(add, x + rx * a0 + ux * b1, y + uy * b1, z + rz * a0 + uz * b1, colour, u, 2 / 3f - v);
					}
				}
				continue;
			}
			add.addVertex(x - rx - ux, y - uy, z - rz - uz, colour, 0f, 1f, 0, 0xF000F0, 0f, 1f, 0f);
			add.addVertex(x + rx - ux, y - uy, z + rz - uz, colour, 1f, 1f, 0, 0xF000F0, 0f, 1f, 0f);
			add.addVertex(x + rx + ux, y + uy, z + rz + uz, colour, 1f, 0f, 0, 0xF000F0, 0f, 1f, 0f);
			add.addVertex(x - rx + ux, y + uy, z - rz + uz, colour, 0f, 0f, 0, 0xF000F0, 0f, 1f, 0f);
		}
	}

	/** The soft light in front of the unit: one additive square of a round glow texture. */
	void unitGlow(VertexConsumer soft, Matrix4f body, double clear, int overlay) {
		float s = (2.1f + unitLight * 1.3f) / 16f, y = (24f - 20.4f) / 16f, z = (float) (-3.2 - clear) / 16f;
		int argb = (int) (Math.min(1f, unitLight * .30f) * 170) << 24 | unitHue;
		soft.addVertex(body, -s, y - s, z).setColor(argb).setUv(0f, 0f).setOverlay(overlay).setLight(0xF000F0).setNormal(0f, 1f, 0f);
		soft.addVertex(body, s, y - s, z).setColor(argb).setUv(1f, 0f).setOverlay(overlay).setLight(0xF000F0).setNormal(0f, 1f, 0f);
		soft.addVertex(body, s, y + s, z).setColor(argb).setUv(1f, 1f).setOverlay(overlay).setLight(0xF000F0).setNormal(0f, 1f, 0f);
		soft.addVertex(body, -s, y + s, z).setColor(argb).setUv(0f, 1f).setOverlay(overlay).setLight(0xF000F0).setNormal(0f, 1f, 0f);
	}
}
