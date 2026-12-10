package com.projecthero.mod.client.stand;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.stand.StandClips;
import com.projecthero.mod.stand.StandConfig;
import com.projecthero.mod.stand.StarPlatinum;
import com.projecthero.mod.stand.Tusk;
import com.projecthero.mod.stand.TuskClips;
import com.projecthero.mod.stand.data.StandState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import static com.projecthero.mod.stand.StandClips.AIM_L;
import static com.projecthero.mod.stand.StandClips.AIM_R;
import static com.projecthero.mod.stand.StandClips.BODY;
import static com.projecthero.mod.stand.StandClips.FWD;
import static com.projecthero.mod.stand.StandClips.HEAD;
import static com.projecthero.mod.stand.StandClips.LA;
import static com.projecthero.mod.stand.StandClips.LEAN;
import static com.projecthero.mod.stand.StandClips.LL;
import static com.projecthero.mod.stand.StandClips.N;
import static com.projecthero.mod.stand.StandClips.RA;
import static com.projecthero.mod.stand.StandClips.RL;
import static com.projecthero.mod.stand.StandClips.ROLL;
import static com.projecthero.mod.stand.StandClips.SIDE;
import static com.projecthero.mod.stand.StandClips.TWIST;
import static com.projecthero.mod.stand.StandClips.UP;

/**
 * v0.18.2 (user: "act 4 ... needs to be animated better like the world and star platinum"): Tusk Act 4 on screen. Star Platinum's system
 * (keyframed clips in {@link TuskClips}, a pose that chases the wanted one every frame, the same steps out in front and back) on his own
 * blocky mesh, whose elbows, knees and waist bend without a gap. The dress hangs, swings behind his moves and flares when he turns.
 * The same sums as {@code scratchpad/stands_v0182/tusk_models/pose_act4.js}: keep the two alike.
 */
public final class Act4Render {
	/** Blocks a model px: he is as tall as a player (1.8). */
	static final float PX = 1.8f / 27.38f;
	private static final int STRINGS = 16;
	private static final float[] HANG = { 0.4f, 0.35f, 0.25f }, PUSH = { 0.16f, 0.62f, -0.12f }, SWAY = { 0.3f, 0.4f, 0.35f };
	private static final int BARRAGE_ARMS = 28;
	private static final float BARRAGE_LIFE = 4.5f;
	/** How far back his fists' trails reach (ticks). */
	private static final float TRAIL = 3.5f;

	/** One of him: where he is from his user, his pose, his dress, and where his fists have been. */
	private static final class Him {
		Vec3 rel, drag = Vec3.ZERO, last;
		float yaw = Float.NaN, lastYaw, run, rise, side, swayF, swayS, flare, vf, vs, vflare;
		float[] pose;
		long nanos;
		/** The fists, newest last: x, y, z right, x, y, z left, when. */
		final List<double[]> fists = new ArrayList<>();
		float seen = -100f;
	}

	/** One of his arms out of a hole: where, which way, which arm, since when, a reaching hand (not a punch). */
	private record Hole(Vec3 at, Vec3 dir, boolean right, boolean grab, long start) {
	}

	private static final Map<Integer, Him> HIM = new ConcurrentHashMap<>();
	private static final List<Hole> HOLES = new ArrayList<>();

	private Act4Render() {
	}

	static void reset() {
		HIM.clear();
		HOLES.clear();
	}

	private static float ease(float t) {
		t = Mth.clamp(t, 0f, 1f);
		return t * t * (3f - 2f * t);
	}

	private static Vec3 dir(float yawDeg) {
		float r = yawDeg * Mth.DEG_TO_RAD;
		return new Vec3(-Mth.sin(r), 0, Mth.cos(r));
	}

	/** {@code grow}: the evolution scene and Wormhole Travel shrink him (1 = whole). */
	static void render(PoseStack pose, MultiBufferSource buffers, Player p, StandState s, float partial, float age, float grow, Vec3 cam) {
		Minecraft mc = Minecraft.getInstance();
		StandMesh mesh = StandMesh.get("tusk_act4");
		if (mesh == null) {
			return;
		}
		// v0.18.3 Infinite Rotation: the scene has him (where, which way, his pose), and the camera is the scene's
		float fin = TuskFinaleClient.age(p, partial);
		com.projecthero.mod.stand.data.TuskFinaleLook scene = fin >= 0f && fin < com.projecthero.mod.stand.data.TuskFinaleLook.END
				? com.projecthero.mod.stand.TuskFinale.look(p) : null;
		boolean firstPerson = scene == null && p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
		float t = p.level().getGameTime() % 72000L + partial;
		Vec3 at = p.getPosition(partial);
		float bodyYaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot), headYaw = p.getViewYRot(partial), pitch = p.getViewXRot(partial);
		Vec3 fwdBody = dir(bodyYaw), fwdHead = dir(headYaw);
		boolean rides = p.isPassenger();
		Entity victim = scene == null && Tusk.look(p).beat() >= 0 && mc.level != null ? mc.level.getEntity(Tusk.look(p).beat()) : null;
		int place = TuskClips.place(s, age);

