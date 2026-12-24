package com.projecthero.mod.client.ghostrider;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.ghostrider.GhostRiderConfig;
import com.projecthero.mod.ghostrider.data.GhostRiderState;
import com.projecthero.mod.ghostrider.network.GhostRiderFxPayload;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * v0.18.11: Ghost Rider's fire effects that are not on his body: the stream of the Hellfire Breath, the glowing split a chain slam
 * leaves in the ground and the ring that runs out of a Chain Cyclone.
 */
final class GhostRiderFxClient {
	private static final int CRACK_TICKS = 60;
	private static final int PUFFS = 20;

	private record Crack(Vec3 at, List<Vec3[]> lines, long start) {
	}

	private record Ring(Vec3 at, float size, long start) {
	}

	private static final List<Crack> CRACKS = new ArrayList<>();
	private static final List<Ring> RINGS = new ArrayList<>();

	private GhostRiderFxClient() {
	}

	static void reset() {
		CRACKS.clear();
		RINGS.clear();
	}

	static void receive(GhostRiderFxPayload fx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		Vec3 at = new Vec3(fx.x(), fx.y(), fx.z());
		long now = mc.level.getGameTime();
		if (fx.kind() == GhostRiderFxPayload.RING) {
			RINGS.add(new Ring(at, fx.size(), now));
			return;
		}
		// jagged splits running out from the middle, each forking once
		RandomSource r = RandomSource.create();
		List<Vec3[]> lines = new ArrayList<>();
		int n = 7;
		for (int i = 0; i < n; i++) {
			double a = Math.toRadians(fx.yaw()) + Math.PI * 2 * i / n + (r.nextDouble() - 0.5) * 0.5;
			split(lines, r, Vec3.ZERO, a, fx.size() * (0.65 + 0.4 * r.nextDouble()), 5, true);
		}
		CRACKS.add(new Crack(at, lines, now));
		if (CRACKS.size() > 24) {
			CRACKS.remove(0);
		}
	}

	private static void split(List<Vec3[]> lines, RandomSource r, Vec3 from, double angle, double length, int steps, boolean fork) {
		Vec3[] pts = new Vec3[steps + 1];
		pts[0] = from;
		for (int i = 1; i <= steps; i++) {
			angle += (r.nextDouble() - 0.5) * 0.9;
			pts[i] = pts[i - 1].add(Math.cos(angle) * length / steps, 0, Math.sin(angle) * length / steps);
			if (fork && i == 3) {
				split(lines, r, pts[i], angle + (r.nextBoolean() ? 0.8 : -0.8), length * 0.4, 3, false);
			}
		}
		lines.add(pts);
	}

	static void tick(Minecraft mc) {
		if (mc.level == null || mc.isPaused()) {
			return;
		}
		long now = mc.level.getGameTime();
		CRACKS.removeIf(c -> now - c.start() > CRACK_TICKS || now < c.start());
		for (Iterator<Ring> it = RINGS.iterator(); it.hasNext();) {
			Ring ring = it.next();
			long age = now - ring.start();
			if (age > 7 || age < 0) {
				it.remove();
				continue;
			}
			double r = 0.8 + (ring.size() - 0.8) * age / 7.0;
			int n = (int) (12 + r * 7);
			for (int i = 0; i < n; i++) {
				double a = Math.PI * 2 * i / n;
				mc.level.addParticle(ParticleTypes.FLAME, ring.at().x + Math.cos(a) * r, ring.at().y + 0.15 + mc.level.random.nextDouble() * 0.5,
						ring.at().z + Math.sin(a) * r, Math.cos(a) * 0.12, 0.05, Math.sin(a) * 0.12);
			}
		}
		for (Player p : mc.level.players()) {
			GhostRiderState s = GhostRiderMotion.state(p);
			if (s != null && s.blasting && !BeamClashClient.hides(p)) {
				Vec3 look = p.getLookAngle(), from = mouth(p, 1f);
				for (int i = 0; i < 4; i++) {
					Vec3 v = look.add((mc.level.random.nextDouble() - 0.5) * 0.35, (mc.level.random.nextDouble() - 0.5) * 0.35,
							(mc.level.random.nextDouble() - 0.5) * 0.35).scale(0.55);
					Vec3 at = from.add(look.scale(1.0 + mc.level.random.nextDouble() * 2.0));
					if (p == mc.player && mc.options.getCameraType().isFirstPerson()) {
						at = at.add(look.scale(1.5)).add(0, -0.4, 0);
					}
					mc.level.addParticle(i == 0 ? ParticleTypes.SMOKE : ParticleTypes.FLAME, at.x, at.y, at.z, v.x, v.y, v.z);
				}
			}
		}
	}

