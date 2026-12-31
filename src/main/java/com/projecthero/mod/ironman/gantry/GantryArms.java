package com.projecthero.mod.ironman.gantry;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.suit.IronManSuitPoses;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 round 2 (user: "the arms bend the wrong way inside the player"): where the Stark Gantry's robot arms are, joint by joint,
 * as pure numbers -- the renderer draws them from here and the tests measure them against the wearer's body.
 *
 * <p>Local frame: the way the wearer faces is -Z, his right +X, y 0 = the floor's top, the lift's middle at the origin (blocks).
 *
 * <p><b>Which way an elbow points</b> is one fixed direction per arm ({@link #pole}), never worked out from where the arm happens to be
 * reaching: up to 0.18.10 it was "from the target back to the shoulder, and up", which for a part down in the pit or further out than
 * the shoulder points <i>at</i> him. Each direction is chosen so no reach of that arm ever runs along it, so it cannot flip either.
 */
public final class GantryArms {
	/** Upper arm and forearm (blocks); wrist -> the middle of the jaws. */
	public static final double LINK = 1.0, LINK_BACK = 1.02, LINK_FRONT = 0.7, WALK_LINK = 1.0, JAW = 6.0 / 16.0;
	public static final double MAST_FOOT = -15.0 / 16.0, SHOULDER_DOWN = -0.8;
	/** The masts: the side ones, the rear one (its shoulder at his neck), the low front one at his right. */
	public static final double SIDE_X = 1.2, SIDE_Z = 0.15, SIDE_UP = 1.5, BACK_X = 0.05, BACK_Z = 1.32, BACK_UP = 2.04, FRONT_X = 0.58, FRONT_Z = -1.2, FRONT_UP = 0.52;
	/** How much longer an arm's links can run out. */
	private static final double STRETCH = 1.6;
	/** Half the thickness of an arm's links as drawn (corner to middle). */
	public static final double THICK = 0.12;

	private GantryArms() {
	}

	/** One arm's aim: wrist position, clamp direction, jaw opening 0..1, elbow pole, tool head turn. */
	public record Pose(Vec3 wrist, Vec3 dir, float open, Vec3 pole, float roll) {
		public Pose lerp(Pose o, float f) {
			return new Pose(lerpV(wrist, o.wrist, f), nlerp(dir, o.dir, f), Mth.lerp(f, open, o.open), nlerp(pole, o.pole, f), f > 0.5f ? o.roll : roll);
		}
	}

	/** One arm this frame: its joints and its aim. */
	public record Arm(Vec3 foot, Vec3 shoulder, Vec3 elbow, Vec3 wrist, Pose pose) {
	}

	/** The elbow of an arm from {@code shoulder} to {@code to} (stopping short if that is out of reach), and the wrist it really gets to. */
	public static Vec3[] bend(Vec3 shoulder, Vec3 to, Vec3 pole, double l1, double l2) {
		Vec3 d = to.subtract(shoulder);
		double dist = d.length();
		Vec3 u = dist < 1e-4 ? new Vec3(0, -1, 0) : d.scale(1.0 / dist);
		double reach = Mth.clamp(dist, 0.03, l1 + l2 - 1e-3);
		double a = (l1 * l1 - l2 * l2 + reach * reach) / (2 * reach);
		double h = Math.sqrt(Math.max(0, l1 * l1 - a * a));
		Vec3 v = pole.subtract(u.scale(pole.dot(u)));
		if (v.lengthSqr() < 1e-6) {
			v = new Vec3(0, 0, -1).subtract(u.scale(-u.z));
		}
		return new Vec3[] { shoulder.add(u.scale(a)).add(v.normalize().scale(h)), shoulder.add(u.scale(reach)) };
	}

	// ---------------- the gantry's four arms ----------------

	/** The elbow's side: a side arm's straight out from him, the rear arm's out to his right (it moves in the plane behind and over him, so it never points along it), the front arm's away in front of him. */
	public static Vec3 pole(int arm) {
		return switch (arm) {
			case GantryTimeline.ARM_RIGHT -> new Vec3(1, 0.15, 0.35).normalize();
			case GantryTimeline.ARM_LEFT -> new Vec3(-1, 0.15, 0.35).normalize();
			case GantryTimeline.ARM_BACK -> new Vec3(1, 0.25, 0).normalize();
			default -> new Vec3(0.7, 0.2, -0.7).normalize();
		};
	}

	private static final Vec3 OVER_HEAD = new Vec3(0.324, 0.906, 0.272).normalize();

	private static Vec3 inward(int arm) {
		return switch (arm) {
			case GantryTimeline.ARM_RIGHT -> new Vec3(-1, 0, 0);
			case GantryTimeline.ARM_LEFT -> new Vec3(1, 0, 0);
			case GantryTimeline.ARM_BACK -> new Vec3(0, 0, -1);
			default -> new Vec3(0, 0, 1);
		};
	}

	private static final Vec3 DOWN = new Vec3(0, -1, 0);
	/** The wrist's distance from the point the fingers hold (blocks): their tips just reach over the edge of the piece. */
	public static final double WRIST = 0.4;

	/** A point of the film ({@link SuitFilm}'s pixels, from between his feet) in the gantry's own frame (blocks from the floor's top). */
	public static Vec3 world(org.joml.Vector3f p, GantryFilm.Moment m) {
		return new Vec3(p.x / GantryFilm.B, m.lift * GantryTimeline.LIFT + p.y / GantryFilm.B, p.z / GantryFilm.B);
	}

	/** Every arm at this moment of the film. */
	public static Arm[] arms(GantryFilm.Moment m) {
		Arm[] out = new Arm[GantryTimeline.ARMS];
		for (int a = 0; a < out.length; a++) {
			boolean front = a == GantryTimeline.ARM_FRONT;
			double x = a == GantryTimeline.ARM_RIGHT ? SIDE_X : a == GantryTimeline.ARM_LEFT ? -SIDE_X : front ? FRONT_X : BACK_X;
			double z = a == GantryTimeline.ARM_BACK ? BACK_Z : front ? FRONT_Z : SIDE_Z;
			double top = a == GantryTimeline.ARM_BACK ? BACK_UP : front ? FRONT_UP : SIDE_UP;
			float up = GantryFilm.arm(a, m.t, m.plan);
			Vec3 foot = new Vec3(x, MAST_FOOT, z), shoulder = new Vec3(x, Mth.lerp(up, SHOULDER_DOWN, top), z), pole = pole(a);
			if (x * x > 1) { // his arms held out in front of him (his own view): the elbow goes over them
				pole = nlerp(pole, new Vec3(Math.signum(x) * 0.3, 1, -0.55).normalize(), m.inFront());
			}
			if (a == GantryTimeline.ARM_BACK) { // with the faceplate or the dome over his head: the elbow goes up and over with them
				pole = nlerp(pole, OVER_HEAD, SuitFilm.ss(GantryFilm.HEAD_FROM - 0.7f, GantryFilm.HEAD_FROM + 0.3f, m.t));
			}
			Pose p = folded(inward(a), shoulder, pole);
			if (up > 0f) {
				GantryFilm.Tip tip = m.tip(a);
				Vec3 dir = new Vec3(-tip.out().x, -tip.out().y, -tip.out().z);
				p = p.lerp(new Pose(world(tip.at(), m).subtract(dir.scale(WRIST)), dir, tip.open(), pole, 0f), up);
			}
			// stowed, the links are run into each other: the whole arm is under the panels
			out[a] = arm(foot, shoulder, p, (a == GantryTimeline.ARM_BACK ? LINK_BACK : front ? LINK_FRONT : LINK) * (0.4 + 0.6 * up));
		}
		return out;
	}

	private static Arm arm(Vec3 foot, Vec3 shoulder, Pose p, double link) {
		link = Math.max(link, Math.min(link * STRETCH, shoulder.distanceTo(p.wrist()) * 0.52)); // the links run out for a far tray
		Vec3[] b = bend(shoulder, p.wrist(), p.pole(), link, link);
		return new Arm(foot, shoulder, b[0], b[1], p);
	}

	/** Tucked beside its mast, jaws turned down: the whole arm goes down through the opening with it. */
	private static Pose folded(Vec3 in, Vec3 s, Vec3 pole) {
		return new Pose(s.add(in.scale(0.05)).add(0, 0.04, 0), in.scale(0.3).add(0, -1, 0).normalize(), 0.2f, new Vec3(pole.x * 0.12, 1, pole.z * 0.12).normalize(), 0f);
	}

	// ---------------- the walk-off's pairs of arms ----------------

	/** Where a pair of arms takes hold, per {@link WalkOff} stage: sideways (each to its own side), up, back -- pixels from between his feet. */
	private static final double[][] WALK_HOLD = { { 4.8, 28, 1 }, { 8.4, 17.5, 1 }, { 5.6, 19, -2.6 }, { 2.6, 18, 3.6 }, { 5.2, 8.5, 0.5 } };
	private static final double WALK_X = 0.32, WALK_Z = 0.16;
	/** At his back the jaws point a little down. */
	private static final Vec3 AT_BACK = new Vec3(0, -0.2, -1).normalize();

	/**
	 * One arm of walk-off stage {@code s} at its own clock {@code a}, in the frame of the tile it stands in. {@code d}: 1 = the right one;
	 * {@code p}, {@code lat}, {@code up}: where he is (tiles along the line, blocks to its right, above the floor).
	 */
	public static Arm walk(int s, int d, float a, double p, double lat, double up) {
		float rise = WalkOff.rise(a);
		double y = Mth.lerp(rise, SHOULDER_DOWN, s == WalkOff.LEGS ? 0.8 : s == WalkOff.HELM ? 1.5 : 1.25);
		Vec3 foot = new Vec3(d * WALK_X, MAST_FOOT, WALK_Z), shoulder = new Vec3(d * WALK_X, y, WALK_Z), pole = (s == WalkOff.BACK ? new Vec3(d * 0.7, 0.5, 1) : new Vec3(d, 0.5, 0.45)).normalize();
		float open = a < WalkOff.GRIP ? 1f - GantryTimeline.smooth((a - WalkOff.GRIP + 3) / 3f) : 0f;
		float turn = GantryTimeline.smooth((a - WalkOff.GRIP) / 3f);
		// from his side (the back plates: from behind him), turning down as it takes the part under the floor
		Vec3 at = walkHold(s, d, a, p, lat, up), way = s == WalkOff.BACK ? AT_BACK : new Vec3(-d, 0, 0);
		Vec3 dir = nlerp(DOWN, way, GantryTimeline.smooth((float) (at.y + 0.2) / 0.8f));
		Pose g = new Pose(at.subtract(dir.scale(JAW + 0.08)), dir, open, pole, turn * Mth.TWO_PI);
		float k = GantryTimeline.smooth((a - 1f) / (WalkOff.GRIP - 1f));
		Pose q = folded(new Vec3(-d, 0, 0), shoulder, pole).lerp(g, k);
		if (s != WalkOff.BACK) { // round his side, not through it
			q = new Pose(q.wrist().add(d * 1.6 * k * (1 - k), 0, 0), q.dir(), q.open(), q.pole(), q.roll());
		}
		return arm(foot, shoulder, q, WALK_LINK * (0.4 + 0.6 * rise));
	}

	/** Where the jaws of that arm are, in the tile's frame. */
	public static Vec3 walkHold(int s, int d, float a, double p, double lat, double up) {
		double[] h = WALK_HOLD[s];
		float[] c = WalkOff.carry(s, Math.min(a, WalkOff.DOWN - 0.01f), p, lat, d);
		double b = GantryTimeline.BODY;
		return new Vec3(lat + d * (h[0] / 16 + c[0]) * b, up + (h[1] / 16 + c[1]) * b, s - p + (h[2] / 16 + c[2]) * b);
	}

	// ---------------- his body, for measuring ----------------

	/** A box of the wearer: turned by {@code x}, {@code y}, {@code z} (the game's own order) about {@code pivot}; {@code lo} .. {@code hi} from the pivot, blocks. */
	public record Box(String name, Vec3 pivot, float x, float y, float z, Vec3 lo, Vec3 hi) {
		/** The distance from {@code p} to the box (0 = inside). */
		public double distance(Vec3 p) {
			// into the box's own frame: undo z, then y, then x (the game's x and y are turned the other way up)
			Vec3 v = turn(turn(turn(p.subtract(pivot), 2, -z), 1, y), 0, x);
			double dx = Math.max(0, Math.max(lo.x - v.x, v.x - hi.x)), dy = Math.max(0, Math.max(lo.y - v.y, v.y - hi.y)), dz = Math.max(0, Math.max(lo.z - v.z, v.z - hi.z));
			return Math.sqrt(dx * dx + dy * dy + dz * dz);
		}
	}

	private static Vec3 turn(Vec3 v, int axis, double r) {
		double c = Math.cos(r), s = Math.sin(r);
		return switch (axis) {
			case 0 -> new Vec3(v.x, v.y * c - v.z * s, v.y * s + v.z * c);
			case 1 -> new Vec3(v.x * c + v.z * s, v.y, -v.x * s + v.z * c);
			default -> new Vec3(v.x * c - v.y * s, v.x * s + v.y * c, v.z);
		};
	}

	/** The wearer in his suit (a pixel larger than his skin all round), standing at {@code feet} in the pose {@code key} ({@link IronManSuitPoses}' layout). */
	public static List<Box> body(Vec3 feet, float[] key) {
		List<Box> l = new ArrayList<>(6);
		l.add(box("head", feet, 0, 24, key[IronManSuitPoses.HX], key[IronManSuitPoses.HY], 0, -4, 0, -4, 4, 8, 4));
		l.add(box("body", feet, 0, 24, 0, 0, 0, -4, -12, -2, 4, 0, 2));
		l.add(box("right arm", feet, 5, 22, key[IronManSuitPoses.RAX], key[IronManSuitPoses.RAY], key[IronManSuitPoses.RAZ], -1, -10, -2, 3, 2, 2));
		l.add(box("left arm", feet, -5, 22, key[IronManSuitPoses.LAX], key[IronManSuitPoses.LAY], key[IronManSuitPoses.LAZ], -3, -10, -2, 1, 2, 2));
		l.add(box("right leg", feet, 2, 12, key[IronManSuitPoses.RLX], 0, key[IronManSuitPoses.RLZ], -2, -12, -2, 2, 0, 2));
		l.add(box("left leg", feet, -2, 12, key[IronManSuitPoses.LLX], 0, key[IronManSuitPoses.LLZ], -2, -12, -2, 2, 0, 2));
		return l;
	}

	private static Box box(String name, Vec3 feet, double px, double py, float x, float y, float z, double x0, double y0, double z0, double x1, double y1, double z1) {
		double b = GantryTimeline.BODY / 16;
		return new Box(name, feet.add(px * b, py * b, 0), x, y, z, new Vec3((x0 - 1) * b, (y0 - 1) * b, (z0 - 1) * b), new Vec3((x1 + 1) * b, (y1 + 1) * b, (z1 + 1) * b));
	}

	/** The least room between the links of {@code arm} (shoulder - elbow - wrist, the jaws not counted) or its mast and the body; negative = inside it by the links' thickness. */
	public static double clearance(Arm arm, List<Box> body) {
		double least = Double.MAX_VALUE;
		Vec3[] at = { arm.foot(), arm.shoulder(), arm.elbow(), arm.wrist() };
		for (int i = 0; i + 1 < at.length; i++) {
			for (int k = 0; k <= 24; k++) {
				Vec3 p = lerpV(at[i], at[i + 1], k / 24.0);
				for (Box b : body) {
					least = Math.min(least, b.distance(p) - THICK);
				}
			}
		}
		return least;
	}

	/** The same for the tool head: from the wrist to the tips of its fingers. (With a part in its jaws, or closing on one, it is meant to be near.) */
	public static double jawClearance(Arm arm, List<Box> body) {
		double least = Double.MAX_VALUE;
		for (int k = 0; k <= 8; k++) {
			Vec3 p = arm.wrist().add(arm.pose().dir().scale(k / 8.0 * 7 / 16));
			for (Box b : body) {
				least = Math.min(least, b.distance(p) - 0.15);
			}
		}
		return least;
	}

	// ---------------- maths ----------------

	public static Vec3 lerpV(Vec3 a, Vec3 b, double f) {
		return a.add(b.subtract(a).scale(f));
	}

	public static Vec3 nlerp(Vec3 a, Vec3 b, double f) {
		Vec3 v = lerpV(a, b, f);
		return v.lengthSqr() < 1e-6 ? b : v.normalize();
	}
}
