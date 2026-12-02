package com.projecthero.mod.client.gui;

import net.minecraft.client.gui.GuiGraphics;

/**
 * v0.17.7 (user: "if helmet is destroyed make it so that the HUD flickers instead of full on disappears"): the broken-visor look for a
 * Hulkbuster whose head piece is destroyed -- the HUD cuts out in irregular bursts, jitters sideways, and carries rolling scanlines and
 * bars of static. Everything is a function of the wall clock, so it needs no state.
 */
public final class HudGlitch {
	private HudGlitch() {
	}

	/** One flicker slot (ms): each slot is either drawn or cut. */
	static final long SLOT_MS = 90L;
	/** About this share of the slots are cut; every few seconds a longer drop-out. */
	static final int CUT_PERCENT = 38;

	private static int hash(long v) {
		long h = v * 0x9E3779B97F4A7C15L;
		h ^= h >>> 29;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 32;
		return (int) (h & 0x7FFFFFFF);
	}

	/** Is the HUD cut out at {@code ms}? */
	public static boolean cut(long ms) {
		long slot = ms / SLOT_MS;
		if (hash(slot / 30) % 4 == 0 && (slot % 30) < 7) {
			return true; // a longer drop-out (~0.6 s) now and then
		}
		return hash(slot) % 100 < CUT_PERCENT;
	}

	/** A small sideways tear (gui px), mostly 0. */
	public static float jitter(long ms) {
		int h = hash(ms / 60L + 7L);
		return h % 7 == 0 ? (h % 5) - 2 : 0f;
	}

	/** Scanlines and static over the screen; {@code dark} = the HUD is cut this frame (a fainter, emptier screen). */
	public static void overlay(GuiGraphics g, long ms, boolean dark) {
		int w = g.guiWidth(), h = g.guiHeight();
		int roll = (int) ((ms / 40L) % 4L);
		int line = dark ? 0x10000000 : 0x1C000000;
		for (int y = roll; y < h; y += 4) {
			g.fill(0, y, w, y + 1, line);
		}
		long slot = ms / 70L;
		int bars = 2 + hash(slot) % 4;
		for (int i = 0; i < bars; i++) {
			int hb = hash(slot * 31L + i);
			int y = hb % Math.max(1, h);
			int bh = 1 + (hb >>> 8) % 3;
			int x = (hb >>> 4) % Math.max(1, w / 2);
			int bw = w / 6 + (hb >>> 12) % Math.max(1, w / 2);
			int c = ((hb >>> 3) & 1) == 0 ? 0x30D0F0FF : 0x28FFFFFF;
			g.fill(x, y, Math.min(w, x + bw), y + bh, c);
			// specks of static along the bar
			for (int sx = x; sx < Math.min(w, x + bw); sx += 3 + (hash(sx + slot) % 5)) {
				g.fill(sx, y - 1, sx + 1, y, 0x40FFFFFF);
			}
		}
	}
}
