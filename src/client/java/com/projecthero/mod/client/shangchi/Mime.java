package com.projecthero.mod.client.shangchi;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: how somebody stands in a cutscene of the Temple Master's fight ({@link MasterStage}). Straight limbs: each arm and leg is
 * only the way it points, as he sees it himself (to his right, up, forward); the body turns and leans from the hips.
 */
final class Mime {
	private static final int RA = 0, LA = 3, RL = 6, LL = 9, HD = 12, TW = 15, BEND = 16, SIDE = 17, PITCH = 18, ROLL = 19, UP = 20, TURN = 21, SIZE = 22;
	/** One pixel of a player. */
	static final float PX = 0.9375f / 16;
	static final DoubleUnaryOperator IN = u -> u * u * u, OUT = u -> 1 - Math.pow(1 - u, 3), IO = u -> u * u * (3 - 2 * u);
	/** At ease. */
	static final Mime REST = new Mime(new float[SIZE]).ra(0.12, -1, 0.05).la(-0.12, -1, 0.05).rl(0.04, -1, 0).ll(-0.04, -1, 0);

	private final float[] v;

	private Mime(float[] v) {
		this.v = v;
	}

	private Mime with(int at, double... x) {
		float[] n = v.clone();
		for (int i = 0; i < x.length; i++) {
			n[at + i] = (float) x[i];
		}
		return new Mime(n);
	}

	Mime ra(double r, double u, double f) {
		return with(RA, r, u, f);
	}

	Mime la(double r, double u, double f) {
		return with(LA, r, u, f);
	}

	Mime rl(double r, double u, double f) {
		return with(RL, r, u, f);
	}

	Mime ll(double r, double u, double f) {
		return with(LL, r, u, f);
	}

	/** The same stance mirrored on both legs, or both arms. */
	Mime legs(double r, double u, double f) {
		return rl(r, u, f).ll(-r, u, -f);
	}

	Mime arms(double r, double u, double f) {
		return ra(r, u, f).la(-r, u, f);
	}

	/** Up, to his left, sideways. */
	Mime head(double up, double left, double side) {
		return with(HD, up, left, side);
	}

	Mime twist(double a) {
		return with(TW, a);
	}

	Mime bend(double a) {
		return with(BEND, a);
	}

	Mime side(double a) {
		return with(SIDE, a);
	}

	float up() {
		return v[UP];
	}

	static Mime mix(Mime a, Mime b, double u) {
		float[] n = new float[SIZE];
		for (int i = 0; i < SIZE; i++) {
			n[i] = (float) Mth.lerp(u, a.v[i], b.v[i]);
		}
		return new Mime(n);
	}

	/** Poses on a time line (seconds). */
	static final class Keys {
		private record Key(double t, Mime pose, DoubleUnaryOperator way) {
		}

		private final List<Key> keys = new ArrayList<>();

		Keys at(double t, Mime pose) {
			return at(t, pose, IO);
		}

		/** {@code way}: how he gets there. */
		Keys at(double t, Mime pose, DoubleUnaryOperator way) {
			keys.add(new Key(t, pose, way));
			return this;
		}

		Mime get(double t) {
			Key a = keys.getFirst();
			for (Key b : keys) {
				if (t < b.t) {
					return b == a ? a.pose : mix(a.pose, b.pose, b.way.applyAsDouble((t - a.t) / (b.t - a.t)));
				}
				a = b;
			}
			return a.pose;
		}
	}

	/** Numbers on a time line. */
	static final class Line {
		private record Key(double t, double[] v, DoubleUnaryOperator way) {
		}

		private final List<Key> keys = new ArrayList<>();

		Line at(double t, double... v) {
			keys.add(new Key(t, v, IO));
			return this;
		}

		Line at(double t, DoubleUnaryOperator way, double... v) {
			keys.add(new Key(t, v, way));
			return this;
		}

