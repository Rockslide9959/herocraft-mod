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
	/** Body space in pixels for a right-handed Rider: x his left, y down, z back. The jacket's surface is at x 4.25, z 2.25. */
	private static final float[][] ROUND = { { 0.5f, 8.2f, 3.0f }, { 3.0f, 4.4f, 3.2f }, { 4.4f, 1.0f, 2.9f }, { 4.9f, -0.7f, 0f }, { 4.3f, 1.4f, -3.0f }, { 1.4f, 4.6f, -3.3f },
			{ -3.0f, 7.6f, -3.2f }, { -5.0f, 8.4f, -1.2f }, { -5.0f, 8.6f, 1.4f }, { -3.0f, 8.6f, 3.2f }, { 0.5f, 8.2f, 3.4f }, { 3.4f, 7.6f, 3.2f }, { 5.0f, 7.4f, 1.2f },
			{ 5.0f, 7.5f, -1.4f }, { 3.2f, 8.0f, -3.2f }, { 0f, 10.0f, -3.4f }, { -3.2f, 11.0f, -3.2f }, { -5.0f, 11.2f, -1.2f }, { -5.0f, 11.3f, 1.4f }, { -3.6f, 11.4f, 3.2f } };
	private static final int PER = 4;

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
	static void worn(PoseStack pose, MultiBufferSource buffers, Player p, HumanoidModel<?> model, float out, float ember, boolean blue, float time, float partial, int light) {
		if (out >= 1f) {
			return;
		}
		float m = p.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f;
		List<Vec3> path = new ArrayList<>();
		for (int i = 0; i < ROUND.length - 1; i++) {
			float[] a = ROUND[Math.max(0, i - 1)], b = ROUND[i], c = ROUND[i + 1], d = ROUND[Math.min(ROUND.length - 1, i + 2)];
			for (int k = 0; k < PER; k++) {
				float t = k / (float) PER;
				path.add(at(m * Mth.catmullrom(t, a[0], b[0], c[0], d[0]), Mth.catmullrom(t, a[1], b[1], c[1], d[1]), Mth.catmullrom(t, a[2], b[2], c[2], d[2])));
			}
		}
		// the loose end hangs straight down whatever his torso does, swings back as he runs and rides over the leg behind it
		ModelPart leg = m > 0 ? model.rightLeg : model.leftLeg;
		float bend = model.body.xRot, down = Mth.cos(bend), fore = -Mth.sin(bend);
		double vx = p.getX() - p.xo, vz = p.getZ() - p.zo;
		float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
		float run = Mth.clamp((float) (-vx * Mth.sin(yaw) + vz * Mth.cos(yaw)), -0.1f, 0.6f);
		float swing = 0.1f + 0.07f * Mth.sin(time * 0.09f) + run * 1.5f + 0.12f * run * Mth.sin(time * 0.7f);
		swing = Math.max(swing, model.crouching ? 0.55f : p.isPassenger() ? 0.2f : Mth.sin(leg.xRot) + 0.05f);
		float side = 0.06f * Mth.sin(time * 0.07f + 1f);
		float[] hip = ROUND[ROUND.length - 1];
		int hang = p.isPassenger() ? 3 : 8;
		for (int i = 0; i <= hang; i++) {
			float along = i * (1f - 0.15f * Math.min(1f, Math.abs(swing))), back = i * swing;
			path.add(at(m * (hip[0] - i * side), hip[1] + along * down, hip[2] + along * fore + back));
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
		pose.pushPose();
		model.body.translateAndRotate(pose);
		pose.scale(-1f, -1f, 1f);
		Vector3f v = pose.last().pose().transformPosition(end.toVector3f());
		TAILS.put(p.getId(), new Tail(new Vec3(v.x, v.y, v.z), p.level().getGameTime()));
		ChainMesh.draw(pose, buffers, Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS), on, time, 0.45f * ember, blue, null, 0.72f * ember,
				ember > 0.3f ? net.minecraft.client.renderer.LightTexture.FULL_BRIGHT : light);
		pose.popPose();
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
					return b.getY() + s.max(Direction.Axis.Y) + 0.06;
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
