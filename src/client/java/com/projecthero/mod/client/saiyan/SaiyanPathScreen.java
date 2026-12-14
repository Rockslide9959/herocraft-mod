package com.projecthero.mod.client.saiyan;

import java.util.List;

import com.projecthero.mod.saiyan.SaiyanPath;
import com.projecthero.mod.saiyan.network.SaiyanActionPayload;
import com.projecthero.mod.saiyan.network.SaiyanPathPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * v0.18.7 (user-approved): the Saiyan path picker, opened after Vegeta's trial and by {@code /projecthero power grant saiyan}
 * ({@code SaiyanPath.offer} -> {@link SaiyanPathPayload}). Two cards, Kakarot's path and the Prince's path, each with what it changes;
 * click a card (or 1 / 2) to pick it, then "Walk this path" (or Enter) sends {@code SET_PATH}. Esc doesn't close it (the question stays
 * open on the server, so a relog asks again). Every line is wrapped to its card ({@code font.split}); the cards shrink with the window.
 */
public final class SaiyanPathScreen extends Screen {
	private static final int GOLD = 0xFFFFB238, PURPLE = 0xFFB25CFF, DIM = 0xFFB8B8C8;
	/** 0 Goku, 1 Vegeta, -1 none picked yet. */
	private int pick;
	private Button confirm;
	private int cardW, cardH, cardY, leftX, rightX;

	public SaiyanPathScreen(int current) {
		super(Component.translatable("screen.projecthero.saiyan.path.title"));
		this.pick = current == SaiyanPath.VEGETA ? 1 : -1;
	}

	/** From the server: open it (a screen already up is replaced only if it isn't this one). */
	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(SaiyanPathPayload.TYPE, (payload, context) -> context.client().execute(() -> {
			Minecraft mc = Minecraft.getInstance();
			if (!(mc.screen instanceof SaiyanPathScreen)) {
				mc.setScreen(new SaiyanPathScreen(payload.current()));
			}
		}));
	}

	@Override
	protected void init() {
		cardW = Mth.clamp((this.width - 60) / 2, 120, 210);
		cardH = Mth.clamp(this.height - 120, 120, 190);
		int gap = 16;
		leftX = this.width / 2 - gap / 2 - cardW;
		rightX = this.width / 2 + gap / 2;
		cardY = 54;
		confirm = Button.builder(Component.translatable("screen.projecthero.saiyan.path.confirm"), b -> send())
				.bounds(this.width / 2 - 70, cardY + cardH + 14, 140, 20).build();
		confirm.active = pick >= 0;
		addRenderableWidget(confirm);
	}

	private void send() {
		if (pick < 0) {
			return;
		}
		ClientPlayNetworking.send(new SaiyanActionPayload(SaiyanActionPayload.Action.SET_PATH, pick == 1 ? SaiyanPath.VEGETA : SaiyanPath.GOKU));
		onClose();
	}

	private void choose(int which) {
		pick = which;
		if (confirm != null) {
			confirm.active = true;
		}
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (my >= cardY && my <= cardY + cardH) {
			if (mx >= leftX && mx <= leftX + cardW) {
				choose(0);
				return true;
			}
			if (mx >= rightX && mx <= rightX + cardW) {
				choose(1);
				return true;
			}
		}
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (key == 49 || key == 263) { // 1 or left arrow
			choose(0);
			return true;
		}
		if (key == 50 || key == 262) { // 2 or right arrow
			choose(1);
			return true;
		}
		if ((key == 257 || key == 335) && pick >= 0) { // Enter
			send();
			return true;
		}
		return super.keyPressed(key, scan, mods);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float partial) {
		super.render(g, mx, my, partial);
		int textW = Math.min(this.width - 20, 2 * cardW + 16);
		int y = 14;
		g.drawCenteredString(this.font, this.title, this.width / 2, y, 0xFFFFFFFF);
		y += 14;
		for (FormattedCharSequence line : this.font.split(Component.translatable("screen.projecthero.saiyan.path.sub"), textW)) {
			g.drawCenteredString(this.font, line, this.width / 2, y, DIM);
			y += 10;
		}
		card(g, leftX, 0, GOLD, "goku", mx, my);
		card(g, rightX, 1, PURPLE, "vegeta", mx, my);
		List<FormattedCharSequence> foot = this.font.split(Component.translatable("screen.projecthero.saiyan.path.foot"), textW);
		int fy = cardY + cardH + 40;
		for (FormattedCharSequence line : foot) {
			g.drawCenteredString(this.font, line, this.width / 2, fy, 0xFF8A8A9A);
			fy += 10;
		}
	}

	private void card(GuiGraphics g, int x, int which, int colour, String key, int mx, int my) {
		boolean picked = pick == which;
		boolean hover = mx >= x && mx <= x + cardW && my >= cardY && my <= cardY + cardH;
		int bg = picked ? (colour & 0x00FFFFFF) | 0x50000000 : hover ? 0x60202030 : 0x90101018;
		g.fill(x, cardY, x + cardW, cardY + cardH, bg);
		int edge = picked ? colour : hover ? (colour & 0x00FFFFFF) | 0xA0000000 : 0x60FFFFFF;
		g.fill(x, cardY, x + cardW, cardY + 1, edge);
		g.fill(x, cardY + cardH - 1, x + cardW, cardY + cardH, edge);
		g.fill(x, cardY, x + 1, cardY + cardH, edge);
		g.fill(x + cardW - 1, cardY, x + cardW, cardY + cardH, edge);
		if (picked) {
			g.fill(x + 1, cardY + 1, x + cardW - 1, cardY + 3, colour);
		}
		int pad = 8, w = cardW - 2 * pad, y = cardY + 8;
		String base = "screen.projecthero.saiyan.path." + key;
		for (FormattedCharSequence line : this.font.split(Component.translatable(base).withStyle(s -> s.withBold(true)), w)) {
			g.drawCenteredString(this.font, line, x + cardW / 2, y, colour);
			y += 10;
		}
		for (FormattedCharSequence line : this.font.split(Component.translatable(base + ".who"), w)) {
			g.drawCenteredString(this.font, line, x + cardW / 2, y, DIM);
			y += 10;
		}
		y += 4;
		for (int i = 1; i <= 5; i++) {
			for (FormattedCharSequence line : this.font.split(Component.literal("• ").append(Component.translatable(base + "." + i)), w)) {
				if (y + 9 > cardY + cardH - 14) {
					break;
				}
				g.drawString(this.font, line, x + pad, y, 0xFFE8E8F0, false);
				y += 10;
			}
			y += 2;
		}
		Component hint = Component.translatable("screen.projecthero.saiyan.path.key", which + 1);
		g.drawCenteredString(this.font, hint, x + cardW / 2, cardY + cardH - 12, picked ? colour : 0xFF7A7A8A);
	}
}
