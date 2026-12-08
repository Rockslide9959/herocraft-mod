package com.projecthero.mod.client.space.mars.trials;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.space.mars.trials.TrialsNet;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/** v0.18.2 Trials of Ares: the quartermaster's list and the warden's desk (how it works, skipping a match, surrender with a confirm). */
final class TrialsScreen extends Screen {
	private static final int W = 248, ROW = 24, ROWS = 7;

	private TrialsNet.Menu menu;
	private boolean confirm;
	private int scroll;
	private int left, top, height;

	private TrialsScreen(TrialsNet.Menu menu) {
		super(Component.translatable(menu.shop() ? "projecthero.trials.shop.title" : "projecthero.trials.warden.title"));
		this.menu = menu;
	}

	static void receive(TrialsNet.Menu m) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.screen instanceof TrialsScreen s && s.menu.shop() == m.shop()) {
			s.menu = m;
			s.rebuildWidgets();
		} else if (m.open()) {
			mc.setScreen(new TrialsScreen(m));
		}
	}

	private static void act(TrialsNet.Action a, int arg) {
		ClientPlayNetworking.send(new TrialsNet.Act(a, arg));
	}

	private List<Component> text() {
		List<Component> out = new ArrayList<>();
		if (confirm) {
			out.add(Component.translatable(menu.champion() ? "projecthero.trials.warden.leave_sure" : "projecthero.trials.warden.sure"));
			if (menu.fighting()) {
				out.add(Component.translatable("projecthero.trials.warden.after"));
			}
		} else {
			out.add(Component.translatable("projecthero.trials.warden.text", menu.match()));
			out.add(Component.translatable(menu.canSkip() ? "projecthero.trials.warden.skip_ready" : "projecthero.trials.warden.skip_how"));
			if (menu.leaving()) {
				out.add(Component.translatable("projecthero.trials.leaving"));
			}
		}
		return out;
	}

	private int textHeight() {
		int h = 0;
		for (Component c : text()) {
			h += font.split(c, W - 20).size() * 10 + 5;
		}
		return h;
	}

	@Override
	protected void init() {
		height = menu.shop() ? 34 + ROWS * ROW + 8 : 30 + textHeight() + (confirm ? 30 : 76);
		left = (width - W) / 2;
		top = Math.max(4, (super.height - height) / 2);
		if (menu.shop()) {
			scroll = Mth.clamp(scroll, 0, Math.max(0, menu.lines().size() - ROWS));
			for (int i = 0; i < ROWS && i + scroll < menu.lines().size(); i++) {
				int n = i + scroll;
				TrialsNet.Menu.Line l = menu.lines().get(n);
				Button b = Button.builder(l.price() < 0 ? Component.literal("-") : Component.translatable("projecthero.trials.shop.price", l.price()), x -> act(TrialsNet.Action.BUY, n))
						.bounds(left + W - 66, top + 32 + i * ROW, 58, 18).build();
				b.active = l.price() >= 0 && menu.marks() >= l.price();
				addRenderableWidget(b);
			}
			return;
		}
		int y = top + 28 + textHeight();
		if (confirm) {
			addRenderableWidget(Button.builder(Component.translatable("projecthero.trials.warden.no"), b -> {
				confirm = false;
				rebuildWidgets();
			}).bounds(left + 10, y, 111, 20).build());
			addRenderableWidget(Button.builder(Component.translatable(menu.champion() ? "projecthero.trials.warden.leave" : "projecthero.trials.warden.surrender"), b -> {
				act(TrialsNet.Action.SURRENDER, 0);
				onClose();
			}).bounds(left + W - 121, y, 111, 20).build());
			return;
		}
		Button skip = Button.builder(menu.skipVotes() > 0 ? Component.translatable("projecthero.trials.warden.skip_votes", menu.skipVotes(), menu.needed())
				: Component.translatable("projecthero.trials.warden.skip"), b -> act(TrialsNet.Action.SKIP_MATCH, 0)).bounds(left + 10, y, W - 20, 20).build();
		skip.active = menu.canSkip();
		addRenderableWidget(skip);
		if (menu.leaving()) {
			addRenderableWidget(Button.builder(Component.translatable("projecthero.trials.warden.stay"), b -> {
				act(TrialsNet.Action.KEEP_FIGHTING, 0);
				onClose();
			}).bounds(left + 10, y + 23, W - 20, 20).build());
		} else {
			addRenderableWidget(Button.builder(Component.translatable(menu.champion() ? "projecthero.trials.warden.leave" : "projecthero.trials.warden.surrender"), b -> {
				confirm = true;
				rebuildWidgets();
			}).bounds(left + 10, y + 23, W - 20, 20).build());
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		if (menu.shop()) {
			scroll -= (int) Math.signum(dy);
			rebuildWidgets();
			return true;
		}
		return super.mouseScrolled(x, y, dx, dy);
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.renderBackground(g, mouseX, mouseY, partial);
		g.fill(left - 2, top - 2, left + W + 2, top + height + 2, 0xFFB07A34);
		g.fill(left - 1, top - 1, left + W + 1, top + height + 1, 0xFF1A0B08);
		g.fillGradient(left, top, left + W, top + height, 0xFF43190F, 0xFF220D09);
		g.fill(left, top + 22, left + W, top + 23, 0xFFB07A34);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		g.drawString(font, title, left + 10, top + 8, 0xFFFFC36B);
		Component marks = Component.translatable("projecthero.trials.hud.marks", menu.marks());
		g.drawString(font, marks, left + W - 10 - font.width(marks), top + 8, 0xFFE8D8C8);
		if (!menu.shop()) {
			int y = top + 30;
			for (Component c : text()) {
				for (FormattedCharSequence s : font.split(c, W - 20)) {
					g.drawString(font, s, left + 10, y, 0xFFE8D8C8);
					y += 10;
				}
				y += 5;
			}
			return;
		}
		for (int i = 0; i < ROWS && i + scroll < menu.lines().size(); i++) {
			TrialsNet.Menu.Line l = menu.lines().get(i + scroll);
			int y = top + 32 + i * ROW;
			g.renderItem(l.icon(), left + 8, y + 1);
			boolean note = !l.note().getString().isEmpty();
			g.drawString(font, cut(l.name()), left + 30, note ? y : y + 5, 0xFFFFF0E0);
			if (note) {
				g.drawString(font, cut(l.note()), left + 30, y + 10, 0xFFB89880);
			}
			if (mouseX >= left + 6 && mouseX < left + W - 70 && mouseY >= y && mouseY < y + 18) {
				g.renderTooltip(font, l.icon(), mouseX, mouseY);
			}
		}
		int more = menu.lines().size() - ROWS;
		if (more > 0) {
			int track = ROWS * ROW - 6, size = track * ROWS / menu.lines().size(), y = top + 32 + (track - size) * scroll / more;
			g.fill(left + W - 5, y, left + W - 3, y + size, 0xFFB07A34);
		}
	}

	private FormattedCharSequence cut(Component c) {
		return font.split(c, W - 102).get(0);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
