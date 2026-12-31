package com.projecthero.mod.client.symbiote.trial;

import java.util.List;

import com.projecthero.mod.client.gui.VanillaBars;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.symbiote.trial.GripEntity;
import com.projecthero.mod.symbiote.trial.SymbioteTrial;
import com.projecthero.mod.symbiote.trial.TrialState;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the mind trial from the player's chair. The goo closes over the screen and opens on the dark place, one line at the top says
 * what to do, one bar at the bottom is their will-power, and the Symbiote's voice comes in between. The tendrils' pull is applied here,
 * the way walking is, so it feels the same with any connection.
 */
public final class TrialClient {
	/** What one tendril adds to the player's speed every tick; walking against one is easy, against four it is work. */
	private static final double PULL = 0.03;
	private static final int WILL = 0xFFB48CFF, WILL_LOW = 0xFFFF5555, DONE = 0xFFFFFFFF;

	/** Since when (game time) the screen is closed after the trial, for the way home. */
	private static long leftAt = -1000;
	private static boolean was;
	private static int loading;
	private static float shownWill = 100f;

	/** The last moment inside, by the clock: the world (and its time) is another one on the way home. */
	private static long lastIn = -100_000L;

	private TrialClient() {
	}

	public static void initialize() {
		TrialScene.initialize();
		ClientTickEvents.START_CLIENT_TICK.register(TrialClient::tick);
		HudRenderCallback.EVENT.register(TrialClient::hud);
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
			java.util.function.BooleanSupplier before = VanillaHud.muteOthers;
			VanillaHud.muteOthers = () -> before.getAsBoolean() || viewTaken();
		});
	}

	/** This player's own trial, or null. */
	public static TrialState state() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player == null || mc.level == null ? null : mc.player.getAttached(SymbioteTrial.STATE);
	}

	/** Hotbar, hearts and every other power's HUD are left out: there is only the will in here. */
	public static boolean viewTaken() {
		return state() != null;
	}

	/** "Loading terrain" on the way in or out: black instead. */
	public static boolean covered() {
		return state() != null || net.minecraft.Util.getMillis() - lastIn < 3000;
	}

	private static void tick(Minecraft mc) {
		TrialState s = state();
		if (mc.player == null || mc.level == null) {
			was = false;
			return;
		}
		long now = mc.level.getGameTime();
		if (s == null) {
			if (was) {
				was = false;
				leftAt = now;
			}
		} else {
			if (!was) {
				shownWill = 100f;
			}
			was = true;
			lastIn = net.minecraft.Util.getMillis();
			shownWill = Mth.approach(shownWill, s.will(), 1.2f);
			if (s.part() == TrialState.SINK || s.part() == TrialState.WON || s.part() == TrialState.LOST) {
				stand(mc);
			}
			if (s.part() == TrialState.HOLD) {
				pull(mc);
			}
		}
		if (mc.screen instanceof ReceivingLevelScreen && covered()) {
			if (++loading > 8) {
				mc.setScreen(null);
				loading = 0;
			}
		} else {
			loading = 0;
		}
	}

	/** The keys that move the body do nothing. */
	static void stand(Minecraft mc) {
		mc.options.keyUp.setDown(false);
		mc.options.keyDown.setDown(false);
		mc.options.keyLeft.setDown(false);
		mc.options.keyRight.setDown(false);
		mc.options.keyJump.setDown(false);
		mc.options.keySprint.setDown(false);
		mc.options.keyShift.setDown(false);
		mc.options.keyAttack.setDown(false);
		mc.options.keyUse.setDown(false);
	}

	private static void pull(Minecraft mc) {
		Vec3 sum = Vec3.ZERO;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof GripEntity g && g.holds() && mc.player.getUUID().equals(g.ownerId().orElse(null))) {
				Vec3 d = g.root().subtract(mc.player.position()).multiply(1, 0, 1);
				if (d.lengthSqr() > 0.01) {
					sum = sum.add(d.normalize().scale(PULL));
				}
			}
		}
		if (sum.lengthSqr() > 0) {
			mc.player.setDeltaMovement(mc.player.getDeltaMovement().add(sum));
		}
	}

	// ---------------------------------------------------------------- the screen

	private static void hud(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		TrialState s = state();
		if (mc.level == null) {
			return;
		}
		float partial = delta.getGameTimeDeltaPartialTick(false);
		double now = mc.level.getGameTime() + partial;
		if (s == null) {
			// eyes open again, back in the body
			float shut = 1f - (float) (now - leftAt - 4) / 26f;
			if (shut > 0f && now >= leftAt) {
				curtain(g, Math.min(1f, shut), (float) now);
			}
			return;
		}
		float t = (float) (now - s.partAt());
		int w = g.guiWidth(), h = g.guiHeight();
		float hurt = 1f - (float) (now - s.hurtAt()) / 16f;
		if (s.hurtAt() > 0 && hurt > 0f && hurt <= 1f) {
			curtain(g, 0.24f * hurt * hurt, (float) now);
		}
		// the closer the end, the further the black comes in
		if (shownWill < 45f && s.part() != TrialState.WON) {
			edges(g, w, h, (45f - shownWill) / 45f * (0.8f + 0.2f * Mth.sin((float) now * 0.25f)));
		}
		switch (s.part()) {
			case TrialState.SINK -> curtain(g, 1f - ease((t - 26f) / 40f), (float) now);
			case TrialState.LOST -> curtain(g, ease(t / 32f), (float) now);
			case TrialState.WON -> {
				int a = (int) (255 * ease((t - 8f) / 28f));
				g.fill(0, 0, w, h, a << 24 | 0xF4EEFF);
			}
			default -> {
				if (s.part() != TrialState.RUN && t < 16f) { // between two parts
					curtain(g, 1f - ease(t / 16f), (float) now);
				}
			}
		}
		if (mc.options.hideGui) {
			return;
		}
		g.pose().pushPose();
		g.pose().translate(0, 0, 100);
		if (s.part() >= TrialState.RUN && s.part() <= TrialState.HOLD) {
			int y = 14;
			g.pose().pushPose();
			g.pose().translate(w / 2f, y, 0);
			g.pose().scale(1.6f, 1.6f, 1f);
			g.drawCenteredString(mc.font, Component.translatable("hud.projecthero.symbiote_trial.part." + s.part()), 0, 0, 0xFFFFFFFF);
			g.pose().popPose();
			y += 18;
			for (FormattedCharSequence line : mc.font.split(Component.translatable("hud.projecthero.symbiote_trial.do." + s.part()), Math.min(260, w - 24))) {
				g.drawCenteredString(mc.font, line, w / 2, y, 0xFFC9BFDC);
				y += 10;
			}
			VanillaBars.hairline(g, w / 2 - 60, y + 1, 120, s.progress(), DONE);
			// the will
			int bw = 182, by = h - 20;
			boolean low = shownWill < 30f;
			g.drawCenteredString(mc.font, Component.translatable("hud.projecthero.symbiote_trial.will"), w / 2, by - 11, low ? WILL_LOW : 0xFFD9C8FF);
			VanillaBars.gauge(g, w / 2 - bw / 2, by, bw, shownWill / 100f, low ? WILL_LOW : WILL);
		}
		voice(g, mc, s, now, w, h);
		g.pose().popPose();
	}

	/** What it says to them: slow, in the middle of the screen's lower half, gone after a few seconds. */
	private static void voice(GuiGraphics g, Minecraft mc, TrialState s, double now, int w, int h) {
		float a = (float) (now - s.lineAt());
		if (s.line() <= 0 || a < 0 || a > 90) {
			return;
		}
		int alpha = (int) (255 * Math.min(1f, Math.min(a / 8f, (90 - a) / 20f)));
		if (alpha < 8) {
			return;
		}
		List<FormattedCharSequence> lines = mc.font.split(Component.translatable("hud.projecthero.symbiote_trial.voice." + s.line())
				.withStyle(net.minecraft.ChatFormatting.ITALIC), Math.min(280, w - 40));
		int y = h - 62 - lines.size() * 10;
		int rgb = s.part() == TrialState.WON ? 0x4A2A86 : 0xC79BFF;
		for (FormattedCharSequence line : lines) {
			float shake = Mth.sin((float) now * 1.7f) * 0.6f;
			g.pose().pushPose();
			g.pose().translate(shake, 0, 0);
			g.drawString(mc.font, line, w / 2 - mc.font.width(line) / 2, y, alpha << 24 | rgb, s.part() != TrialState.WON);
			g.pose().popPose();
			y += 10;
		}
	}

	private static float ease(float x) {
		float t = Mth.clamp(x, 0f, 1f);
		return t * t * (3f - 2f * t);
	}

	/** Living goo closing over the screen from all sides: 0 open, 1 shut. Runs down from the top in strings, creeps up from below. */
	static void curtain(GuiGraphics g, float shut, float time) {
		if (shut <= 0.004f) {
			return;
		}
		int w = g.guiWidth(), h = g.guiHeight();
		g.pose().pushPose();
		g.pose().translate(0, 0, 60);
		if (shut >= 0.995f) {
			g.fill(0, 0, w, h, 0xFF06040A);
			g.pose().popPose();
			return;
		}
		int step = 3;
		for (int x = 0; x < w; x += step) {
			double u = x / 40.0;
			double run = 0.5 + 0.5 * Math.sin(u * 2.1 + Math.sin(u * 0.7 + time * 0.03) * 2.2);
			double thin = Math.pow(0.5 + 0.5 * Math.sin(u * 6.3 + Math.sin(u * 1.9) * 3), 6);
			double side = Math.pow(Math.abs(x - w / 2.0) / (w / 2.0), 3);
			double open = 1 - shut;
			int top = (int) (h * Math.min(1, shut * (0.42 + 0.3 * run + 0.55 * thin * Math.min(1, open * 4) + 0.55 * side + 0.2 * shut)));
			int low = (int) (h * Math.min(1, shut * (0.34 + 0.2 * (1 - run) + 0.45 * side + 0.35 * shut)));
			g.fill(x, 0, x + step, top, 0xFF08060D);
			g.fill(x, top, x + step, Math.min(h, top + 2), 0xFF2B2340);
			g.fill(x, h - low, x + step, h, 0xFF08060D);
			g.fill(x, h - low - 1, x + step, h - low, 0xFF231C34);
		}
		g.pose().popPose();
	}

	/** Black coming in from the edges, {@code k} 0..1. */
	static void edges(GuiGraphics g, int w, int h, float k) {
		int a = (int) (Mth.clamp(k, 0f, 1f) * 225);
		int band = h / 4;
		g.fillGradient(0, 0, w, band, a << 24 | 0x06040A, 0x0006040A);
		g.fillGradient(0, h - band, w, h, 0x0006040A, a << 24 | 0x06040A);
		int cols = 14, cw = Math.max(1, w / 5 / cols);
		for (int i = 0; i < cols; i++) {
			int c = (int) (a * Math.pow(1 - i / (double) cols, 1.6) * 0.5) << 24 | 0x06040A;
			g.fill(i * cw, 0, (i + 1) * cw, h, c);
			g.fill(w - (i + 1) * cw, 0, w - i * cw, h, c);
		}
	}
}
