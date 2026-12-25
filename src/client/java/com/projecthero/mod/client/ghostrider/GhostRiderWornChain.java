package com.projecthero.mod.client.ghostrider;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.joml.Vector3f;

/**
 * v0.18.11: Ghost Rider's chain while no move swings it. <b>Worn</b>: over the shoulder of his off hand, across his chest and twice round him,
 * the loose end swinging at his chain hand's hip; it unwinds from that end ({@link #worn}, in the player's own space, so every pose carries
 * it). <b>In his hand</b>: a {@link Rope} with weight, that swings as he moves and drags on the ground.
 */
final class GhostRiderWornChain {
	/**
	 * Body space in pixels for a right-handed Rider: x his left, y down, z back. Only which way it runs: {@link #lay} puts each point on the
	 * surface of what he wears.
	 */
	private static final float[][] ROUND = { { 0.5f, 8.2f, 2.7f }, { 2.3f, 4.8f, 2.7f }, { 3.4f, 1.6f, 2.7f }, { 4.3f, -0.8f, 2.6f }, { 4.6f, -0.8f, 0f }, { 4.3f, -0.8f, -2.6f },
			{ 3.4f, 1.6f, -2.7f }, { 0.9f, 5.0f, -2.7f }, { -2.6f, 7.4f, -2.7f }, { -4.6f, 8.2f, -1.4f }, { -4.6f, 8.4f, 1.4f }, { -2.6f, 8.5f, 2.7f }, { 0.5f, 8.2f, 2.7f }, { 2.8f, 7.7f, 2.7f },
			{ 4.6f, 7.4f, 1.4f }, { 4.6f, 7.5f, -1.4f }, { 2.6f, 8.4f, -2.7f }, { 0f, 9.6f, -2.7f }, { -2.6f, 10.1f, -2.7f }, { -4.6f, 10.2f, -1.4f }, { -4.6f, 10.4f, 0.6f },
			{ -4.4f, 11.1f, 2.3f } };
	/** How far the middle of the chain is off the cloth, in pixels (half a link stood on edge), and how wide it takes his corners: links have to turn there. */
	private static final float OFF = 0.48f, TURN = 1.15f;
	private static final int PER = 6;

	/** Where the worn part ends this frame, relative to the camera. */
	private record Tail(Vec3 at, long tick) {
	}

	private static final Map<Integer, Tail> TAILS = new HashMap<>();

	private GhostRiderWornChain() {
	}

	static void reset() {
		TAILS.clear();
	}

