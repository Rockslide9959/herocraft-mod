package com.projecthero.mod.client.space.viltrum;

import com.projecthero.mod.space.viltrum.ViltrumNet;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * v0.18.7 the Viltrum Star Chart's hologram: a 4-second star map over the middle of the screen. Stars fade in, the old routes (Earth,
 * Moon, Mars, the icy moon) light up, then a red line runs out past the belt to Viltrum, which pulses with its name and the arena's
 * coordinates. Drawn flat on the HUD (no world rendering), so it shows the same in any view.
 */
public final class ViltrumChartHud {
	public static final int LENGTH = 80;
	private static long start = -1000;
	private static ViltrumNet.ChartPayload last;

	/** Star positions on the map, -1..1, fixed. */
	private static final float[][] STARS = new float[70][];
	/** The known bodies on the map (Earth at the middle), then Viltrum far off at the edge. */
	private static final float[][] BODIES = { { 0, 0 }, { 0.12f, -0.1f }, { 0.36f, -0.22f }, { 0.62f, 0.18f }, { -0.78f, 0.52f } };
	private static final int[] COLOURS = { 0x6FB4FF, 0xD8D8D8, 0xE0663A, 0xBFE6FF, 0xE0302A };

	static {
		long s = 0x5EED;
		for (int i = 0; i < STARS.length; i++) {
			s = s * 6364136223846793005L + 1442695040888963407L;
			float x = ((s >>> 33) % 2000) / 1000f - 1;
			s = s * 6364136223846793005L + 1442695040888963407L;
			float y = ((s >>> 33) % 2000) / 1000f - 1;
			STARS[i] = new float[] { x, y, ((s >>> 20) % 100) / 100f };
		}
	}

	private ViltrumChartHud() {
	}

	public static void play(ViltrumNet.ChartPayload p) {
		Minecraft mc = Minecraft.getInstance();
		start = mc.level == null ? 0 : mc.level.getGameTime();
		last = p;
	}

	public static boolean showing() {
		Minecraft mc = Minecraft.getInstance();
		return last != null && mc.level != null && mc.level.getGameTime() - start < LENGTH;
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (!showing() || mc.options.hideGui) {
			return;
		}
		float t = mc.level.getGameTime() - start + delta.getGameTimeDeltaPartialTick(false);
		float in = Mth.clamp(t / 8f, 0, 1), out = Mth.clamp((LENGTH - t) / 10f, 0, 1), a = in * out;
		int w = g.guiWidth(), h = g.guiHeight();
		int half = Math.min(110, Math.min(w, h) / 2 - 24), cx = w / 2, cy = h / 2 - 10;
		// the panel: a faint cyan glass disc, scan lines
		g.fill(cx - half - 6, cy - half - 6, cx + half + 6, cy + half + 6, argb(a * 0.55f, 0x04101C));
		frame(g, cx - half - 6, cy - half - 6, cx + half + 6, cy + half + 6, argb(a * 0.9f, 0x5FD3FF));
		for (int y = cy - half; y < cy + half; y += 3) {
			g.fill(cx - half, y, cx + half, y + 1, argb(a * 0.06f, 0x5FD3FF));
		}
		// stars twinkle in
		for (float[] s : STARS) {
			float k = Mth.clamp((t - s[2] * 14) / 6f, 0, 1) * (0.55f + 0.45f * Mth.sin(t * 0.3f + s[2] * 20));
			int x = cx + Math.round(s[0] * half), y = cy + Math.round(s[1] * half);
			g.fill(x, y, x + 1, y + 1, argb(a * k, 0xD8F6FF));
		}
		// the known worlds and their routes
		for (int i = 0; i < 4; i++) {
			float k = Mth.clamp((t - 10 - i * 3) / 6f, 0, 1);
			if (i > 0) {
				line(g, cx, cy, half, BODIES[i - 1], BODIES[i], k, argb(a * 0.6f, 0x5FD3FF));
			}
			dot(g, cx, cy, half, BODIES[i], 2, argb(a * k, COLOURS[i]));
		}
		// the red line out to Viltrum
		float run = Mth.clamp((t - 26) / 20f, 0, 1);
		line(g, cx, cy, half, BODIES[0], BODIES[4], run, argb(a, 0xFF4A3A));
		if (run >= 1) {
			float pulse = 0.6f + 0.4f * Mth.sin(t * 0.5f);
			int r = 3 + Math.round(2 * pulse);
			dot(g, cx, cy, half, BODIES[4], r, argb(a, 0xE0302A));
			int vx = cx + Math.round(BODIES[4][0] * half), vy = cy + Math.round(BODIES[4][1] * half);
			frame(g, vx - r - 4, vy - r - 4, vx + r + 4, vy + r + 4, argb(a * pulse, 0xFFB08A));
			Font f = mc.font;
			g.drawString(f, Component.translatable("hud.projecthero.viltrum.chart_title"), vx + r + 7, vy - 4, argb(a, 0xFF6A50), true);
		}
		Font f = mc.font;
		Component title = Component.translatable(last.fresh() ? "hud.projecthero.viltrum.chart_sub" : "hud.projecthero.viltrum.chart_known");
		g.drawCenteredString(f, title, cx, cy - half - 2 - 12, argb(a, 0x5FD3FF));
		if (t > 46) {
			g.drawCenteredString(f, Component.translatable("hud.projecthero.viltrum.chart_arena", last.arenaX(), last.arenaZ()), cx, cy + half + 10,
					argb(a * Mth.clamp((t - 46) / 6f, 0, 1), 0xF0BF4C));
		}
	}

	private static void dot(GuiGraphics g, int cx, int cy, int half, float[] p, int r, int c) {
		int x = cx + Math.round(p[0] * half), y = cy + Math.round(p[1] * half);
		g.fill(x - r, y - r, x + r + 1, y + r + 1, c);
	}

	/** A dotted line from {@code a} to {@code b}, drawn {@code k} of the way. */
	private static void line(GuiGraphics g, int cx, int cy, int half, float[] a, float[] b, float k, int c) {
		float x0 = cx + a[0] * half, y0 = cy + a[1] * half, x1 = cx + b[0] * half, y1 = cy + b[1] * half;
		int n = (int) (Math.hypot(x1 - x0, y1 - y0) / 2);
		for (int i = 0; i <= n * k; i++) {
			float u = i / (float) Math.max(1, n);
			int x = Math.round(Mth.lerp(u, x0, x1)), y = Math.round(Mth.lerp(u, y0, y1));
			g.fill(x, y, x + 1, y + 1, c);
		}
	}

	private static void frame(GuiGraphics g, int x0, int y0, int x1, int y1, int c) {
		g.fill(x0, y0, x1, y0 + 1, c);
		g.fill(x0, y1 - 1, x1, y1, c);
		g.fill(x0, y0, x0 + 1, y1, c);
		g.fill(x1 - 1, y0, x1, y1, c);
	}

	private static int argb(float a, int rgb) {
		return (Mth.clamp(Math.round(a * 255), 0, 255) << 24) | rgb;
	}
}
