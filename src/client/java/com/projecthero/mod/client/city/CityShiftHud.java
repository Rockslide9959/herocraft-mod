package com.projecthero.mod.client.city;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;

import com.projecthero.mod.city.jobs.CityJob;
import com.projecthero.mod.city.jobs.JobPayloads;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 City v2 part 5: a shift on the left of the screen (what to do, where, how long yet), and signs in the street that only the player at work sees. */
public final class CityShiftHud {
	private static final int W = 138;
	private static JobPayloads.OnShift now;
	private static long heard;

	private CityShiftHud() {
	}

	static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(JobPayloads.OnShift.TYPE, (p, ctx) -> {
			now = p.job() < 0 ? null : p;
			heard = System.currentTimeMillis();
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> now = null));
		HudRenderCallback.EVENT.register(CityShiftHud::hud);
		WorldRenderEvents.LAST.register(CityShiftHud::signs); // (after water, glass and clouds)
	}

	private static JobPayloads.OnShift shift() {
		return now != null && System.currentTimeMillis() - heard < 5000 ? now : null;
	}

	private static JobPayloads.Mark nearest(JobPayloads.OnShift s, Vec3 from) {
		JobPayloads.Mark best = null;
		for (JobPayloads.Mark m : s.marks()) {
			if (best == null || m.pos().getCenter().distanceToSqr(from) < best.pos().getCenter().distanceToSqr(from)) {
				best = m;
			}
		}
		return best;
	}

	private static void hud(GuiGraphics g, DeltaTracker tick) {
		Minecraft mc = Minecraft.getInstance();
		JobPayloads.OnShift s = shift();
		if (s == null || mc.player == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen() || mc.screen instanceof CityOfficeScreen) {
			return;
		}
		Font font = mc.font;
		CityJob job = CityJob.of(s.job());
		List<FormattedCharSequence> what = font.split(s.text(), W - 12);
		List<FormattedCharSequence> where = s.where().getString().isEmpty() ? List.of() : font.split(s.where(), W - 12);
		JobPayloads.Mark m = nearest(s, mc.player.position());
		int h = 28 + what.size() * 10 + where.size() * 10 + (m == null ? 0 : 11);
		int x = 4;
		int y = Math.max(4, g.guiHeight() * 2 / 5 - h / 2);
		g.fill(x, y, x + W, y + h, 0x90101216);
		g.fill(x, y, x + 2, y + h, job.colour);
		String time = JobBoardScreen.time(s.seconds());
		int tx = x + 7;
		g.drawString(font, cut(font, job.rankName(s.rank()), W - 16 - font.width(time)), tx, y + 4, 0xFFFFFFFF, true);
		g.drawString(font, time, x + W - 4 - font.width(time), y + 4, s.seconds() < 60 ? 0xFFFF7A6A : 0xFFAAAAAA, true);
		int ty = y + 15;
		for (FormattedCharSequence l : what) {
			g.drawString(font, l, tx, ty, 0xFFFFFF55, true);
			ty += 10;
		}
		for (FormattedCharSequence l : where) {
			g.drawString(font, l, tx, ty, 0xFFCFCFCF, true);
			ty += 10;
		}
		if (m != null) {
			Vec3 to = m.pos().getCenter().subtract(mc.player.position());
			arrow(g, tx + 4, ty + 4, (float) (Mth.wrapDegrees(Math.toDegrees(Math.atan2(-to.x, to.z)) - mc.player.getViewYRot(tick.getGameTimeDeltaPartialTick(true)))));
			g.drawString(font, Component.translatable("job.projecthero.hud.blocks", (int) Math.hypot(to.x, to.z)), tx + 13, ty, 0xFFA8F09A, true);
			ty += 11;
		}
		g.drawString(font, cut(font, Component.translatable("job.projecthero.hud.done", s.done(), s.earned()), W - 12), tx, ty, 0xFF9A9A9A, true);
	}

	private static FormattedCharSequence cut(Font font, Component c, int most) {
		return font.split(c, Math.max(20, most)).stream().findFirst().orElse(FormattedCharSequence.EMPTY);
	}

	private static void arrow(GuiGraphics g, int x, int y, float degrees) {
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(degrees));
		for (int i = 0; i < 4; i++) {
			g.fill(-i, i - 4, i + 1, i - 3, 0xFFA8F09A);
		}
		g.fill(-1, 0, 2, 4, 0xFFA8F09A);
		g.pose().popPose();
	}

	/** The signs keep their size on the screen from afar and never go further out than the fog. */
	private static void signs(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		JobPayloads.OnShift s = shift();
		if (s == null || mc.options.hideGui || ctx.matrixStack() == null) {
			return;
		}
		Vec3 cam = ctx.camera().getPosition();
		PoseStack pose = ctx.matrixStack();
		var buffers = mc.renderBuffers().bufferSource();
		for (JobPayloads.Mark m : s.marks()) {
			Vec3 at = Vec3.atBottomCenterOf(m.pos()).add(0, 2.5, 0);
			double far = at.distanceTo(cam);
			if (far < 1.5) {
				continue;
			}
			Vec3 to = far > 48 ? cam.add(at.subtract(cam).scale(48 / far)) : at;
			float k = 0.022f * (float) Math.max(1, Math.min(far, 48) / 9);
			Component dist = Component.translatable("job.projecthero.hud.blocks", (int) far);
			pose.pushPose();
			pose.translate(to.x - cam.x, to.y - cam.y, to.z - cam.z);
			pose.mulPose(ctx.camera().rotation());
			pose.scale(k, -k, k);
			line(mc.font, m.label(), 0, 0xFFFFE27A, pose, buffers);
			line(mc.font, dist, 10, 0xFFFFFFFF, pose, buffers);
			pose.popPose();
		}
		buffers.endBatch();
	}

	private static void line(Font font, Component c, float y, int colour, PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers) {
		// (through walls: these show the way)
		font.drawInBatch(c, -font.width(c) / 2f, y, colour, false, pose.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, 0x90000000, LightTexture.FULL_BRIGHT);
	}
}
