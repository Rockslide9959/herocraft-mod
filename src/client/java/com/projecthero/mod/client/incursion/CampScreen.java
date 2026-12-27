package com.projecthero.mod.client.incursion;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.incursion.battleworld.BattleworldItems;
import com.projecthero.mod.incursion.battleworld.BattleworldState;
import com.projecthero.mod.incursion.battleworld.CampNet;
import com.projecthero.mod.incursion.battleworld.CampNet.Camp;
import com.projecthero.mod.incursion.battleworld.CampNet.Press;
import com.projecthero.mod.incursion.battleworld.Lands;
import com.projecthero.mod.incursion.battleworld.Market;
import com.projecthero.mod.incursion.battleworld.WarSoldiers;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** v0.18.11: the camp's screen in Battleworld with its three pages: the war, the supplies, the market. */
public final class CampScreen extends Screen {
	private static final int GOLD = 0xFFD977, GREEN = 0x7DFFA0, RED = 0xFF7A6A, GRAY = 0xA8B0AC, WHITE = 0xF2F6F2, LINE = 24;

	private record Spot(int x, int y, int w, int h, Runnable does, Component tip, ItemStack item) {
	}

	private final List<Spot> spots = new ArrayList<>();
	private Camp now;
	private int page, shelf, scroll, left, top, wide, high;
	/** Ticks since the server's last word, to count the time down in between. */
	private int age;

	public CampScreen(Camp c) {
		super(Component.translatable("gui.projecthero.camp"));
		now = c;
		page = c.page();
	}

	void now(Camp c) {
		now = c;
		age = 0;
		if (c.open()) {
			page = c.page();
		}
	}

	@Override
	protected void init() {
		wide = Math.min(width - 12, 372);
		high = Math.min(height - 12, 232);
		left = (width - wide) / 2;
		top = (height - high) / 2;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void tick() {
		age++;
	}

	@Override
	public void removed() {
		press(Press.CLOSED, 0);
	}

	private static void press(int what, int arg) {
		if (ClientPlayNetworking.canSend(Press.TYPE)) {
			ClientPlayNetworking.send(new Press(what, arg));
		}
	}

	private static Component t(String key, Object... with) {
		return Component.translatable("gui.projecthero.camp." + key, with);
	}

	private static Component land(int l) {
		return Component.translatable("title.projecthero.battleworld.land." + Lands.NAMES[l]);
	}

	// ================================================================ drawing

	/** Text in {@code w} pixels, over as many lines as it needs; returns the next line's y. */
	private int text(GuiGraphics g, Component c, int x, int y, int w, int ink) {
		for (FormattedCharSequence r : font.split(c, w)) {
			g.drawString(font, r, x, y, ink, false);
			y += 10;
		}
		return y;
	}

	/** One line that is shortened if it must be. */
	private void line(GuiGraphics g, Component c, int x, int y, int w, int ink) {
		List<FormattedCharSequence> l = font.split(c, w);
		if (!l.isEmpty()) {
			g.drawString(font, l.get(0), x, y, ink, false);
		}
	}

	private void frame(GuiGraphics g, int x, int y, int w, int h, int fill, int edge) {
		g.fill(x, y, x + w, y + h, 0xFF000000 | edge);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF000000 | fill);
	}

