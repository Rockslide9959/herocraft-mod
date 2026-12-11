package com.projecthero.mod.client.ultron.contagion;

import java.util.List;

import org.joml.Matrix4f;
import org.joml.Vector4f;

import com.mojang.math.Axis;
import com.projecthero.mod.ultron.contagion.tracker.NexusTargetLock;
import com.projecthero.mod.ultron.contagion.tracker.NexusTracker;
import com.projecthero.mod.ultron.contagion.tracker.NexusTrackerItem;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.4 Nexus Tracker HUD: while a tracker is held (either hand), ONE Nexus is shown -- a red diamond over it (projected
 * onto the screen, so it shows through terrain; bigger when closer), an arrow at the screen edge when it is off-screen, and
 * "Nexus 2 of 4 · 312 m" under the crosshair. The lock ({@link NexusTargetLock}) keeps its target until it falls, then moves
 * to the next-nearest with a chime and "Next Nexus: 240 m". Positions come from the server ({@link NexusTracker.Positions}).
 */
public final class NexusTrackerHud {
	/** The spire is 9 blocks tall: the marker sits just over its top. */
	private static final double MARKER_HEIGHT = 10.0;
	private static final int FLASH_TICKS = 60;
	private static final int RED = 0xFFFF2A20;

	private static final NexusTargetLock LOCK = new NexusTargetLock();
	private static List<BlockPos> positions;
	private static Component flash;
	private static int flashColor;
	private static int flashLeft;

	private static final Matrix4f PROJ_VIEW = new Matrix4f();
	private static Vec3 camPos = Vec3.ZERO;
	private static boolean matricesReady;

