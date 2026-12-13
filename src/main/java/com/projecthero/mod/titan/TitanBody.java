package com.projecthero.mod.titan;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the Titan boss's body hit-boxes. One vanilla box can't match an 18-block hunched giant with arms down to
 * its knees: air beside its waist counted as a hit while its fists and head (outside the box) could not be hit. So
 * the body is 14 oriented boxes (head, chest, belly, hips, and each upper arm, forearm, fist, thigh and shin) that
 * follow the animation every tick.
 *
 * <p>They come from the same files the client renders -- {@code geo/titan.geo.json} (bone pivots, rest rotations and
 * cubes) and {@code animations/titan.animation.json} (keyframes and easings), both written by
 * {@code scratchpad/gen_v01420_titan_model.js} -- evaluated with the generator's own forward kinematics, so the boxes
 * sit on the bones the player sees, on the server and on the client alike. Each box is the bounds of its bones'
 * plain (unrotated) cubes in the bone's own frame: spikes, chains, claws and rags are left out.
 *
 * <p>Nothing here holds a world or an entity: the parsed model is immutable and shared, the per-tick boxes live on
 * each {@code TitanEntity}.
 */
public final class TitanBody {
	/** Rest model height 49.42 px -> 18 blocks (same constant as {@code TitanRenderer.MODEL_SCALE}). */
	public static final double MODEL_SCALE = 5.8277;
	private static final double PX = MODEL_SCALE / 16.0;

	/** The body parts, each built from one bone (plus the bones whose cubes it also covers, posed at rest). */
	public enum Part {
		HEAD("head", "jaw"),
		CHEST("chest"),
		BELLY("waist"),
		HIPS("pelvis"),
		ARM_R("arm_r"),
		FOREARM_R("forearm_r"),
		FIST_R("hand_r", "fingers_r"),
		ARM_L("arm_l"),
		FOREARM_L("forearm_l"),
		FIST_L("hand_l", "fingers_l"),
		THIGH_R("leg_r"),
		SHIN_R("shin_r", "foot_r"),
		THIGH_L("leg_l"),
		SHIN_L("shin_l", "foot_l");

		final String bone;
		final String[] extra;

		Part(String bone, String... extra) {
			this.bone = bone;
			this.extra = extra;
		}

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** An oriented box in world space: centre, three unit axes and the half-size along each. */
	public record Box(Part part, Vec3 center, Vec3 ax, Vec3 ay, Vec3 az, double hx, double hy, double hz) {
		/** True when {@code p} is inside the box grown by {@code inflate} on every side. */
		public boolean contains(Vec3 p, double inflate) {
			Vec3 d = p.subtract(center);
			return Math.abs(d.dot(ax)) <= hx + inflate && Math.abs(d.dot(ay)) <= hy + inflate
					&& Math.abs(d.dot(az)) <= hz + inflate;
		}

		/**
		 * Where the segment {@code from -> to} enters the box grown by {@code inflate}, like {@link AABB#clip}: empty
		 * when it misses, and empty when it starts inside (callers check {@link #contains} for that, as vanilla does).
		 */
		public Optional<Vec3> clip(Vec3 from, Vec3 to, double inflate) {
			Vec3 o = from.subtract(center);
			Vec3 dir = to.subtract(from);
			double[] lo = {o.dot(ax), o.dot(ay), o.dot(az)};
			double[] dv = {dir.dot(ax), dir.dot(ay), dir.dot(az)};
			double[] h = {hx + inflate, hy + inflate, hz + inflate};
			double tmin = 0.0, tmax = 1.0;
			boolean inside = true;
			for (int i = 0; i < 3; i++) {
				if (Math.abs(lo[i]) > h[i]) {
					inside = false;
				}
				if (Math.abs(dv[i]) < 1.0e-9) {
					if (Math.abs(lo[i]) > h[i]) {
						return Optional.empty();
					}
					continue;
				}
				double t1 = (-h[i] - lo[i]) / dv[i];
				double t2 = (h[i] - lo[i]) / dv[i];
				if (t1 > t2) {
					double s = t1;
					t1 = t2;
					t2 = s;
				}
				tmin = Math.max(tmin, t1);
				tmax = Math.min(tmax, t2);
				if (tmin > tmax) {
					return Optional.empty();
				}
			}
			if (inside) {
				return Optional.empty();
			}
			return Optional.of(from.add(dir.scale(tmin)));
		}