	/** {@code out} of it is in his hand: the rest is drawn round his body. {@code ember} 0 cold iron .. 1 smouldering. */
	static void worn(PoseStack pose, MultiBufferSource buffers, Player p, HumanoidModel<?> model, float out, float ember, boolean blue, float time, float partial, int light, float cloth) {
		if (out >= 1f) {
			return;
		}
		float m = p.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f;
		List<Vec3> path = new ArrayList<>(), outward = new ArrayList<>();
		// the arm under it on the shoulder: its corner comes up as it swings
		float swung = (m > 0 ? model.leftArm : model.rightArm).xRot - model.body.xRot;
		float lift = (2f + cloth) * (1f / Math.max(Math.abs(Mth.cos(swung)), Math.abs(Mth.sin(swung))) - 1f);
		for (int i = 0; i < ROUND.length - 1; i++) {
			float[] a = ROUND[Math.max(0, i - 1)], b = ROUND[i], c = ROUND[i + 1], d = ROUND[Math.min(ROUND.length - 1, i + 2)];
			for (int k = 0; k < PER; k++) {
				float t = k / (float) PER;
				lay(path, outward, m, Mth.catmullrom(t, a[0], b[0], c[0], d[0]), Mth.catmullrom(t, a[1], b[1], c[1], d[1]), Mth.catmullrom(t, a[2], b[2], c[2], d[2]), cloth, lift);
			}
		}
		// the loose end hangs straight down whatever his torso does, swings back as he runs and rides over the leg behind it
		ModelPart leg = m > 0 ? model.rightLeg : model.leftLeg;
		float bend = model.body.xRot, cos = Mth.cos(bend), sin = Mth.sin(bend);
		double vx = p.getX() - p.xo, vz = p.getZ() - p.zo;
		float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
		float run = Mth.clamp((float) (-vx * Mth.sin(yaw) + vz * Mth.cos(yaw)), -0.1f, 0.6f);
		float swing = 0.1f + 0.07f * Mth.sin(time * 0.09f) + run * 1.5f + 0.12f * run * Mth.sin(time * 0.7f);
		if (p.isVisuallySwimming()) {
			swing = 0.03f; // (crawling: along his legs)
		}
		float side = 0.06f * Mth.sin(time * 0.07f + 1f);
		float[] hip = ROUND[ROUND.length - 1];
		float hipZ = 2f + cloth + OFF;
		lay(path, outward, m, hip[0], hip[1], hip[2], cloth, lift);
		Vec3 last = path.remove(path.size() - 1), turned = outward.remove(outward.size() - 1);
		float hipX = (float) last.x * -16f, hipY = (float) last.y * -16f, hipBack = (float) last.z * 16f;
		// (in the model's own space, where the legs are; then back into the body's)
		float y0 = model.body.y + hipY * cos - hipBack * sin, z0 = model.body.z + hipY * sin + hipBack * cos;
		float legSin = Mth.sin(leg.xRot), legCos = Mth.cos(leg.xRot);
		int hang = p.isPassenger() ? 3 : 8;
		float angle = Math.max((float) Math.atan(swing), p.isPassenger() ? 0.2f : leg.xRot);
		for (int i = 0; i <= hang; i++) {
			float y = y0 + i * Mth.cos(angle), z = z0 + i * Mth.sin(angle);
			if (!p.isPassenger()) {
				float clear = hipZ - ((z - leg.z) * legCos - (y - leg.y) * legSin); // off the back of the leg
				if (clear > 0f) {
					float k = Math.min(1f, i / 2f) * clear;
					y -= k * legSin;
					z += k * legCos;
				}
			}
			float dy = y - model.body.y, dz = z - model.body.z;
			float in = GhostRiderMotion.smooth(i / 4f); // (it comes round the corner of his hip on its way down)
			path.add(at(hipX + m * (0.9f * in - i * side), dy * cos + dz * sin, dz * cos - dy * sin));
			outward.add(turned.lerp(new Vec3(0, 0, 1), in));
		}
		double[] far = new double[path.size()];
		for (int i = 1; i < far.length; i++) {
			far[i] = far[i - 1] + path.get(i).distanceTo(path.get(i - 1));
		}
		double left = far[far.length - 1] * (1.0 - out);
		int n = 1;
		while (n < far.length - 1 && far[n] < left) {
			n++;
		}
		Vec3 end = path.get(n - 1).lerp(path.get(n), Mth.clamp((left - far[n - 1]) / Math.max(1.0e-6, far[n] - far[n - 1]), 0.0, 1.0));
		List<Vec3> on = new ArrayList<>(path.subList(0, n));
		on.add(end);
		List<Vec3> off = outward.subList(0, n + 1);
		pose.pushPose();
		model.body.translateAndRotate(pose);
		pose.scale(-1f, -1f, 1f);
		Vector3f v = pose.last().pose().transformPosition(end.toVector3f());
		TAILS.put(p.getId(), new Tail(new Vec3(v.x, v.y, v.z), p.level().getGameTime()));
		ChainMesh.draw(pose, buffers, Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS), on, time, 0.45f * ember, blue, null, 0.72f * ember,
				ember > 0.3f ? net.minecraft.client.renderer.LightTexture.FULL_BRIGHT : light, off);
		pose.popPose();
	}

	/** One point of the way round him, set down on the surface of his torso and {@link #OFF} off it. */
	private static void lay(List<Vec3> path, List<Vec3> outward, float m, float x, float y, float z, float cloth, float lift) {
		float w = 4f + cloth, d = 2f + cloth, top = -cloth;
		if (y > top) {
			float k = Math.max(Math.abs(x) / (w + OFF), Math.abs(z) / (d + OFF));
			if (k < 1f) { // (a corner cut short)
				x /= k;
				z /= k;
			}
		}
		float high = Mth.clamp((1.5f - y) / 2f, 0f, 1f);
		float turn = Mth.lerp(high, TURN, 1.6f), in = turn - OFF; // (wider over the shoulder: a link standing off that edge would reach his jaw)
		float qx = Mth.clamp(x, in - w, w - in), qy = Math.max(y, top + in), qz = Mth.clamp(z, in - d, d - in);
		Vec3 n = new Vec3(x - qx, y - qy, z - qz);
		n = n.lengthSqr() < 1.0e-8 ? new Vec3(0, -1, 0) : n.normalize();
		float up = lift * high;
		path.add(at(m * (qx + (float) n.x * turn), qy + (float) n.y * turn - up, qz + (float) n.z * turn));
		outward.add(new Vec3(-m * n.x, -n.y, n.z));
	}

	/** Model pixels to blocks, turned upright (the pose is flipped back to match). */
	private static Vec3 at(float x, float y, float z) {
		return new Vec3(-x / 16.0, -y / 16.0, z / 16.0);
	}

	/** Where the chain leaves his body this frame, in the world. */
	static Vec3 tail(Player p, float partial, boolean firstPerson, Vec3 camera) {
		Tail t = TAILS.get(p.getId());
		if (!firstPerson && t != null && p.level().getGameTime() - t.tick() <= 1) {
			return camera.add(t.at());
		}
		Vec3 right = Vec3.directionFromRotation(0f, Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot) + (p.getMainArm() == HumanoidArm.RIGHT ? 90f : -90f));
		return p.getPosition(partial).add(right.scale(0.3)).add(0, p.getBbHeight() * 0.45, 0);
	}

	/** The free length in his fist: a dozen weights on a line, stepped once a game tick. */
	static final class Rope {
		private static final int N = 15;
		private static final double REST = 0.205;
		private final Vec3[] now = new Vec3[N], was = new Vec3[N];
		private long tick = Long.MIN_VALUE;

		/** {@code out}: how much of the chain he has. */
		void step(Player p, Vec3 hand, float out) {
			Level level = p.level();
			long t = level.getGameTime();
			if (tick == Long.MIN_VALUE || t < tick || t - tick > 10 || now[0].distanceToSqr(hand) > 36) {
				for (int i = 0; i < N; i++) {
					now[i] = was[i] = hand.add(0, -0.02 * i, 0);
				}
				tick = t;
			}
			double rest = REST * Math.max(0.08, out);
			for (; tick < t; tick++) {
				for (int i = 1; i < N; i++) {
					Vec3 next = now[i].add(now[i].subtract(was[i]).scale(0.88)).add(0, -0.05, 0);
					was[i] = now[i];
					now[i] = next;
				}
				was[0] = now[0];
				now[0] = hand;
				Vec3 mid = p.position();
				for (int pass = 0; pass < 10; pass++) {
					for (int i = 1; i < N; i++) {
						Vec3 d = now[i].subtract(now[i - 1]);
						double len = d.length();
						if (len > rest) { // (it can bunch up, never stretch)
							Vec3 fix = d.scale((len - rest) / len);
							if (i == 1) {
								now[i] = now[i].subtract(fix);
							} else {
								now[i] = now[i].subtract(fix.scale(0.5));
								now[i - 1] = now[i - 1].add(fix.scale(0.5));
							}
						}
					}
				}
				for (int i = 1; i < N; i++) {
					Vec3 q = now[i];
					double dx = q.x - mid.x, dz = q.z - mid.z, r = Math.sqrt(dx * dx + dz * dz), keep = p.getBbWidth() * 0.62;
					if (r < keep && r > 1.0e-3 && q.y > mid.y && q.y < mid.y + 1.4 && !p.isPassenger()) {
						q = new Vec3(mid.x + dx / r * keep, q.y, mid.z + dz / r * keep); // round his legs, not through them
					}
					double floor = floor(level, q);
					if (q.y < floor) {
						q = new Vec3(Mth.lerp(0.35, q.x, was[i].x), floor, Mth.lerp(0.35, q.z, was[i].z)); // it drags
					}
					now[i] = q;
				}
			}
		}

		private static double floor(Level level, Vec3 q) {
			for (int up = 1; up >= 0; up--) {
				BlockPos b = BlockPos.containing(q.x, q.y + 0.3 - (1 - up), q.z);
				VoxelShape s = level.getBlockState(b).getCollisionShape(level, b);
				if (!s.isEmpty()) {
					return b.getY() + s.max(Direction.Axis.Y) + 0.04;
				}
			}
			return Double.NEGATIVE_INFINITY;
		}

		/** The line this frame, from exactly where his fist is. */
		List<Vec3> line(Vec3 hand, float partial) {
			Vec3 off = hand.subtract(was[0].lerp(now[0], partial));
			List<Vec3> pts = new ArrayList<>(N);
			for (int i = 0; i < N; i++) {
				double k = 1.0 - i / (N - 1.0);
				pts.add(was[i].lerp(now[i], partial).add(off.scale(k * k)));
			}
			return pts;
		}
	}
}