		// ---- where
		Vec3 want;
		float wantYaw = headYaw;
		if (scene != null) {
			want = scene.tuskFeet(fin);
			wantYaw = scene.tuskYaw(fin);
		} else if (victim != null) {
			Vec3 c = victim.getPosition(partial), away = at.subtract(c);
			away = new Vec3(away.x, 0, away.z);
			away = away.lengthSqr() < 1.0e-4 ? fwdHead.scale(-1) : away.normalize();
			want = c.add(away.scale(1.45 + victim.getBbWidth() * 0.5)).add(0, 0.05, 0);
			wantYaw = (float) (Mth.atan2(away.x, -away.z) * Mth.RAD_TO_DEG);
		} else if (place != TuskClips.BESIDE) {
			want = at.add(fwdHead.scale(firstPerson ? rides ? 2.9 : 2.2 : rides ? 1.9 : 1.05)).add(0, rides ? 0.35 : 0.05, 0);
			if (place == TuskClips.ASIDE) {
				want = want.add(StarPlatinum.rightOf(fwdHead).scale(firstPerson ? 1.4 : 0.8));
			}
		} else {
			want = at.add(fwdBody.scale(-0.55)).add(StarPlatinum.rightOf(fwdBody).scale(rides ? 1.1 : 0.95))
					.add(0, (rides ? 0.55 : 0.13) + 0.05 * Mth.sin(t * 0.1f), 0);
			wantYaw = bodyYaw;
		}
		// out of his user, turning as he comes, over the same 0.4 s as the others; a dismissal runs it back
		float emerge = 1f;
		boolean coming = s.summoned && s.animId == StandState.ANIM_SUMMON && age < StandConfig.SUMMON_ANIM_TICKS && age > -10f;
		if (coming) {
			emerge = ease(Math.max(0f, age) / StandConfig.SUMMON_ANIM_TICKS);
		} else if (!s.summoned) {
			emerge = 1f - ease(age / StandConfig.SUMMON_ANIM_TICKS);
		}
		Him h = HIM.computeIfAbsent(p.getId(), k -> new Him());
		long nanos = System.nanoTime();
		float dt = h.nanos == 0L ? 1f : Mth.clamp((nanos - h.nanos) / 5.0e7f, 0f, 3f);
		if (mc.isPaused()) {
			dt = 0f;
		}
		h.nanos = nanos;
		Vec3 rel = want.subtract(at);
		if (h.rel == null || Math.abs(t - h.seen) > 20f || h.rel.distanceToSqr(rel) > 40 * 40 && victim == null) {
			h.rel = rel;
			h.yaw = wantYaw;
			h.pose = null;
			h.last = null;
			h.fists.clear();
		}
		h.seen = t;
		boolean fight = scene != null || victim != null || place != TuskClips.BESIDE;
		h.rel = h.rel.lerp(rel, 1f - (float) Math.exp(-(fight ? 0.85f : firstPerson ? 0.16f : 0.32f) * dt));
		h.yaw += Mth.wrapDegrees(wantYaw - h.yaw) * (1f - (float) Math.exp(-(fight ? 0.6f : 0.35f) * dt));
		if (scene != null) { // exactly where the scene has him: the victim is drawn by the same sums
			h.rel = rel;
			h.yaw = wantYaw;
		}

