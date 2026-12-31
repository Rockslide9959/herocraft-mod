package com.projecthero.mod.client.gui;

import java.util.function.IntUnaryOperator;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import com.projecthero.mod.hero.visual.MutationMeters.Style;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.2 (user: "For ever bar in the mod if prefer if it were minecraft style"): the bars that need their exact colour, more than one
 * colour or a place of their own. The game's coloured boss bars are its white one multiplied by a colour, so these do the same with the
 * white sprites: any colour, still the game's own bar. {@link VanillaHud#meter} stays the first choice for a labelled power meter.
 * Bars are 5 px tall from {@code y}; a Hairline is the middle three rows (y + 1 to y + 4). Listed in {@code docs/HUD_BARS.md}.
 */
public final class VanillaBars {
	private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace("boss_bar/white_background");
	private static final ResourceLocation PROGRESS = ResourceLocation.withDefaultNamespace("boss_bar/white_progress");
	private static final ResourceLocation XP_BACKGROUND = ResourceLocation.withDefaultNamespace("hud/experience_bar_background");
	private static final int OUTLINE = 0xFF000000;

	private VanillaBars() {
	}

	/** The plain Meter. */
	public static void bar(GuiGraphics g, int x, int y, int w, float frac, int colour) {
		bar(g, x, y, w, frac, colour, Style.METER);
	}

	/** A Hairline, drawn from {@code y} + 1. */
	public static void hairline(GuiGraphics g, int x, int y, int w, float frac, int colour) {
		bar(g, x, y, w, frac, colour, Style.HAIRLINE);
	}

	/** A ten-part Gauge. */
	public static void gauge(GuiGraphics g, int x, int y, int w, float frac, int colour) {
		bar(g, x, y, w, frac, colour, Style.GAUGE);
	}

	public static void bar(GuiGraphics g, int x, int y, int w, float frac, int colour, Style style) {
		segments(g, x, y, w, style, new float[] { frac }, new int[] { colour });
	}

	/** One bar in several colours: {@code colours[i]} runs up to {@code ends[i]} (0..1, rising); the empty rest is background. */
	public static void segments(GuiGraphics g, int x, int y, int w, Style style, float[] ends, int[] colours) {
		background(g, x, y, w, style, colours[0]);
		int from = 0;
		for (int i = 0; i < ends.length; i++) {
			int to = Math.round(w * Mth.clamp(ends[i], 0f, 1f));
			if (to > from) {
				tint(g, colours[i]);
				VanillaHud.piece(g, PROGRESS, x, y, w, from, to, style == Style.HAIRLINE);
				from = to;
			}
		}
		g.setColor(1f, 1f, 1f, HudFlyIn.alpha());
		if (style == Style.GAUGE) {
			VanillaHud.notches(g, x, y, w);
		}
	}

	/** A Gauge's ten-part notches over a bar drawn some other way. */
	public static void notches(GuiGraphics g, int x, int y, int w) {
		g.flush();
		VanillaHud.notches(g, x, y, w);
	}

	/** A Meter whose colour changes along it: {@code colourAt} gives the colour at each pixel from the left. */
	public static void gradient(GuiGraphics g, int x, int y, int w, float frac, IntUnaryOperator colourAt) {
		background(g, x, y, w, Style.METER, 0xFFFFFFFF);
		int fill = Math.round(w * Mth.clamp(frac, 0f, 1f));
		for (int i = 0; i < fill; i += 3) {
			tint(g, colourAt.applyAsInt(i));
			VanillaHud.piece(g, PROGRESS, x, y, w, i, Math.min(fill, i + 3), false);
		}
		g.setColor(1f, 1f, 1f, HudFlyIn.alpha());
	}

	/** A Hairline standing on end, 3 px wide from {@code x}, filling upwards. */
	public static void vertical(GuiGraphics g, int x, int y, int h, float frac, int colour) {
		g.pose().pushPose();
		g.pose().translate(x - 1, y + h, 0f);
		g.pose().mulPose(Axis.ZP.rotationDegrees(-90f));
		bar(g, 0, 0, h, frac, colour, Style.HAIRLINE);
		g.pose().popPose();
	}

	/** A Meter in a 9 px row with its amount over it, outlined like the number over the experience bar. */
	public static void withText(GuiGraphics g, Font font, int x, int y, int w, float frac, int colour, String text) {
		bar(g, x, y + 2, w, frac, colour);
		if (text == null || text.isEmpty()) {
			return;
		}
		int tx = x + (w - font.width(text)) / 2, ty = y + 1;
		g.drawString(font, text, tx + 1, ty, OUTLINE, false);
		g.drawString(font, text, tx - 1, ty, OUTLINE, false);
		g.drawString(font, text, tx, ty + 1, OUTLINE, false);
		g.drawString(font, text, tx, ty - 1, OUTLINE, false);
		g.drawString(font, text, tx, ty, 0xFFFFFFFF, false);
	}

	/** Dark dividers cutting a bar into {@code parts} equal steps (one per hit, per grade...). */
	public static void steps(GuiGraphics g, int x, int y, int w, int parts) {
		for (int i = 1; i < parts; i++) {
			int at = x + Math.round(w * i / (float) parts);
			g.fill(at, y + 1, at + 1, y + 4, 0xC0000000);
		}
	}

	/** A direction strip centred on (cx, cy): the empty experience bar, which the game's own locator bar is drawn on. */
	public static void locator(GuiGraphics g, int cx, int cy, int w) {
		g.flush();
		VanillaHud.piece(g, XP_BACKGROUND, cx - w / 2, cy - 2, w, 0, w, false);
	}

	private static void background(GuiGraphics g, int x, int y, int w, Style style, int colour) {
		g.flush(); // a batched panel must not land on top of the sprites
		RenderSystem.enableBlend();
		// a dark colour keeps its hue but not its darkness, or the empty part would be plain black
		float max = Math.max(1, Math.max(colour >> 16 & 255, Math.max(colour >> 8 & 255, colour & 255)));
		g.setColor((colour >> 16 & 255) / max, (colour >> 8 & 255) / max, (colour & 255) / max, HudFlyIn.alpha());
		VanillaHud.piece(g, BACKGROUND, x, y, w, 0, w, style == Style.HAIRLINE);
	}

	private static void tint(GuiGraphics g, int colour) {
		g.setColor((colour >> 16 & 255) / 255f, (colour >> 8 & 255) / 255f, (colour & 255) / 255f, HudFlyIn.alpha());
	}
}
