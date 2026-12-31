package com.projecthero.mod.client.city;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

/** The metro's line map, drawn the same way on a station's wall and on the ticket machine: 160 x 100. */
final class MetroMapPicture {
	static final int WIDE = 160;
	static final int HIGH = 100;
	static final int[] COLOURS = {0xFF2262BE, 0xFFCE342C};

	interface Pen {
		void rect(float x, float y, float w, float h, int colour);

		/** {@code align}: -1 begins at x, 0 centred, 1 ends at x. */
		void text(Component c, float x, float y, float scale, int align, int colour);
	}

	private MetroMapPicture() {
	}

	/** @param line where "you" are, or -1 */
	static void draw(Pen p, List<List<String>> lines, int line, int stop) {
		if (lines.size() < 2) {
			return;
		}
		Font f = Minecraft.getInstance().font;
		List<String> a = lines.get(0);
		List<String> b = lines.get(1);
		int m = a.size() / 2;
		float cx = 80;
		float cy = 52;
		float dx = 62f / Math.max(1, m);
		float dy = 36f / Math.max(1, b.size() / 2);
		p.rect(cx - dx * m, cy - 2, dx * 2 * m, 4, COLOURS[0]);
		p.rect(cx - 2, cy - dy * (b.size() / 2), 4, dy * 2 * (b.size() / 2), COLOURS[1]);
		p.text(Component.translatable("city.projecthero.metro.line.0"), 4, 4, 0.6f, -1, COLOURS[0]);
		p.text(Component.translatable("city.projecthero.metro.line.1"), 4, 11, 0.6f, -1, COLOURS[1]);
		for (int l = 0; l < 2; l++) {
			List<String> names = lines.get(l);
			for (int i = 0; i < names.size(); i++) {
				boolean middle = i == names.size() / 2;
				if (middle && l == 1) {
					continue;
				}
				float x = l == 0 ? cx + (i - m) * dx : cx;
				float y = l == 0 ? cy : cy + (i - b.size() / 2) * dy;
				boolean here = i == stop && l == line || middle && stop == names.size() / 2 && line >= 0;
				float r = middle ? 5 : 3.5f;
				p.rect(x - r, y - r, 2 * r, 2 * r, 0xFF1C2028);
				p.rect(x - r + 1.2f, y - r + 1.2f, 2 * r - 2.4f, 2 * r - 2.4f, here ? 0xFFFFC428 : 0xFFFFFFFF);
				Component c = Component.literal(names.get(i));
				float most = l == 0 ? middle ? 60 : 50 : 60;
				float s = Math.min(0.7f, most / Math.max(1, f.width(c)));
				if (l == 0 && !middle) { // under the end of the line, kept on the picture
					float half = f.width(c) * s / 2;
					p.text(c, Math.max(4 + half, Math.min(WIDE - 4 - half, x)), y + 7, s, 0, 0xFF1C2028);
				} else {
					p.text(c, x + r + 3, middle ? y - r - 6 : y - 3, s, -1, 0xFF1C2028);
				}
				if (here) {
					Component you = Component.translatable("city.projecthero.metro.map.here");
					float w = f.width(you) * 0.55f;
					float px = l == 0 && !middle ? Math.max(4, Math.min(WIDE - 4 - w, x - w / 2)) : x - r - 4 - w;
					p.text(you, px, l == 0 && !middle ? y - r - 8 : y + (middle ? 6 : -2), 0.55f, -1, 0xFFB06A00);
				}
			}
		}
	}
}
