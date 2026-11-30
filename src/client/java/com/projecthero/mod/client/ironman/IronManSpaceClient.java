package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves;
import com.projecthero.mod.ironman.data.TonyStarkState;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user) Mk VIII Space moveset, the drawn FX every client sees (off the synced {@code TonyStarkState} flags):
 * <ul>
 *   <li>the Solar Supernova's charge -- the suit wrapped in a gold aura (turning rings round the body and a halo) that grows and
 *       brightens over the 1.5 s charge, then pulses white-gold while it waits to be let go;</li>
 *   <li>the Satellite Drone -- a small gold-and-white satellite with two blue solar wings orbiting above its owner (at
 *       {@link EraTwoMk8Moves#dronePos}, the spot the server shoots from);</li>
 *   <li>the Particle Cannon's charge -- a violet orb swelling at the palms.</li>
 * </ul>
 */
public final class IronManSpaceClient {
	private static final int GOLD = 0xFFC844;
	private static final int GOLD_HOT = 0xFFF0B0;
	private static final int PANEL = 0x5AA8FF;
	private static final int VIOLET = 0xB48CFF;

	private IronManSpaceClient() {
	}

	public static void initialize() {
		WorldRenderEvents.AFTER_ENTITIES.register(IronManSpaceClient::render);
	}

	private static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		long gt = mc.level.getGameTime();
		boolean any = false;
		for (Player p : mc.level.players()) {
			if (shows(p, gt)) {
				any = true;
				break;
			}
		}
		if (!any) {
			return;
		}
		MultiBufferSource buffers = ctx.consumers();
		float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		float now = gt + pt;
		Vec3 cam = ctx.camera().getPosition();
		PoseStack pose = ctx.matrixStack();
		pose.pushPose();
		pose.translate(-cam.x, -cam.y, -cam.z);
		PoseStack.Pose last = pose.last();
		boolean firstPerson = mc.options.getCameraType().isFirstPerson();
		for (int pass = 0; pass < 2; pass++) {
			boolean glow = pass == 0;
			VertexConsumer vc = buffers.getBuffer(glow ? RenderType.debugQuads() : RenderType.lightning());
			for (Player p : mc.level.players()) {
				if (p.isInvisible() || !EraTwoMk8Moves.wearing(p)) {
					continue;
				}
				TonyStarkState st = p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
				boolean self = p == mc.player && firstPerson;
				long nova = EraTwoMk8Moves.novaSynced(st);
				if (nova > 0L) {
					nova(vc, glow, last, p, pt, now - nova, now, cam, self);
				}
				if (EraTwoMk8Moves.droneUp(p, gt)) {
					drone(vc, glow, last, p, pt, now, cam);
				}
				long cannon = EraTwoMk8Moves.cannonSynced(st);
				if (cannon > 0L && !self) {
					cannon(vc, glow, last, p, pt, now - cannon, cam);
				}
			}
		}
		pose.popPose();
	}

	private static boolean shows(Player p, long gt) {
		if (!EraTwoMk8Moves.wearing(p)) {
			return false;
		}
		TonyStarkState st = p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		return EraTwoMk8Moves.novaSynced(st) > 0L || EraTwoMk8Moves.droneUp(p, gt) || EraTwoMk8Moves.cannonSynced(st) > 0L;
	}

	/** The Supernova's gold aura: three tilted rings turning round the body and a halo, growing over the charge. */
	private static void nova(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float age, float now, Vec3 cam, boolean self) {
		float k = Mth.clamp(age / EraTwoMk8Moves.SUPERNOVA_CHARGE_TICKS, 0f, 1f);
		boolean ready = age >= EraTwoMk8Moves.SUPERNOVA_CHARGE_TICKS;
		float pulse = ready ? 0.75f + 0.25f * Mth.sin(now * 1.3f) : 1f;
		Vec3 c = p.getPosition(pt).add(0, p.getBbHeight() * 0.55, 0);
		int col = ready ? GOLD_HOT : GOLD;
		float alpha = (0.35f + 0.6f * k) * pulse;
		double r = 0.7 + 0.5 * k;
		for (int ring = 0; ring < 3; ring++) {
			double tilt = ring * Math.PI / 3 + now * 0.05;
			double spin = now * (0.15 + 0.05 * ring);
			Vec3 axisA = new Vec3(Math.cos(tilt), 0, Math.sin(tilt));
			Vec3 axisB = new Vec3(0, 1, 0).scale(Math.cos(ring * 0.7)).add(axisA.cross(new Vec3(0, 1, 0)).scale(Math.sin(ring * 0.7)));
			if (axisB.lengthSqr() < 1.0e-4) {
				axisB = new Vec3(0, 1, 0);
			}
			axisB = axisB.normalize();
			int seg = 20;
			for (int i = 0; i < seg; i++) {
				double a0 = spin + i * Math.PI * 2 / seg;
				double a1 = spin + (i + 1) * Math.PI * 2 / seg;
				Vec3 p0 = c.add(axisA.scale(Math.cos(a0) * r)).add(axisB.scale(Math.sin(a0) * r));
				Vec3 p1 = c.add(axisA.scale(Math.cos(a1) * r)).add(axisB.scale(Math.sin(a1) * r));
				BeamDraw.segment(vc, pose, p0, p1, cam, glow ? 0.09f : 0.035f, glow ? 0.09f : 0.035f, glow ? col : 0xFFFFFF, alpha, alpha);
			}
		}
		if (!self && glow) {
			// the body glow: a soft gold column over the suit
			Vec3 feet = p.getPosition(pt);
			BeamDraw.segment(vc, pose, feet.add(0, 0.1, 0), feet.add(0, p.getBbHeight() - 0.1, 0), cam, (float) (0.45 + 0.25 * k),
					(float) (0.45 + 0.25 * k), col, 0.3f * k * pulse, 0.3f * k * pulse);
		}
	}

	/** The Satellite Drone: a gold body, a white antenna and two blue solar wings, slowly turning. */
	private static void drone(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float now, Vec3 cam) {
		double t = now; // the server's orbit clock (game time), plus the partial tick
		Vec3 at = EraTwoMk8Moves.dronePos(p, t).add(p.getPosition(pt).subtract(p.position()));
		double yaw = t * 0.2;
		Vec3 side = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
		Vec3 up = new Vec3(0, 1, 0);
		// body
		BeamDraw.segment(vc, pose, at.subtract(up.scale(0.1)), at.add(up.scale(0.1)), cam, glow ? 0.16f : 0.09f, glow ? 0.16f : 0.09f,
				glow ? GOLD : 0xFFF4D0, 0.95f, 0.95f);
		// wings
		for (int s = -1; s <= 1; s += 2) {
			Vec3 a = at.add(side.scale(0.12 * s));
			Vec3 b = at.add(side.scale(0.42 * s));
			BeamDraw.segment(vc, pose, a, b, cam, glow ? 0.1f : 0.06f, glow ? 0.1f : 0.06f, glow ? PANEL : 0xD8ECFF, 0.85f, 0.85f);
		}
		// antenna + a blinking light
		BeamDraw.segment(vc, pose, at.add(up.scale(0.1)), at.add(up.scale(0.26)), cam, 0.012f, 0.012f, 0xFFFFFF, 0.9f, 0.9f);
		if (((int) now / 6) % 2 == 0) {
			Vec3 tip = at.add(up.scale(0.27));
			BeamDraw.segment(vc, pose, tip.subtract(0, 0.02, 0), tip.add(0, 0.02, 0), cam, 0.04f, 0.04f, glow ? 0xFF4040 : 0xFFB0B0, 1f, 1f);
		}
	}

	/** The Particle Cannon's charge: a violet orb swelling between the palms. */
	private static void cannon(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float age, Vec3 cam) {
		float k = Mth.clamp(age / EraTwoMk8Moves.CANNON_CHARGE_TICKS, 0f, 1f);
		Vec3 look = p.getViewVector(pt);
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : flat.normalize();
		Vec3 right = flat.cross(new Vec3(0, 1, 0)).normalize();
		Vec3 c = p.getPosition(pt).add(0, p.getBbHeight() * 0.45, 0).add(flat.scale(0.45)).add(right.scale(0.3));
		float w = 0.08f + 0.22f * k;
		BeamDraw.segment(vc, pose, c.subtract(0, w * 0.5, 0), c.add(0, w * 0.5, 0), cam, glow ? w * 1.4f : w * 0.7f, glow ? w * 1.4f : w * 0.7f,
				glow ? VIOLET : 0xF0E8FF, 0.5f + 0.5f * k, 0.5f + 0.5f * k);
	}
}