		/** v0.18.7: does the box grown by {@code grow} overlap the world box {@code b}? (separating axes: the box's three and the world's three) */
		public boolean intersects(double x0, double y0, double z0, double x1, double y1, double z1, double grow) {
			double ex = Math.max(0, hx + grow), ey = Math.max(0, hy + grow), ez = Math.max(0, hz + grow);
			double bx = (x1 - x0) / 2, by = (y1 - y0) / 2, bz = (z1 - z0) / 2;
			Vec3 d = new Vec3((x0 + x1) / 2 - center.x, (y0 + y1) / 2 - center.y, (z0 + z1) / 2 - center.z);
			// world axes
			if (Math.abs(d.x) > bx + Math.abs(ax.x) * ex + Math.abs(ay.x) * ey + Math.abs(az.x) * ez) {
				return false;
			}
			if (Math.abs(d.y) > by + Math.abs(ax.y) * ex + Math.abs(ay.y) * ey + Math.abs(az.y) * ez) {
				return false;
			}
			if (Math.abs(d.z) > bz + Math.abs(ax.z) * ex + Math.abs(ay.z) * ey + Math.abs(az.z) * ez) {
				return false;
			}
			// the box's own axes
			Vec3[] axes = {ax, ay, az};
			double[] h = {ex, ey, ez};
			for (int i = 0; i < 3; i++) {
				Vec3 u = axes[i];
				double r = Math.abs(u.x) * bx + Math.abs(u.y) * by + Math.abs(u.z) * bz;
				if (Math.abs(d.dot(u)) > h[i] + r) {
					return false;
				}
			}
			return true;
		}

		/** v0.18.7: squared distance from {@code p} to the box grown by {@code grow} (0 inside). */
		public double distanceToSqr(Vec3 p, double grow) {
			Vec3 d = p.subtract(center);
			double out = 0;
			Vec3[] axes = {ax, ay, az};
			double[] h = {hx + grow, hy + grow, hz + grow};
			for (int i = 0; i < 3; i++) {
				double l = Math.abs(d.dot(axes[i])) - Math.max(0, h[i]);
				if (l > 0) {
					out += l * l;
				}
			}
			return out;
		}

		/** The eight corners (for drawing and for bounds). */
		public Vec3[] corners() {
			Vec3[] out = new Vec3[8];
			int i = 0;
			for (int sx = -1; sx <= 1; sx += 2) {
				for (int sy = -1; sy <= 1; sy += 2) {
					for (int sz = -1; sz <= 1; sz += 2) {
						out[i++] = center.add(ax.scale(sx * hx)).add(ay.scale(sy * hy)).add(az.scale(sz * hz));
					}
				}
			}
			return out;
		}

		public AABB bounds() {
			double ex = Math.abs(ax.x) * hx + Math.abs(ay.x) * hy + Math.abs(az.x) * hz;
			double ey = Math.abs(ax.y) * hx + Math.abs(ay.y) * hy + Math.abs(az.y) * hz;
			double ez = Math.abs(ax.z) * hx + Math.abs(ay.z) * hy + Math.abs(az.z) * hz;
			return new AABB(center.x - ex, center.y - ey, center.z - ez, center.x + ex, center.y + ey, center.z + ez);
		}
	}

	/** A clip playing at a time: the main layer, plus an optional overlay that wins for the bones it keys (the Swat). */
	public record Layer(String clip, double seconds) {
	}