		double[] all(double t) {
			Key a = keys.getFirst();
			for (Key b : keys) {
				if (t < b.t) {
					if (a == b) {
						return a.v;
					}
					double u = b.way.applyAsDouble((t - a.t) / (b.t - a.t));
					double[] o = new double[a.v.length];
					for (int i = 0; i < o.length; i++) {
						o[i] = Mth.lerp(u, a.v[i], b.v[i]);
					}
					return o;
				}
				a = b;
			}
			return a.v;
		}

		double get(double t) {
			return all(t)[0];
		}

		/** The same keys as one smooth curve through all of them. */
		Vec3 curve(double t) {
			int n = keys.size(), i = 0;
			if (t <= keys.getFirst().t) {
				return vec(keys.getFirst().v);
			}
			if (t >= keys.getLast().t) {
				return vec(keys.getLast().v);
			}
			while (t > keys.get(i + 1).t) {
				i++;
			}
			Key k0 = keys.get(Math.max(0, i - 1)), k1 = keys.get(i), k2 = keys.get(i + 1), k3 = keys.get(Math.min(n - 1, i + 2));
			double h = k2.t - k1.t, u = (t - k1.t) / h, u2 = u * u, u3 = u2 * u;
			double[] o = new double[3];
			for (int d = 0; d < 3; d++) {
				double m1 = i > 0 ? (k2.v[d] - k0.v[d]) / (k2.t - k0.t) * h : 0, m2 = i < n - 2 ? (k3.v[d] - k1.v[d]) / (k3.t - k1.t) * h : 0;
				o[d] = (2 * u3 - 3 * u2 + 1) * k1.v[d] + (u3 - 2 * u2 + u) * m1 + (-2 * u3 + 3 * u2) * k2.v[d] + (u3 - u2) * m2;
			}
			return vec(o);
		}

		private static Vec3 vec(double[] v) {
			return new Vec3(v[0], v[1], v[2]);
		}
	}

	// ---------------------------------------------------------------- the body it makes

	/** Everything of one body in one frame: its parts in the model's pixels, and where hands, feet and rings are in the scene. */
	static final class Rig {
		final Mime pose;
		final Vec3 at;
		/** Where it faces: 0 = north, turning left. Null-frame bodies only. */
		final float yaw;
		/** The whole model turned freely (hung on a camera), or null. */
		final Matrix4f frame;
		private final Matrix4f body, head, ra, la, rl, ll, model;
		final float drop;
		private boolean noHead, noChest;

		Rig(Mime p, Vec3 at, double yaw, boolean air) {
			this(p, at, yaw, air, null);
		}

		Rig(Mime p, Vec3 at, double yaw, boolean air, Matrix4f frame) {
			this.pose = p;
			this.at = at;
			this.yaw = (float) yaw;
			this.frame = frame;
			float[] v = p.v;
			Matrix4f hip = new Matrix4f().translate(0, 12, 0).rotateY(v[TURN]).rotateZYX(v[ROLL], 0, v[PITCH]);
			rl = new Matrix4f(hip).translate(-1.9f, 0, 0);
			limb(rl, v, RL);
			ll = new Matrix4f(hip).translate(1.9f, 0, 0);
			limb(ll, v, LL);
			body = new Matrix4f(hip).rotateY(v[TW]).rotateZYX(v[SIDE], 0, v[BEND]).translate(0, -12, 0);
			ra = new Matrix4f(body).translate(-5, 2, 0);
			limb(ra, v, RA);
			la = new Matrix4f(body).translate(5, 2, 0);
			limb(la, v, LA);
			head = new Matrix4f(body).rotateZYX(v[HD + 2], v[HD + 1], -v[HD]);
			float low = -99;
			for (Matrix4f l : new Matrix4f[] { rl, ll }) {
				for (int i = 0; i < 4; i++) {
					low = Math.max(low, l.transformPosition(new Vector3f((i & 1) * 4 - 2, 12, (i >> 1) * 4 - 2)).y);
				}
			}
			drop = air ? 0 : 24 - low;
			model = new Matrix4f().translate((float) 0, v[UP], 0).mul(turn()).scale(-PX, -PX, PX).translate(0, drop - 24, 0);
		}