	private static Vec3 mouth(Player p, float partial) {
		return p.getEyePosition(partial).add(p.getViewVector(partial).scale(0.3)).add(0, -0.14, 0);
	}

	static void render(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || context.consumers() == null || context.matrixStack() == null) {
			return;
		}
		Camera cam = context.camera();
		float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
		PoseStack pose = context.matrixStack();
		long now = mc.level.getGameTime();
		for (Crack c : CRACKS) {
			float age = now - c.start() + partial;
			float grow = GhostRiderMotion.smooth(age / 4f), fade = 1f - GhostRiderMotion.smooth((age - 30f) / 30f);
			pose.pushPose();
			pose.translate(c.at().x - cam.getPosition().x, c.at().y - cam.getPosition().y + 0.03, c.at().z - cam.getPosition().z);
			VertexConsumer vc = context.consumers().getBuffer(RenderType.lightning());
			for (Vec3[] line : c.lines()) {
				split(vc, pose.last().pose(), line, 0.17f, grow, 255, 60, 10, (int) (150 * fade));
				split(vc, pose.last().pose(), line, 0.07f, grow, 255, 190, 80, (int) (255 * fade));
			}
			pose.popPose();
		}
		for (Player p : mc.level.players()) {
			GhostRiderState s = GhostRiderMotion.state(p);
			if (s != null && s.blasting && !BeamClashClient.hides(p)) {
				breath(context, pose, cam, p, partial, p == mc.player && mc.options.getCameraType().isFirstPerson());
			}
		}
	}

	private static void split(VertexConsumer vc, Matrix4f m, Vec3[] pts, float width, float grow, int r, int g, int b, int alpha) {
		int n = pts.length - 1;
		for (int i = 0; i < n; i++) {
			Vec3 a = pts[i].scale(grow), c = pts[i + 1].scale(grow);
			Vec3 d = c.subtract(a);
			if (d.lengthSqr() < 1.0e-6) {
				continue;
			}
			Vec3 s = new Vec3(-d.z, 0, d.x).normalize();
			Vec3 s0 = s.scale(width * (1f - i / (float) n)), s1 = s.scale(width * (1f - (i + 1) / (float) n));
			Vec3[] q = { a.subtract(s0), a.add(s0), c.add(s1), c.subtract(s1) };
			for (int k = 0; k < 4; k++) {
				vc.addVertex(m, (float) q[k].x, 0f, (float) q[k].z).setColor(r, g, b, alpha);
			}
			for (int k = 3; k >= 0; k--) { // (lightning is culled: both windings)
				vc.addVertex(m, (float) q[k].x, 0f, (float) q[k].z).setColor(r, g, b, alpha);
			}
		}
	}

	/** The stream: tufts of fire flowing out of the mouth, growing and spreading until they burn out at its end (or at a wall). */
	private static void breath(WorldRenderContext context, PoseStack pose, Camera cam, Player p, float partial, boolean firstPerson) {
		Vec3 from = mouth(p, partial), look = p.getViewVector(partial);
		double range = GhostRiderConfig.BREATH_RANGE;
		Vec3 drop = firstPerson ? new Vec3(0, -0.42, 0) : Vec3.ZERO;
		Vec3 end = p.level().clip(new ClipContext(from, from.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
		range = Math.max(0.6, end.distanceTo(from));
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : right.normalize();
		Vec3 up = right.cross(look);
		float t = (p.level().getGameTime() % 100000L) + partial;
		TextureAtlasSprite[] fire = { ModelBakery.FIRE_0.sprite(), ModelBakery.FIRE_1.sprite() };
		VertexConsumer vc = context.consumers().getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
		Vector3f cl = cam.getLeftVector();
		Vec3 left = new Vec3(cl.x, cl.y, cl.z);
		double start = firstPerson ? 1.0 : 0.15; // (not in his own eyes)
		for (int i = 0; i < PUFFS; i++) {
			double k = (i / (double) PUFFS + t * 0.075) % 1.0;
			double d = start + k * GhostRiderConfig.BREATH_RANGE;
			if (d > range + 0.3) {
				continue;
			}
			double spread = 0.05 + Math.tan(Math.toRadians(GhostRiderConfig.BREATH_HALF_DEGREES)) * d * 0.55;
			double a = i * 2.4 + t * 0.12;
			Vec3 c = from.add(look.scale(d)).add(right.scale(Math.cos(a) * spread)).add(up.scale(Math.sin(a) * spread)).add(drop.scale(1.0 - k * 0.6))
					.subtract(cam.getPosition());
			double size = (firstPerson ? 0.05 + 0.075 * d : 0.14 + 0.1 * d) * (k > 0.8 ? (1.0 - k) * 5.0 : 1.0);
			// the tongue streams back along the flight
			Vec3 tip = look.scale(-size * 1.5).add(0, size * 0.5, 0);
			Vec3 w = left.scale(size * ((i & 1) == 0 ? 1 : -1));
			quad(vc, pose.last(), fire[i & 1], c.subtract(w), c.add(w), c.add(w).add(tip), c.subtract(w).add(tip));
			Vec3 h = new Vec3(0, size * 1.4, 0);
			quad(vc, pose.last(), fire[(i + 1) & 1], c.subtract(w).subtract(h.scale(0.5)), c.add(w).subtract(h.scale(0.5)), c.add(w).add(h), c.subtract(w).add(h));
		}
		// a hot core down the middle, thin at the mouth
		VertexConsumer glow = context.consumers().getBuffer(RenderType.lightning());
		Vec3 a = from.add(look.scale(start)).add(drop).subtract(cam.getPosition()), b = from.add(look.scale(range)).subtract(cam.getPosition());
		core(glow, pose.last().pose(), a, b, right, up, 0.05, 0.10 + range * 0.06, firstPerson ? 70 : 130);
	}

	private static void core(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 right, Vec3 up, double r0, double r1, int alpha) {
		int n = 8;
		for (int i = 0; i < n; i++) {
			double t0 = Math.PI * 2 * i / n, t1 = Math.PI * 2 * (i + 1) / n;
			Vec3 d0 = right.scale(Math.cos(t0)).add(up.scale(Math.sin(t0))), d1 = right.scale(Math.cos(t1)).add(up.scale(Math.sin(t1)));
			Vec3[] q = { a.add(d0.scale(r0)), a.add(d1.scale(r0)), b.add(d1.scale(r1)), b.add(d0.scale(r1)) };
			int[] al = { alpha, alpha, 0, 0 };
			for (int k = 0; k < 4; k++) {
				vc.addVertex(m, (float) q[k].x, (float) q[k].y, (float) q[k].z).setColor(255, 170, 60, al[k]);
			}
			for (int k = 3; k >= 0; k--) {
				vc.addVertex(m, (float) q[k].x, (float) q[k].y, (float) q[k].z).setColor(255, 170, 60, al[k]);
			}
		}
	}

	private static void quad(VertexConsumer vc, PoseStack.Pose last, TextureAtlasSprite sp, Vec3 b0, Vec3 b1, Vec3 t1, Vec3 t0) {
		vertex(vc, last, b0, sp.getU0(), sp.getV1());
		vertex(vc, last, b1, sp.getU1(), sp.getV1());
		vertex(vc, last, t1, sp.getU1(), sp.getV0());
		vertex(vc, last, t0, sp.getU0(), sp.getV0());
	}

	private static void vertex(VertexConsumer vc, PoseStack.Pose last, Vec3 p, float u, float v) {
		vc.addVertex(last.pose(), (float) p.x, (float) p.y, (float) p.z).setColor(255, 255, 255, 255).setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(last, 0f, 1f, 0f);
	}
}
