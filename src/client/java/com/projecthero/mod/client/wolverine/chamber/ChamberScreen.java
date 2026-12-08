package com.projecthero.mod.client.wolverine.chamber;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.lwjgl.glfw.GLFW;

import com.projecthero.mod.wolverine.WolverineConfig;
import com.projecthero.mod.wolverine.chamber.ChamberTrial;

import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * The minigame: a strip along the bottom so the tank stays in view. A heartbeat trace runs right to left; every beat carries one of the
 * player's own movement keys (the arrow keys work too) and wants it as it crosses the line. Above it the three stages, below it the Healing
 * Factor that is draining. All of it in GUI pixels from the window's scaled size, so it fits from 320 x 240 up.
 */
public class ChamberScreen extends Screen {
	private static final String KEY = "screen.projecthero.adamantium_chamber.";
	private static final int TRACK_H = 30;
	/** How far ahead the strip shows, in ms. */
	private static final int AHEAD_MS = 2_400;
	private static final int[] ARROWS = {GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_RIGHT};
	private static final int[] LANE_COLOURS = {0xFF5AB8E8, 0xFFE8B04A, 0xFF7AD67A, 0xFFE07AC0};
	/** Keys that are down, so a held key's repeats don't count as presses. */
	private final Set<Integer> down = new HashSet<>();

	public ChamberScreen() {
		super(Component.translatable(KEY + "title"));
	}

	private static KeyMapping[] moveKeys() {
		var o = Minecraft.getInstance().options;
		return new KeyMapping[] {o.keyLeft, o.keyDown, o.keyUp, o.keyRight};
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (!down.add(key)) {
			return true;
		}
		KeyMapping[] move = moveKeys();
		for (int lane = 0; lane < ChamberTrial.LANES; lane++) {
			if (key == ARROWS[lane] || move[lane].matches(key, scan)) {
				ChamberClient.press(lane);
				break;
			}
		}
		return true;
	}

	@Override
	public boolean keyReleased(int key, int scan, int mods) {
		down.remove(key);
		return true;
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		KeyMapping[] move = moveKeys();
		for (int lane = 0; lane < ChamberTrial.LANES; lane++) {
			if (move[lane].matchesMouse(button)) {
				ChamberClient.press(lane);
				break;
			}
		}
		return true;
	}

	// ------------------------------------------------------------------ drawing