		private Matrix4f turn() {
			return frame != null ? frame : new Matrix4f().rotateY(yaw);
		}

		/** Without its head (the camera is there), and without its chest. */
		Rig unseen(boolean noHead, boolean noChest) {
			this.noHead = noHead;
			this.noChest = noChest;
			return this;
		}

		private static void limb(Matrix4f m, float[] v, int at) {
			float x = v[at], y = v[at + 1], z = v[at + 2], l = Math.max(1.0e-4f, Mth.sqrt(x * x + y * y + z * z));
			m.rotateX((float) Math.atan2(-z / l, -y / l)).rotateZ((float) Math.asin(Mth.clamp(x / l, -1, 1)));
		}

		private Vec3 point(Matrix4f part, double x, double y, double z) {
			Vector3f p = model.transformPosition(part.transformPosition(new Vector3f((float) x, (float) y, (float) z)));
			return at.add(p.x, p.y, p.z);
		}

		Vec3 rightHand() {
			return point(ra, -1, 10, 0);
		}

		Vec3 leftHand() {
			return point(la, 1, 10, 0);
		}

		Vec3 rightShoulder() {
			return point(ra, -1, 0, 0);
		}

		Vec3 leftShoulder() {
			return point(la, 1, 0, 0);
		}

		Vec3 neck() {
			return point(body, 0, 0, 0);
		}

		Vec3 chest() {
			return point(body, 0, 4, -2);
		}

		/** Where ring {@code i} sits on its arm. */
		Vec3 slot(int i) {
			return point(i < 5 ? ra : la, i < 5 ? -1 : 1, RingFlight.SLOT[i % 5], 0);
		}

		/** In the middle of an arm (or past its hand), {@code y} pixels down from the shoulder. */
		Vec3 along(boolean right, double y) {
			return along(right, y, 0, 0);
		}

		/** Beside that. */
		Vec3 along(boolean right, double y, double x, double z) {
			return point(right ? ra : la, (right ? -1 : 1) + x, y, z);
		}

		/** The arm's own space (pixels) from where he stands. */
		Matrix4f arm(boolean right) {
			return new Matrix4f(model).mul(right ? ra : la);
		}

		/** Along that arm, to the hand. */
		Vec3 axis(int i) {
			Matrix4f part = i < 5 ? ra : la;
			return point(part, 0, 1, 0).subtract(point(part, 0, 0, 0)).normalize();
		}

		/** The ways the model's own axes point in the scene (to turn a way in the scene into one of a limb): his right, up, forward. */
		Vec3 inBody(Vec3 way) {
			Vector3f x = body.transformDirection(new Vector3f(-1, 0, 0)), y = body.transformDirection(new Vector3f(0, -1, 0)), z = body.transformDirection(new Vector3f(0, 0, -1));
			Vec3 w = way.normalize();
			return new Vec3(w.dot(dir(x)), w.dot(dir(y)), w.dot(dir(z)));
		}

		private Vec3 dir(Vector3f d) {
			model.transformDirection(d).normalize();
			return new Vec3(d.x, d.y, d.z);
		}

		/** Onto the model's parts. */
		void put(HumanoidModel<?> m) {
			part(m.body, body);
			part(m.head, head);
			part(m.rightArm, ra);
			part(m.leftArm, la);
			part(m.rightLeg, rl);
			part(m.leftLeg, ll);
			if (noHead) {
				m.head.y = 40000; // with whatever he wears on it
			}
			if (noChest) {
				m.body.y = 40000;
			}
			m.hat.copyFrom(m.head);
		}

		private void part(ModelPart p, Matrix4f m) {
			p.x = m.m30();
			p.y = m.m31() + drop;
			p.z = m.m32();
			Vector3f e = ShangPose.angles(m.getUnnormalizedRotation(new Quaternionf()));
			p.setRotation(e.x, e.y, e.z);
		}
	}
}
