package com.projecthero.mod.space.eclipsetoad;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * v0.18.2: the Eclipse Toad's body as the server sees it. It plays the same clips on the same model the client draws (both files are in
 * the jar) and wraps the result in {@link #boxes()} small boxes, so what you see is what you can hit: in every pose, at every yaw. The
 * head's look and the planted feet of {@code EclipseToadIk} are followed too (roughly: whole hands and feet are moved, nothing is solved).
 *
 * <p>The boxes: each group of bones is cut into a grid of cells ({@link #GROUPS}), each cell keeps the outermost points of the model's
 * surface in it, and its box goes around those points wherever the pose puts them. {@code scratchpad/eclipse_toad_v0182_hitboxes.js}
 * measures the fit: nothing uncovered, about a block of air between a box and the skin.
 */
final class ToadPose {
	/** Blocks in one model pixel. */
	private static final float PX = EclipseToadEntity.MODEL_SCALE / 16f;
	/** Pixels between the points sampled on the model. */
	private static final float STEP = 3;
	/** Blocks added around every box. */
	private static final double PAD = 0.05;
	/** A space-separated list of bones (# = r and l, one group each), and its cells from side to side, up and back. */
	private static final Object[][] GROUPS = { { "body", 4, 1, 2 }, { "rump", 2, 2, 1 }, { "head eyelid_r eyelid_l lid_r lid_l", 4, 1, 2 }, { "jaw sac", 4, 1, 2 }, { "arm_#", 1, 1, 1 },
			{ "forearm_#", 1, 2, 1 }, { "hand_# finger1_# finger2_# finger3_# finger4_#", 1, 1, 1 }, { "thigh_#", 1, 1, 1 }, { "shin_#", 1, 2, 1 }, { "foot_#", 1, 1, 2 } };
	private static final String[] ENDS = { "hand_r", "hand_l", "foot_r", "foot_l" };

	private record Cube(Vector3f from, Vector3f size, Matrix4f turn) {
	}

	private record Bone(String name, int parent, Vector3f pivot, Vector3f rot, List<Cube> cubes) {
	}

	/** A point of the model, in the space of its bone; {@code foot} is the planted hand or foot it moves with (-1 = none), by {@code share}. */
	private record Point(int bone, Vector3f at, int foot, float share) {
	}

	/** Nine numbers a bone (turn, move, scale), each with its keys: ticks, then values. */
	private record Clip(float length, float[][][][] keys) {
		float[][] at(float t) {
			float[][] out = new float[keys.length][9];
			for (int b = 0; b < keys.length; b++) {
				for (int c = 0; c < 3; c++) {
					for (int i = 0; i < 3; i++) {
						out[b][c * 3 + i] = value(keys[b][c], t, i, c == 2 ? 1 : 0);
					}
				}
			}
			return out;
		}

		private static float value(float[][] k, float t, int i, float none) {
			if (k == null) {
				return none;
			}
			for (int n = 0; n < k.length; n++) {
				if (t <= k[n][0]) {
					return n == 0 ? k[0][1 + i] : Mth.lerp((t - k[n - 1][0]) / (k[n][0] - k[n - 1][0]), k[n - 1][1 + i], k[n][1 + i]);
				}
			}
			return k[k.length - 1][1 + i];
		}
	}

	private static List<Bone> bones;
	private static Map<String, Clip> clips;
	private static List<List<Point>> cells;

	// ---------------------------------------------------------------- the model

	/** Reads the model and the clips once (about a tenth of a second). */
	static synchronized void load() {
		if (cells != null) {
			return;
		}
		List<Bone> list = new ArrayList<>();
		Map<String, Integer> index = new HashMap<>();
		for (JsonElement e : read("geo/eclipse_toad.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
			JsonObject b = e.getAsJsonObject();
			List<Cube> cubes = new ArrayList<>();
			if (b.has("cubes")) {
				for (JsonElement q : b.getAsJsonArray("cubes")) {
					JsonObject c = q.getAsJsonObject();
					Vector3f size = vec(c.get("size")), o = vec(c.get("origin"));
					cubes.add(new Cube(new Vector3f(-o.x - size.x, o.y, o.z), size, matrix(mirror(vec(c.get("pivot"))), angles(vec(c.get("rotation"))), new Vector3f(), new Vector3f(1))));
				}
			}
			index.put(b.get("name").getAsString(), list.size());
			list.add(new Bone(b.get("name").getAsString(), b.has("parent") ? index.get(b.get("parent").getAsString()) : -1, mirror(vec(b.get("pivot"))), angles(vec(b.get("rotation"))), cubes));
		}
		Map<String, Clip> read = new HashMap<>();
		String[] channels = { "rotation", "position", "scale" };
		for (var a : read("animations/eclipse_toad.animation.json").getAsJsonObject("animations").entrySet()) {
			JsonObject o = a.getValue().getAsJsonObject();
			float[][][][] keys = new float[list.size()][3][][];
			for (var b : o.getAsJsonObject("bones").entrySet()) {
				for (int c = 0; c < 3; c++) {
					JsonElement ch = b.getValue().getAsJsonObject().get(channels[c]);
					if (ch != null && index.containsKey(b.getKey())) {
						keys[index.get(b.getKey())][c] = keys(ch, c);
					}
				}
			}
			read.put(a.getKey().substring(a.getKey().lastIndexOf('.') + 1), new Clip(o.get("animation_length").getAsFloat() * 20, keys));
		}
		List<List<Point>> found = new ArrayList<>();
		for (Object[] g : GROUPS) {
			String names = (String) g[0];
			int[] n = { (int) g[1], (int) g[2], (int) g[3] };
			if (names.contains("#")) {
				cut(list, index, names.replace('#', 'r'), n, found);
				cut(list, index, names.replace('#', 'l'), n, found);
			} else {
				cut(list, index, names, n, found);
			}
		}
		bones = list;
		clips = read;
		cells = found;
	}

	private static JsonObject read(String path) {
		try (Reader r = new InputStreamReader(ToadPose.class.getResourceAsStream("/assets/projecthero/" + path), StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(r).getAsJsonObject();
		} catch (Exception e) {
			throw new IllegalStateException("The Eclipse Toad's " + path, e);
		}
	}

	private static Vector3f vec(JsonElement e) {
		if (e == null) {
			return new Vector3f();
		}
		JsonArray a = e.getAsJsonArray();
		return new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat());
	}

	/** GeckoLib bakes models mirrored: x is flipped, and so are the x and y angles. */
	private static Vector3f mirror(Vector3f v) {
		return new Vector3f(-v.x, v.y, v.z);
	}

	private static Vector3f angles(Vector3f v) {
		return new Vector3f(-v.x, -v.y, v.z).mul(Mth.DEG_TO_RAD);
	}

	private static float[][] keys(JsonElement e, int channel) {
		TreeMap<Float, Vector3f> all = new TreeMap<>();
		if (e.isJsonArray()) {
			all.put(0f, vec(e));
		} else {
			e.getAsJsonObject().entrySet().forEach(k -> all.put(Float.parseFloat(k.getKey()) * 20, vec(k.getValue())));
		}
		float[][] out = new float[all.size()][];
		int i = 0;
		for (var k : all.entrySet()) {
			Vector3f v = channel == 0 ? angles(k.getValue()) : channel == 1 ? mirror(k.getValue()) : k.getValue();
			out[i++] = new float[] { k.getKey(), v.x, v.y, v.z };
		}
		return out;
	}

	private static Matrix4f matrix(Vector3f pivot, Vector3f rot, Vector3f move, Vector3f scale) {
		return new Matrix4f().translate(pivot.x + move.x, pivot.y + move.y, pivot.z + move.z).rotateZ(rot.z).rotateY(rot.y).rotateX(rot.x).scale(scale).translate(-pivot.x, -pivot.y, -pivot.z);
	}

	private static void cut(List<Bone> list, Map<String, Integer> index, String names, int[] n, List<List<Point>> out) {
		List<Point> all = new ArrayList<>();
		for (String name : names.split(" ")) {
			int b = index.get(name), foot = -1;
			for (int i = 0; i < 4; i++) {
				if (name.endsWith(ENDS[i].substring(4)) && (i < 2 ? name.matches("(hand|finger\\d|forearm)_.") : name.matches("(foot|shin)_."))) {
					foot = i;
				}
			}
			for (Cube c : list.get(b).cubes) {
				for (Vector3f p : surface(c, STEP)) {
					all.add(new Point(b, p, foot, name.startsWith("forearm") || name.startsWith("shin") ? 0.5f : 1));
				}
			}
		}
		Vector3f lo = new Vector3f(Float.MAX_VALUE), hi = new Vector3f(-Float.MAX_VALUE);
		all.forEach(p -> {
			lo.min(p.at);
			hi.max(p.at);
		});
		Map<Integer, List<Point>> grid = new TreeMap<>();
		for (Point p : all) {
			// a point near a seam belongs to the cells on both sides of it, so no swing slips between two boxes
			Set<Integer> in = new LinkedHashSet<>();
			for (int corner = 0; corner < 8; corner++) {
				int key = 0;
				for (int i = 0; i < 3; i++) {
					float at = p.at.get(i) + ((corner >> i & 1) == 0 ? -STEP : STEP);
					key = key * 16 + Mth.clamp((int) ((at - lo.get(i)) / (hi.get(i) - lo.get(i)) * n[i]), 0, n[i] - 1);
				}
				in.add(key);
			}
			in.forEach(key -> grid.computeIfAbsent(key, k -> new ArrayList<>()).add(p));
		}
		for (List<Point> cell : grid.values()) {
			// only the outermost points can ever touch the box, whichever way the bone is turned
			Map<Integer, List<Point>> perBone = new TreeMap<>();
			cell.forEach(p -> perBone.computeIfAbsent(p.bone, k -> new ArrayList<>()).add(p));
			Set<Point> keep = new LinkedHashSet<>();
			for (List<Point> l : perBone.values()) {
				for (int i = 0; i < 80; i++) {
					float y = 1 - 2 * (i + 0.5f) / 80, r = Mth.sqrt(1 - y * y), a = i * 2.39996f;
					Vector3f dir = new Vector3f(r * Mth.cos(a), y, r * Mth.sin(a));
					Point best = l.get(0);
					for (Point p : l) {
						if (p.at.dot(dir) > best.at.dot(dir)) {
							best = p;
						}
					}
					keep.add(best);
				}
			}
			out.add(List.copyOf(keep));
		}
	}

	private static List<Vector3f> surface(Cube c, float step) {
		int nx = Math.max(1, Mth.ceil(c.size.x / step)), ny = Math.max(1, Mth.ceil(c.size.y / step)), nz = Math.max(1, Mth.ceil(c.size.z / step));
		List<Vector3f> out = new ArrayList<>();
		for (int i = 0; i <= nx; i++) {
			for (int j = 0; j <= ny; j++) {
				for (int k = 0; k <= nz; k++) {
					if (i % nx == 0 || j % ny == 0 || k % nz == 0) {
						out.add(c.turn.transformPosition(c.from.x + c.size.x * i / nx, c.from.y + c.size.y * j / ny, c.from.z + c.size.z * k / nz, new Vector3f()));
					}
				}
			}
		}
		return out;
	}

	// ---------------------------------------------------------------- one toad's pose

	private static final class Foot {
		Vec3 plant, from;
		float step = -1, waited;
		Vec3 off = Vec3.ZERO;
	}

	private final EclipseToadEntity toad;
	private final Foot[] feet = { new Foot(), new Foot(), new Foot(), new Foot() };
	private final Matrix4f[] world;
	private String clip = "idle", next;
	private float t, look, nod;
	private float[][] now, before;

	ToadPose(EclipseToadEntity toad) {
		load();
		this.toad = toad;
		world = new Matrix4f[bones.size()];
		set("idle", 0);
	}

	/** How many boxes the body needs. */
	static int boxes() {
		load();
		return cells.size();
	}

	/** Starts a clip the way GeckoLib does: {@link EclipseToadEntity#BLEND} ticks from the pose it is in, then the clip, then {@code then} in a loop. */
	void play(String name, String then) {
		clip = name;
		next = then;
		before = now;
		t = -EclipseToadEntity.BLEND;
	}

	/** Its clip while it does nothing else. */
	void rest(String name) {
		if (!clip.equals(name)) {
			play(name, name);
		}
	}

	/** Straight to one moment of a clip, feet where the clip has them. */
	void set(String name, float tick) {
		clip = name;
		next = null;
		before = null;
		t = tick;
		look = nod = 0;
		for (Foot f : feet) {
			f.plant = null;
			f.off = Vec3.ZERO;
		}
		solve();
	}

	static float length(String name) {
		load();
		return clips.get(name).length;
	}

	static Set<String> names() {
		load();
		return clips.keySet();
	}

	void tick() {
		t++;
		Clip c = clips.get(clip);
		if (t >= c.length && next != null) {
			t -= c.length;
			clip = next;
		}
		look();
		solve();
		for (int i = 0; i < 4; i++) {
			plant(i);
		}
	}

	private void look() {
		float to = 0, up = 0;
		if (toad.watching() != null) {
			Vec3 d = toad.watching().getEyePosition().subtract(toad.position().add(0, 12, 0));
			to = Mth.clamp(Mth.wrapDegrees((float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90 - toad.getYRot()) / 55f, -1, 1);
			up = Mth.clamp((float) (d.y / Math.max(8, d.horizontalDistance())), -0.6f, 0.9f);
		}
		look += (to - look) * 0.2f;
		nod += (up - nod) * 0.1f;
	}

	private void solve() {
		float[][] v = clips.get(clip).at(Math.max(0, t));
		if (t < 0 && before != null) {
			float k = 1 + t / EclipseToadEntity.BLEND;
			for (int b = 0; b < v.length; b++) {
				for (int i = 0; i < 9; i++) {
					v[b][i] = Mth.lerp(k, before[b][i], v[b][i]);
				}
			}
		}
		now = v;
		boolean calm = switch (toad.act()) {
			case NONE, BITE, INHALE, TONGUE, ROAR -> true;
			default -> false;
		};
		for (int i = 0; i < world.length; i++) {
			Bone b = bones.get(i);
			Vector3f rot = new Vector3f(v[i][0], v[i][1], v[i][2]).add(b.rot);
			if (calm && (b.name.equals("head") || b.name.equals("jaw"))) {
				rot.y -= look * 5 * Mth.DEG_TO_RAD;
				rot.x += Math.max(0, nod) * 8 * Mth.DEG_TO_RAD;
			}
			Matrix4f m = matrix(b.pivot, rot, new Vector3f(v[i][3], v[i][4], v[i][5]), new Vector3f(v[i][6], v[i][7], v[i][8]));
			world[i] = b.parent < 0 ? m : new Matrix4f(world[b.parent]).mul(m);
		}
	}

	/** {@code EclipseToadIk}'s rules for a hand or foot: it stays where it was put down until the body has left it behind, then steps. */
	private void plant(int i) {
		Foot f = feet[i];
		int b = 0;
		while (!bones.get(b).name.equals(ENDS[i])) {
			b++;
		}
		Vector3f pivot = bones.get(b).pivot, at = world[b].transformPosition(pivot, new Vector3f());
		Vec3 here = toad.position().add(turned(at));
		boolean air = switch (toad.act()) {
			case LEAP, DIVE, WAKE, SINK, BURST -> true;
			default -> false;
		};
		if (f.plant == null || f.plant.distanceTo(here) > 11) {
			f.plant = here;
			f.step = -1;
		}
		double lift = 0;
		if (air || at.y >= pivot.y + 3.5f || at.y <= pivot.y - 4) {
			f.step = -1;
			f.plant = here.add(f.plant.subtract(here).scale(0.55));
		} else if (f.step >= 0) {
			f.step = Math.min(1, f.step + 1 / 7f);
			f.plant = f.from.lerp(here, f.step * f.step * (3 - 2 * f.step));
			lift = Mth.sin(f.step * Mth.PI) * (i < 2 ? 2.2 : 1.4);
			if (f.step >= 1) {
				f.step = -1;
				f.waited = 0;
			}
		} else {
			double off = f.plant.subtract(here).horizontalDistance();
			f.waited++;
			boolean free = feet[i ^ 1].step < 0 && feet[i ^ 2].step < 0;
			if (off > 4.5 || free && (off > 1.7 || off > 0.5 && f.waited > 30)) {
				f.step = 0;
				f.from = f.plant;
			}
		}
		f.off = new Vec3(f.plant.x - here.x, lift, f.plant.z - here.z);
	}

	/** A spot of the model as an offset from the toad in the world. */
	private Vec3 turned(Vector3f p) {
		return new Vec3(p.x * PX, p.y * PX, p.z * PX).yRot((180 - toad.getYRot()) * Mth.DEG_TO_RAD);
	}

	/** Box {@code i} in the world right now. */
	AABB box(int i) {
		double[] b = { 1e9, 1e9, 1e9, -1e9, -1e9, -1e9 };
		Vector3f q = new Vector3f();
		for (Point p : cells.get(i)) {
			Vec3 v = turned(world[p.bone].transformPosition(p.at, q));
			if (p.foot >= 0) {
				v = v.add(feet[p.foot].off.scale(p.share));
			}
			b[0] = Math.min(b[0], v.x);
			b[1] = Math.min(b[1], v.y);
			b[2] = Math.min(b[2], v.z);
			b[3] = Math.max(b[3], v.x);
			b[4] = Math.max(b[4], v.y);
			b[5] = Math.max(b[5], v.z);
		}
		return new AABB(b[0], b[1], b[2], b[3], b[4], b[5]).inflate(PAD).move(toad.position());
	}

	/** The middle of its trunk, from the toad. */
	Vec3 core() {
		return turned(world[1].transformPosition(0, 30, 20, new Vector3f()));
	}

	/** Every bump of the model's skin in the world, about a block apart, with the bone it is on (tests and the film). Nothing inside the mouth. */
	Map<String, List<Vec3>> skin() {
		Map<String, List<Vec3>> out = new HashMap<>();
		for (int i = 0; i < bones.size(); i++) {
			Bone b = bones.get(i);
			if (!b.name.startsWith("tongue") && !b.name.startsWith("pupil")) {
				for (Cube c : b.cubes) {
					for (Vector3f p : surface(c, 5)) {
						out.computeIfAbsent(b.name, k -> new ArrayList<>()).add(toad.position().add(turned(world[i].transformPosition(p))));
					}
				}
			}
		}
		return out;
	}
}
