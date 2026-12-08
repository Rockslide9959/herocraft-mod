package com.projecthero.mod.hero.visual;

import java.util.function.IntUnaryOperator;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.2: a Minecraft boss bar as text, for progress shown in a message over the hotbar or on an info page. The font
 * {@code projecthero:vanilla_bar} cuts the game's white boss bar into 2-px letters (background from U+E000, progress from U+E100, and
 * U+E3FF steps back over the pixel between letters); the text colour tints them.
 */
public final class BarText {
	private static final ResourceLocation FONT = ProjectHeroMod.id("vanilla_bar");
	private static final char BACKGROUND = '\uE000', PROGRESS = '\uE100', JOIN = '\uE3FF';
	/** The sprite is 91 letters long; the last one is its right end. */
	private static final int LAST = 90;
	private static final int EMPTY = 0xFFFFFF;

	private BarText() {
	}

	/** A bar {@code px} wide (at most 182), {@code frac} full in {@code rgb}. */
	public static MutableComponent of(int px, float frac, int rgb) {
		return of(px, frac, percent -> rgb);
	}

	/** The same with a colour for each point along it (given 0..100). */
	public static MutableComponent of(int px, float frac, IntUnaryOperator rgbAt) {
		int n = Mth.clamp(px / 2, 2, LAST + 1);
		int full = Math.round(n * Mth.clamp(frac, 0f, 1f));
		MutableComponent out = Component.empty();
		StringBuilder run = new StringBuilder();
		for (int i = 0; i < n; i++) {
			run.append((char) ((i < full ? PROGRESS : BACKGROUND) + (i == n - 1 ? LAST : i))).append(JOIN);
			int colour = colour(i, n, full, rgbAt);
			if (i == n - 1 || colour(i + 1, n, full, rgbAt) != colour) {
				out.append(Component.literal(run.toString()).withStyle(s -> s.withFont(FONT).withColor(colour).withBold(false).withItalic(false)));
				run.setLength(0);
			}
		}
		return out;
	}

	private static int colour(int i, int n, int full, IntUnaryOperator rgbAt) {
		return i < full ? rgbAt.applyAsInt(Math.round((i + 0.5f) * 100f / n)) & 0xFFFFFF : EMPTY;
	}
}
