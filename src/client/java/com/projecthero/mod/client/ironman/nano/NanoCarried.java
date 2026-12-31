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

	private static final int FRAMES = 24;
	private static final java.util.Map<net.minecraft.resources.ResourceLocation, net.minecraft.resources.ResourceLocation[]> FLOWS = new java.util.HashMap<>();

	/** The armour texture {@code base} with only {@code p} (0..1) of its pixels there yet, the newest ones still bare dark nanites. Render thread only. */
	public static net.minecraft.resources.ResourceLocation flow(net.minecraft.resources.ResourceLocation base, float p) {
		if (p >= 1f) {
			return base;
		}
		net.minecraft.resources.ResourceLocation[] all = FLOWS.computeIfAbsent(base, NanoCarried::flows);
		return all.length == 0 ? base : all[Mth.clamp((int) (p * FRAMES), 0, FRAMES - 1)];
	}

	private static net.minecraft.resources.ResourceLocation[] flows(net.minecraft.resources.ResourceLocation base) {
		var mc = net.minecraft.client.Minecraft.getInstance();
		var res = mc.getResourceManager().getResource(base);
		if (res.isEmpty()) {
			return new net.minecraft.resources.ResourceLocation[0];
		}
		try (var in = res.get().open(); var src = com.mojang.blaze3d.platform.NativeImage.read(in)) {
			var out = new net.minecraft.resources.ResourceLocation[FRAMES];
			for (int k = 0; k < FRAMES; k++) {
				float p = k / (float) FRAMES;
				var img = new com.mojang.blaze3d.platform.NativeImage(src.getWidth(), src.getHeight(), true);
				for (int y = 0; y < src.getHeight(); y++) {
					for (int x = 0; x < src.getWidth(); x++) {
						int c = src.getPixelRGBA(x, y), h = (x * 73856093 ^ y * 19349663) * 0x9E3779B1;
						float when = ((h >>> 8) & 0xFFFF) / 65536f * 0.8f;
						if (c >>> 24 == 0 || p <= when) {
							img.setPixelRGBA(x, y, 0);
						} else {
							img.setPixelRGBA(x, y, p - when < 0.2f ? 0xFF302A28 : c);
						}
					}
				}
				out[k] = com.projecthero.mod.ProjectHeroMod.id("dynamic/nano_flow/" + base.getPath().replaceAll("[^a-z0-9_]", "_") + "_" + k);
				mc.getTextureManager().register(out[k], new net.minecraft.client.renderer.texture.DynamicTexture(img));
			}
			return out;
		} catch (java.io.IOException e) {
			return new net.minecraft.resources.ResourceLocation[0];
		}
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
