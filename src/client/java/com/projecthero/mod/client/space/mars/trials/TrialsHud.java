package com.projecthero.mod.client.space.mars.trials;

import com.projecthero.mod.client.mixin.BossHealthOverlayAccessor;
import com.projecthero.mod.space.mars.trials.TrialTeam.Phase;
import com.projecthero.mod.space.mars.trials.Trials;
import com.projecthero.mod.space.mars.trials.TrialsNet;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** v0.18.2 Trials of Ares: the line under the boss bars ({@code TrialsBars}): your Marks, the lift, or that you have fallen. */
final class TrialsHud {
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
			line(g, mc, MarsTrialsClient.hud());
		}
		TrialsScene.renderOverlay(g, partial);
	}

	/** One plain line under however many boss bars are up. */
	private static void line(GuiGraphics g, Minecraft mc, TrialsNet.Hud h) {
		Component line;
		if (h.phase() == Phase.FIGHT.ordinal() || h.phase() == Phase.AFTER.ordinal()) {
			line = h.fallen() ? Component.translatable("projecthero.trials.hud.fallen") : null;
		} else if (h.phase() != Phase.PRISON.ordinal()) {
			line = null;
		} else if (h.countdown() > 0) {
			line = Component.translatable("projecthero.trials.hud.lift_in", Mth.ceil((Trials.COUNTDOWN - h.countdown()) / 20f));
		} else if (h.onLift() > 0) {
			line = Component.translatable("projecthero.trials.hud.lift_wait", h.onLift(), h.online());
		} else {
			line = h.crowd() >= 100 ? Component.translatable("projecthero.trials.hud.crowd_full", h.marks()) : Component.translatable("projecthero.trials.hud.marks", h.marks());
		}
		if (line != null) {
			int bars = ((BossHealthOverlayAccessor) mc.gui.getBossOverlay()).projecthero$events().size();
			// vanilla starts a bar every 19 pixels and stops at a third of the screen
			int y = 5 + Math.min(bars * 19, (g.guiHeight() / 3 - 12 + 18) / 19 * 19);
			g.drawCenteredString(mc.font, line, g.guiWidth() / 2, y, 0xFFE8D8C8);
		}
	}
}
