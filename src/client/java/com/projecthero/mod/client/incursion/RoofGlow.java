package com.projecthero.mod.client.incursion;

import com.mojang.blaze3d.systems.RenderSystem;
import com.projecthero.mod.incursion.other.OtherPlan;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the roof to go to on the other Earth. A red band round the edge of the deck, light that runs up out of it, a halo round the sign and
 * a beam into the sky, seen from the whole City through rain and fog. A few dozen quads, no blocks, so it is on Earths made before it too.
 */
final class RoofGlow {
	private static final float[] RED = { 1, .1f, .07f }, HOT = { 1, .5f, .4f }, DEEP = { .85f, .03f, .03f };
	private static final double TALL = 260;
	private static final Hex HEX = new Hex();
	private static float shown;
	private static long last;

	private RoofGlow() {
	}

	/** {@code on}: there is still an answer to be had up there. It fades in and out. */
	static void draw(WorldRenderContext ctx, MultiBufferSource.BufferSource buffers, Vec3 roof, boolean on, float secs, float far) {
		long now = System.nanoTime();
		float dt = Math.min(.1f, (now - last) / 1e9f);
		last = now;
		shown = Hex.clamp(shown + (on ? dt : -dt) / 1.5f);
		if (shown <= 0) {
			return;
		}
		Vec3 eye = ctx.camera().getPosition();
		double away = roof.distanceTo(eye), most = far * 2.6; // everything further off than four times the render distance is cut away
		double k = away > most ? most / away : 1;
		var stack = ctx.matrixStack();
		stack.pushPose();
		stack.translate((roof.x - eye.x) * k, (roof.y - eye.y) * k, (roof.z - eye.z) * k);
		stack.scale((float) k, (float) k, (float) k);
		Hex h = HEX;
		float from = RenderSystem.getShaderFogStart(), to = RenderSystem.getShaderFogEnd();
		RenderSystem.setShaderFogStart(1e6f);
		RenderSystem.setShaderFogEnd(2e6f);
		float behind = Hex.smooth(30, 60, (float) away) * shown;
		if (behind > 0) { // the houses round the square are higher than the roof: it shows through them
			h.begin(roof, eye, ctx.camera().getLeftVector(), ctx.camera().getUpVector(), secs);
			hidden(h, roof, eye, (float) away, behind * (.82f + .18f * (float) Math.sin(secs * 2.2)));
			h.through(stack, buffers);
		}
		h.begin(roof, eye, ctx.camera().getLeftVector(), ctx.camera().getUpVector(), secs);
		shapes(h, roof, eye, (float) away, secs, shown);
		h.flush(stack, buffers);
		RenderSystem.setShaderFogStart(from);
		RenderSystem.setShaderFogEnd(to);
		stack.popPose();
	}

	/** What can be seen of it behind houses: the edge of the roof and the beam. */
	private static void hidden(Hex h, Vec3 roof, Vec3 eye, float away, float a) {
		double x = OtherPlan.DECK_X + .56, n = -OtherPlan.DECK_N - .56, s = OtherPlan.DECK_S + .56, thick = .5 + Math.min(1.4, away / 200);
		Vec3[] c = { roof.add(-x, 0, n), roof.add(x, 0, n), roof.add(x, 0, s), roof.add(-x, 0, s) };
		for (int i = 0; i < 4; i++) {
			Vec3 p = c[i], q = c[(i + 1) % 4];
			h.light(up(p, -1 - thick), up(q, -1 - thick), up(q, 0), up(p, 0), RED, 1, .6f * a, .6f * a, .6f * a, .6f * a);
			h.light(up(p, 0), up(q, 0), up(q, 5), up(p, 5), RED, 1, .25f * a, .25f * a, 0, 0);
		}
		Vec3 b = roof.add(0, 0, -2), side = eye.subtract(b).multiply(1, 0, 1);
		side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : new Vec3(-side.z, 0, side.x).normalize();
		float wide = 1.1f + away * .005f;
		beam(h, b, side, wide * 2.6f, RED, false, .4f * a);
		beam(h, b, side, wide * .9f, HOT, true, .5f * a);
	}