	private NexusTrackerHud() {
	}

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(NexusTracker.Positions.TYPE, (payload, ctx) -> ctx.client().execute(() -> positions = payload.list()));
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> {
			positions = null;
			LOCK.clear();
			flash = null;
			flashLeft = 0;
		});
		ClientTickEvents.END_CLIENT_TICK.register(NexusTrackerHud::tick);
		HudRenderCallback.EVENT.register(NexusTrackerHud::render);
		WorldRenderEvents.END.register(ctx -> {
			PROJ_VIEW.set(ctx.projectionMatrix()).mul(ctx.positionMatrix());
			camPos = ctx.camera().getPosition();
			matricesReady = true;
		});
		NexusTrackerItem.clientUse = (player, sneaking) -> onUse(sneaking);
	}

	private static boolean usable(LocalPlayer p) {
		return p != null && positions != null && p.level().dimension() == Level.OVERWORLD;
	}

	private static void tick(Minecraft mc) {
		if (flashLeft > 0) {
			flashLeft--;
		}
		LocalPlayer p = mc.player;
		if (p == null || !NexusTracker.holds(p) || !usable(p)) {
			return;
		}
		NexusTargetLock.Event e = LOCK.update(positions, p.position());
		if (e == NexusTargetLock.Event.NEXT) {
			setFlash(Component.translatable("hud.projecthero.nexus_tracker.next", meters(p, LOCK.target())), 0xFF55FFFF);
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.5f, 0.8f));
		} else if (e == NexusTargetLock.Event.NONE_LEFT) {
			setFlash(Component.translatable("hud.projecthero.nexus_tracker.none"), 0xFF55FF55);
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.0f, 0.8f));
		}
	}

	private static void onUse(boolean sneaking) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (!usable(p)) {
			return;
		}
		BlockPos t = sneaking ? LOCK.resetNearest(positions, p.position()) : LOCK.cycle(positions, p.position());
		if (t != null) {
			setFlash(Component.translatable("hud.projecthero.nexus_tracker.target", LOCK.number(positions), positions.size(), meters(p, t)), 0xFFFFAA55);
		}
		mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), sneaking ? 1.4f : 1.8f, 0.4f));
	}

	private static void setFlash(Component c, int color) {
		flash = c;
		flashColor = color;
		flashLeft = FLASH_TICKS;
	}

	private static int meters(LocalPlayer p, BlockPos t) {
		return t == null ? 0 : (int) Math.round(Math.sqrt(NexusTargetLock.distSqr(t, p.position())));
	}

	private static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.options.hideGui || !NexusTracker.holds(p)) {
			return;
		}
		Font font = mc.font;
		int w = g.guiWidth(), h = g.guiHeight();
		int cx = w / 2, ly = h / 2 + 12;
		Component line;
		int color = 0xFFFF5550;
		BlockPos t = LOCK.target();
		if (p.level().dimension() != Level.OVERWORLD) {
			line = Component.translatable("hud.projecthero.nexus_tracker.no_signal");
			color = 0xFFAAAAAA;
		} else if (positions == null) {
			line = Component.translatable("hud.projecthero.nexus_tracker.scanning");
			color = 0xFFAAAAAA;
		} else if (t == null || positions.isEmpty()) {
			line = Component.translatable("hud.projecthero.nexus_tracker.none");
			color = 0xFF55FF55;
		} else {
			int m = meters(p, t);
			line = Component.translatable("hud.projecthero.nexus_tracker.line", LOCK.number(positions), positions.size(), m);
			drawTarget(g, font, t, m, w, h, ly, font.width(line), mc.level.getGameTime() + delta.getGameTimeDeltaPartialTick(false));
		}
		g.drawCenteredString(font, line, cx, ly, color);
		if (flash != null && flashLeft > 0) {
			int a = Mth.clamp(flashLeft * 255 / 20, 16, 255);
			g.drawCenteredString(font, flash, cx, ly + 11, (a << 24) | (flashColor & 0xFFFFFF));
		}
	}

	private static void drawTarget(GuiGraphics g, Font font, BlockPos t, int meters, int w, int h, int lineY, int lineW, float now) {
		if (!matricesReady) {
			return;
		}
		Vector4f v = new Vector4f((float) (t.getX() + 0.5 - camPos.x), (float) (t.getY() + MARKER_HEIGHT - camPos.y), (float) (t.getZ() + 0.5 - camPos.z),
				1f).mul(PROJ_VIEW);
		boolean behind = v.w <= 0.01f;
		float nx = v.x / Math.abs(v.w), ny = v.y / Math.abs(v.w);
		if (behind) {
			nx = -nx;
			ny = -ny;
		}
		float sx = (nx * 0.5f + 0.5f) * w, sy = (0.5f - ny * 0.5f) * h;
		float pulse = 0.85f + 0.15f * Mth.sin(now * 0.25f);
		if (!behind && Math.abs(nx) <= 1f && Math.abs(ny) <= 1f) {
			// on screen: a red diamond, 4-12 px half-size (bigger when closer)
			float s = (4f + 8f * (1f - Math.min(meters, 512) / 512f)) * pulse;
			int si = Math.max(3, Math.round(s));
			// never on top of the line under the crosshair: a far spire sits on the horizon, right at it
			float bottom = sy + si * 1.42f;
			if (Math.abs(sx - w / 2f) < lineW / 2f + si * 1.42f + 4 && bottom > lineY - 3 && sy < lineY + 22) {
				sy = lineY - 3 - si * 1.42f;
			}
			g.pose().pushPose();
			g.pose().translate(sx, sy, 0);
			g.pose().mulPose(Axis.ZP.rotationDegrees(45));
			g.fill(-si, -si, si, si, RED);
			g.fill(-si + 2, -si + 2, si - 2, si - 2, 0x90400000);
			g.fill(-1, -1, 1, 1, RED);
			g.pose().popPose();
			String d = meters + " m";
			g.drawString(font, d, Math.round(sx - font.width(d) / 2f), Math.round(sy - si * 1.42f - 11), 0xFFFF7060);
			return;
		}
		// off screen: an arrow at the edge pointing the way
		float cx = w / 2f, cy = h / 2f, dx = sx - cx, dy = sy - cy;
		if (dx * dx + dy * dy < 1f) {
			dy = 1f;
		}
		float margin = 20f;
		float k = Math.min((cx - margin) / Math.max(Math.abs(dx), 0.001f), (cy - margin) / Math.max(Math.abs(dy), 0.001f));
		float ax = cx + dx * k, ay = cy + dy * k;
		g.pose().pushPose();
		g.pose().translate(ax, ay, 0);
		g.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
		int col = ((int) (pulse * 255) << 24) | (RED & 0xFFFFFF);
		for (int i = 0; i < 10; i++) {
			int half = (9 - i) * 7 / 9;
			g.fill(i - 5, -half, i - 4, half + 1, col);
		}
		g.pose().popPose();
	}
}
