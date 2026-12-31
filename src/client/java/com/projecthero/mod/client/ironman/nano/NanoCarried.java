package com.projecthero.mod.client.ironman.nano;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.util.Mth;

import org.joml.Matrix4f;

/** v0.18.11 Extremis: a nanotech suit's chest unit by itself in the world ({@code SuitCarrierEntity}), the same one that sits on the chest. */
public final class NanoCarried {
	/** The Mk XII's own red. */
	private static final float[] RED = { 1f, .05f, .03f };

	private NanoCarried() {
	}

	/** {@code pose} at the unit's middle, its face towards +z; {@code sink} 0..1: how far it is gone into the suit's breastplate. */
	public static void unit(String suitId, PoseStack pose, VertexConsumer vc, float daylight, double sink) {
		int mark;
		try {
			mark = Integer.parseInt(suitId.substring(suitId.lastIndexOf('_') + 1));
		} catch (NumberFormatException e) {
			return;
		}
		NanoLook look = NanoLook.of(suitId);
		Matrix4f m = pose.last().pose();
		NanoUnits.Slab slab = (pts, lo, hi, bev, c, e) -> slab(m, vc, daylight, pts, lo, hi, bev, c, e);
		NanoUnits.draw(slab, mark, 0, 0, 0, 1, sink, look == null || look.hot == null ? RED : look.hot);
		double r = 1.5; // its back
		quad(m, vc, daylight * .5f, new float[] { .05f, .05f, .06f }, null, new double[][] { { -r, -r, -.02 }, { r, -r, -.02 }, { r, r, -.02 }, { -r, r, -.02 } });
	}

	private static void slab(Matrix4f m, VertexConsumer vc, float day, double[][] pts, double lo, double hi, double bev, float[] c, float[] e) {
		int n = pts.length;
		double cx = 0, cy = 0;
		for (double[] p : pts) {
			cx += p[0] / n;
			cy += p[1] / n;
		}
		double[][] in = new double[n][];
		for (int i = 0; i < n; i++) {
			double dx = pts[i][0] - cx, dy = pts[i][1] - cy, k = 1 - bev / Math.hypot(dx, dy);
			in[i] = new double[] { cx + dx * k, cy + dy * k, hi };
		}
		float[] metal = e == null ? c : new float[] { .1f, .1f, .1f }, side = { metal[0] * .8f, metal[1] * .8f, metal[2] * .8f };
		float[] glow = e == null ? null : new float[] { e[0] * .3f, e[1] * .3f, e[2] * .3f };
		double[] mid = { cx, cy, hi };
		for (int i = 0; i < n; i++) {
			int j = (i + 1) % n;
			quad(m, vc, day * .8f, side, glow, new double[][] { { pts[i][0], pts[i][1], lo }, { pts[j][0], pts[j][1], lo }, in[j], in[i] });
			quad(m, vc, day, metal, e, new double[][] { mid, in[i], in[j], mid });
		}
	}

	private static void quad(Matrix4f m, VertexConsumer vc, float day, float[] c, float[] e, double[][] p) {
		int r = shade(c[0], day, e == null ? 0 : e[0]), g = shade(c[1], day, e == null ? 0 : e[1]), b = shade(c[2], day, e == null ? 0 : e[2]);
		for (double[] v : p) {
			vc.addVertex(m, (float) (-v[0] / 16), (float) (v[1] / 16), (float) (v[2] / 16)).setColor(r, g, b, 255);
		}
	}

	private static int shade(float metal, float day, float light) {
		return Math.round(255f * (float) Math.pow(Mth.clamp(metal * day * day + light, 0f, 1f), 1 / 2.2));
	}
}