	private static void shapes(Hex h, Vec3 roof, Vec3 eye, float away, float secs, float a) {
		float beat = .82f + .18f * (float) Math.sin(secs * 2.2);
		double x = OtherPlan.DECK_X + .56, n = -OtherPlan.DECK_N - .56, s = OtherPlan.DECK_S + .56;
		Vec3[] c = { roof.add(-x, 0, n), roof.add(x, 0, n), roof.add(x, 0, s), roof.add(-x, 0, s) };
		// from afar the band is made thicker, or it would be thinner than a pixel
		double thick = Math.max(0, Math.min(1.6, away / 160 - .4));
		for (int i = 0; i < 4; i++) {
			Vec3 p = c[i], q = c[(i + 1) % 4], out = q.subtract(p).normalize();
			out = new Vec3(out.z, 0, -out.x);
			h.paint(up(p, -1.1 - thick), up(q, -1.1 - thick), up(q, .1 + thick * .4), up(p, .1 + thick * .4), HOT, a, a, a, a);
			h.light(up(p, -1.1 - thick), up(q, -1.1 - thick), up(q, .1 + thick * .4), up(p, .1 + thick * .4), RED, 1, a * beat, a * beat, a * beat, a * beat);
			float w = .5f * a * beat; // light up out of the edge, and down over the wall
			h.light(up(p, .1), up(q, .1), up(q, 7), up(p, 7), RED, 1, w, w, 0, 0);
			h.light(up(p, -1.1).add(out.scale(.02)), up(q, -1.1).add(out.scale(.02)), up(q, -9), up(p, -9), RED, 1, w, w, 0, 0);
		}
		Vec3 sign = roof.add(SuperiorFx.CORNER);
		h.glow(sign.add(-.86, -.28, .1), 3.4f, RED, 1, .75f * a * beat);
		h.glow(roof.add(0, 2, 0), 16 + away * .05f, RED, .8f, .3f * a * beat);
		// the beam stands over the middle of the deck and turns with whoever looks at it
		Vec3 b = roof.add(0, 9, -2), side = eye.subtract(b).multiply(1, 0, 1);
		side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : new Vec3(-side.z, 0, side.x).normalize();
		float wide = 1.1f + away * .005f, close = Hex.smooth(8, 45, away); // on the roof itself it isn't in the way
		beam(h, b, side, wide * 3.6f, DEEP, false, .34f * a * close);
		beam(h, b, side, wide, HOT, true, .85f * a * close);
		beam(h, b, side, wide * 2.6f, RED, false, .7f * a * beat * close);
		for (int i = 0; i < 4; i++) { // rings of light that climb it
			float u = (secs * .16f + i / 4f) % 1;
			h.glow(b.add(0, u * 150, 0), wide * 3.2f, RED, 1, .6f * a * close * (1 - u));
		}
	}

	private static Vec3 up(Vec3 p, double y) {
		return p.add(0, y, 0);
	}

	/** Bright in the middle, nothing at both edges, and thinner and fainter the higher it goes. */
	private static void beam(Hex h, Vec3 foot, Vec3 side, float w, float[] col, boolean covers, float a) {
		int parts = 5;
		for (int i = 0; i < parts; i++) {
			double y0 = TALL * i / parts, y1 = TALL * (i + 1) / parts;
			float a0 = a * (1 - i / (float) parts), a1 = a * (1 - (i + 1) / (float) parts);
			Vec3 p = foot.add(0, y0, 0), q = foot.add(0, y1, 0);
			for (int s = -1; s <= 1; s += 2) {
				Vec3 e = side.scale(w * s);
				if (covers) {
					h.paint(p, p.add(e), q.add(e), q, col, a0, 0, 0, a1);
				} else {
					h.light(p, p.add(e), q.add(e), q, col, 1, a0, 0, 0, a1);
				}
			}
		}
	}
}