	private boolean button(GuiGraphics g, int mx, int my, int x, int y, int w, int h, Component c, boolean on, boolean lit, Component tip, Runnable does) {
		boolean over = mx >= x && my >= y && mx < x + w && my < y + h;
		frame(g, x, y, w, h, lit ? 0x24583A : over && on ? 0x2E3E36 : 0x1C2622, lit ? GOLD : on ? over ? 0x8FE0AC : 0x4B7A5E : 0x39423D);
		List<FormattedCharSequence> rows = font.split(c, w - 6);
		int n = Math.min(rows.size(), Math.max(1, (h - 2) / 10)), at = y + (h - n * 10) / 2 + 1;
		for (int i = 0; i < n; i++) {
			g.drawString(font, rows.get(i), x + (w - font.width(rows.get(i))) / 2, at + i * 10, on ? lit ? GOLD : WHITE : 0x6C756F, false);
		}
		if (on || tip != null) {
			spots.add(new Spot(x, y, w, h, on ? does : null, tip, ItemStack.EMPTY));
		}
		return over;
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float partial) {
		super.render(g, mx, my, partial);
		spots.clear();
		frame(g, left - 2, top - 2, wide + 4, high + 4, 0x0C120F, 0x6A5220);
		frame(g, left, top, wide, high, 0x141C18, 0x2F5A41);
		int w = (wide - 16) / 3;
		for (int i = 0; i < 3; i++) {
			int p = i;
			button(g, mx, my, left + 8 + i * w, top + 7, w - 4, 18, t("page." + i), true, page == i, null, () -> page = p);
		}
		int marks = now.marks(), mw = font.width("" + marks);
		int x = left + 10, y = top + 32, in = wide - 20;
		line(g, Component.translatable("title.projecthero.battleworld.land." + Lands.NAMES[now.faction()]).append(" ").append(t("yours")), x, y + 2, in - mw - 24, WarSoldiers.COLOURS[now.faction()]);
		g.drawString(font, "" + marks, left + wide - 10 - mw, y + 2, GOLD, false);
		g.renderItem(new ItemStack(BattleworldItems.MARK), left + wide - 28 - mw, y - 3);
		g.fill(x, y + 14, x + in, y + 15, 0xFF2F5A41);
		y += 20;
		if (page == CampNet.WAR) {
			war(g, mx, my, x, y, in);
		} else if (page == CampNet.SUPPLIES) {
			supplies(g, mx, my, x, y, in);
		} else {
			market(g, mx, my, x, y, in);
		}
		for (Spot s : spots) {
			if (mx >= s.x && my >= s.y && mx < s.x + s.w && my < s.y + s.h) {
				if (!s.item.isEmpty()) {
					g.renderTooltip(font, s.item, mx, my);
				} else if (s.tip != null) {
					g.renderTooltip(font, font.split(s.tip, 200), mx, my);
				}
			}
		}
	}

	private void war(GuiGraphics g, int mx, int my, int x, int y, int in) {
		boolean on = (now.flags() & Camp.ON) != 0, coming = (now.flags() & Camp.COMING) != 0;
		int s = Math.max(0, (now.nextWar() - age) / 20), b = 104, end = on ? text(g, t("war.on"), x, y, in - b - 8, RED) : text(g, t("war.next", s >= 3600 ? s / 3600 + ":" + two(s / 60 % 60) + ":" + two(s % 60) : s / 60 + ":" + two(s % 60)), x, y, in - b - 8, WHITE);
		end = text(g, t("war.record", now.wars(), now.won()), x, end, in - b - 8, GRAY);
		button(g, mx, my, x + in - b, y, b, 22, on ? t("war.front") : coming ? t("war.coming") : t("war.accept"), on || !coming && s <= 300, coming && !on, on || s <= 300 ? null : t("war.accept.tip"), () -> press(Press.FRONT, 0));
		y = Math.max(end, y + 26) + 4;
		y = text(g, t("war.vote"), x, y, in, GOLD) + 2;
		for (int l = 0; l < 4; l++) {
			if (l == now.faction()) {
				continue;
			}
			int land = l, at = now.sources().get(l), h = 34;
			frame(g, x, y, in, h - 3, 0x1A2420, 0x2C3A33);
			g.fill(x + 1, y + 1, x + 4, y + h - 4, 0xFF000000 | WarSoldiers.COLOURS[l]);
			line(g, land(l), x + 9, y + 5, in - 100, WarSoldiers.COLOURS[l]);
			line(g, at == BattleworldState.CAMP ? t("source.camp") : at == BattleworldState.CARRIED ? t("source.carried") : now.weakened() == l ? t("source.weak") : t("source.vault"), x + 9, y + 17, in - 100, at == BattleworldState.CAMP ? GREEN : now.weakened() == l ? GOLD : GRAY);
			int n = now.votes().get(l);
			button(g, mx, my, x + in - 84, y + 5, 78, 20, n > 0 ? t("war.votes", n) : t("war.pick"), !on, now.vote() == l, t("war.pick.tip"), () -> press(Press.VOTE, land));
			y += h;
		}
	}

	private static String two(int n) {
		return n < 10 ? "0" + n : "" + n;
	}