	static void panel(GuiGraphics g, int x, int y, int w, int h) {
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF4A565E);
		g.fillGradient(x, y, x + w, y + h, 0xF4161C22, 0xF40A0D11);
		g.fill(x + 2, y + 2, x + w - 2, y + 3, 0x30FFFFFF);
	}

	/** The Healing Factor with its label and number on one line, the bar under it. {@code ghost} = where it was at the start. */
	static void poolBar(GuiGraphics g, Font font, int x, int y, int w, float pool, float ghost) {
		float max = WolverineConfig.HEAL_POOL_MAX;
		float f = Mth.clamp(pool / max, 0.0f, 1.0f);
		int colour = f < 0.2f ? 0xFFD03030 : f < 0.45f ? 0xFFE0A030 : 0xFF3ADB5A;
		g.drawString(font, font.plainSubstrByWidth(Component.translatable(KEY + "pool").getString(), w - 60), x, y, 0xFFD8DEE4);
		String v = Mth.ceil(Math.max(0.0f, pool)) + " / " + (int) max;
		g.drawString(font, v, x + w - font.width(v), y, colour);
		y += 10;
		g.fill(x - 1, y - 1, x + w + 1, y + 8, 0xFF000000);
		g.fill(x, y, x + w, y + 7, 0xFF20262C);
		g.fill(x, y, x + Math.round(w * Mth.clamp(ghost / max, 0.0f, 1.0f)), y + 7, 0xFF3A444C);
		g.fill(x, y, x + Math.round(w * f), y + 7, colour);
		g.fill(x, y, x + Math.round(w * f), y + 1, 0x60FFFFFF);
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		// the tank stays in plain view
	}

	private void label(GuiGraphics g, String s, int cx, int y, int room, int colour) {
		String t = font.plainSubstrByWidth(s, room);
		g.drawString(font, t, cx - font.width(t) / 2, y, colour, false);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		ChamberClient.update();
		ChamberTrial t = ChamberClient.trial;
		if (t == null) {
			if (ChamberClient.won) {
				g.drawCenteredString(font, Component.translatable(KEY + "setting").withStyle(ChatFormatting.BOLD), width / 2, height - 78, 0xFFE8F2F6);
			}
			return;
		}
		double now = ChamberClient.clock();
		int w = Math.min(380, width - 8);
		int x = (width - w) / 2;
		int in = w - 20;
		int x0 = x + 10;
		int resume = Math.max(0, t.clock());
		List<FormattedCharSequence> tip = font.split(Component.translatable(KEY + "tip"), in);
		int h = 8 + 15 + TRACK_H + 6 + 19 + 5 + Math.min(2, tip.size()) * 10 + 3;
		int y = height - h - 4;
		// a miss jolts the panel and reddens the edges of the view; so does a nearly empty bar
		double since = now - t.lastResultMs();
		boolean missed = t.lastResult() == ChamberTrial.Result.MISS && since < 450;
		float low = Mth.clamp((50.0f - t.pool()) / 50.0f, 0.0f, 1.0f) * (0.6f + 0.4f * Mth.sin((float) now * 0.009f));
		float red = Math.max(missed ? (float) (1.0 - since / 450) : 0.0f, low * 0.8f);
		if (red > 0.01f) {
			int c = (Math.round(red * 120.0f) << 24) | 0xC01818;
			g.fillGradient(0, 0, width, 36, c, 0x00C01818);
			g.fillGradient(0, height - 36, width, height, 0x00C01818, c);
		}
		if (missed) {
			x0 += Math.round(Math.sin(since * 0.06) * 3 * (1 - since / 450));
		}
		panel(g, x, y, w, h);
		y += 7;

		// the three stages
		int seg = in / ChamberTrial.STAGES;
		int stage = ChamberTrial.stage(resume);
		for (int i = 0; i < ChamberTrial.STAGES; i++) {
			int sx = x0 + i * seg;
			float done = Mth.clamp((resume - i * ChamberTrial.STAGE_MS) / (float) ChamberTrial.STAGE_MS, 0.0f, 1.0f);
			label(g, Component.translatable(KEY + "stage." + i).getString(), sx + seg / 2, y, seg - 6, i == stage ? 0xFFFFFFFF : i < stage ? 0xFFB8C8D0 : 0xFF6A747C);
			g.fill(sx + 2, y + 10, sx + seg - 2, y + 12, 0xFF2A3238);
			g.fill(sx + 2, y + 10, sx + 2 + Math.round((seg - 4) * done), y + 12, 0xFFC8DCE6);
		}
		y += 16;

		// the trace
		int line = x0 + in / 5;
		double ppm = (in - in / 5) / (double) AHEAD_MS;
		g.fill(x0 - 1, y - 1, x0 + in + 1, y + TRACK_H + 1, 0xFF000000);
		g.fill(x0, y, x0 + in, y + TRACK_H, 0xFF0E1418);
		g.enableScissor(x0, y, x0 + in, y + TRACK_H);
		int mid = y + TRACK_H / 2;
		for (int px = x0; px < x0 + in; px++) { // a flat pulse with a spike under every beat
			double ms = now + (px - line) / ppm;
			int d = 0;
			for (int b : t.beatMs) {
				double q = (ms - b) * ppm;
				if (q > -16 && q < 16) {
					d = q < -10 ? (int) (-(q + 16) * 0.4) : q < -4 ? (int) ((q + 10) * 0.9) : q < 4 ? (int) (-q * 3) : q < 10 ? (int) ((q - 10) * 0.9) : (int) (-(16 - q) * 0.3);
					break;
				}
			}
			g.fill(px, mid + d, px + 1, mid + d + 1, 0xFF2E6A50);
		}
		g.fill(line - 1, y, line + 1, y + TRACK_H, 0xFFE8F2F6);
		boolean flash = since < 200 && t.lastResult() == ChamberTrial.Result.HIT;
		g.renderOutline(line - 11, mid - 11, 22, 22, flash ? 0xFF7CFF9A : missed ? 0xFFFF5A4A : 0xFF8AA0AC);
		KeyMapping[] move = moveKeys();
		for (int i = 0; i < t.beatMs.length; i++) {
			int bx = line + (int) Math.round((t.beatMs[i] - now) * ppm);
			if (bx < x0 - 12 || bx > x0 + in + 12 || t.results[i] == ChamberTrial.Result.HIT) {
				continue;
			}
			boolean miss = t.results[i] == ChamberTrial.Result.MISS;
			boolean next = i == t.index();
			int col = miss ? 0xFF6A2A2A : LANE_COLOURS[t.beatLane[i]];
			g.fill(bx - 9, mid - 9, bx + 9, mid + 9, next ? 0xFFFFFFFF : 0xFF000000);
			g.fill(bx - 8, mid - 8, bx + 8, mid + 8, col);
			String k = move[t.beatLane[i]].getTranslatedKeyMessage().getString();
			k = font.width(k) <= 14 ? k.toUpperCase(java.util.Locale.ROOT) : new String[] {"←", "↓", "↑", "→"}[t.beatLane[i]];
			g.drawString(font, k, bx - font.width(k) / 2 + (font.width(k) == 5 || font.width(k) == 6 ? 0 : 1), mid - 4, 0xFF101418, false);
		}
		g.disableScissor();
		if (t.hits() + t.misses() == 0 && now < t.beatMs[Math.min(t.index(), t.beatMs.length - 1)] - AHEAD_MS * 3 / 4) {
			label(g, Component.translatable(KEY + "ready").getString(), x0 + in / 2, mid - 4, in - 10, 0xFFFFD34A);
		}
		y += TRACK_H + 6;

		poolBar(g, font, x0, y, in, t.pool(), ChamberClient.startPool);
		y += 19 + 5;
		for (int i = 0; i < Math.min(2, tip.size()); i++, y += 10) {
			g.drawString(font, tip.get(i), x0 + (in - font.width(tip.get(i))) / 2, y, 0xFF93A2AC);
		}
	}
}
