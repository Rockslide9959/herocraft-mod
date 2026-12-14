package com.projecthero.mod.client.gui;

import java.util.List;

import com.projecthero.mod.hero.GrantChoices;
import com.projecthero.mod.network.GrantChoicePayload;
import com.projecthero.mod.network.GrantChooserPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * v0.18.7: the grant chooser -- the card menu an operator's {@code /projecthero power grant} opens for a power with a choice
 * (Titan Shifting: the four Titans). Generic: every card's text comes from the server ({@link GrantChooserPayload}). Laid
 * out like the Titan Serum's picker -- two columns of cards, each with a name, one detail line and a wrapped description --
 * and sized for the smallest scaled screen (320 x 240). Click a card or press 1-9; Escape leaves the choice pending (it
 * comes back on the next join, with {@code /projecthero power choose}, or by sneaking and using the Guidebook).
 */
public class GrantChooserScreen extends Screen {
	public static final int MAX_PANEL_W = 360;
	private static final int GAP = 6;
	private static final int PAD = 5;
	private static final int LINE = 9;
	/** The most description lines a card shows; cards grow to the longest wrapped description up to this. */
	public static final int MAX_TEXT_LINES = 6;

	/** A menu that arrived while another screen (loading, an inventory) was open; opened once that closes. */
	private static GrantChooserPayload waiting;

	private final GrantChooserPayload payload;
	private int textLines = 1;

	public GrantChooserScreen(GrantChooserPayload payload) {
		super(payload.title());
		this.payload = payload;
	}

	/** Client init: the receiver, plus the wait for a free screen (joining shows a loading screen first). */
	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(GrantChooserPayload.TYPE, (payload, context) -> context.client().execute(() -> {
			waiting = payload;
			tryOpen(context.client());
		}));
		ClientTickEvents.END_CLIENT_TICK.register(GrantChooserScreen::tryOpen);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> waiting = null);
	}

	private static void tryOpen(Minecraft mc) {
		if (waiting == null || mc.player == null || mc.level == null) {
			return;
		}
		Screen s = mc.screen;
		if (s == null || s instanceof ChatScreen || s instanceof HeroPackGuideScreen) {
			GrantChooserPayload p = waiting;
			waiting = null;
			mc.setScreen(new GrantChooserScreen(p));
		}
	}

	public static int cardWidth(int screenW) {
		int panelW = Math.min(screenW - 16, MAX_PANEL_W);
		return (panelW - GAP) / 2;
	}

	private int cardHeight() {
		return PAD * 2 + 11 + 10 + textLines * LINE;
	}

	private int rows() {
		return (payload.options().size() + 1) / 2;
	}

	@Override
	protected void init() {
		super.init();
		int tw = cardWidth(width) - PAD * 2;
		textLines = 1;
		for (GrantChoices.Option o : payload.options()) {
			textLines = Math.max(textLines, Math.min(MAX_TEXT_LINES, font.split(o.description(), tw).size()));
		}
		// on a short screen, give up description lines before the cards run off the bottom
		while (textLines > 1 && 14 + rows() * (cardHeight() + GAP) + 24 > height - 8) {
			textLines--;
		}
	}

	private int[] cardRect(int i) {
		int cw = cardWidth(width);
		int ch = cardHeight();
		int n = payload.options().size();
		int panelW = cw * 2 + GAP;
		int x0 = (width - panelW) / 2;
		int totalH = 14 + rows() * (ch + GAP) + 14;
		int y0 = Math.max(4, (height - totalH) / 2) + 14;
		int col = i % 2;
		int row = i / 2;
		int x = x0 + col * (cw + GAP);
		if (n % 2 == 1 && i == n - 1) {
			x = (width - cw) / 2; // an odd last card sits in the middle
		}
		return new int[] { x, y0 + row * (ch + GAP), cw, ch };
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		List<GrantChoices.Option> opts = payload.options();
		if (opts.isEmpty()) {
			return;
		}
		int[] first = cardRect(0);
		g.drawCenteredString(font, payload.title().copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), width / 2, first[1] - 12,
				0xFFFFAA00);
		for (int i = 0; i < opts.size(); i++) {
			GrantChoices.Option o = opts.get(i);
			int[] r = cardRect(i);
			boolean over = mouseX >= r[0] && mouseX < r[0] + r[2] && mouseY >= r[1] && mouseY < r[1] + r[3];
			boolean mine = o.id().equals(payload.current());
			g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], over ? 0xE0302418 : 0xD0161210);
			g.renderOutline(r[0], r[1], r[2], r[3], over ? 0xFFFFC040 : mine ? 0xFF6FB0FF : 0xFF4A3A28);
			int tx = r[0] + PAD;
			int ty = r[1] + PAD;
			int tw = r[2] - PAD * 2;
			Component name = Component.literal((i + 1) + ". ").append(o.name()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
			g.drawString(font, font.split(name, tw).get(0), tx, ty, 0xFFFFAA00, true);
			ty += 11;
			g.drawString(font, font.split(o.detail(), tw).get(0), tx, ty, mine ? 0xFF8FC8FF : 0xFFA89880, false);
			ty += 10;
			List<FormattedCharSequence> lines = font.split(o.description(), tw);
			for (int k = 0; k < Math.min(textLines, lines.size()); k++) {
				g.drawString(font, lines.get(k), tx, ty, 0xFFE6E0D8, false);
				ty += LINE;
			}
		}
		int[] last = cardRect(opts.size() - 1);
		List<FormattedCharSequence> hint = font.split(Component.translatable("screen.projecthero.grant_chooser.hint", opts.size())
				.withStyle(ChatFormatting.GRAY), cardWidth(width) * 2 + GAP);
		int hy = last[1] + last[3] + 4;
		for (FormattedCharSequence l : hint) {
			g.drawCenteredString(font, l, width / 2, hy, 0xFFAAAAAA);
			hy += LINE;
		}
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button == 0) {
			for (int i = 0; i < payload.options().size(); i++) {
				int[] r = cardRect(i);
				if (mouseX >= r[0] && mouseX < r[0] + r[2] && mouseY >= r[1] && mouseY < r[1] + r[3]) {
					pick(i);
					return true;
				}
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		int i = key - org.lwjgl.glfw.GLFW.GLFW_KEY_1;
		if (i >= 0 && i < Math.min(9, payload.options().size())) {
			pick(i);
			return true;
		}
		return super.keyPressed(key, scan, mods);
	}

	/** Also used by the film harness. */
	public void pick(int i) {
		ClientPlayNetworking.send(new GrantChoicePayload(payload.power(), payload.options().get(i).id()));
		onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
