package com.projecthero.mod.client.wolverine.chamber;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.wolverine.WolverineConfig;
import com.projecthero.mod.wolverine.chamber.ChamberTrial;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Before the lid shuts: what is about to happen, that it can kill him, how much Healing Factor he is taking in, Begin or Leave. */
public class ChamberWarningScreen extends Screen {
	private static final String KEY = "screen.projecthero.adamantium_chamber.";
	private final BlockPos pos;
	private final float pool;
	private final List<FormattedCharSequence> lines = new ArrayList<>();
	private final List<Integer> colours = new ArrayList<>();
	private int left, top, w, h;

	public ChamberWarningScreen(BlockPos pos, float pool) {
		super(Component.translatable(KEY + "title"));
		this.pos = pos;
		this.pool = pool;
	}

	private void text(Component c, int colour) {
		for (FormattedCharSequence l : font.split(c, w - 24)) {
			lines.add(l);
			colours.add(colour);
		}
	}

	@Override
	protected void init() {
		lines.clear();
		colours.clear();
		w = Math.min(290, width - 12);
		text(Component.translatable(KEY + "warn_death").withStyle(ChatFormatting.BOLD), 0xFFFF6A5C);
		text(Component.translatable(KEY + "warn_rules"), 0xFFD8DEE4);
		text(Component.translatable(KEY + "warn_pool"), 0xFFD8DEE4);
		if (pool < ChamberTrial.PERFECT_COST + 12.0f) {
			text(Component.translatable(KEY + "warn_low"), 0xFFFF6A5C);
		} else if (pool < WolverineConfig.HEAL_POOL_MAX * 0.6f) {
			text(Component.translatable(KEY + "warn_half"), 0xFFFFC24A);
		}
		h = 26 + lines.size() * 10 + 4 + 24 + 28;
		left = (width - w) / 2;
		top = Math.max(2, (height - h) / 2);
		int bw = (w - 30) / 2;
		addRenderableWidget(Button.builder(Component.translatable(KEY + "leave"), b -> onClose()).bounds(left + 12, top + h - 26, bw, 20).build());
		addRenderableWidget(Button.builder(Component.translatable(KEY + "begin").withStyle(ChatFormatting.RED), b -> {
			onClose();
			ChamberClient.begin(pos);
		}).bounds(left + w - 12 - bw, top + h - 26, bw, 20).build());
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		g.fill(0, 0, width, height, 0x70000000);
		ChamberScreen.panel(g, left, top, w, h);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		g.drawCenteredString(font, title.copy().withStyle(ChatFormatting.BOLD), left + w / 2, top + 8, 0xFFE8F2F6);
		int y = top + 24;
		for (int i = 0; i < lines.size(); i++, y += 10) {
			g.drawString(font, lines.get(i), left + 12, y, colours.get(i));
		}
		ChamberScreen.poolBar(g, font, left + 12, y + 4, w - 24, pool, pool);
	}
}
