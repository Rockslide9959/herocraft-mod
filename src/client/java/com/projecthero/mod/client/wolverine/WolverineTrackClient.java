package com.projecthero.mod.client.wolverine;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.network.WolverineTrackPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2, Scent Track on the tracker's own screen: three thin amber wisps weaving along the trail just above the ground, from the point
 * nearest him toward the target, with brighter pulses running along them the way to go. The HUD names the target and how far the trail runs.
 */
public final class WolverineTrackClient {
	private static final int[] COLOURS = {0xFFB347, 0xFF8A2A, 0xFFD98A};
	private static final double SIGHT = 56.0;
	private static List<Vec3> points = List.of();
	private static String name = "";
	private static long until;

	private WolverineTrackClient() {
	}

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(WolverineTrackPayload.TYPE, (p, ctx) -> ctx.client().execute(() -> {
			points = p.points();
			name = p.name();
			until = ctx.client().level == null ? 0L : ctx.client().level.getGameTime() + p.ticks();
		}));
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> points = List.of());
		WorldRenderEvents.AFTER_TRANSLUCENT.register(WolverineTrackClient::render);
	}

	public static boolean active() {
		Minecraft mc = Minecraft.getInstance();
		return !points.isEmpty() && mc.level != null && mc.level.getGameTime() < until;
	}

	public static String name() {
		return name;
	}

	public static int secondsLeft() {
		return (int) ((until - Minecraft.getInstance().level.getGameTime() + 19) / 20);
	}

	/** Blocks to the end of the trail. */
	public static int distance() {
		return (int) Math.round(Minecraft.getInstance().player.position().distanceTo(points.get(points.size() - 1)));
	}

	private static Vec3 at(List<Vec3> p, int i, int strand, float time) {
		double phase = i * 0.8 + strand * 2.1 - time * 0.09;
		double r = 0.14 + 0.05 * strand;
		return p.get(i).add(Math.cos(phase) * r, 0.28 + 0.12 * strand + 0.1 * Math.sin(phase * 1.3), Math.sin(phase) * r);
	}

	private static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (!active() || mc.player == null || ctx.consumers() == null || points.size() < 2) {
			return;
		}
		List<Vec3> p = points;
		float time = mc.level.getGameTime() + mc.getTimer().getGameTimeDeltaPartialTick(false);
		Vec3 me = mc.player.getPosition(mc.getTimer().getGameTimeDeltaPartialTick(false));
		int from = 0;
		for (int i = 1; i < p.size(); i++) { // the last point that is (about) the nearest: a loop in the trail is skipped, not walked again
			if (p.get(i).distanceToSqr(me) <= Math.max(p.get(from).distanceToSqr(me), 4.0)) {
				from = i;
			}
		}
		Vec3 cam = ctx.camera().getPosition();
		float fade = Math.min(1.0f, (until - time) / 40.0f);
		PoseStack pose = ctx.matrixStack();
		VertexConsumer vc = ctx.consumers().getBuffer(RenderType.lightning());
		pose.pushPose();
		pose.translate(-cam.x, -cam.y, -cam.z);
		for (int i = from; i < p.size() - 1; i++) {
			if (p.get(i).distanceToSqr(cam) > SIGHT * SIGHT) {
				continue;
			}
			float near = Mth.clamp((i - from + 0.5f) / 2.5f, 0.15f, 1.0f); // fades in ahead of his feet
			for (int s = 0; s < 3; s++) {
				float a = alpha(i, s, time) * near * fade;
				float b = alpha(i + 1, s, time) * near * fade;
				Vec3 u = at(p, i, s, time);
				Vec3 v = at(p, i + 1, s, time);
				BeamDraw.segment(vc, pose.last(), u, v, cam, 0.03f, 0.03f, COLOURS[s], a, b);
				BeamDraw.segment(vc, pose.last(), u, v, cam, 0.12f, 0.12f, COLOURS[s], a * 0.22f, b * 0.22f);
			}
		}
		pose.popPose();
	}

	/** A faint line with a bright pulse running along it toward the target. */
	private static float alpha(int i, int strand, float time) {
		float x = Mth.frac((i - time * 0.45f + strand * 2.0f) / 8.0f);
		return 0.28f + 0.62f * x * x * x;
	}
}
