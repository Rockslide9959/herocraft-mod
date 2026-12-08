package com.projecthero.mod.client.space.mars.trials;

import com.projecthero.mod.space.mars.trials.TrialTeam.Phase;
import com.projecthero.mod.space.mars.trials.Trials;
import com.projecthero.mod.space.mars.trials.TrialsNet;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** v0.18.2 Trials of Ares: the match's bar and the Crowd bar at the top; in the prison the next match, the Marks and the lift. */
final class TrialsHud {
	private static float crowd, fight = 1;

	private TrialsHud() {
	}

	static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		float partial = delta.getGameTimeDeltaPartialTick(false);
		if (mc.player == null) {
			return;
		}
		TrialsScene.renderNet(g);
		if (MarsTrialsClient.here() && !mc.options.hideGui && !TrialsScene.holdsCamera()) {
			bars(g, mc.font, MarsTrialsClient.hud());
		}
		TrialsScene.renderOverlay(g, partial);
	}

	private static void bars(GuiGraphics g, Font font, TrialsNet.Hud h) {
		int cx = g.guiWidth() / 2;
		crowd = Mth.lerp(0.08f, crowd, h.crowd());
		boolean arena = h.phase() == Phase.FIGHT.ordinal() || h.phase() == Phase.AFTER.ordinal();
		int y = 5;
		if (arena && h.fight() < 0) {
			y = 34; // room for a boss bar
		}
		Component title = Component.translatable("projecthero.trials.hud.match", h.match(), h.title());
		g.drawCenteredString(font, title, cx, y, 0xFFFFC36B);
		y += 11;
		if (arena && h.fight() >= 0) {
			fight = Math.abs(h.fight() - fight) > 0.5f ? h.fight() : Mth.lerp(0.12f, fight, h.fight());
			bar(g, cx - 91, y, 182, 5, fight, 0xFFB3261A, 0xFFE8553A);
			y += 8;
		}
		// the crowd: ten notches
		int w = 120;
		bar(g, cx - w / 2, y, w, 4, crowd / 100f, 0xFFC08A2E, 0xFFFFD36B);
		for (int i = 1; i < 10; i++) {
			g.fill(cx - w / 2 + w * i / 10, y, cx - w / 2 + w * i / 10 + 1, y + 4, 0xA0000000);
		}
		y += 7;
		if (arena) {
			if (h.fallen()) {
				g.drawCenteredString(font, Component.translatable("projecthero.trials.hud.fallen"), cx, y, 0xFFC0A8A0);
			}
			return;
		}
		Component line;
		if (h.phase() == Phase.LIFT.ordinal()) {
			return;
		} else if (h.countdown() > 0) {
			line = Component.translatable("projecthero.trials.hud.lift_in", Mth.ceil((Trials.COUNTDOWN - h.countdown()) / 20f));
		} else if (h.onLift() > 0) {
			line = Component.translatable("projecthero.trials.hud.lift_wait", h.onLift(), h.online());
		} else {
			line = h.crowd() >= 100 ? Component.translatable("projecthero.trials.hud.crowd_full", h.marks()) : Component.translatable("projecthero.trials.hud.marks", h.marks());
		}
		g.drawCenteredString(font, line, cx, y, 0xFFE8D8C8);
	}

	private static void bar(GuiGraphics g, int x, int y, int w, int h, float k, int low, int high) {
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xC0140806);
		int f = Mth.clamp(Math.round(w * k), 0, w);
		if (f > 0) {
			g.fillGradient(x, y, x + f, y + h, high, low);
		}
	}
}
