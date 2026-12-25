package com.projecthero.mod.client.gui;

import java.util.List;

import com.projecthero.mod.ironman.ui.IronManUiLayout;
import com.projecthero.mod.ironman.ui.IronManUiLayout.Rect;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/**
 * v0.16.7 (user): the small fill bar of a held Iron Man key, beside the C box of the left key column -- an icon, what the hold does (wrapped
 * to the bar's width, never running off) and a cyan bar that fills. v0.18.11: every H hold uses it ({@code IronManHClient}). The server
 * times the real thing; this only shows it.
 */
public final class IronManFoldHoldBar {
	/** The vanilla hotbar + hearts / armour / food stack at the bottom centre (gui px). */
	private static final int HOTBAR_ZONE_H = 52;

	private IronManFoldHoldBar() {
	}

	/** {@code p} = 0..1 of the hold. */
	public static void draw(GuiGraphics g, Font font, ItemStack packed, float p, Component label) {
		Rect c = IronManUiLayout.abilityStrip(g.guiWidth(), g.guiHeight())[5];
		int x = c.right() + 6;
		int w = Math.min(IronManUiLayout.HUD_W, g.guiWidth() / 2 - x - 20); // clear of the crosshair
		if (c.bottom() > g.guiHeight() - HOTBAR_ZONE_H) {
			// a short screen pushes the key column down beside the hotbar: stop short of the hotbar, hearts and armour
			w = Math.min(w, g.guiWidth() / 2 - 91 - 6 - x);
		}
		w = Math.max(48, w);
		int textX = x + 20;
		int textW = w - 20;
		List<FormattedCharSequence> lines = font.split(label, textW);
		int textH = Math.max(16, lines.size() * 9);
		int h = textH + 9;
		int y = Math.max(2, Math.min(c.y() + (c.h() - h) / 2, g.guiHeight() - h - 2));
		int accent = p >= 1f ? IronManGui.GOLD : IronManGui.CYAN;
		g.fill(x - 3, y - 3, x + w + 3, y + h + 2, 0x8C050B12);
		g.fill(x - 3, y + h + 2, x + w + 3, y + h + 3, IronManGui.alpha(IronManGui.CYAN_DIM, 0.6f));
		IronManGui.brackets(g, x - 3, y - 3, w + 6, h + 6, 4, IronManGui.alpha(accent, 0.8f));
		g.renderFakeItem(packed, x, y + (textH - 16) / 2);
		int ty = y + (textH - lines.size() * 9) / 2;
		for (FormattedCharSequence line : lines) {
			g.drawString(font, line, textX, ty, IronManGui.TEXT, true);
			ty += 9;
		}
		VanillaBars.bar(g, x, y + textH + 3, w, p, accent);
	}
}
