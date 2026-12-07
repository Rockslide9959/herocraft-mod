package com.projecthero.mod.client.spin.quest;

import java.util.List;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.spin.SpinHud;
import com.projecthero.mod.client.spin.SteelBallItemRenderer;
import com.projecthero.mod.spin.Spin;
import com.projecthero.mod.spin.quest.QuestItems;
import com.projecthero.mod.spin.quest.QuestNet;
import com.projecthero.mod.spin.quest.entity.QuestEntities;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.HorseRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;

/**
 * v0.18.2, the Steel Ball Run on the client: Gyro, the quest screen, the practice ball's Golden Rectangle, and the racer's own gates and
 * HUD line. The gates are golden rectangles standing on the sand with a tall light over them; only the racer gets them.
 */
public final class QuestClient {
	private static List<Vec3> gates = List.of();
	private static QuestNet.Standing standing = new QuestNet.Standing(0, 0, false, 0);

	private QuestClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(QuestEntities.GYRO, GyroRenderer::new);
		EntityRendererRegistry.register(QuestEntities.GYRO_HORSE, HorseRenderer::new);
		BuiltinItemRendererRegistry.INSTANCE.register(QuestItems.PRACTICE_BALL, new SteelBallItemRenderer());
		ClientPlayNetworking.registerGlobalReceiver(QuestNet.Info.TYPE, (p, c) -> {
			if (c.client().screen instanceof QuestScreen s) {
				s.info = p;
				s.refresh();
			} else if (p.open()) {
				c.client().setScreen(new QuestScreen(p));
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(QuestNet.Course.TYPE, (p, c) -> {
			gates = p.gates();
			standing = new QuestNet.Standing(0, 0, false, 0);
		});
		ClientPlayNetworking.registerGlobalReceiver(QuestNet.Standing.TYPE, (p, c) -> standing = p);
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> gates = List.of());
		HudRenderCallback.EVENT.register(QuestClient::hud);
		WorldRenderEvents.AFTER_ENTITIES.register(QuestClient::world);
	}

	/** A course is up: the powers may be held by the race, so the Quirk HUD leaves out its ERASED banner. */
	public static boolean inRace() {
		return !gates.isEmpty();
	}

	// ---------------------------------------------------------------- the HUD

	private static void hud(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.options.hideGui) {
			return;
		}
		if (p.isUsingItem() && p.getUseItem().is(QuestItems.PRACTICE_BALL)) {
			SpinHud.rectangle(g, mc, p.getTicksUsingItem() + delta.getGameTimeDeltaPartialTick(false), Spin.chargeTicksFor(p),
					"hud.projecthero.spin_quest.practice");
		}
		if (!Spin.hasPower(p)) {
			SpinHud.flash(g, mc);
		}
		if (gates.isEmpty() || standing.next() >= gates.size()) {
			return;
		}
		Font font = mc.font;
		Vec3 d = gates.get(standing.next()).subtract(p.position());
		float turn = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-d.x, d.z)) - p.getYRot());
		String arrow = Math.abs(turn) < 20 ? "▲" : Math.abs(turn) > 135 ? "▼" : turn < 0 ? "◀" : "▶";
		int metres = (int) d.horizontalDistance();
		Component line = !standing.running() ? Component.translatable("hud.projecthero.spin_quest.to_start", arrow, metres)
				: Component.translatable(standing.next() == gates.size() - 1 ? "hud.projecthero.spin_quest.finish" : "hud.projecthero.spin_quest.gate", arrow,
						standing.next(), gates.size() - 1, metres);
		boolean first = standing.lead() >= 0;
		Component place = !standing.running() ? Component.translatable(metres <= 6 && p.isPassenger() ? "hud.projecthero.spin_quest.ready" : "hud.projecthero.spin_quest.waiting") : standing.remount() > 0
				? Component.translatable("hud.projecthero.spin_quest.remount", standing.remount())
				: Component.translatable(first ? "hud.projecthero.spin_quest.first" : "hud.projecthero.spin_quest.second", Math.abs(standing.lead()));
		int y = 40; // under a boss bar or two
		int w = Math.max(font.width(line), font.width(place)) / 2 + 6;
		int cx = g.guiWidth() / 2;
		g.fill(cx - w, y - 4, cx + w, y + 22, 0x80000000);
		g.fill(cx - w, y - 5, cx + w, y - 4, 0xFFE8C440);
		g.drawCenteredString(font, line, cx, y, 0xFFFFE9A0);
		g.drawCenteredString(font, place, cx, y + 11, !standing.running() ? 0xFFFFFFFF : first && standing.remount() == 0 ? 0xFF7CE08A : 0xFFFF8A60);
	}

	// ---------------------------------------------------------------- the gates

	private static void world(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (gates.isEmpty() || mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		Vec3 cam = ctx.camera().getPosition();
		VertexConsumer vc = ctx.consumers().getBuffer(RenderType.debugQuads());
		Matrix4f m = ctx.matrixStack().last().pose();
		for (int i = Math.min(standing.next() + 1, gates.size() - 1); i >= standing.next(); i--) {
			gate(vc, m, cam, mc, i, i == standing.next() ? 1f : 0.35f);
		}
	}

	private static void gate(VertexConsumer vc, Matrix4f m, Vec3 cam, Minecraft mc, int i, float alpha) {
		Vec3 at = gates.get(i);
		int bx = Mth.floor(at.x), bz = Mth.floor(at.z);
		double y = mc.level.hasChunk(bx >> 4, bz >> 4) ? mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz) : at.y; // the client has no NO_LEAVES map
		Vec3 way = gates.get(Math.max(1, i)).subtract(gates.get(Math.max(1, i) - 1)).multiply(1, 0, 1).normalize();
		Vec3 side = new Vec3(-way.z, 0, way.x);
		Vec3 o = new Vec3(at.x, y - 0.5, at.z).subtract(cam);
		int gold = i == gates.size() - 1 ? 0xFFFFFF : 0xFFC83A;
		double w = 12.944, h = 8; // a golden rectangle
		bar(vc, m, o, side, -w / 2, -w / 2 + 0.4, 0, h, gold, 0.9f * alpha);
		bar(vc, m, o, side, w / 2 - 0.4, w / 2, 0, h, gold, 0.9f * alpha);
		bar(vc, m, o, side, -w / 2, w / 2, h - 0.4, h, gold, 0.9f * alpha);
		// the rectangle's squares, the Zeppeli lesson
		double x0 = -w / 2, y0 = 0, rw = w, rh = h;
		for (int k = 0; k < 5; k++) {
			double sq = Math.min(rw, rh);
			if (k % 2 == 0) {
				double cut = k % 4 == 0 ? x0 + sq : x0 + rw - sq;
				bar(vc, m, o, side, cut - 0.06, cut + 0.06, y0, y0 + rh, gold, 0.45f * alpha);
				x0 = k % 4 == 0 ? cut : x0;
				rw -= sq;
			} else {
				double cut = k % 4 == 1 ? y0 + rh - sq : y0 + sq;
				bar(vc, m, o, side, x0, x0 + rw, cut - 0.06, cut + 0.06, gold, 0.45f * alpha);
				y0 = k % 4 == 1 ? y0 : cut;
				rh -= sq;
			}
		}
		// a tall light over it, turned to the camera
		Vec3 face = new Vec3(-o.z, 0, o.x);
		if (face.lengthSqr() > 1) {
			bar(vc, m, o, face.normalize(), -0.25, 0.25, h, 70, gold, 0.55f * alpha);
		}
	}

	private static void bar(VertexConsumer vc, Matrix4f m, Vec3 o, Vec3 side, double a, double b, double y0, double y1, int rgb, float alpha) {
		int c = (int) (alpha * 255) << 24 | rgb;
		vertex(vc, m, o, side, a, y0, c);
		vertex(vc, m, o, side, b, y0, c);
		vertex(vc, m, o, side, b, y1, c);
		vertex(vc, m, o, side, a, y1, c);
	}

	private static void vertex(VertexConsumer vc, Matrix4f m, Vec3 o, Vec3 side, double a, double y, int colour) {
		vc.addVertex(m, (float) (o.x + side.x * a), (float) (o.y + y), (float) (o.z + side.z * a)).setColor(colour);
	}
}
