package com.projecthero.mod.client.space.eclipsetoad;

import java.util.Map;
import java.util.WeakHashMap;

import com.projecthero.mod.space.eclipsetoad.EclipseToadEntity;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import software.bernie.geckolib.animation.AnimationProcessor;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * v0.18.2: keeps the Eclipse Toad's hands and feet where they were put down while its body heaves and turns over them, and steps them
 * one at a time when they are left behind. A foot the clip lifts follows the clip. Also its eyes: the pupils slide along the slits after
 * whoever it is fighting, and it blinks.
 *
 * <p>All in the baked model's space (pixels, forward = -Z, right = +X). The two joints of a limb are solved from the clip's pose
 * (damped least squares over five angles), so a limb that needs no help is left exactly as animated.
 */
final class EclipseToadIk {
	/** Blocks in one model pixel. */
	private static final float PX = EclipseToadEntity.MODEL_SCALE / 16f;
	private static final String[][] LIMBS = { { "arm_r", "forearm_r", "hand_r" }, { "arm_l", "forearm_l", "hand_l" }, { "thigh_r", "shin_r", "foot_r" }, { "thigh_l", "shin_l", "foot_l" } };
	private static final Map<EclipseToadEntity, State> STATES = new WeakHashMap<>();

	private static final class Foot {
		/** Where it stands, as an offset from where the clip has it, and the toad's yaw when it was put there. */
		Vec3 plant, from;
		float yaw, fromYaw, step = -1, waited;
	}

	static final class State {
		final Foot[] feet = { new Foot(), new Foot(), new Foot(), new Foot() };
		float last = -1, look, nod;
		int tick = -1;
		Vec3 tongueOld, tongue;
	}

	private EclipseToadIk() {
	}

	static State state(EclipseToadEntity e) {
		State s = STATES.computeIfAbsent(e, k -> new State());
		if (s.tick != e.tickCount) {
			s.tick = e.tickCount;
			s.tongueOld = s.tongue;
			s.tongue = e.tongueTip();
			if (s.tongueOld == null) {
				s.tongueOld = s.tongue;
			}
		}
		return s;
	}

