package com.projecthero.mod.client.ghostrider;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.ghostrider.GhostRider;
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

	private record Crack(Vec3 at, List<Vec3[]> lines, long start, boolean blue) {
	}

	private record Ring(Vec3 at, float size, long start, boolean blue) {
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
		boolean blue = (fx.kind() & GhostRiderFxPayload.BLUE) != 0;
		if ((fx.kind() & ~GhostRiderFxPayload.BLUE) == GhostRiderFxPayload.RING) {
			RINGS.add(new Ring(at, fx.size(), now, blue));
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
		CRACKS.add(new Crack(at, lines, now, blue));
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
				mc.level.addParticle(ring.blue() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME, ring.at().x + Math.cos(a) * r, ring.at().y + 0.15 + mc.level.random.nextDouble() * 0.5,
						ring.at().z + Math.sin(a) * r, Math.cos(a) * 0.12, 0.05, Math.sin(a) * 0.12);
			}
		}
		for (Player p : mc.level.players()) {
			GhostRiderState s = GhostRiderMotion.state(p);
			net.minecraft.world.entity.LivingEntity stared = s == null ? null : GhostRiderVictims.stared(p);
			if (stared != null && now - s.stareAt > 8) {
				Vec3 from = stared.getEyePosition(), to = p.getEyePosition().subtract(from).scale(0.06);
				mc.level.addParticle(now % 3 == 0 ? ParticleTypes.SOUL : GhostRider.blue(p) ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SMALL_FLAME,
						from.x + (mc.level.random.nextDouble() - 0.5) * 0.3, from.y, from.z + (mc.level.random.nextDouble() - 0.5) * 0.3, to.x, to.y + 0.02, to.z);
			}
			if (s != null && s.blasting && !BeamClashClient.hides(p)) {
				Vec3 look = p.getLookAngle(), from = mouth(p, 1f);
				for (int i = 0; i < 4; i++) {
					Vec3 v = look.add((mc.level.random.nextDouble() - 0.5) * 0.35, (mc.level.random.nextDouble() - 0.5) * 0.35,
							(mc.level.random.nextDouble() - 0.5) * 0.35).scale(0.55);
					Vec3 at = from.add(look.scale(1.0 + mc.level.random.nextDouble() * 2.0));
					if (p == mc.player && mc.options.getCameraType().isFirstPerson()) {
						at = at.add(look.scale(1.5)).add(0, -0.4, 0);
					}
					mc.level.addParticle(i == 0 ? ParticleTypes.SMOKE : GhostRider.blue(p) ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME, at.x, at.y, at.z, v.x, v.y, v.z);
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
				split(vc, pose.last().pose(), line, 0.17f, grow, c.blue() ? 20 : 255, c.blue() ? 110 : 60, c.blue() ? 255 : 10, (int) (150 * fade));
				split(vc, pose.last().pose(), line, 0.07f, grow, c.blue() ? 140 : 255, c.blue() ? 235 : 190, c.blue() ? 255 : 80, (int) (255 * fade));
			}
			pose.popPose();
		}
		for (Player p : mc.level.players()) {
			GhostRiderState s = GhostRiderMotion.state(p);
			if (s != null && s.stareTarget != -1) {
				eyes(context, pose, cam, p, s, partial);
			}
			if (s != null && s.blasting && !BeamClashClient.hides(p)) {
				breath(context, pose, cam, p, partial, p == mc.player && mc.options.getCameraType().isFirstPerson());
			}
		}
	}

	/**
	 * The sins burning in a stared-down creature's eyes: two white-hot points on its face with fire standing out of them, and wisps of
	 * its soul drawn off into the skull. Placed by its eye height and width, so it sits right on anything built like a person.
	 */
	private static void eyes(WorldRenderContext context, PoseStack pose, Camera cam, Player p, GhostRiderState s, float partial) {
		net.minecraft.world.entity.LivingEntity t = GhostRiderVictims.stared(p);
		if (t == null) {
			return;
		}
		float age = p.level().getGameTime() - s.stareAt + partial;
		float k = GhostRiderMotion.smooth((age - 7f) / 16f);
		if (k <= 0f) {
			return;
		}
		boolean blue = GhostRider.blue(p);
		Vec3 at = t.getPosition(partial);
		Vec3 grip = GhostRiderVictims.gripOffset(t, partial);
		if (grip != null) {
			at = at.add(grip);
		}
		Vec3 to = p.getPosition(partial).subtract(at);
		Vec3 f = s.stareLift ? Vec3.directionFromRotation(0f, p.getViewYRot(partial)).scale(-1) : new Vec3(to.x, 0, to.z).normalize();
		if (!s.stareLift) {
			f = Vec3.directionFromRotation(0f, t.getViewYRot(partial)); // (it need not be facing him)
		}
		Vec3 r = new Vec3(-f.z, 0, f.x);
		double w = t.getBbWidth() / 0.6;
		// the lifted head is tipped back a little about its neck
		double tip = s.stareLift ? 0.18 : 0.0, up = 0.22;
		Vec3 face = at.add(0, t.getEyeHeight() - 0.03, 0).add(f.scale((0.262 - Math.sin(tip) * up) * w)).add(0, 0.04 * (tip > 0 ? 1 : 0), 0).subtract(cam.getPosition());
		VertexConsumer fire = context.consumers().getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
		float time = (p.level().getGameTime() % 100000L) + partial;
		for (int i = -1; i <= 1; i += 2) {
			Vec3 c = face.add(r.scale(i * 0.125 * w));
			double h = (0.10 + 0.13 * k + 0.025 * Math.sin(time * 1.3 + i)) * w, b = 0.075 * w * (0.6 + 0.4 * k);
			TextureAtlasSprite sp = GhostRiderRender.fire(i < 0 ? 0 : 1, blue);
			Vec3 out = f.scale(0.05 * w), side = r.scale(b), lo = new Vec3(0, -0.05 * w, 0), hi = new Vec3(0, h, 0).add(f.scale(0.07 * w));
			quad(fire, pose.last(), sp, c.subtract(side).add(lo), c.add(side).add(lo), c.add(side).add(hi), c.subtract(side).add(hi));
			quad(fire, pose.last(), sp, c.subtract(out).add(lo), c.add(out.scale(1.8)).add(lo), c.add(out.scale(1.8)).add(hi), c.subtract(out).add(hi));
		}
		VertexConsumer glow = context.consumers().getBuffer(RenderType.lightning());
		for (int i = -1; i <= 1; i += 2) {
			Vec3 c = face.add(r.scale(i * 0.125 * w)).add(f.scale(0.004)), x = r.scale(0.0625 * w), y = new Vec3(0, 0.034 * w, 0);
			Vec3[] q = { c.subtract(x).subtract(y), c.add(x).subtract(y), c.add(x).add(y), c.subtract(x).add(y) };
			for (int o = 0; o < 8; o++) {
				Vec3 v = q[o < 4 ? o : 7 - o];
				glow.addVertex(pose.last().pose(), (float) v.x, (float) v.y, (float) v.z).setColor(blue ? 190 : 255, blue ? 240 : 225, blue ? 255 : 150, (int) (255 * k));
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
		boolean blue = GhostRider.blue(p);
		TextureAtlasSprite[] fire = { GhostRiderRender.fire(0, blue), GhostRiderRender.fire(1, blue) };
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
		core(glow, pose.last().pose(), a, b, right, up, 0.05, 0.10 + range * 0.06, firstPerson ? 70 : 130, blue);
	}

	private static void core(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 right, Vec3 up, double r0, double r1, int alpha, boolean blue) {
		int n = 8;
		for (int i = 0; i < n; i++) {
			double t0 = Math.PI * 2 * i / n, t1 = Math.PI * 2 * (i + 1) / n;
			Vec3 d0 = right.scale(Math.cos(t0)).add(up.scale(Math.sin(t0))), d1 = right.scale(Math.cos(t1)).add(up.scale(Math.sin(t1)));
			Vec3[] q = { a.add(d0.scale(r0)), a.add(d1.scale(r0)), b.add(d1.scale(r1)), b.add(d0.scale(r1)) };
			int[] al = { alpha, alpha, 0, 0 };
			for (int k = 0; k < 4; k++) {
				vc.addVertex(m, (float) q[k].x, (float) q[k].y, (float) q[k].z).setColor(blue ? 90 : 255, blue ? 200 : 170, blue ? 255 : 60, al[k]);
			}
			for (int k = 3; k >= 0; k--) {
				vc.addVertex(m, (float) q[k].x, (float) q[k].y, (float) q[k].z).setColor(blue ? 90 : 255, blue ? 200 : 170, blue ? 255 : 60, al[k]);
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
