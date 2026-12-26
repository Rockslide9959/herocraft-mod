package com.projecthero.mod.client.ironman;

import org.joml.Matrix4f;
import org.joml.Vector4f;

import com.projecthero.mod.client.gui.IronManGui;
import com.projecthero.mod.ironman.ability.IronManHKey;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: while Shift + H is held to send a suit, who gets it: brackets round them with a ring that fills, their name and how far they
 * are. It sits on them through hills and walls, and at the edge of the screen when they are out of view.
 */
public final class SendSuitMarker {
	private static final int DOTS = 40, EDGE = 26;
	private static final Matrix4f VIEW = new Matrix4f(), PROJECTION = new Matrix4f();
	private static Vec3 camera = Vec3.ZERO;

	private SendSuitMarker() {
	}

	public static void initialize() {
		WorldRenderEvents.START.register(ctx -> {
			VIEW.set(ctx.positionMatrix());
			PROJECTION.set(ctx.projectionMatrix());
			camera = ctx.camera().getPosition();
		});
		HudRenderCallback.EVENT.register(SendSuitMarker::render);
	}

	private static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || mc.options.hideGui || mc.screen != null) {
			return;
		}
		var to = IronManHClient.sendingTo(mc.player);
		Entity e = to == null ? null : mc.level.getEntity(to.id());
		float partial = delta.getGameTimeDeltaPartialTick(false);
		float done = IronManHClient.sendProgress(partial);
		if (to == null || done * IronManHKey.SEND_TICKS < 3f) {
			return;
		}
		Vec3 mid = e == null ? new Vec3(to.x(), to.y(), to.z()) : e.getPosition(partial).add(0, e.getBbHeight() * 0.5, 0);
		Vec3 at = mid.subtract(camera);
		Vector4f v = new Vector4f((float) at.x, (float) at.y, (float) at.z, 1f).mul(VIEW).mul(PROJECTION);
		float w = Math.max(1e-3f, Math.abs(v.w));
		float nx = v.x / w, ny = v.y / w;
		if (v.w <= 0f || Math.abs(nx) > 1f || Math.abs(ny) > 1f) { // out of view: on the edge, on their side
			float most = Math.max(1e-3f, Math.max(Math.abs(nx), Math.abs(ny)));
			nx /= most;
			ny /= most;
		}
		int x = Mth.clamp(Math.round((nx * 0.5f + 0.5f) * g.guiWidth()), EDGE, g.guiWidth() - EDGE);
		int y = Mth.clamp(Math.round((0.5f - ny * 0.5f) * g.guiHeight()), EDGE, g.guiHeight() - EDGE - 22);
		int accent = done >= 1f ? IronManGui.GOLD : IronManGui.CYAN;
		int r = 15;
		for (int i = 0; i < DOTS; i++) {
			double a = Math.PI * 2 * i / DOTS - Math.PI / 2;
			int px = x + (int) Math.round(Math.cos(a) * r), py = y + (int) Math.round(Math.sin(a) * r);
			g.fill(px - 1, py - 1, px + 1, py + 1, (i + 1f) / DOTS <= done ? accent : 0x80101820);
		}
		IronManGui.brackets(g, x - 9, y - 9, 18, 18, 5, accent);
		Component line = Component.literal(mc.font.plainSubstrByWidth(to.name(), 120) + "  " + Math.round(mid.distanceTo(mc.player.position())) + " m");
		int half = mc.font.width(line) / 2;
		int tx = Mth.clamp(x, half + 6, Math.max(half + 6, g.guiWidth() - half - 6));
		g.fill(tx - half - 3, y + r + 4, tx + half + 3, y + r + 16, 0x90050B12);
		g.drawString(mc.font, line, tx - half, y + r + 6, IronManGui.TEXT, true);
	}
}