		// ---- on the move: he hangs back a little and leans into it
		Entity mover = rides ? p.getVehicle() : p;
		Vec3 vel = new Vec3(mover.getX() - mover.xo, mover.getY() - mover.yo, mover.getZ() - mover.zo);
		vel = vel.lengthSqr() > 9.0 ? Vec3.ZERO : vel; // a teleport
		Vec3 facing = dir(h.yaw), right = StarPlatinum.rightOf(facing);
		float k = 1f - (float) Math.exp(-0.28f * dt);
		Vec3 drag = fight ? Vec3.ZERO : vel.scale(-1.9);
		h.drag = h.drag.lerp(drag.lengthSqr() > 0.64 ? drag.normalize().scale(0.8) : drag, k);
		h.run += (Mth.clamp((float) vel.dot(facing) / 0.3f, -0.6f, 1.15f) * (fight ? 0.3f : 1f) - h.run) * k;
		h.side += (Mth.clamp((float) vel.dot(right) / 0.3f, -1f, 1f) * (fight ? 0.3f : 1f) - h.side) * k;
		h.rise += ((p.onGround() || rides ? 0f : Mth.clamp((float) vel.y / 0.5f, -1f, 1f)) * (fight ? 0f : 1f) - h.rise) * k;

		// ---- the pose
		float[] target = new float[N];
		if (scene != null) {
			TuskClips.finale(fin, t, target);
		} else {
			TuskClips.target(s, age, t, victim != null, target);
		}
		if (!fight) {
			TuskClips.drift(target, h.run, h.rise, t);
			target[ROLL] += 0.2f * h.side;
		}
		if (h.pose == null) {
			h.pose = target.clone();
		}
		float follow = 1f - (float) Math.exp(-1.7f * dt);
		for (int i = 0; i < N; i++) {
			float d = target[i] - h.pose[i];
			if (i == TWIST && Math.abs(d) > Mth.PI) {
				h.pose[i] += Math.round(d / Mth.TWO_PI) * Mth.TWO_PI; // a full turn ends where it began: never unwind it
				d = target[i] - h.pose[i];
			}
			h.pose[i] += d * follow;
		}
		float[] q = h.pose;
		Vec3 pos = at.add(h.rel).add(h.drag);
		if (emerge < 1f) {
			pos = at.add(0, 0.1, 0).lerp(at.add(rel), emerge);
			h.rel = rel;
		}
		pos = pos.add(facing.scale(q[FWD])).add(0, q[UP], 0).add(right.scale(q[SIDE]));
		float turn = q[TWIST] - (1f - emerge) * Mth.TWO_PI;

		// ---- the dress: thrown by how he himself moves and turns
		if (h.last == null) {
			h.last = pos;
			h.lastYaw = h.yaw * Mth.DEG_TO_RAD - turn;
		}
		float heading = h.yaw * Mth.DEG_TO_RAD - turn;
		if (dt > 1.0e-3f) {
			Vec3 own = pos.subtract(h.last).scale(1.0 / Math.max(0.25f, dt));
			Vec3 f = dir(heading * Mth.RAD_TO_DEG);
			float toF = Mth.clamp((float) own.dot(f) * 1.5f, -0.75f, 0.75f), toS = Mth.clamp((float) own.dot(StarPlatinum.rightOf(f)) * 1.5f, -0.6f, 0.6f);
			float spun = Math.abs(Mth.wrapDegrees((heading - h.lastYaw) * Mth.RAD_TO_DEG)) / Math.max(0.25f, dt);
			float toFlare = Mth.clamp(spun * 0.013f + (float) Math.max(0.0, -own.y) * 0.9f, 0f, 0.75f);
			for (float left = dt; left > 1.0e-3f; left -= 0.25f) {
				float d = Math.min(0.25f, left);
				h.vf += ((toF - h.swayF) * 0.22f - h.vf * 0.3f) * d;
				h.vs += ((toS - h.swayS) * 0.22f - h.vs * 0.3f) * d;
				h.vflare += ((toFlare - h.flare) * 0.3f - h.vflare * 0.4f) * d;
				h.swayF += h.vf * d;
				h.swayS += h.vs * d;
				h.flare += h.vflare * d;
			}
			h.last = pos;
			h.lastYaw = heading;
		}

		// (gliding past your shoulder he would fill the screen for a few frames)
		if (firstPerson && (pos.add(0, 1.0, 0).distanceTo(cam) < 1.5 || pos.add(0, 1.7, 0).distanceTo(cam) < 1.2) || grow < 0.03f) {
			h.fists.clear();
			return;
		}

