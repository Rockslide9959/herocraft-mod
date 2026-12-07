package com.projecthero.mod.client.spin.quest;

import java.util.List;

import com.projecthero.mod.spin.quest.QuestConfig;
import com.projecthero.mod.spin.quest.QuestNet;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * v0.18.2: what the Entry Ticket shows -- the six quests of the Steel Ball Run with their progress, what to do now, and for the last two a
 * button to call or race Gyro. Asks the server for fresh numbers once a second. Doesn't pause the game.
 */
public class QuestScreen extends Screen {
	private static final int W = 248;
	private static final int H = 206;
	private static final int INK = 0xFF4A3216;
	private static final int FAINT = 0xFF9C8456;
	private static final int GREEN = 0xFF2F7A3C;
	private static final int RED = 0xFFB5372F;

	QuestNet.Info info;
	private int ticks;
	private Button gyro;

	public QuestScreen(QuestNet.Info info) {
		super(Component.translatable("projecthero.spin_quest.title"));
		this.info = info;
	}

	private int left() {
		return (width - W) / 2;
	}

	private int top() {
		return Math.max(2, (height - H) / 2);
	}

	@Override
	protected void init() {
		gyro = addRenderableWidget(Button.builder(Component.empty(), b -> {
			boolean quit = info.racing();
			ClientPlayNetworking.send(new QuestNet.Action(quit ? QuestNet.Action.QUIT : QuestNet.Action.GYRO));
			onClose();
		}).bounds(left() + 12, top() + H - 28, 148, 18).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(left() + W - 76, top() + H - 28, 64, 18).build());
		refresh();
	}

	void refresh() {
		if (gyro == null) {
			return;
		}
		gyro.visible = info.stage() >= QuestConfig.RECTANGLE;
		gyro.setMessage(Component.translatable(info.racing() ? "projecthero.spin_quest.give_up" : info.stage() == QuestConfig.RECTANGLE
				? "projecthero.spin_quest.call_gyro" : info.stage() == QuestConfig.DONE ? "projecthero.spin_quest.rematch" : "projecthero.spin_quest.race_gyro"));
	}

	@Override
	public void tick() {
		if (++ticks % 20 == 0) {
			ClientPlayNetworking.send(new QuestNet.Action(QuestNet.Action.REFRESH));
		}
	}

	private Component progress(int q) {
		return switch (q) {
			case QuestConfig.RIDE -> Component.translatable("projecthero.spin_quest.ride_progress", info.distance(), QuestConfig.RIDE_BLOCKS, info.biomes(),
					QuestConfig.RIDE_BIOMES);
			case QuestConfig.FENCES -> Component.literal(info.fences() + " / " + QuestConfig.FENCES_GOAL);
			case QuestConfig.SADDLE_FIGHT -> Component.literal(info.kills() + " / " + QuestConfig.KILLS_GOAL);
			case QuestConfig.RECTANGLE -> Component.literal(info.perfects() + " / " + QuestConfig.PERFECTS_GOAL);
			default -> Component.empty();
		};
	}

	private float fraction() {
		return switch (info.stage()) {
			case QuestConfig.RIDE -> Math.min(info.distance() / (float) QuestConfig.RIDE_BLOCKS, 0.75f + 0.25f * info.biomes() / QuestConfig.RIDE_BIOMES);
			case QuestConfig.FENCES -> info.fences() / (float) QuestConfig.FENCES_GOAL;
			case QuestConfig.SADDLE_FIGHT -> info.kills() / (float) QuestConfig.KILLS_GOAL;
			case QuestConfig.RECTANGLE -> info.perfects() / (float) QuestConfig.PERFECTS_GOAL;
			default -> -1f;
		};
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.renderBackground(g, mouseX, mouseY, partial);
		int x = left(), y = top();
		g.fill(x - 2, y - 2, x + W + 2, y + H + 2, 0xFF6B4A22);
		g.fill(x, y, x + W, y + H, 0xFFF3E3B4);
		g.fill(x + 3, y + 3, x + W - 3, y + 21, RED);
		g.fill(x + 3, y + 22, x + W - 3, y + 23, 0xFFE8C440);
		for (int i = 0; i < H - 8; i += 8) { // the torn ticket edge
			g.fill(x, y + 6 + i, x + 2, y + 9 + i, 0xFF6B4A22);
			g.fill(x + W - 2, y + 6 + i, x + W, y + 9 + i, 0xFF6B4A22);
		}
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		int x = left(), y = top();
		g.drawCenteredString(font, title, x + W / 2, y + 8, 0xFFFFE9A0);
		int row = y + 29;
		for (int q = 1; q <= QuestConfig.RACE; q++) {
			boolean done = info.stage() > q, now = info.stage() == q;
			if (now) {
				g.fill(x + 6, row - 2, x + W - 6, row + 10, 0x40E8A020);
			}
			int colour = done ? GREEN : now ? INK : FAINT;
			g.drawString(font, done ? "✔" : q + ".", x + 12, row, colour, false);
			Component p = now ? progress(q) : Component.empty();
			int pw = font.width(p);
			String name = font.plainSubstrByWidth(Component.translatable("projecthero.spin_quest.q" + q).getString(), W - 46 - pw);
			g.drawString(font, name, x + 28, row, colour, false);
			g.drawString(font, p, x + W - 12 - pw, row, INK, false);
			row += 13;
		}
		float f = fraction();
		if (f >= 0) {
			g.fill(x + 12, row, x + W - 12, row + 4, 0xFFCDB67A);
			g.fill(x + 12, row, x + 12 + Math.round((W - 24) * Math.min(1f, f)), row + 4, GREEN);
		}
		row += 9;
		Component help = Component.translatable(info.stage() >= QuestConfig.DONE ? info.hasSpin() ? "projecthero.spin_quest.done_spin"
				: "projecthero.spin_quest.done" : "projecthero.spin_quest.q" + Math.max(1, info.stage()) + ".help");
		List<FormattedCharSequence> lines = font.split(help, W - 24);
		for (int i = 0; i < Math.min(5, lines.size()); i++) {
			g.drawString(font, lines.get(i), x + 12, row, INK, false);
			row += 10;
		}
		if (info.stage() != QuestConfig.RECTANGLE && info.stage() < QuestConfig.DONE) {
			Component horse = info.horse().isEmpty() ? Component.translatable("projecthero.spin_quest.no_horse")
					: Component.translatable("projecthero.spin_quest.horse", info.horse());
			g.drawString(font, font.plainSubstrByWidth(horse.getString(), W - 24), x + 12, y + H - 40, info.horse().isEmpty() ? RED : GREEN, false);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
