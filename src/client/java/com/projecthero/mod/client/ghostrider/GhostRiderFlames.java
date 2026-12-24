package com.projecthero.mod.client.ghostrider;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * v0.18.11: Ghost Rider's own fire. One looping tongue of flame ({@code hellfire.png}, 16 frames) drawn as many separate tongues, each on
 * its own frame and pulse, so the blaze never moves as one sheet. The tongues stand up in the body's space, not the head's: he can
 * tip his head and the fire still climbs, and it streams back when he runs ({@link #lean}).
 *
 * <p>The skull fire has one shape with one dial, {@code blaze}: 0 is his everyday fire (it starts at the crown and sweeps down the back of
 * the skull, leaving the face clear), 1 swallows the whole head. Everything between is the same tongues part way there, which is why
 * the blaze after the change can calm down without a pop.
 */
final class GhostRiderFlames {
	static final ResourceLocation FLAME = ProjectHeroMod.id("textures/entity/ghost_rider/hellfire.png");
	static final ResourceLocation FLAME_BLUE = ProjectHeroMod.id("textures/entity/ghost_rider/hellfire_blue.png");
	static final ResourceLocation GLOW = ProjectHeroMod.id("textures/entity/ghost_rider/glow.png");
	static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
	private static final int FRAMES = 16;

	private GhostRiderFlames() {
	}

	static VertexConsumer flames(MultiBufferSource buffers, boolean blue) {
		return buffers.getBuffer(RenderType.entityCutoutNoCull(blue ? FLAME_BLUE : FLAME));
	}

	/** Light added to whatever is behind it (the colour is the strength); drawn from both sides by {@link #light}. */
	static VertexConsumer lights(MultiBufferSource buffers) {
		return buffers.getBuffer(RenderType.eyes(WHITE));
	}

	static VertexConsumer glows(MultiBufferSource buffers) {
		return buffers.getBuffer(RenderType.eyes(GLOW));
	}

	static float hash(int i, int salt) {
		int h = i * 374761393 + salt * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		h ^= h >>> 16;
		return (h & 0xFFFF) / 65535f;
	}

	static float smooth(float t) {
		t = Mth.clamp(t, 0f, 1f);
		return t * t * (3f - 2f * t);
	}

	/** Where the camera is in {@code pose}'s space (for sheets that turn to face it). */
	static Vector3f camera(PoseStack.Pose pose) {
		return new Matrix4f(pose.pose()).invert().transformPosition(new Vector3f());
	}

	/** Half a sheet's width, square on to the camera, for a sheet standing along {@code up} at {@code at}. */
	static Vector3f across(Vector3f at, Vector3f up, Vector3f cam, float half) {
		Vector3f to = new Vector3f(cam).sub(at);
		Vector3f side = new Vector3f(up).cross(to);
		if (side.lengthSquared() < 1.0e-6f) {
			side.set(1f, 0f, 0f);
		}
		return side.normalize(half);
	}

	/** One tongue: its foot centred on {@code at}, {@code side} half its width, {@code up} its full height. */
	static void tongue(VertexConsumer vc, PoseStack.Pose pose, Vector3f at, Vector3f side, Vector3f up, float time, int seed) {
		int f = Math.floorMod((int) Math.floor(time * (0.75f + 0.35f * hash(seed, 3)) + hash(seed, 1) * FRAMES), FRAMES);
		boolean flip = hash(seed, 2) > 0.5f;
		float u0 = f / (float) FRAMES + 0.0005f, u1 = (f + 1) / (float) FRAMES - 0.0005f;
		if (flip) {
			float k = u0;
			u0 = u1;
			u1 = k;
		}
		vertex(vc, pose, at.x - side.x, at.y - side.y, at.z - side.z, u0, 0.999f);
		vertex(vc, pose, at.x + side.x, at.y + side.y, at.z + side.z, u1, 0.999f);
		vertex(vc, pose, at.x + side.x + up.x, at.y + side.y + up.y, at.z + side.z + up.z, u1, 0.001f);
		vertex(vc, pose, at.x - side.x + up.x, at.y - side.y + up.y, at.z - side.z + up.z, u0, 0.001f);
	}

	/** A tongue whose foot curls under in a short lick the other way, so a blaze standing in the air has no cut edge. */
	static void lick(VertexConsumer vc, PoseStack.Pose pose, Vector3f at, Vector3f side, Vector3f up, float time, int seed) {
		tongue(vc, pose, at, side, up, time, seed);
		tongue(vc, pose, at, side, new Vector3f(up).mul(-0.2f), time, seed);
	}

	private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v) {
		vc.addVertex(pose, x, y, z).setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0f, -1f, 0f);
	}

	/** A four-sided patch of light, seen from both sides; one strength (0..1, colour multiplied in) per corner. */
	static void light(VertexConsumer vc, PoseStack.Pose pose, Vector3f a, Vector3f b, Vector3f c, Vector3f d, float r, float g, float bl, float ka,
			float kb, float kc, float kd) {
		lightVertex(vc, pose, a, r, g, bl, ka, 0f, 0f);
		lightVertex(vc, pose, b, r, g, bl, kb, 1f, 0f);
		lightVertex(vc, pose, c, r, g, bl, kc, 1f, 1f);
		lightVertex(vc, pose, d, r, g, bl, kd, 0f, 1f);
		lightVertex(vc, pose, d, r, g, bl, kd, 0f, 1f);
		lightVertex(vc, pose, c, r, g, bl, kc, 1f, 1f);
		lightVertex(vc, pose, b, r, g, bl, kb, 1f, 0f);
		lightVertex(vc, pose, a, r, g, bl, ka, 0f, 0f);
	}

	private static void lightVertex(VertexConsumer vc, PoseStack.Pose pose, Vector3f p, float r, float g, float b, float k, float u, float v) {
		k = Math.max(0f, k);
		vc.addVertex(pose, p.x, p.y, p.z).setColor(Math.min(1f, r * k), Math.min(1f, g * k), Math.min(1f, b * k), 1f).setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0f, -1f, 0f);
	}

	/** A round light facing the camera ({@code vc} from {@link #glows}), or a square spark ({@code vc} from {@link #lights}). */
	static void spot(VertexConsumer vc, PoseStack.Pose pose, Vector3f at, Vector3f cam, float half, float r, float g, float b, float k) {
		Vector3f side = across(at, new Vector3f(0f, -1f, 0f), cam, half);
		Vector3f up = new Vector3f(side).cross(new Vector3f(cam).sub(at));
		if (up.lengthSquared() < 1.0e-8f) {
			return;
		}
		up.normalize(half);
		light(vc, pose, new Vector3f(at).sub(side).sub(up), new Vector3f(at).add(side).sub(up), new Vector3f(at).add(side).add(up),
				new Vector3f(at).sub(side).add(up), r, g, b, k, k, k, k);
	}

	/** Which way his fire climbs in body space (-y is up): straight up when he stands, streaming behind him when he moves. */
	static Vector3f lean(net.minecraft.world.entity.LivingEntity e, float partial) {
		double vx = e.getX() - e.xo, vy = e.getY() - e.yo, vz = e.getZ() - e.zo;
		if (vx * vx + vy * vy + vz * vz > 9.0) {
			return new Vector3f(0f, -1f, 0f); // (a teleport, not a run)
		}
		float yaw = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD;
		float fwd = (float) (-Mth.sin(yaw) * vx + Mth.cos(yaw) * vz), right = (float) (-Mth.cos(yaw) * vx - Mth.sin(yaw) * vz);
		Vector3f up = new Vector3f(Mth.clamp(right * 1.7f, -0.8f, 0.8f), -1f, Mth.clamp(fwd * 1.7f, -0.8f, 1.1f));
		return up.normalize();
	}

	/**
	 * The burning skull. {@code pose} is the body's; {@code strength} the size of the fire (1 = normal), {@code blaze} how far it has
	 * swallowed the head.
	 */
	static void skull(PoseStack stack, MultiBufferSource buffers, ModelPart head, float strength, float blaze, Vector3f up, float time, boolean blue) {
		if (strength <= 0.01f) {
			return;
		}
		PoseStack hs = new PoseStack();
		head.translateAndRotate(hs);
		Matrix4f toBody = hs.last().pose();
		PoseStack.Pose pose = stack.last();
		VertexConsumer vc = flames(buffers, blue);
		Vector3f cam = camera(pose);
		float s = Math.min(strength, 1.9f), b = smooth(blaze);
		// the ring: from the brow round the temples and down the back of the skull; in the blaze it drops below the jaw
		int ring = 11;
		for (int i = 0; i < ring; i++) {
			double a = Math.PI * 2 * i / ring + 0.2;
			float cos = (float) Math.cos(a), sin = (float) Math.sin(a); // sin -1 is the face
			float back = (sin + 1f) * 0.5f;
			float r = Mth.lerp(b, 0.255f, 0.35f);
			float y = Mth.lerp(b, Mth.lerp(back, -0.47f, -0.13f), 0.03f);
			Vector3f at = toBody.transformPosition(new Vector3f(cos * r, y, sin * r));
			float pulse = 0.84f + 0.16f * Mth.sin(time * 0.55f + i * 1.7f);
			float len = Mth.lerp(b, 0.34f + 0.16f * hash(i, 5) + 0.12f * back, 1.05f + 0.35f * hash(i, 6)) * pulse * s;
			Vector3f out = toBody.transformDirection(new Vector3f(cos, 0f, sin));
			Vector3f rise = new Vector3f(up).mul(len).add(new Vector3f(out).mul(Mth.lerp(b, 0.09f, 0.02f)));
			Vector3f side = toBody.transformDirection(new Vector3f(-sin, 0f, cos)).mul(Mth.lerp(b, 0.135f, 0.23f) * Math.min(1f, s + 0.25f));
			if (b > 0.05f) {
				lick(vc, pose, at, side, rise, time, i);
			} else {
				tongue(vc, pose, at, side, rise, time, i);
			}
		}
		// the body of the fire over the crown: sheets that turn to face whoever is looking
		for (int i = 0; i < 7; i++) {
			double a = Math.PI * 2 * i / 6 + 0.5;
			float r = i == 0 ? 0f : Mth.lerp(b, 0.12f, 0.3f);
			Vector3f at = toBody.transformPosition(new Vector3f((float) Math.cos(a) * r, Mth.lerp(b, -0.46f, i == 0 ? -0.2f : -0.04f), (float) Math.sin(a) * r + 0.03f));
			float len = Mth.lerp(b, i == 0 ? 0.74f : 0.42f + 0.2f * hash(i, 7), i == 0 ? 1.75f : 1.1f + 0.45f * hash(i, 8))
					* (0.88f + 0.12f * Mth.sin(time * 0.7f + i * 2.1f)) * s;
			Vector3f rise = new Vector3f(up).mul(len);
			rise.x += 0.05f * Mth.sin(time * 0.23f + i);
			rise.z += 0.05f * Mth.cos(time * 0.19f + i * 2f);
			tongue(vc, pose, at, across(at, rise, cam, Mth.lerp(b, i == 0 ? 0.22f : 0.15f, i == 0 ? 0.42f : 0.3f) * Math.min(1f, s + 0.2f)), rise, time, 20 + i);
		}
		// licks that break away and go out above him
		for (int i = 0; i < 4; i++) {
			float life = 11f + 4f * hash(i, 9), k = time / life + hash(i, 10);
			int n = (int) Math.floor(k);
			float t = k - n;
			float size = (1f - t) * Mth.lerp(b, 0.13f, 0.26f) * Math.min(1f, s);
			Vector3f at = toBody.transformPosition(new Vector3f((hash(n * 7 + i, 11) - 0.5f) * 0.42f, -0.5f, (hash(n * 7 + i, 12) - 0.5f) * 0.42f));
			at.add(new Vector3f(up).mul(Mth.lerp(b, 0.3f, 0.95f) * s + t * Mth.lerp(b, 0.45f, 0.9f)));
			Vector3f rise = new Vector3f(up).mul(size * 2.4f);
			tongue(vc, pose, at, across(at, rise, cam, size), rise, time, 40 + i);
		}
	}

	/** Fire round one fist (the Half Spirit); {@code pose} is the body's, {@code arm} already posed. */
	static void hand(PoseStack stack, MultiBufferSource buffers, ModelPart arm, boolean right, float strength, Vector3f up, float time, int seed, boolean blue) {
		if (strength <= 0.01f) {
			return;
		}
		PoseStack hs = new PoseStack();
		arm.translateAndRotate(hs);
		Matrix4f toBody = hs.last().pose();
		PoseStack.Pose pose = stack.last();
		VertexConsumer vc = flames(buffers, blue);
		Vector3f cam = camera(pose);
		float cx = right ? -0.0625f : 0.0625f;
		for (int i = 0; i < 6; i++) {
			double a = Math.PI * 2 * i / 6 + 0.4;
			Vector3f at = toBody.transformPosition(new Vector3f(cx + (float) Math.cos(a) * 0.145f, 0.63f - 0.08f * hash(i, seed), (float) Math.sin(a) * 0.145f));
			float len = (0.24f + 0.12f * hash(i, seed + 1)) * (0.85f + 0.15f * Mth.sin(time * 0.6f + i * 1.9f)) * strength;
			Vector3f rise = new Vector3f(up).mul(len);
			tongue(vc, pose, at, across(at, rise, cam, 0.085f * strength), rise, time, seed * 10 + i);
		}
	}
}