		// ---- draw
		float lookYaw = Mth.clamp(Mth.wrapDegrees(headYaw - h.yaw), -35f, 35f) * Mth.DEG_TO_RAD, lookPitch = Mth.clamp(pitch, -60f, 60f) * Mth.DEG_TO_RAD;
		if (victim != null || scene != null) {
			lookYaw = 0f;
			lookPitch = 0f;
		}
		mesh.reset();
		pose(mesh, q, lookPitch, lookYaw);
		dress(mesh, q, h, t);
		int light = SmallStandRender.light(p, pos.add(0, 0.9, 0));
		float size = PX * grow * (0.35f + 0.65f * emerge);
		Matrix4f base = new Matrix4f(pose.last().pose());
		pose.pushPose();
		pose.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
		pose.mulPose(Axis.YP.rotationDegrees(-h.yaw - (1f - grow) * 360f));
		pose.mulPose(Axis.YP.rotation(turn));
		pose.scale(size, size, size);
		pose.translate(0f, 12f, 0f);
		pose.mulPose(Axis.XP.rotation(q[LEAN]));
		pose.mulPose(Axis.ZP.rotation(-q[ROLL]));
		pose.translate(0f, -12f, 0f);
		mesh.render(pose, buffers, light, 0f);
		if (grow > 0.98f && emerge >= 1f) {
			keepFists(h, mesh, base, cam, t);
		}
		if (s.rushing || victim != null || scene != null && TuskClips.finaleRush(fin)) {
			rushArms(pose, buffers, mesh, t, light);
		}
		pose.popPose();
		StandRender.renderText(pose, buffers, p, s, pos, age, t, cam);
	}

	// ================================================================ his body

	/** A pose on the mesh (a player model's turn (x, y, z) is (x, -y, -z) here). */
	private static void pose(StandMesh m, float[] p, float lookPitch, float lookYaw) {
		float yaw = p[BODY + 1];
		m.bone("body").rot(p[BODY], -yaw, -p[BODY + 2]);
		m.bone("hip").rot(p[BODY] * 0.5f, 0f, 0f);
		m.bone("face").rot(Mth.clamp(p[HEAD] + lookPitch * 0.5f, -0.45f, 0.35f), -Mth.clamp(p[HEAD + 1] + lookYaw, -0.5f, 0.5f), 0f);
		Matrix3f chest = new Matrix3f().rotateZYX(-p[BODY + 2], -yaw, p[BODY]);
		for (int i = 0; i < 2; i++) {
			String l = i == 0 ? "R" : "L";
			float s = i == 0 ? -1f : 1f;
			int a = i == 0 ? RA : LA, g = i == 0 ? RL : LL;
			Vector3f shoulder = chest.transform(new Vector3f(s * 5f, 10f, 0f));
			m.bone("arm" + l).rot(p[a] + p[i == 0 ? AIM_R : AIM_L] * lookPitch * 0.85f, -(p[a + 1] + yaw), -p[a + 2]).move(shoulder.x - s * 5f, shoulder.y - 10f, shoulder.z);
			m.bone("fore" + l).rot(-p[a + 3], 0f, 0f);
			m.bone("elbow" + l).rot(-p[a + 3] * 0.5f, 0f, 0f);
			m.bone("pad" + l).rot(0f, 0f, s * Mth.clamp((Math.abs(p[a + 2]) - 0.3f) * 0.5f, 0f, 0.5f));
			m.bone("leg" + l).rot(p[g], -p[g + 1], -p[g + 2]);
			m.bone("shin" + l).rot(p[g + 3], 0f, 0f);
			m.bone("knee" + l).rot(p[g + 3] * 0.5f, 0f, 0f);
		}
	}

	/** The strings of plates: straight down whatever the chest does, off the thighs, and swung by his own movement. */
	private static void dress(StandMesh m, float[] p, Him h, float t) {
		float down = -(p[BODY] + p[LEAN]) * 0.75f;
		for (int i = 0; i < STRINGS; i++) {
			float a = (i + 0.5f) / STRINGS * Mth.TWO_PI, fz = Mth.cos(a), fx = Mth.sin(a), push = 0f;
			for (int leg = 0; leg < 2; leg++) {
				float side = Mth.clamp(0.55f + (leg == 0 ? -1f : 1f) * fx * 1.2f, 0f, 1f), f = -p[leg == 0 ? RL : LL] + p[BODY];
				push = Math.max(push, side * Math.max(0f, f * fz) * (float) Math.pow(Math.abs(fz), 0.3));
			}
			for (int k = 0; k < 3; k++) {
				float wave = Mth.sin(t * 0.09f + a * 2f - k * 0.9f) * (0.02f + k * 0.022f) + 0.01f;
				float back = HANG[k] * down + SWAY[k] * h.swayF, out = push * PUSH[k] + wave + SWAY[k] * Math.max(0f, h.flare), over = SWAY[k] * h.swayS;
				if (-fz * back < -0.1f) {
					back = 0.05f / fz; // never through him
				}
				if (fx * over < -0.1f) {
					over = -0.05f / fx;
				}
				m.bone("sk" + i + "_" + k).rot(back - fz * out, 0f, fx * out + over);
			}
		}
	}

	/** Where his fists are this frame, in the world. */
	private static void keepFists(Him h, StandMesh mesh, Matrix4f base, Vec3 cam, float t) {
		Matrix4f back = base.invert(new Matrix4f());
		Vector3f r = back.transformPosition(mesh.point("foreR", -6f, 12.6f, 0f)), l = back.transformPosition(mesh.point("foreL", 6f, 12.6f, 0f));
		h.fists.add(new double[] { cam.x + r.x, cam.y + r.y, cam.z + r.z, cam.x + l.x, cam.y + l.y, cam.z + l.z, t });
		h.fists.removeIf(f -> t - f[6] > TRAIL || f[6] > t);
	}

	private static float hash(int n) {
		n = (n << 13) ^ n;
		n = n * (n * n * 15731 + 789221) + 1376312589;
		return (n & 0x7fffffff) / (float) 0x7fffffff;
	}

	/** Star Platinum's barrage, with his arms: a crowd of them, each snapping out of a folded elbow, gone at full reach. */
	private static void rushArms(PoseStack pose, MultiBufferSource buffers, StandMesh m, float t, int light) {
		for (int i = 0; i < BARRAGE_ARMS; i++) {
			float phase = t / BARRAGE_LIFE + i * 0.618f;
			int cycle = Mth.floor(phase), seed = i * 7919 + cycle * 104729;
			float u = phase - cycle;
			if (u < 0.08f || u > 0.8f) {
				continue;
			}
			boolean right = (seed & 1) == 0;
			String l = right ? "R" : "L";
			float ox = (hash(seed) - 0.5f) * 24f, oy = (hash(seed + 1) - 0.6f) * 16f, reach = 4f + 20f * ease(Math.min(1f, u * 1.6f));
			float x = (right ? -5f : 5f) + ox * 0.6f, y = 22f - oy;
			if (Math.abs(x) < 9.5f) {
				y = Math.min(y, 15.5f); // never across his own face
			}
			float bend = 1.9f * (1f - ease(Math.min(1f, u * 2f)));
			m.bone("arm" + l).rot(-Mth.HALF_PI + (hash(seed + 3) - 0.5f) * 0.25f, ox * 0.022f - (hash(seed + 2) - 0.5f) * 0.12f, 0f)
					.move(x - (right ? -5f : 5f), y - 22f, reach - 2f);
			m.bone("fore" + l).rot(-bend, 0f, 0f);
			m.bone("elbow" + l).rot(-bend * 0.5f, 0f, 0f);
			m.renderPart("arm" + l, pose, buffers, light);
		}
	}

	// ================================================================ his arms out of holes

	static void hole(Vec3 at, Vec3 dir, boolean right, boolean grab, long start) {
		if (HOLES.size() > 48) {
			HOLES.remove(0);
		}
		HOLES.add(new Hole(at, dir.normalize(), right, grab, start));
	}

	/** Every arm reaching out of a hole right now (Wormhole Barrage, Dimension Tear). */
	static void holes(PoseStack pose, MultiBufferSource buffers, Player viewer, float partial, Vec3 cam) {
		long now = viewer.level().getGameTime();
		HOLES.removeIf(h -> now - h.start > 20 || now < h.start - 5);
		StandMesh m = HOLES.isEmpty() ? null : StandMesh.get("tusk_act4");
		if (m == null) {
			return;
		}
		for (Hole h : HOLES) {
			float a = now - h.start + partial, out;
			if (h.grab) { // reaches as he does (ticks 13 to 16 of the move, 5 to 8 of the tear), closes, and is hauled back
				out = ease((a - 4f) / 2.5f) * (1f - ease((a - 8f) / 2.5f));
			} else {
				out = ease((a - 1f) / 2.2f) * (1f - ease((a - 5f) / 3f));
			}
			if (out < 0.02f) {
				continue;
			}
			m.reset();
			String l = h.right ? "R" : "L";
			float size = PX * 1.35f, x = h.right ? -6f : 6f;
			pose.pushPose();
			pose.translate(h.at.x - cam.x, h.at.y - cam.y, h.at.z - cam.z);
			Vector3f n = pose.last().pose().transformDirection(new Vector3f((float) h.dir.x, (float) h.dir.y, (float) h.dir.z));
			Vector3f o = pose.last().pose().transformPosition(new Vector3f());
			m.cut = new Vector4f(n.x, n.y, n.z, -n.dot(o) + 0.02f); // only what is through the hole
			pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0f, -1f, 0f), new Vector3f((float) h.dir.x, (float) h.dir.y, (float) h.dir.z)));
			pose.mulPose(Axis.YP.rotation((1f - out) * 2.5f)); // it screws its way out
			pose.scale(size, size, size);
			pose.translate(-x, -11f - 13f * out + 1f, 0f); // the knuckles (y 11) at the hole's mouth, then 13 px through it
			m.renderPart("arm" + l, pose, buffers, SmallStandRender.light(viewer, h.at));
			m.cut = null;
			pose.popPose();
		}
	}

	// ================================================================ the spin on his fists (TuskFx)

	static void fx(VertexConsumer vc, Matrix4f m, Player p, float partial, float time, Vec3 eye) {
		Him h = HIM.get(p.getId());
		StandState s = com.projecthero.mod.stand.Stands.peek(p);
		float t = p.level().getGameTime() % 72000L + partial;
		if (h == null || s == null || h.fists.isEmpty() || Math.abs(t - h.seen) > 0.5f || s.rushing || Tusk.look(p).beat() >= 0 || TuskFinaleClient.age(p, partial) >= 0f) {
			return;
		}
		s = Tusk.fists(p) ? StandSwing.overlay(p, s, p.level().getGameTime()) : s;
		float age = p.level().getGameTime() - s.animStart + partial;
		if (TuskClips.place(s, age) == TuskClips.BESIDE) {
			return;
		}
		boolean jab = s.animId == StandState.ANIM_PUNCH_R || s.animId == StandState.ANIM_PUNCH_L;
		for (int side = 0; side < 2; side++) {
			List<Vec3> path = new ArrayList<>();
			double length = 0;
			for (int i = h.fists.size() - 1; i >= 0; i--) {
				double[] f = h.fists.get(i);
				Vec3 at = new Vec3(f[side * 3], f[side * 3 + 1], f[side * 3 + 2]);
				if (!path.isEmpty()) {
					double d = at.distanceTo(path.get(path.size() - 1));
					if (d < 0.02) {
						continue;
					}
					length += d;
				}
				path.add(at);
			}
			float a = Mth.clamp((float) (length - 0.55) / 0.9f, 0f, 1f) * (jab ? 0.6f : 1f);
			if (a > 0.02f && path.size() >= 3) {
				TuskFx.ribbon(vc, m, path, eye, jab ? 0.09f : 0.15f, 0f, TuskFx.GOLD, TuskFx.GOLD, a * 0.6f, 0f);
				TuskFx.ribbon(vc, m, path, eye, jab ? 0.035f : 0.06f, 0f, TuskFx.WHITE, TuskFx.HOT, a, 0f);
			}
		}
		// the wind-up: the golden rectangle draws itself round the fist that is about to land
		float wind = s.animId == StandState.ANIM_TUSK_INFINITE ? age / TuskClips.INFINITE_HIT : s.animId == StandState.ANIM_TUSK_RIPPER ? age / TuskClips.RIPPER_HIT : 0f;
		if (wind > 0.1f && wind < 1f) {
			double[] f = h.fists.get(h.fists.size() - 1);
			Vec3 fist = new Vec3(f[0], f[1], f[2]), n = eye.subtract(fist).normalize();
			Vec3[] w = TuskFx.plane(n);
			float g = time * 0.35f;
			Vec3 u = w[0].scale(Math.cos(g)).add(w[1].scale(Math.sin(g))), v = w[0].scale(-Math.sin(g)).add(w[1].scale(Math.cos(g)));
			Vec3 front = fist.add(n.scale(0.35));
			TuskFx.goldenSpiral(vc, m, front, u, v, eye, 0.25f + 0.5f * wind, wind * 1.2f, 0.95f);
			TuskFx.swirl(vc, m, fist, n, eye, 4, 0.75f * (1.15f - wind), -time * 1.4f, TuskFx.GOLD, wind);
			TuskFx.glint(vc, m, front, eye, 0.7f * wind, time * 0.5f, TuskFx.GOLD, wind);
		}
	}
}