	// ---------------------------------------------------------------- loaded model

	private static final class Bone {
		final String name;
		final int parent;
		final double[] pivot;
		final double[] rot;
		final List<double[][]> cubes = new ArrayList<>(); // [from, to] of the plain cubes

		Bone(String name, int parent, double[] pivot, double[] rot) {
			this.name = name;
			this.parent = parent;
			this.pivot = pivot;
			this.rot = rot;
		}
	}

	/** One keyframed channel: times (s), values, and the easing into each keyframe. */
	private record Channel(double[] times, double[][] values, String[] easing) {
		double[] sample(double t) {
			int n = times.length;
			if (t <= times[0]) {
				return values[0];
			}
			if (t >= times[n - 1]) {
				return values[n - 1];
			}
			for (int i = 1; i < n; i++) {
				if (t <= times[i]) {
					double span = times[i] - times[i - 1];
					double k = span <= 0 ? 1.0 : (t - times[i - 1]) / span;
					k = ease(easing[i], k);
					double[] a = values[i - 1], b = values[i];
					return new double[] {a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k};
				}
			}
			return values[n - 1];
		}
	}

	private record Clip(double length, boolean loop, Map<String, Channel> rotation, Channel rootPosition) {
	}

	private static final class Model {
		final List<Bone> bones = new ArrayList<>();
		final Map<String, Integer> index = new HashMap<>();
		final Map<String, Clip> clips = new HashMap<>();
		/** Per part: the box in its bone's cube space -- {min, max}. */
		final double[][][] partBox = new double[Part.values().length][][];
		final int[] partBone = new int[Part.values().length];
	}

	private static volatile Model model;
	private static volatile boolean failed;

	/** True when the model and animations loaded (otherwise the Titan falls back to its plain box). */
	public static boolean available() {
		return model() != null;
	}

	private static Model model() {
		Model m = model;
		if (m == null && !failed) {
			synchronized (TitanBody.class) {
				if (model == null && !failed) {
					try {
						model = load();
					} catch (Exception e) {
						failed = true;
						ProjectHeroMod.LOGGER.error("Titan body hit-boxes: couldn't read the model/animations, using the plain box", e);
					}
				}
				m = model;
			}
		}
		return m;
	}

