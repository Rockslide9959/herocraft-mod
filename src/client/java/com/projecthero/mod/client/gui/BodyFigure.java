package com.projecthero.mod.client.gui;

import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part;

import net.minecraft.client.gui.GuiGraphics;

/**
 * v0.18.11 (user: "make them have regular minecraft player proportions please and make it look good"): the little armoured body of the Iron
 * Man HUDs, seen from the front at a player's own proportions (head 8 x 8, body 8 x 12, arms and legs 4 x 12: 16 x 32 in all), one GUI pixel
 * a cell so it is crisp at every GUI scale. The suit that is on its way ({@code SuitFlightHud}) and the state of a Hulkbuster
 * ({@link HulkbusterHealthHud}) are both this figure: they only say which colour each part has.
 */
public final class BodyFigure {
	public static final int W = 16, H = 32;
	/** The light: h, l = lit from the top left, . = the part's colour, s = its far side, d = a seam, o / w = what glows. */
	private static final String[] SHADE = {
			"....hhhhhhhl....",
			"....hl.....s....",
			"....hl.....s....",
			"....dddddddd....",
			"....dooddood....", // the eyes
			"....hl.....s....",
			"....l.dddd.s....",
			"....l......s....",
			"hhhlhlllll.shhhl",
			"hl.shldood.shl.s", // the reactor
			"hl.sl.owwo.shl.s",
			"l..sl.owwo.sl..s",
			"sssshldood.sssss",
			"hlldsssssssshlld",
			"l..dhl.ss..sl..d",
			"l..dl..ss..sl..d",
			"l..dl..ss..sl..d",
			"l..dssssssssl..d",
			"ddddhlllll.sdddd",
			"loodddddddddlood", // the palms
			"....hl.dhl.s....",
			"....hl.dhl.s....",
			"....l..dl..s....",
			"....l..dl..s....",
			"....dddddddd....",
			"....hhldhhls....", // the knees
			"....l..dl..s....",
			"....dddddddd....",
			"....hl.dhl.s....",
			"....l..dl..s....",
			"....l..dl..s....",
			"....sssdssss....",
	};
	private static final int LINE = 0xE0061220, SHADOW = 0x000810, GLOW = 0xFFDFFAFF;

	/** What a part looks like. */
	public interface Paint {
		/** Its colour in {@code row} of the figure, with alpha. */
		int colour(Part part, int row);

		/** Do its eyes, reactor or palm glow? */
		boolean glows(Part part);
	}

	private BodyFigure() {
	}

	/** Which part is at (x, y); its right is on the left, as it faces you. Null = beside the body. */
	static Part at(int x, int y) {
		if (x < 0 || x >= W || y < 0 || y >= H) {
			return null;
		}
		boolean arm = x < 4 || x > 11, right = x < 8;
		if (y < 8) {
			return arm ? null : y < 4 ? Part.HELMET : Part.FACEPLATE;
		}
		if (y < 20) {
			return arm ? y < 13 ? right ? Part.RIGHT_SHOULDER : Part.LEFT_SHOULDER : right ? Part.RIGHT_GAUNTLET : Part.LEFT_GAUNTLET
					: y < 14 ? Part.CHEST : Part.BACK;
		}
		return arm ? null : y < 25 ? right ? Part.RIGHT_HIP : Part.LEFT_HIP : right ? Part.RIGHT_BOOT : Part.LEFT_BOOT;
	}

	/** The body with its top left corner at (x, y), and a thin dark line round it ({@code strength} 0..1). */
	public static void draw(GuiGraphics g, int x, int y, Paint paint, float strength) {
		g.drawManaged(() -> {
			int line = IronManGui.alpha(LINE, strength);
			for (int row = -1; row <= H; row++) {
				int from = -1, colour = 0;
				for (int col = -1; col <= W + 1; col++) { // (one further, to finish the last run)
					int c = col > W ? 0 : cell(paint, line, col, row);
					if (c != colour) {
						if (colour != 0) {
							g.fill(x + from, y + row, x + col, y + row + 1, colour);
						}
						from = col;
						colour = c;
					}
				}
			}
		});
	}

	private static int cell(Paint paint, int line, int x, int y) {
		Part p = at(x, y);
		if (p == null) {
			return at(x - 1, y) != null || at(x + 1, y) != null || at(x, y - 1) != null || at(x, y + 1) != null ? line : 0;
		}
		int c = paint.colour(p, y);
		c = switch (SHADE[y].charAt(x)) {
			case 'h' -> mix(c, 0xFFFFFF, 0.46f);
			case 'l' -> mix(c, 0xFFFFFF, 0.18f);
			case 's' -> mix(c, SHADOW, 0.26f);
			case 'd' -> mix(c, SHADOW, 0.58f);
			case 'o' -> paint.glows(p) ? GLOW : mix(c, SHADOW, 0.7f);
			case 'w' -> paint.glows(p) ? 0xFFFFFFFF : mix(c, SHADOW, 0.7f);
			default -> c;
		};
		return (y & 1) == 0 ? c : mix(c, SHADOW, 0.07f); // a hint of the hologram's lines
	}

	/** {@code a} towards {@code rgb}, its alpha kept. */
	private static int mix(int a, int rgb, float t) {
		int out = a & 0xFF000000;
		for (int s = 0; s < 24; s += 8) {
			int p = a >>> s & 255, q = rgb >>> s & 255;
			out |= Math.round(p + (q - p) * t) << s;
		}
		return out;
	}
}