	static void apply(EclipseToadEntity e, AnimationProcessor<?> bones, float partial) {
		State s = state(e);
		float now = e.tickCount + partial, dt = Mth.clamp(now - s.last, 0, 3);
		boolean fresh = s.last < 0 || now - s.last > 10;
		s.last = now;
		Vec3 at = e.getPosition(partial);
		float yaw = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot);
		eyes(e, s, bones, at, yaw, now, dt);
		float turn = (180 - yaw) * Mth.DEG_TO_RAD;
		for (int i = 0; i < 4; i++) {
			limb(e, s, i, bones, at, yaw, turn, dt, fresh);
		}
	}

	// ---------------------------------------------------------------- eyes

	private static void eyes(EclipseToadEntity e, State s, AnimationProcessor<?> bones, Vec3 at, float yaw, float now, float dt) {
		float look = 0, nod = 0;
		if (e.watching() != null) {
			Vec3 d = e.watching().getEyePosition().subtract(at.add(0, 12, 0));
			float off = Mth.wrapDegrees((float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90 - yaw); // clockwise = to its right
			look = Mth.clamp(off / 55f, -1, 1);
			nod = Mth.clamp((float) (d.y / Math.max(8, d.horizontalDistance())), -0.6f, 0.9f);
		}
		float ease = 1 - (float) Math.pow(0.8, dt);
		s.look += (look - s.look) * ease;
		s.nod += (nod - s.nod) * ease * 0.5f;
		boolean calm = switch (e.act()) {
			case NONE, BITE, INHALE, TONGUE, ROAR -> true;
			default -> false;
		};
		for (int k = 0; k < 2; k++) {
			String side = k == 0 ? "r" : "l";
			GeoBone pupil = bones.getBone("pupil_" + side), lid = bones.getBone("lid_" + side), brow = bones.getBone("eyelid_" + side);
			float out = Mth.clamp(3 + (k == 0 ? s.look : -s.look) * 9, -4, 14); // along the slit: outwards is up and back
			pupil.setPosX(k == 0 ? -out : out);
			pupil.setPosY(out * 0.19f);
			pupil.setPosZ(out * 0.21f);
			if (calm) {
				int cycle = (int) now / 97, start = 20 + (int) Mth.frac((cycle * 7 + e.getId()) * 0.618f) * 60 + (cycle * 31 + e.getId()) % 60;
				float b = now % 97 - start, shut = b < 0 || b > 9 ? 0 : b < 3 ? b / 3 : b < 4.5f ? 1 : 1 - (b - 4.5f) / 4.5f;
				float lidNow = Math.max(shut, -lid.getPosY() / 4.9f);
				lid.setPosY(-4.9f * lidNow);
				lid.setPosZ(-0.9f * Math.min(1, lidNow * 4));
				brow.setPosY(brow.getPosY() - 1.3f * shut);
			}
		}
		if (calm) {
			// head and jaw together, so the teeth keep meeting
			for (String n : new String[] { "head", "jaw" }) {
				GeoBone b = bones.getBone(n);
				b.setRotY(b.getRotY() - s.look * 5 * Mth.DEG_TO_RAD);
				b.setRotX(b.getRotX() + Math.max(0, s.nod) * 8 * Mth.DEG_TO_RAD);
			}
		}
	}

	// ---------------------------------------------------------------- limbs

	private static Matrix4f local(GeoBone b, float rx, float ry, float rz) {
		return new Matrix4f().translate(-b.getPosX() + b.getPivotX(), b.getPosY() + b.getPivotY(), b.getPosZ() + b.getPivotZ()).rotateZ(rz).rotateY(ry).rotateX(rx)
				.scale(b.getScaleX(), b.getScaleY(), b.getScaleZ()).translate(-b.getPivotX(), -b.getPivotY(), -b.getPivotZ());
	}

	private static Matrix4f world(GeoBone b) {
		Matrix4f m = local(b, b.getRotX(), b.getRotY(), b.getRotZ());
		return b.getParent() == null ? m : world(b.getParent()).mul(m);
	}

	private static void limb(EclipseToadEntity e, State s, int i, AnimationProcessor<?> bones, Vec3 at, float yaw, float turn, float dt, boolean fresh) {
		GeoBone up = bones.getBone(LIMBS[i][0]), lo = bones.getBone(LIMBS[i][1]), end = bones.getBone(LIMBS[i][2]);
		Foot f = s.feet[i];
		Matrix4f base = world(up.getParent());
		float[] rest = { up.getRotX(), up.getRotY(), up.getRotZ(), lo.getRotX(), lo.getRotZ() };
		float[] a = rest.clone();
		Vector3f clip = tip(base, up, lo, end, a);
		Matrix3f was = turnOf(base, up, lo, a);
		Vec3 here = at.add(new Vec3(clip.x * PX, clip.y * PX, clip.z * PX).yRot(turn));
		boolean air = switch (e.act()) {
			case LEAP, DIVE, WAKE, SINK, BURST -> true;
			default -> false;
		};
		boolean down = !air && clip.y < end.getPivotY() + 3.5f && clip.y > end.getPivotY() - 4;
		if (fresh || f.plant == null || f.plant.distanceTo(here) > 11) {
			f.plant = here;
			f.yaw = yaw;
			f.step = -1;
		}
		float lift = 0;
		if (!down) {
			f.step = -1;
			float k = 1 - (float) Math.pow(0.55, dt);
			Vec3 off = f.plant.subtract(here).scale(1 - k);
			f.plant = here.add(off);
			f.yaw = Mth.rotLerp(k, f.yaw, yaw);
		} else if (f.step >= 0) {
			f.step = Math.min(1, f.step + dt / 7f);
			float k = f.step * f.step * (3 - 2 * f.step);
			Vec3 to = here.add(e.getX() - e.xo, 0, e.getZ() - e.zo);
			f.plant = f.from.lerp(to, k);
			f.yaw = Mth.rotLerp(k, f.fromYaw, yaw);
			lift = Mth.sin(f.step * Mth.PI) * (i < 2 ? 2.2f : 1.4f);
			if (f.step >= 1) {
				f.step = -1;
				f.waited = 0;
			}
		} else {
			double off = f.plant.subtract(here).horizontalDistance();
			f.waited += dt;
			// its neighbour on the other side and the other limb on this side stay down meanwhile
			boolean free = s.feet[i ^ 1].step < 0 && s.feet[i ^ 2].step < 0;
			if (off > 4.5 || free && (off > 1.7 || off > 0.5 && f.waited > 30)) {
				f.step = 0;
				f.from = f.plant;
				f.fromYaw = f.yaw;
			}
		}
		Vec3 goalWorld = f.plant.add(0, lift, 0).subtract(at).yRot(-turn);
		Vector3f goal = new Vector3f((float) goalWorld.x / PX, down ? clip.y + lift / PX : (float) goalWorld.y / PX, (float) goalWorld.z / PX);
		float held = Mth.wrapDegrees(yaw - f.yaw) * Mth.DEG_TO_RAD;
		if (goal.distance(clip) < 0.15f && Math.abs(held) < 0.01f) {
			return;
		}
		for (int it = 0; it < 9; it++) {
			Vector3f p = tip(base, up, lo, end, a), err = new Vector3f(goal).sub(p);
			if (err.length() < 0.15f) {
				break;
			}
			Vector3f[] j = new Vector3f[5];
			Matrix3f m = new Matrix3f().zero();
			for (int v = 0; v < 5; v++) {
				float keep = a[v];
				a[v] += 0.01f;
				j[v] = tip(base, up, lo, end, a).sub(p).mul(100);
				a[v] = keep;
				for (int c = 0; c < 3; c++) {
					for (int r = 0; r < 3; r++) {
						m.set(c, r, m.get(c, r) + j[v].get(c) * j[v].get(r));
					}
				}
			}
			m.m00 += 12;
			m.m11 += 12;
			m.m22 += 12;
			Vector3f y = m.invert().transform(err);
			for (int v = 0; v < 5; v++) {
				a[v] += Mth.clamp(j[v].dot(y), -0.35f, 0.35f) + (it < 5 ? (rest[v] - a[v]) * 0.08f : 0);
			}
		}
		up.setRotX(a[0]);
		up.setRotY(a[1]);
		up.setRotZ(a[2]);
		lo.setRotX(a[3]);
		lo.setRotZ(a[4]);
		// the hand keeps the clip's angle to the ground, and the way it pointed when it was put down
		Matrix3f hand = new Matrix3f().rotateZ(end.getRotZ()).rotateY(end.getRotY()).rotateX(end.getRotX());
		Matrix3f want = turnOf(base, up, lo, a).transpose().mul(new Matrix3f().rotateY(held)).mul(was).mul(hand);
		Vector3f r = want.getEulerAnglesZYX(new Vector3f());
		end.setRotX(r.x);
		end.setRotY(r.y);
		end.setRotZ(r.z);
	}

	private static Vector3f tip(Matrix4f base, GeoBone up, GeoBone lo, GeoBone end, float[] a) {
		return new Matrix4f(base).mul(local(up, a[0], a[1], a[2])).mul(local(lo, a[3], lo.getRotY(), a[4])).transformPosition(end.getPivotX(), end.getPivotY(), end.getPivotZ(), new Vector3f());
	}

	private static Matrix3f turnOf(Matrix4f base, GeoBone up, GeoBone lo, float[] a) {
		return new Matrix3f(new Matrix4f(base).mul(local(up, a[0], a[1], a[2])).mul(local(lo, a[3], lo.getRotY(), a[4])));
	}
}