	private static JsonObject read(String path) throws Exception {
		try (InputStream in = TitanBody.class.getResourceAsStream("/assets/projecthero/" + path)) {
			if (in == null) {
				throw new IllegalStateException("missing " + path);
			}
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	private static double[] vec(JsonElement e) {
		JsonArray a = e.getAsJsonArray();
		return new double[] {a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
	}

	private static Model load() throws Exception {
		Model m = new Model();
		JsonObject geo = read("geo/titan.geo.json");
		JsonArray bones = geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
		for (JsonElement el : bones) {
			JsonObject b = el.getAsJsonObject();
			String name = b.get("name").getAsString();
			int parent = b.has("parent") ? m.index.get(b.get("parent").getAsString()) : -1;
			Bone bone = new Bone(name, parent, vec(b.get("pivot")), b.has("rotation") ? vec(b.get("rotation")) : new double[3]);
			if (b.has("cubes")) {
				for (JsonElement ce : b.getAsJsonArray("cubes")) {
					JsonObject c = ce.getAsJsonObject();
					if (c.has("rotation")) {
						continue; // spikes, claws, ribs, the thumb: not part of the body mass
					}
					double[] o = vec(c.get("origin")), s = vec(c.get("size"));
					if (Math.min(s[0], Math.min(s[1], s[2])) < 1.2) {
						continue; // hair strands, chain links, rope, rags, tooth rows
					}
					bone.cubes.add(new double[][] {o, {o[0] + s[0], o[1] + s[1], o[2] + s[2]}});
				}
			}
			m.index.put(name, m.bones.size());
			m.bones.add(bone);
		}
		// part boxes, in the main bone's cube space (extra bones' cubes brought over through their rest transforms)
		Aff[] rest = world(m, Map.of(), new double[3]);
		for (Part p : Part.values()) {
			int bi = m.index.get(p.bone);
			m.partBone[p.ordinal()] = bi;
			double[] lo = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
			double[] hi = {-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
			List<String> names = new ArrayList<>();
			names.add(p.bone);
			names.addAll(List.of(p.extra));
			Aff toMain = rest[bi].inverse();
			for (String n : names) {
				int oi = m.index.get(n);
				Aff rel = toMain.mul(rest[oi]);
				for (double[][] c : m.bones.get(oi).cubes) {
					for (int k = 0; k < 8; k++) {
						double[] q = rel.apply(new double[] {c[(k & 1)][0], c[(k >> 1) & 1][1], c[(k >> 2) & 1][2]});
						for (int i = 0; i < 3; i++) {
							lo[i] = Math.min(lo[i], q[i]);
							hi[i] = Math.max(hi[i], q[i]);
						}
					}
				}
			}
			m.partBox[p.ordinal()] = new double[][] {lo, hi};
		}
		JsonObject anims = read("animations/titan.animation.json").getAsJsonObject("animations");
		for (String key : anims.keySet()) {
			JsonObject a = anims.getAsJsonObject(key);
			double length = a.get("animation_length").getAsDouble();
			boolean loop = a.has("loop") && a.get("loop").isJsonPrimitive() && a.get("loop").getAsJsonPrimitive().isBoolean()
					&& a.get("loop").getAsBoolean();
			Map<String, Channel> rot = new HashMap<>();
			Channel rootPos = null;
			JsonObject bonesObj = a.getAsJsonObject("bones");
			for (String bn : bonesObj.keySet()) {
				JsonObject bo = bonesObj.getAsJsonObject(bn);
				if (bo.has("rotation")) {
					rot.put(bn, channel(bo.getAsJsonObject("rotation")));
				}
				if (bn.equals("root") && bo.has("position")) {
					rootPos = channel(bo.getAsJsonObject("position"));
				}
			}
			m.clips.put(key.substring(key.lastIndexOf('.') + 1), new Clip(length, loop, rot, rootPos));
		}
		return m;
	}

	private static Channel channel(JsonObject o) {
		Map<Double, JsonElement> sorted = new java.util.TreeMap<>();
		for (String k : o.keySet()) {
			sorted.put(Double.parseDouble(k), o.get(k));
		}
		int n = sorted.size();
		double[] t = new double[n];
		double[][] v = new double[n][];
		String[] e = new String[n];
		int i = 0;
		for (var en : sorted.entrySet()) {
			t[i] = en.getKey();
			JsonElement val = en.getValue();
			if (val.isJsonObject()) {
				v[i] = vec(val.getAsJsonObject().get("vector"));
				e[i] = val.getAsJsonObject().has("easing") ? val.getAsJsonObject().get("easing").getAsString() : "linear";
			} else {
				v[i] = vec(val);
				e[i] = "linear";
			}
			i++;
		}
		return new Channel(t, v, e);
	}

	static double ease(String name, double k) {
		return switch (name.toLowerCase(Locale.ROOT)) {
			case "easeinoutsine" -> -(Math.cos(Math.PI * k) - 1.0) / 2.0;
			case "easeinquad" -> k * k;
			case "easeoutquad" -> 1.0 - (1.0 - k) * (1.0 - k);
			case "easeinoutquad" -> k < 0.5 ? 2 * k * k : 1 - Math.pow(-2 * k + 2, 2) / 2;
			case "easeinquart" -> k * k * k * k;
			case "easeoutquart" -> 1.0 - Math.pow(1.0 - k, 4);
			case "easeinsine" -> 1.0 - Math.cos(k * Math.PI / 2.0);
			case "easeoutsine" -> Math.sin(k * Math.PI / 2.0);
			case "easeincubic" -> k * k * k;
			case "easeoutcubic" -> 1.0 - Math.pow(1.0 - k, 3);
			default -> k;
		};
	}

	// ---------------------------------------------------------------- math (json model space, as in the generator)

	/** affine m * p + t (m row-major 3x3). */
	private record Aff(double[] m, double[] t) {
		static final Aff ID = new Aff(new double[] {1, 0, 0, 0, 1, 0, 0, 0, 1}, new double[3]);

		Aff mul(Aff b) {
			double[] r = new double[9];
			for (int i = 0; i < 3; i++) {
				for (int j = 0; j < 3; j++) {
					r[i * 3 + j] = m[i * 3] * b.m[j] + m[i * 3 + 1] * b.m[3 + j] + m[i * 3 + 2] * b.m[6 + j];
				}
			}
			return new Aff(r, apply(b.t));
		}

		double[] apply(double[] p) {
			return new double[] {
					m[0] * p[0] + m[1] * p[1] + m[2] * p[2] + t[0],
					m[3] * p[0] + m[4] * p[1] + m[5] * p[2] + t[1],
					m[6] * p[0] + m[7] * p[1] + m[8] * p[2] + t[2]};
		}

		double[] dir(double[] p) {
			return new double[] {m[0] * p[0] + m[1] * p[1] + m[2] * p[2], m[3] * p[0] + m[4] * p[1] + m[5] * p[2],
					m[6] * p[0] + m[7] * p[1] + m[8] * p[2]};
		}

		/** Inverse of a rigid transform (m is a rotation). */
		Aff inverse() {
			double[] r = {m[0], m[3], m[6], m[1], m[4], m[7], m[2], m[5], m[8]};
			Aff ri = new Aff(r, new double[3]);
			double[] nt = ri.apply(t);
			return new Aff(r, new double[] {-nt[0], -nt[1], -nt[2]});
		}
	}

	private static double[] mm(double[] a, double[] b) {
		return new Aff(a, new double[3]).mul(new Aff(b, new double[3])).m;
	}

	private static double[] rx(double a) {
		double c = Math.cos(a), s = Math.sin(a);
		return new double[] {1, 0, 0, 0, c, -s, 0, s, c};
	}

	private static double[] ry(double a) {
		double c = Math.cos(a), s = Math.sin(a);
		return new double[] {c, 0, s, 0, 1, 0, -s, 0, c};
	}

	private static double[] rz(double a) {
		double c = Math.cos(a), s = Math.sin(a);
		return new double[] {c, -s, 0, s, c, 0, 0, 0, 1};
	}

	private static final double[] MIR = {-1, 0, 0, 0, 1, 0, 0, 0, 1};

	/** GeckoLib: baked x = -json x, baked rotation = (-rx, -ry, rz), applied Rz * Ry * Rx (as the generator does). */
	private static double[] rotJ(double[] r) {
		double d = Math.PI / 180.0;
		return mm(MIR, mm(rz(r[2] * d), mm(ry(-r[1] * d), mm(rx(-r[0] * d), MIR))));
	}

	private static Aff pivotRot(double[] piv, double[] r) {
		double[] m = rotJ(r);
		Aff a = new Aff(m, new double[3]);
		double[] mp = a.dir(piv);
		return new Aff(m, new double[] {piv[0] - mp[0], piv[1] - mp[1], piv[2] - mp[2]});
	}

	private static Aff[] world(Model m, Map<String, double[]> offsets, double[] rootPos) {
		Aff[] w = new Aff[m.bones.size()];
		for (int i = 0; i < w.length; i++) {
			Bone b = m.bones.get(i);
			double[] off = offsets.getOrDefault(b.name, null);
			double[] r = off == null ? b.rot : new double[] {b.rot[0] + off[0], b.rot[1] + off[1], b.rot[2] + off[2]};
			Aff local = pivotRot(b.pivot, r);
			if (b.parent < 0) {
				local = new Aff(Aff.ID.m, rootPos).mul(local);
			}
			w[i] = b.parent < 0 ? local : w[b.parent].mul(local);
		}
		return w;
	}

	// ---------------------------------------------------------------- posing

	/** Clip length in seconds (0 if unknown). */
	public static double clipLength(String clip) {
		Model m = model();
		Clip c = m == null ? null : m.clips.get(clip);
		return c == null ? 0.0 : c.length;
	}

	private static double clipTime(Clip c, double seconds) {
		if (c.loop && c.length > 0) {
			double t = seconds % c.length;
			return t < 0 ? t + c.length : t;
		}
		return Math.max(0.0, Math.min(seconds, c.length));
	}

	/**
	 * The posed boxes in world space.
	 *
	 * @param main     the main controller's clip and time (null clip = rest pose)
	 * @param overlay  a clip that wins for the bones it keys, or null
	 * @param neckYaw  head-look yaw (degrees, model's own turn to its right is negative as in vanilla netHeadYaw)
	 * @param neckPitch head-look pitch (degrees, vanilla x-rot)
	 * @param origin   the entity's feet position
	 * @param bodyYaw  the entity's body yaw (degrees, vanilla)
	 * @return the boxes, or null when the model isn't available
	 */
	public static Box[] pose(Layer main, Layer overlay, double neckYaw, double neckPitch, Vec3 origin, float bodyYaw) {
		Model m = model();
		if (m == null) {
			return null;
		}
		Map<String, double[]> off = new LinkedHashMap<>();
		double[] rootPos = new double[3];
		for (Layer layer : new Layer[] {main, overlay}) {
			if (layer == null || layer.clip == null) {
				continue;
			}
			Clip c = m.clips.get(layer.clip);
			if (c == null) {
				continue;
			}
			double t = clipTime(c, layer.seconds);
			for (var en : c.rotation.entrySet()) {
				off.put(en.getKey(), en.getValue().sample(t));
			}
			if (c.rootPosition != null) {
				rootPos = c.rootPosition.sample(t);
			}
		}
		off.put("neck", new double[] {-neckPitch, -neckYaw, 0.0});
		Aff[] w = world(m, off, rootPos);
		// json -> world: forward = -z, the model's right = -x; scaled from model pixels to blocks
		double yr = Math.toRadians(bodyYaw);
		Vec3 fwd = new Vec3(-Math.sin(yr), 0, Math.cos(yr));
		Vec3 right = new Vec3(-Math.cos(yr), 0, -Math.sin(yr));
		Box[] out = new Box[Part.values().length];
		for (Part p : Part.values()) {
			Aff bw = w[m.partBone[p.ordinal()]];
			double[][] bx = m.partBox[p.ordinal()];
			double[] c = {(bx[0][0] + bx[1][0]) / 2, (bx[0][1] + bx[1][1]) / 2, (bx[0][2] + bx[1][2]) / 2};
			double[] pc = bw.apply(c);
			Vec3 center = origin.add(toWorld(pc, fwd, right).scale(PX));
			Vec3 ax = toWorld(bw.dir(new double[] {1, 0, 0}), fwd, right);
			Vec3 ay = toWorld(bw.dir(new double[] {0, 1, 0}), fwd, right);
			Vec3 az = toWorld(bw.dir(new double[] {0, 0, 1}), fwd, right);
			out[p.ordinal()] = new Box(p, center, ax, ay, az,
					(bx[1][0] - bx[0][0]) / 2 * PX, (bx[1][1] - bx[0][1]) / 2 * PX, (bx[1][2] - bx[0][2]) / 2 * PX);
		}
		return out;
	}

	private static Vec3 toWorld(double[] j, Vec3 fwd, Vec3 right) {
		return right.scale(-j[0]).add(0, j[1], 0).add(fwd.scale(-j[2]));
	}

	private TitanBody() {
	}
}
