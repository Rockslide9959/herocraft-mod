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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 (user): the Great Ape's fight for control, seen from the player's chair: blood-red screen edges that throb, a pale moon
 * glowing at the top.
 *
 * <p>v0.18.7 (user: "having it be based on audio isnt good, make it something else ape themed"; picked Chain Break): the beast's two
 * furred fists in iron cuffs, with {@link SaiyanConfig#CHAINS} heavy chains strung between them. Left / right (A / D by default) in turn
 * strain the left arm, then the right; each press is sent as {@code APE_PULL} and judged on the server, which sends the strain back.
 * The chain being pulled sags less as it tightens, rattles and shakes; a padlock slides along it, and before it locks it flashes amber
 * with a "!" ({@link SaiyanConfig#LOCK_WARN} ticks), then glows red with "STOP!" -- pulling then snaps the chain back. A full strain
 * bar shatters the chain into flying links. Everything is drawn: the sounds (chain rattles, roars, chest-beats) are only flavour.
 * Movement keys do nothing while it fights itself.
 *
 * <p>Control lost: "CONTROL LOST" and the time left, the edges stay red, the camera stays behind the ape (forced third person, given
 * back afterwards), and the keys stay dead while the server drives it.
 */
public final class ApeControlClient {
	private static ApeControlPayload state = ApeControlPayload.off();
	private static long ticks;
	/** {@link #ticks} when the current surge began here (-1: none), and when the last state arrived. */
	private static long surgeStart = -1L, gotAt;
	/** The arm pressed last here (shown at once, before the server answers) and when. */
	private static int pressedSide = -1;
	private static long pressedAt = -100L;
	private static long snapAt = -100L, shatterAt = -100L;
	private static int shattered = -1;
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
		ApeControlPayload was = state;
		boolean wasSurge = was.surgeAge() >= 0;
		state = p;
		gotAt = ticks;
		if (p.surgeAge() < 0) {
			surgeStart = -1L;
		} else if (surgeStart < 0L || Math.abs((ticks - surgeStart) - p.surgeAge()) > 3) {
			surgeStart = ticks - p.surgeAge();
		}
		if (!wasSurge && p.surgeAge() >= 0) {
			play(ApeSounds.ROAR, 0.7f, 0.9f);
			play(SoundEvents.CHAIN_PLACE, 1.0f, 0.6f);
			shattered = -1;
			pressedSide = -1;
			return;
		}
		if (!wasSurge || p.surgeAge() < 0 && !p.lost()) {
			if (wasSurge && p.chain() > was.chain()) {
				shatterAt = ticks; // the last chain: shown as the HUD clears
			}
			return;
		}
		if (p.chain() > was.chain()) {
			shatterAt = ticks;
			shattered = was.chain();
			play(ApeSounds.ROAR, 0.5f, 1.1f);
		} else if (p.chain() == was.chain() && p.strain() < was.strain() - 0.01f) {
			snapAt = ticks;
			play(ApeSounds.GROWL, 0.8f, 0.7f);
		}
		if (p.lock() == 1 && was.lock() != 1) {
			play(SoundEvents.CHAIN_STEP, 0.9f, 0.5f);
		}
	}

	public static boolean surging() {
		return state.active() && surgeStart >= 0L && !state.lost();
	}

	public static boolean lost() {
		return state.active() && state.lost();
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
		if (surging()) {
			// v0.18.7 Chain Break: left / right are the two arms; every press goes to the server, which judges it
			while (mc.options.keyLeft.consumeClick()) {
				press(0);
			}
			while (mc.options.keyRight.consumeClick()) {
				press(1);
			}
		}
		if (surging() || lost()) {
			mc.options.keyUp.setDown(false);
			mc.options.keyDown.setDown(false);
			mc.options.keyLeft.setDown(false);
			mc.options.keyRight.setDown(false);
			mc.options.keyJump.setDown(false);
			mc.options.keySprint.setDown(false);
		}
		if (!surging()) {
			drain(mc);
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

	/** Presses from before a surge don't carry into it. */
	private static void drain(Minecraft mc) {
		while (mc.options.keyLeft.consumeClick()) {
		}
		while (mc.options.keyRight.consumeClick()) {
		}
	}

	private static void press(int side) {
		pressedSide = side;
		pressedAt = ticks;
		play(SoundEvents.CHAIN_HIT, 0.9f, side == 0 ? 0.7f : 0.8f);
		ClientPlayNetworking.send(new SaiyanActionPayload(SaiyanActionPayload.Action.APE_PULL, side));
	}

	/** The lock as shown: 0 calm, 1 warning, 2 red; {@link #lockAge} ticks into it. */
	private static int lock() {
		return state.lock();
	}

	private static float lockAge(float partial) {
		return state.lockAge() + (ticks - gotAt) + partial;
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
		float time = ticks + partial;
		int w = g.guiWidth(), h = g.guiHeight();
		Font font = mc.font;
		if (lost()) {
			edges(g, w, h, 0.55f + 0.1f * Mth.sin(time * 0.15f));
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
		int lock = lock();
		float la = lockAge(partial);
		float throb = 0.5f + 0.5f * Mth.sin(time * 0.3f);
		edges(g, w, h, lock == 2 ? 0.85f : 0.4f + 0.2f * throb);
		moon(g, w / 2, 26, 0.6f + 0.2f * throb);
		Component prompt = Component.translatable("hud.projecthero.saiyan.ape.surge", mc.options.keyLeft.getTranslatedKeyMessage(),
				mc.options.keyRight.getTranslatedKeyMessage());
		int lines = wrapped(g, font, prompt, w / 2, 46, Math.min(280, w - 40), 0xFFFFE0C0);

		// ---- the arms and the chains
		int span = Math.min(220, w - 120);
		int cx = w / 2, top = 46 + lines * 10 + 10;
		int rowGap = 13, rows = SaiyanConfig.CHAINS;
		int midY = top + rowGap * (rows - 1) / 2 + 6;
		long sincePress = ticks - pressedAt;
		int jerk = sincePress < 4 ? 4 - (int) sincePress : 0;
		int lx = cx - span / 2 - (pressedSide == 0 ? jerk : 0), rx = cx + span / 2 + (pressedSide == 1 ? jerk : 0);
		int chain = Mth.clamp(state.chain(), 0, rows);
		float strain = Mth.clamp(state.strain(), 0f, 100f) / 100f;
		boolean snapping = ticks - snapAt < 10;
		for (int i = 0; i < rows; i++) {
			int y = top + i * rowGap + 6;
			if (i < chain) {
				brokenChain(g, lx + 10, rx - 10, y, i == shattered ? (ticks - shatterAt) + partial : 99f);
			} else if (i == chain) {
				float sag = (1f - strain) * 7f + (snapping ? 3f : 0f);
				int shake = strain > 0.5f || snapping ? Math.round(Mth.sin(time * 2.7f) * (snapping ? 2f : strain * 1.6f)) : 0;
				int tint = lock == 2 ? 0xFFC03028 : snapping ? 0xFFB04030 : 0xFFB8BCC4;
				chainRow(g, lx + 10, rx - 10, y + shake, sag, tint, true);
				padlock(g, font, lx + 10, rx - 10, y + shake, sag, time, lock, la, strain);
			} else {
				chainRow(g, lx + 10, rx - 10, y, 7f, 0xFF6C7078, false);
			}
		}
		fist(g, lx, midY, false, pressedSide == 0 && jerk > 0);
		fist(g, rx, midY, true, pressedSide == 1 && jerk > 0);

		// ---- the strain bar, the keys, the count and the clock
		int barY = top + rowGap * rows + 6, x0 = cx - span / 2 + 12, x1 = cx + span / 2 - 12;
		g.fill(x0 - 1, barY - 1, x1 + 1, barY + 6, 0xC0000000);
		int fill = x0 + Math.round((x1 - x0) * strain);
		g.fill(x0, barY, fill, barY + 5, lock == 2 ? 0xFFD03030 : snapping ? 0xFFE06040 : 0xFFE8B23A);
		for (int i = 1; i < 6; i++) {
			int mx = x0 + (x1 - x0) * i / 6;
			g.fill(mx, barY, mx + 1, barY + 5, 0x60000000);
		}
		int next = state.side() == 0 ? 1 : state.side() == 1 ? 0 : -1;
		keyBox(g, font, mc.options.keyLeft.getTranslatedKeyMessage(), cx - span / 2, barY + 12, lock, next != 1, time);
		keyBox(g, font, mc.options.keyRight.getTranslatedKeyMessage(), cx + span / 2, barY + 12, lock, next != 0, time);
		Component count = Component.translatable("hud.projecthero.saiyan.ape.chains", chain, rows);
		g.drawCenteredString(font, count, cx, barY + 10, 0xFFFFE0C0);
		int left = Math.max(0, SaiyanConfig.SURGE_TICKS - age());
		int tW = x1 - x0, tY = barY + 22;
		g.fill(x0, tY, x1, tY + 2, 0x80000000);
		g.fill(x0, tY, x0 + Math.round(tW * left / (float) SaiyanConfig.SURGE_TICKS), tY + 2, left < 60 ? 0xFFE04040 : 0xFFC0A080);
		g.drawCenteredString(font, Component.translatable("hud.projecthero.saiyan.ape.hold", left / 20 + 1), cx, tY + 5, left < 60 ? 0xFFFF6050 : 0xFFC0A080);

		// ---- what just happened
		long sinceShatter = ticks - shatterAt, sinceSnap = ticks - snapAt;
		if (sinceSnap < 24 || sinceShatter < 24) {
			boolean snap = sinceSnap < sinceShatter;
			float k = 1f - (snap ? sinceSnap : sinceShatter) / 24f;
			int alpha = Math.max(8, (int) (255 * k));
			Component c = Component.translatable(snap ? "hud.projecthero.saiyan.ape.snap" : "hud.projecthero.saiyan.ape.shatter");
			wrapped(g, font, c, cx, top - 10 - (int) ((1f - k) * 4), Math.min(280, w - 40), (alpha << 24) | (snap ? 0xFF5040 : 0xFFD24A));
		}
	}

	/** One chain from {@code x0} to {@code x1}, sagging {@code sag} px at the middle: oval links, alternately flat and edge-on. */
	private static void chainRow(GuiGraphics g, int x0, int x1, int y, float sag, int argb, boolean live) {
		int dark = shade(argb, 0.55f);
		int n = Math.max(4, (x1 - x0) / 7);
		for (int i = 0; i <= n; i++) {
			float t = i / (float) n;
			int x = Math.round(Mth.lerp(t, x0, x1));
			int yy = y + Math.round(sag * 4f * t * (1f - t));
			if (i % 2 == 0) {
				g.fill(x - 4, yy - 2, x + 4, yy + 3, dark); // a flat link: a ring
				g.fill(x - 3, yy - 2, x + 3, yy - 1, argb);
				g.fill(x - 3, yy + 1, x + 3, yy + 2, argb);
				g.fill(x - 4, yy - 1, x - 3, yy + 1, argb);
				g.fill(x + 3, yy - 1, x + 4, yy + 1, argb);
			} else {
				g.fill(x - 3, yy, x + 3, yy + 1, live ? shade(argb, 1.15f) : argb); // edge-on
			}
		}
	}

	/** A broken chain: two stubs hanging from the cuffs, and for a moment the links flying apart. */
	private static void brokenChain(GuiGraphics g, int x0, int x1, int y, float age) {
		int stub = (x1 - x0) / 5;
		chainRow(g, x0, x0 + stub, y + 2, 2f, 0xFF50545C, false);
		chainRow(g, x1 - stub, x1, y + 2, 2f, 0xFF50545C, false);
		if (age < 16f) {
			int mid = (x0 + x1) / 2;
			int a = (int) (255 * (1f - age / 16f));
			for (int i = 0; i < 10; i++) {
				float dir = (i - 4.5f) / 4.5f;
				int px = mid + Math.round(dir * (x1 - x0) * 0.08f * (1f + age * 0.35f));
				int py = y + Math.round(-age * 1.2f * (1f - Math.abs(dir) * 0.5f) + age * age * 0.09f + (i % 3) * 2);
				g.fill(px - 2, py - 1, px + 2, py + 2, (a << 24) | 0xC8CCD4);
			}
			g.fill(mid - 6, y - 4, mid + 6, y + 6, (Math.max(0, a - 80) << 24) | 0xFFF0C0); // the flash
		}
	}

	/** The padlock riding the live chain. Calm: dark iron, gently rocking. Warning: amber, flashing, "!". Red: glowing, "STOP!". */
	private static void padlock(GuiGraphics g, Font font, int x0, int x1, int y, float sag, float time, int lock, float age, float strain) {
		float t = 0.5f + 0.38f * Mth.sin(time * 0.06f);
		int x = Math.round(Mth.lerp(t, x0, x1));
		int yy = y + Math.round(sag * 4f * t * (1f - t));
		int shake = Math.round(Mth.sin(time * 3.1f) * (lock == 0 ? strain * 1.2f : 1.5f));
		x += shake;
		boolean blink = lock == 1 && ((int) (age / 2f)) % 2 == 0;
		int body = lock == 2 ? 0xFFE02828 : lock == 1 ? blink ? 0xFFFFC020 : 0xFFE07018 : 0xFF4A4038;
		int edge = lock == 2 ? 0xFFFF9080 : lock == 1 ? 0xFFFFF0A0 : 0xFF8A7A60;
		if (lock == 2) {
			int glow = (int) (90 + 60 * Mth.sin(time * 0.8f));
			g.fill(x - 10, yy - 12, x + 10, yy + 10, (glow << 24) | 0xFF2010);
		} else if (lock == 1) {
			float k = Mth.clamp(age / SaiyanConfig.LOCK_WARN, 0f, 1f);
			int ring = 6 + Math.round(10 * (1f - k));
			g.fill(x - ring, yy - ring - 2, x + ring, yy + ring - 2, ((int) (70 * k) << 24) | 0xFFA020);
		}
		g.fill(x - 3, yy - 9, x + 3, yy - 8, edge); // the shackle
		g.fill(x - 3, yy - 8, x - 2, yy - 4, edge);
		g.fill(x + 2, yy - 8, x + 3, yy - 4, edge);
		g.fill(x - 5, yy - 4, x + 5, yy + 4, edge); // the body
		g.fill(x - 4, yy - 3, x + 4, yy + 3, body);
		g.fill(x - 1, yy - 2, x + 1, yy + 1, 0xFF100808); // the keyhole
		g.fill(x, yy + 1, x + 1, yy + 2, 0xFF100808);
		if (lock != 0) {
			Component c = Component.translatable(lock == 2 ? "hud.projecthero.saiyan.ape.stop" : "hud.projecthero.saiyan.ape.ease").withStyle(ChatFormatting.BOLD);
			int col = lock == 2 ? 0xFFFF4030 : 0xFFFFC030;
			g.drawString(font, c, x - font.width(c) / 2, yy - 21, col, true);
		}
	}

	/** A great furred fist in an iron cuff, the chains' end; {@code right} mirrors it. {@code strained} pulls it white-knuckled. */
	private static void fist(GuiGraphics g, int x, int y, boolean right, boolean strained) {
		int s = right ? -1 : 1;
		int fur = 0xFF4A2E18, furDark = 0xFF342010, skin = strained ? 0xFFD8B890 : 0xFFB08A64;
		// the forearm coming in from the edge
		fillX(g, x - s * 22, x - s * 8, y - 7, y + 9, fur);
		fillX(g, x - s * 22, x - s * 8, y - 7, y - 5, furDark);
		// the fist
		fillX(g, x - s * 8, x + s * 6, y - 11, y + 11, fur);
		fillX(g, x - s * 2, x + s * 7, y - 9, y + 9, skin);
		for (int k = 0; k < 4; k++) {
			int ky = y - 8 + k * 4;
			fillX(g, x + s * 4, x + s * 7, ky, ky + 1, 0xFF6A4A30); // knuckle lines
		}
		// the cuff, with a ring each chain hangs from
		fillX(g, x - s * 12, x - s * 5, y - 13, y + 13, 0xFF5C6068);
		fillX(g, x - s * 11, x - s * 6, y - 12, y + 12, 0xFF80868E);
		fillX(g, x - s * 9, x - s * 8, y - 12, y + 12, 0xFF4A4E56);
	}

	private static void fillX(GuiGraphics g, int xa, int xb, int y0, int y1, int argb) {
		g.fill(Math.min(xa, xb), y0, Math.max(xa, xb), y1, argb);
	}

	/** A key cap under a fist: bright and bobbing when it's the arm to pull next, crossed red while the lock is red. */
	private static void keyBox(GuiGraphics g, Font font, Component key, int cx, int y, int lock, boolean next, float time) {
		int bw = Math.max(14, font.width(key) + 8), x = cx - bw / 2;
		int yy = y + (next && lock != 2 ? Math.round(Mth.sin(time * 0.5f) * 1.5f) : 0);
		int border = lock == 2 ? 0xFFE03030 : next ? 0xFFFFD050 : 0xFF706050;
		g.fill(x - 1, yy - 1, x + bw + 1, yy + 13, border);
		g.fill(x, yy, x + bw, yy + 12, lock == 2 ? 0xFF401010 : next ? 0xFF3A2A10 : 0xFF201810);
		g.drawCenteredString(font, key, cx, yy + 2, lock == 2 ? 0xFFFF8070 : next ? 0xFFFFF0C0 : 0xFF908070);
		if (lock == 2) {
			for (int i = 0; i < 12; i++) {
				int px = x + Math.round(i * bw / 12f);
				g.fill(px, yy + i, px + 2, yy + i + 1, 0xC0FF3030);
				g.fill(x + bw - (px - x) - 2, yy + i, x + bw - (px - x), yy + i + 1, 0xC0FF3030);
			}
		}
	}

	private static int shade(int argb, float k) {
		int r = Math.min(255, (int) (((argb >> 16) & 0xFF) * k)), gg = Math.min(255, (int) (((argb >> 8) & 0xFF) * k)), b = Math.min(255, (int) ((argb & 0xFF) * k));
		return (argb & 0xFF000000) | r << 16 | gg << 8 | b;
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

	private static String clock(int ticks) {
		int s = Math.max(0, ticks) / 20;
		return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
	}
}
