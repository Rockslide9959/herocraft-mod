package com.projecthero.mod.client.saiyan.ape;

import java.util.List;

import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanConfig;
import com.projecthero.mod.saiyan.SaiyanMoon;
import com.projecthero.mod.saiyan.ape.ApeSounds;
import com.projecthero.mod.saiyan.network.ApeControlPayload;
import com.projecthero.mod.saiyan.network.SaiyanActionPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 (user): the Great Ape's fight for control, seen from the player's chair. Ape-themed, not the Hulk's look: blood-red screen
 * edges that throb with a primal heartbeat (heartbeats, chest-beat thuds and roars), a pale moon glowing at the top, and a
 * tug-of-war between the Saiyan's face and the beast's (red eyes) on a rope -- gold on the Saiyan's side, red on the beast's.
 * Space taps on the heartbeat pull the knot back toward the Saiyan (judged here, sent as {@code APE_TAP}); the beast pulls it the
 * other way all the time. Movement keys do nothing while it fights itself.
 *
 * <p>Control lost: "CONTROL LOST" and the time left, the edges stay red, the camera stays behind the ape (forced third person, given
 * back afterwards), and the keys stay dead while the server drives it.
 */
public final class ApeControlClient {
	private static ApeControlPayload state = ApeControlPayload.off();
	private static long ticks;
	/** {@link #ticks} when the current surge began here (-1: none). */
	private static long surgeStart = -1L;
	private static long lastBeat = -100L, feedbackAt = -100L;
	private static boolean feedbackHit;
	/** v0.18.7: the heartbeat (nearest beat index) last tapped; only the first tap of each beat counts, so mashing can't win. */
	private static int tappedBeat = Integer.MIN_VALUE;
	private static CameraType savedCamera;

