package com.projecthero.mod.client.ironman;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.projecthero.mod.ironman.suit.MicroRepeaterCall;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "dont have all the text on your hud to show that things are happening, there should only be like 1 or 2 visual indicators
 * and small ones at that"): all a call shows on the screen. A little suit by the left edge whose parts light as they lock on, and a small
 * arrow at the edge of the view towards the incoming armour (over it, when it is in view). Blue on its way, amber while it waits outside
 * with no way in. No words, no numbers, no box.
 */
final class SuitFlightHud {
	private static final int LIT = 0xFF7FE6FF, DARK = 0x66303A44, EDGE = 0xA0101418, AMBER = 0xFFFFB84A;
	/** Where the little suit stands. */
	private static final int X = 7, W = 13, H = 22;

	private SuitFlightHud() {
	}

	static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui || mc.screen != null) {
			return;
		}
		MicroRepeaterCall.State st = MicroRepeaterCall.shown(mc.player);
		float partial = delta.getGameTimeDeltaPartialTick(false);
		if (st == null) {
			SuitFlightClient.Flight w = SuitFlightClient.whole(mc.player.getId());
			if (w != null) { // a suit that comes in one piece: the same little suit, breathing, and the same arrow
				float time = mc.player.level().getGameTime() % 24000 + partial;
				figure(g, null, time, w.waiting());
				arrow(g, mc, w, partial, time, w.waiting());
			} else if (IronManSentryClient.waitingOutside()) { // one of your own on its way to a squad mate, a dog or its place, with no way in
				figure(g, null, mc.player.level().getGameTime() % 24000 + partial, true);
			}
			return;
		}
		float age = mc.player.level().getGameTime() - st.start() + partial;
		SuitFlightClient.Flight f = SuitFlightClient.of(mc.player.getId());
		boolean waiting = f != null && f.waiting();
		figure(g, st, age, waiting);
		if (f != null && !st.allOn()) {
			arrow(g, mc, f, partial, age, waiting);
		}
	}

	private static void figure(GuiGraphics g, MicroRepeaterCall.State st, float age, boolean waiting) {
		int x = X, y = g.guiHeight() / 2 - H / 2;
		if (st == null) {
			int c = mix(DARK, waiting ? AMBER : LIT, 0.35f + 0.2f * Mth.sin(age * 0.2f));
			for (Part p : Part.values()) {
				int[] r = box(p);
				g.fill(x + r[0] - 1, y + r[1] - 1, x + r[2] + 1, y + r[3] + 1, EDGE);
				g.fill(x + r[0], y + r[1], x + r[2], y + r[3], c);
			}
			return;
		}
		var t = st.timing();
		for (Part p : Part.values()) {
			int[] r = box(p);
			float on = st.on(p) ? Mth.clamp((age - t.arrive(p)) / 4f, 0f, 1f) : 0f;
			float flash = st.on(p) ? 1f - Mth.clamp((age - t.arrive(p)) / 9f, 0f, 1f) : 0f;
			int c = mix(waiting ? mix(DARK, AMBER, 0.25f + 0.15f * Mth.sin(age * 0.2f)) : DARK, LIT, on);
			c = mix(c, 0xFFFFFFFF, flash * on * 0.8f);
			g.fill(x + r[0] - 1, y + r[1] - 1, x + r[2] + 1, y + r[3] + 1, EDGE);
			g.fill(x + r[0], y + r[1], x + r[2], y + r[3], c);
		}
	}

	/** Each part on the little suit, seen from the front (its right is on the left): x0, y0, x1, y1. */
	private static int[] box(Part p) {
		return switch (p) {
			case HELMET -> new int[] { 5, 0, 8, 2 };
			case FACEPLATE -> new int[] { 5, 2, 8, 4 };
			case CHEST -> new int[] { 4, 5, 9, 8 };
			case BACK -> new int[] { 4, 9, 9, 11 };
			case RIGHT_SHOULDER -> new int[] { 1, 5, 3, 8 };
			case LEFT_SHOULDER -> new int[] { 10, 5, 12, 8 };
			case RIGHT_GAUNTLET -> new int[] { 1, 9, 3, 12 };
			case LEFT_GAUNTLET -> new int[] { 10, 9, 12, 12 };
			case RIGHT_HIP -> new int[] { 4, 12, 6, 16 };
			case LEFT_HIP -> new int[] { 7, 12, 9, 16 };
			case RIGHT_BOOT -> new int[] { 4, 17, 6, 21 };
			case LEFT_BOOT -> new int[] { 7, 17, 9, 21 };
		};
	}

	private static void arrow(GuiGraphics g, Minecraft mc, SuitFlightClient.Flight f, float partial, float age, boolean waiting) {
		// the middle of what is still out there
		Vec3 sum = Vec3.ZERO;
		int n = 0;
		for (Part p : Part.values()) {
			if (!f.landed(p.ordinal())) {
				sum = sum.add(f.pos(p.ordinal(), partial));
				n++;
			}
		}
		if (n == 0) {
			return;
		}
		Camera cam = mc.gameRenderer.getMainCamera();
		Vec3 to = sum.scale(1.0 / n).subtract(cam.getPosition());
		double dist = to.length();
		float show = (float) Mth.clamp((dist - 4) / 4, 0, 1); // gone once they are all round you
		if (show <= 0.02f) {
			return;
		}
		Vector3f v = new Vector3f((float) to.x, (float) to.y, (float) to.z).rotate(new Quaternionf(cam.rotation()).conjugate());
		// (camera space: x right, y up, looking down -z)
		float w = g.guiWidth(), h = g.guiHeight(), cx = w / 2, cy = h / 2;
		float tan = (float) Math.tan(Math.toRadians(mc.options.fov().get()) / 2);
		float sx = 0, sy = 0;
		boolean ahead = v.z < -0.05f;
		if (ahead) {
			sx = v.x / -v.z / tan * cy;
			sy = -v.y / -v.z / tan * cy;
		}
		float mx = Math.min(cx - 26, cy * 1.5f), my = cy - 44; // clear of the hotbar and the little suit
		int rgb = waiting ? AMBER : LIT;
		float pulse = waiting ? 0.65f + 0.35f * Mth.sin(age * 0.25f) : 0.85f;
		int colour = (int) (255 * show * pulse) << 24 | rgb & 0xFFFFFF;
		if (ahead && Math.abs(sx) < mx && Math.abs(sy) < my) {
			chevron(g, cx + sx, Math.max(12, cy + sy - 9), (float) Math.PI / 2, colour); // over it, pointing down at it
			return;
		}
		float dx = v.x, dy = -v.y;
		if (Math.abs(dx) + Math.abs(dy) < 1e-3f) {
			dy = 1;
		}
		float len = (float) Math.sqrt(dx * dx + dy * dy);
		dx /= len;
		dy /= len;
		chevron(g, cx + dx * mx, cy + dy * my, (float) Math.atan2(dy, dx), colour);
	}

	/** A small arrow head at (x, y) pointing along {@code angle}. */
	private static void chevron(GuiGraphics g, float x, float y, float angle, int argb) {
		var pose = g.pose();
		pose.pushPose();
		pose.translate(x, y, 0);
		pose.mulPose(new Quaternionf().rotationZ(angle));
		int shade = (argb >>> 24) * 3 / 5 << 24 | 0x101418;
		for (int i = -4; i <= 4; i++) {
			int a = 4 - Math.abs(i);
			g.fill(a - 4, i - 1, a + 2, i + 2, shade);
		}
		for (int i = -3; i <= 3; i++) {
			int a = 3 - Math.abs(i);
			g.fill(a - 2, i, a + 1, i + 1, argb);
		}
		pose.popPose();
	}

	private static int mix(int a, int b, float t) {
		int out = 0;
		for (int s = 0; s < 32; s += 8) {
			int p = a >>> s & 255, q = b >>> s & 255;
			out |= Math.round(p + (q - p) * t) << s;
		}
		return out;
	}
}
