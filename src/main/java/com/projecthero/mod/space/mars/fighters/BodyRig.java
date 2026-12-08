package com.projecthero.mod.space.mars.fighters;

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

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * v0.18.2 Mars: a big fighter's model and clips as the server reads them (the files the client draws are in the jar), cut into cells that
 * {@link BodyPose} wraps in hit-boxes. The same idea as the Eclipse Toad's pose, for any model.
 */
final class BodyRig {
	/** Pixels between the points sampled on the model. */
	private static final float STEP = 2;

	/** Bones (space-separated, # = r and l as two groups) cut into cells of about {@code cell} pixels. */
	record Group(String bones, float cell) {
	}

	record Cube(Vector3f from, Vector3f size, Matrix4f turn) {
	}

	record Bone(String name, int parent, Vector3f pivot, Vector3f rot, List<Cube> cubes) {
	}

	/** A point of the model in the space of its bone. */
	record Point(int bone, Vector3f at) {
	}

	/** {@code bone} is the first one of its group, for telling a hand from a hammer. */
	record Cell(String bone, List<Point> points) {
	}

	/** Nine numbers a bone (turn, move, scale), each with its keys: ticks, then values. */
	record Clip(float length, float[][][][] keys) {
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

	final String id;
	/** Blocks in one model pixel. */
	final float px;
	private final Group[] groups;
	private List<Bone> bones;
	private Map<String, Integer> index;
	private Map<String, Clip> clips;
	private List<Cell> cells;

	BodyRig(String id, float pixelsPerBlock, Group... groups) {
		this.id = id;
		this.px = 1 / pixelsPerBlock;
		this.groups = groups;
	}

	List<Bone> bones() {
		load();
		return bones;
	}

	Map<String, Clip> clips() {
		load();
		return clips;
	}

	List<Cell> cells() {
		load();
		return cells;
	}

	int bone(String name) {
		load();
		return index.get(name);
	}

	/** Reads the model and the clips, once. */
	private synchronized void load() {
		if (cells != null) {
			return;
		}
		List<Bone> list = new ArrayList<>();
		Map<String, Integer> at = new HashMap<>();
		for (JsonElement e : read("geo/" + id + ".geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
			JsonObject b = e.getAsJsonObject();
			List<Cube> cubes = new ArrayList<>();
			if (b.has("cubes")) {
				for (JsonElement q : b.getAsJsonArray("cubes")) {
					JsonObject c = q.getAsJsonObject();
					Vector3f size = vec(c.get("size")), o = vec(c.get("origin"));
					cubes.add(new Cube(new Vector3f(-o.x - size.x, o.y, o.z), size, matrix(mirror(vec(c.get("pivot"))), angles(vec(c.get("rotation"))), new Vector3f(), new Vector3f(1))));
				}
			}
			at.put(b.get("name").getAsString(), list.size());
			list.add(new Bone(b.get("name").getAsString(), b.has("parent") ? at.get(b.get("parent").getAsString()) : -1, mirror(vec(b.get("pivot"))), angles(vec(b.get("rotation"))), cubes));
		}
		Map<String, Clip> read = new HashMap<>();
		String[] channels = { "rotation", "position", "scale" };
		for (var a : read("animations/" + id + ".animation.json").getAsJsonObject("animations").entrySet()) {
			JsonObject o = a.getValue().getAsJsonObject();
			float[][][][] keys = new float[list.size()][3][][];
			for (var b : o.getAsJsonObject("bones").entrySet()) {
				for (int c = 0; c < 3; c++) {
					JsonElement ch = b.getValue().getAsJsonObject().get(channels[c]);
					if (ch != null && at.containsKey(b.getKey())) {
						keys[at.get(b.getKey())][c] = keys(ch, c);
					}
				}
			}
			read.put(a.getKey().substring(a.getKey().lastIndexOf('.') + 1), new Clip(o.get("animation_length").getAsFloat() * 20, keys));
		}
		List<Cell> found = new ArrayList<>();
		for (Group g : groups) {
			if (g.bones.contains("#")) {
				cut(list, at, g.bones.replace('#', 'r'), g.cell, found);
				cut(list, at, g.bones.replace('#', 'l'), g.cell, found);
			} else {
				cut(list, at, g.bones, g.cell, found);
			}
		}
		bones = list;
		index = at;
		clips = read;
		cells = found;
	}

	private JsonObject read(String path) {
		try (Reader r = new InputStreamReader(BodyRig.class.getResourceAsStream("/assets/projecthero/" + path), StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(r).getAsJsonObject();
		} catch (Exception e) {
			throw new IllegalStateException("The fighters' " + path, e);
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
			e.getAsJsonObject().entrySet().forEach(k -> all.put(Float.parseFloat(k.getKey()) * 20, vec(k.getValue().isJsonObject() ? k.getValue().getAsJsonObject().get("vector") : k.getValue())));
		}
		float[][] out = new float[all.size()][];
		int i = 0;
		for (var k : all.entrySet()) {
			Vector3f v = channel == 0 ? angles(k.getValue()) : channel == 1 ? mirror(k.getValue()) : k.getValue();
			out[i++] = new float[] { k.getKey(), v.x, v.y, v.z };
		}
		return out;
	}

	static Matrix4f matrix(Vector3f pivot, Vector3f rot, Vector3f move, Vector3f scale) {
		return new Matrix4f().translate(pivot.x + move.x, pivot.y + move.y, pivot.z + move.z).rotateZ(rot.z).rotateY(rot.y).rotateX(rot.x).scale(scale).translate(-pivot.x, -pivot.y, -pivot.z);
	}

	private static void cut(List<Bone> list, Map<String, Integer> index, String names, float size, List<Cell> out) {
		List<Point> all = new ArrayList<>();
		for (String name : names.split(" ")) {
			int b = index.get(name);
			for (Cube c : list.get(b).cubes) {
				for (Vector3f p : surface(c, STEP)) {
					all.add(new Point(b, p));
				}
			}
		}
		Vector3f lo = new Vector3f(Float.MAX_VALUE), hi = new Vector3f(-Float.MAX_VALUE);
		all.forEach(p -> {
			lo.min(p.at);
			hi.max(p.at);
		});
		int[] n = new int[3];
		for (int i = 0; i < 3; i++) {
			n[i] = Math.max(1, Math.round((hi.get(i) - lo.get(i)) / size));
		}
		Map<Integer, List<Point>> grid = new TreeMap<>();
		for (Point p : all) {
			// a point near a seam belongs to the cells on both sides of it, so no swing slips between two boxes
			Set<Integer> in = new LinkedHashSet<>();
			for (int corner = 0; corner < 8; corner++) {
				int key = 0;
				for (int i = 0; i < 3; i++) {
					float at = p.at.get(i) + ((corner >> i & 1) == 0 ? -STEP / 2 : STEP / 2);
					key = key * 64 + Mth.clamp((int) ((at - lo.get(i)) / (hi.get(i) - lo.get(i)) * n[i]), 0, n[i] - 1);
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
				for (int i = 0; i < 60; i++) {
					float y = 1 - 2 * (i + 0.5f) / 60, r = Mth.sqrt(1 - y * y), a = i * 2.39996f;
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
			out.add(new Cell(names.split(" ")[0], List.copyOf(keep)));
		}
	}

	static List<Vector3f> surface(Cube c, float step) {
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
}