	private void supplies(GuiGraphics g, int mx, int my, int x, int y, int in) {
		boolean fed = (now.flags() & Camp.FED) != 0;
		line(g, t("supplies"), x, y + 1, in - 170, WHITE);
		for (int i = 0; i < 3; i++) {
			frame(g, x + in - 168 + i * 18, y, 15, 10, i < now.supplies() ? 0x4FC27A : 0x18201C, i < now.supplies() ? 0xB6FFD0 : 0x39423D);
		}
		button(g, mx, my, x + in - 108, y - 3, 108, 20, fed ? t("food.had") : t("food"), !fed && now.supplies() > 0, false, null, () -> press(Press.FOOD, 0));
		y = text(g, t("supplies.about"), x, y + 20, in, GRAY) + 5;
		for (int i = 0; i < 3; i++) {
			int which = i, step = now.upgrades().get(i), most = CampNet.PRICES[i].length, h = 36;
			frame(g, x, y, in, h - 3, 0x1A2420, 0x2C3A33);
			line(g, t("upgrade." + i).copy().append("  " + step + "/" + most), x + 7, y + 4, in - 108, WHITE);
			int row = 0;
			for (FormattedCharSequence r : font.split(t("upgrade." + i + ".about"), in - 108)) {
				if (row++ < 2) {
					g.drawString(font, r, x + 7, y + 4 + row * 9, GRAY, false);
				}
			}
			boolean full = step >= most;
			int price = full ? 0 : CampNet.PRICES[i][step];
			button(g, mx, my, x + in - 94, y + 6, 88, 20, full ? t("upgrade.full") : t("upgrade.pay", price), !full && now.marks() >= price, false, full || now.marks() >= price ? null : t("poor"), () -> press(Press.UPGRADE, which));
			y += h;
		}
	}

	private void market(GuiGraphics g, int mx, int my, int x, int y, int in) {
		int w = in / 4;
		for (int i = 0; i < 4; i++) {
			int s = i;
			button(g, mx, my, x + i * w, y - 2, w - 3, 16, t("shelf." + i), true, shelf == i, null, () -> {
				shelf = s;
				scroll = 0;
			});
		}
		y += 19;
		if (shelf == Market.RUNES) {
			y = text(g, t((now.flags() & Camp.POWERLESS) != 0 ? "runes.yes" : "runes.no"), x, y, in, (now.flags() & Camp.POWERLESS) != 0 ? GREEN : RED) + 3;
		}
		List<Integer> l = new ArrayList<>();
		for (int i = 0; i < Market.GOODS.size(); i++) {
			if (Market.GOODS.get(i).page() == shelf) {
				l.add(i);
			}
		}
		int rows = Math.max(1, (top + high - 6 - y) / LINE), all = (l.size() + 1) / 2, cell = (in - 8) / 2;
		scroll = Mth.clamp(scroll, 0, Math.max(0, all - rows));
		for (int i = scroll * 2; i < Math.min(l.size(), (scroll + rows) * 2); i++) {
			int n = l.get(i), a = x + i % 2 * cell, b = y + (i / 2 - scroll) * LINE;
			Market.Good good = Market.GOODS.get(n);
			ItemStack item = good.item().get();
			int left = good.stock() == 0 ? 99 : good.stock() - (n < now.sold().size() ? now.sold().get(n) : 0);
			boolean can = left > 0 && now.marks() >= good.price(), over = mx >= a && my >= b && mx < a + cell - 3 && my < b + LINE - 2;
			frame(g, a, b, cell - 3, LINE - 2, over && can ? 0x2E3E36 : 0x1A2420, over && can ? 0x8FE0AC : 0x2C3A33);
			g.renderItem(item, a + 3, b + 3);
			g.renderItemDecorations(font, item, a + 3, b + 3);
			String price = "" + good.price();
			int pw = font.width(price) + 6;
			g.drawString(font, price, a + cell - 3 - pw, b + 7, now.marks() >= good.price() ? GOLD : RED, false);
			int name = cell - 28 - pw;
			line(g, item.getHoverName(), a + 23, good.stock() > 0 ? b + 2 : b + 7, name, can ? WHITE : 0x7A837D);
			if (good.stock() > 0) {
				line(g, left > 0 ? t("left", left) : t("sold_out"), a + 23, b + 12, name, left > 0 ? GRAY : RED);
			}
			spots.add(new Spot(a, b, cell - 3, LINE - 2, can ? () -> press(Press.BUY, n) : null, null, item));
		}
		if (all > rows) {
			int h = rows * LINE - 2, bar = Math.max(12, h * rows / all), at = y + (h - bar) * scroll / (all - rows);
			g.fill(x + in - 4, y, x + in, y + h, 0xFF1A2420);
			g.fill(x + in - 4, at, x + in, at + bar, 0xFF6FB389);
		}
	}

	// ================================================================ the mouse

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		for (Spot s : List.copyOf(spots)) {
			if (button == 0 && s.does != null && mx >= s.x && my >= s.y && mx < s.x + s.w && my < s.y + s.h) {
				minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1));
				s.does.run();
				return true;
			}
		}
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		scroll -= (int) Math.signum(sy);
		return true;
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (minecraft.options.keyInventory.matches(key, scan)) {
			onClose();
			return true;
		}
		return super.keyPressed(key, scan, mods);
	}
}