	private ApeControlClient() {
	}

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(ApeControlPayload.TYPE, (payload, ctx) -> ctx.client().execute(() -> receive(payload)));
		ClientTickEvents.END_CLIENT_TICK.register(ApeControlClient::tick);
		HudRenderCallback.EVENT.register(ApeControlClient::render);
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(() -> {
			state = ApeControlPayload.off();
			surgeStart = -1L;
			restoreCamera(c);
		}));
	}

	private static void receive(ApeControlPayload p) {
		boolean wasSurge = state.surgeAge() >= 0;
		state = p;
		if (p.surgeAge() < 0) {
			surgeStart = -1L;
		} else if (surgeStart < 0L || Math.abs((ticks - surgeStart) - p.surgeAge()) > 3) {
			surgeStart = ticks - p.surgeAge();
		}
		if (!wasSurge && p.surgeAge() >= 0) {
			play(ApeSounds.ROAR, 0.7f, 0.9f);
		}
	}

	public static boolean surging() {
		return state.active() && surgeStart >= 0L && !state.lost();
	}

	public static boolean lost() {
		return state.active() && state.lost();
	}

	/** Ticks into the current surge here (-1: none). */
	public static int surgeAge() {
		return surging() ? age() : -1;
	}

	private static int age() {
		return surgeStart < 0L ? -1 : (int) (ticks - surgeStart);
	}

	private static void play(SoundEvent sound, float volume, float pitch) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
	}

	private static void tick(Minecraft mc) {
		ticks++;
		LocalPlayer p = mc.player;
		if (p == null || !state.active() || !Saiyan.form(p).ape()) {
			if (state.active() && p != null && !Saiyan.form(p).ape()) {
				state = ApeControlPayload.off();
				surgeStart = -1L;
			}
			restoreCamera(mc);
			return;
		}
		if (surging() || lost()) {
			mc.options.keyUp.setDown(false);
			mc.options.keyDown.setDown(false);
			mc.options.keyLeft.setDown(false);
			mc.options.keyRight.setDown(false);
			mc.options.keyJump.setDown(false);
			mc.options.keySprint.setDown(false);
		}
		if (surging()) {
			int a = age();
			if (a % SaiyanConfig.SURGE_BEAT == 0 && a != lastBeat) {
				lastBeat = a;
				play(ApeSounds.HEARTBEAT, 1.0f, 0.85f);
				if ((a / SaiyanConfig.SURGE_BEAT) % 2 == 1) {
					play(ApeSounds.CHEST, 0.55f, 0.8f); // the chest-beat thud on the off beat
				}
			}
			while (mc.options.keyJump.consumeClick()) {
				int beat = Math.floorDiv(a + SaiyanConfig.SURGE_BEAT / 2, SaiyanConfig.SURGE_BEAT);
				if (beat == tappedBeat) {
					continue; // a second tap on the same heartbeat does nothing
				}
				tappedBeat = beat;
				int off = Math.floorMod(a, SaiyanConfig.SURGE_BEAT);
				boolean hit = Math.min(off, SaiyanConfig.SURGE_BEAT - off) <= SaiyanConfig.SURGE_WINDOW;
				feedbackAt = ticks;
				feedbackHit = hit;
				if (!hit) {
					play(ApeSounds.GROWL, 0.6f, 1.1f);
				}
				ClientPlayNetworking.send(new SaiyanActionPayload(SaiyanActionPayload.Action.APE_TAP, hit ? 1 : 0));
			}
		} else {
			lastBeat = -100L;
			tappedBeat = Integer.MIN_VALUE;
		}
		if (lost()) {
			if (savedCamera == null) {
				savedCamera = mc.options.getCameraType();
			}
			if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			}
			Entity t = state.target() >= 0 && mc.level != null ? mc.level.getEntity(state.target()) : null;
			if (t != null) {
				Vec3 d = t.position().add(0, t.getBbHeight() * 0.5, 0).subtract(p.getEyePosition());
				float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f;
				float pitch = Mth.clamp((float) (-Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG), -60f, 40f);
				p.setYRot(Mth.rotLerp(0.5f, p.getYRot(), yaw));
				p.setXRot(Mth.lerp(0.5f, p.getXRot(), pitch));
			}
			if (ticks % 90 == 0) {
				play(ApeSounds.GROWL, 0.5f, 0.8f);
			}
		} else {
			restoreCamera(mc);
		}
	}

	private static void restoreCamera(Minecraft mc) {
		if (savedCamera != null) {
			mc.options.setCameraType(savedCamera);
			savedCamera = null;
		}
	}

	// ---------------------------------------------------------------- the HUD

	private static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.options.hideGui || !state.active() || !Saiyan.form(p).ape() || !(surging() || lost())) {
			return;
		}
		float partial = delta.getGameTimeDeltaPartialTick(false);
		int w = g.guiWidth(), h = g.guiHeight();
		Font font = mc.font;
		if (lost()) {
			edges(g, w, h, 0.55f + 0.1f * Mth.sin((ticks + partial) * 0.15f));
			moon(g, w / 2, 26, 0.5f);
			Component title = Component.translatable("hud.projecthero.saiyan.ape.lost").withStyle(ChatFormatting.BOLD);
			g.pose().pushPose();
			g.pose().translate(w / 2f, 52, 0);
			g.pose().scale(2f, 2f, 1f);
			g.drawString(font, title, -font.width(title) / 2, 0, 0xFFE0202A, true);
			g.pose().popPose();
			Component sub = Component.translatable("hud.projecthero.saiyan.ape.rampage", clock(SaiyanMoon.ticksLeft(p)));
			wrapped(g, font, sub, w / 2, 76, Math.min(260, w - 40), 0xFFFFB0A0);
			return;
		}
		int a = age();
		float sinceBeat = Math.floorMod(a, SaiyanConfig.SURGE_BEAT) + partial;
		float pulse = (float) Math.exp(-sinceBeat * 0.35f);
		edges(g, w, h, 0.35f + 0.45f * pulse);
		moon(g, w / 2, 26, 0.6f + 0.25f * pulse);
		// under the moon: the prompt, then the tug-of-war (the Saiyan's face, the rope and the knot, the beast's face)
		Component prompt = Component.translatable("hud.projecthero.saiyan.ape.surge");
		int lines = wrapped(g, font, prompt, w / 2, 46, Math.min(260, w - 40), 0xFFFFE0C0);
		int barW = Math.min(180, w - 120), x0 = w / 2 - barW / 2, y = 46 + lines * 10 + 12;
		float grip = Mth.clamp(state.grip(), 0f, 100f);
		int knot = x0 + Math.round(barW * grip / 100f); // the Saiyan's gold pushes the knot toward the beast as they win
		g.fill(x0 - 1, y - 1, x0 + barW + 1, y + 7, 0xC0000000);
		g.fill(x0, y, knot, y + 6, 0xFFE8B23A); // the Saiyan's side: gold, like the tail's fur in the moonlight
		g.fill(knot, y, x0 + barW, y + 6, 0xFFB01818); // the beast's side: blood red
		for (int i = x0; i < x0 + barW; i += 6) {
			g.fill(i, y + 2, i + 3, y + 3, 0x40FFFFFF); // the rope's twist
		}
		g.fill(x0 + barW / 2, y - 3, x0 + barW / 2 + 1, y + 9, 0xA0FFFFFF); // the middle
		int r = 3 + Math.round(3 * pulse);
		g.fill(knot - r, y + 3 - r, knot + r, y + 3 + r, 0xFFFFF4D8);
		g.fill(knot - r + 1, y + 4 - r, knot + r - 1, y + 2 + r, 0xFF6A3A1A);
		PlayerFaceRenderer.draw(g, p.getSkin(), x0 - 24, y - 5, 16);
		apeFace(g, x0 + barW + 8, y - 5, pulse);
		long fb = ticks - feedbackAt;
		if (fb < 18) {
			Component c = Component.translatable(feedbackHit ? "hud.projecthero.saiyan.ape.steady" : "hud.projecthero.saiyan.ape.slip");
			int alpha = (int) (255 * (1f - fb / 18f));
			g.drawCenteredString(font, c, w / 2, y + 12, (Math.max(8, alpha) << 24) | (feedbackHit ? 0xFFD24A : 0xFF4040));
		}
		int left = Math.max(0, SaiyanConfig.SURGE_TICKS - a);
		g.drawCenteredString(font, Component.translatable("hud.projecthero.saiyan.ape.hold", left / 20 + 1), w / 2, y + 24, 0xFFC0A080);
	}

	/** Draws {@code c} wrapped to {@code width}, centred on {@code cx}; returns the line count. */
	private static int wrapped(GuiGraphics g, Font font, Component c, int cx, int y, int width, int argb) {
		List<FormattedCharSequence> lines = font.split(c, width);
		for (int i = 0; i < lines.size(); i++) {
			g.drawString(font, lines.get(i), cx - font.width(lines.get(i)) / 2, y + i * 10, argb, true);
		}
		return lines.size();
	}

	/** Blood-red edges, {@code k} 0..1 strong. */
	private static void edges(GuiGraphics g, int w, int h, float k) {
		int depth = Math.max(24, Math.min(w, h) / 7);
		int steps = 12;
		for (int i = 0; i < steps; i++) {
			float f = 1f - i / (float) steps;
			int a = (int) (Mth.clamp(k, 0f, 1f) * 150 * f * f);
			int c = (a << 24) | 0x8A0008;
			int d0 = depth * i / steps, d1 = depth * (i + 1) / steps;
			g.fill(0, d0, w, d1, c);
			g.fill(0, h - d1, w, h - d0, c);
			g.fill(d0, d1, d1, h - d1, c);
			g.fill(w - d1, d1, w - d0, h - d1, c);
		}
	}

	/** A pale full moon with a soft glow. */
	private static void moon(GuiGraphics g, int cx, int cy, float glow) {
		for (int r = 22; r > 10; r -= 3) {
			disc(g, cx, cy, r, ((int) (glow * 40 * (1f - (r - 10) / 12f)) << 24) | 0xD8E4FF);
		}
		disc(g, cx, cy, 10, 0xFFEEF2FF);
		disc(g, cx - 3, cy - 2, 2, 0xFFC8D0E0);
		disc(g, cx + 4, cy + 3, 3, 0xFFCCD4E4);
		disc(g, cx + 1, cy - 5, 1, 0xFFC8D0E0);
	}

	static void disc(GuiGraphics g, int cx, int cy, int r, int argb) {
		for (int dy = -r; dy <= r; dy++) {
			int dx = (int) Math.sqrt(r * r - dy * dy);
			g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, argb);
		}
	}

	/** The beast's face, 16 px: brown fur, a pale muzzle, glowing red eyes, fangs. */
	private static void apeFace(GuiGraphics g, int x, int y, float pulse) {
		g.fill(x, y, x + 16, y + 16, 0xFF3A2414);
		g.fill(x + 1, y + 1, x + 15, y + 4, 0xFF4E3220); // the brow
		g.fill(x + 3, y + 8, x + 13, y + 15, 0xFFB08A64); // the muzzle
		int eye = 0xFF000000 | (Math.min(255, 200 + (int) (55 * pulse)) << 16) | 0x1010;
		g.fill(x + 3, y + 5, x + 6, y + 7, eye);
		g.fill(x + 10, y + 5, x + 13, y + 7, eye);
		g.fill(x + 5, y + 12, x + 11, y + 13, 0xFF201008); // the mouth
		g.fill(x + 5, y + 13, x + 6, y + 15, 0xFFF4F0E0); // fangs
		g.fill(x + 10, y + 13, x + 11, y + 15, 0xFFF4F0E0);
	}

	private static String clock(int ticks) {
		int s = Math.max(0, ticks) / 20;
		return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
	}
}
