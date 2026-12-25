package com.projecthero.mod.ironman.hulkbuster2;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * v0.18.11 Hulkbuster V2: the suit-up, exactly as the approved preview plays it -- the baked mesh and clips
 * ({@code assets/projecthero/hulkbuster_2/}, written by {@code scratchpad/v01811/hb2/export.js}) and the maths that turns a clip
 * time into one matrix per bone. Pure numbers (no client classes), so the gametests can play it too.
 *
 * <p>Space: suit units, y up, the suit faces -z and its right hand is at -x ({@link #UNIT} blocks each; 32 = the suit's height).
 */
public final class HulkbusterClip {
	/** Blocks per suit unit: a vanilla player pixel (0.9375 / 16) at twice the size. */
	public static final float UNIT = 0.9375f / 16f * 2f;
	private static final float RAD = (float) (Math.PI / 180.0);

	/** One bone of the building suit. */
	public record Bone(String name, int parent, float[] pivot) {
	}

	/** {@code flags}: 1 suit skin, 2 outer layer, 4 inside, 8 rim, 16 machinery. */
	public record Quad(int bone, int flags, float[] pos, float[] normal, float[] uv) {
		public boolean skin() {
			return (flags & 1) != 0;
		}

		public boolean over() {
			return (flags & 2) != 0;
		}
	}

	/** A landing piece: when, where, how hard (0..1) and what kind. */
	public record Hit(float at, int bone, float power, String kind) {
	}

	/** A sound: when, its slot, where, how loud. */
	public record Cue(float at, String slot, int bone, float volume) {
	}

	/** A bone's stretch of being there at all, with its nine channels (null = at rest). */
	private record Span(float from, float to, float[][] channels) {
	}

	/** One baked clip. */
	public static final class Track {
		private final Span[][] spans;
		private final float[][] pilot;
		private final float[][] lights;

		private Track(Span[][] spans, float[][] pilot, float[][] lights) {
			this.spans = spans;
			this.pilot = pilot;
			this.lights = lights;
		}
	}

	/** One moment: bone matrices (3x4, row major; null = not there), the pilot's 21 channels and the lights. */
	public static final class Frame {
		public final float[][] bones;
		/** pos 3, rot 3, head 3, right arm 3, left arm 3, right leg 3, left leg 3 (degrees). */
		public final float[] pilot = new float[21];
		/** eyes, reactor, knees, back (0..1). */
		public final float[] lights = new float[4];
		public boolean closed;

		private Frame(int n) {
			bones = new float[n][];
		}
	}

	public final float rate;
	public final float length;
	/** How far behind the pilot the suit is built (units). */
	public final float behind;
	public final List<Bone> bones;
	public final List<Quad> quads;
	public final List<Hit> hits;
	public final List<Cue> cues;
	private final Map<String, Integer> index = new HashMap<>();
	private final Map<String, Float> beats = new HashMap<>();
	private final Track up, upAir, down, downAir;

	private static HulkbusterClip instance;

	/** The baked suit-up (read once from the mod's own files). */
	public static synchronized HulkbusterClip get() {
		if (instance == null) {
			instance = new HulkbusterClip(read("mesh.json"), read("clips.json"));
		}
		return instance;
	}

	private static JsonObject read(String file) {
		try (InputStream in = HulkbusterClip.class.getResourceAsStream("/assets/projecthero/hulkbuster_2/" + file)) {
			if (in == null) {
				throw new IllegalStateException("Missing " + file);
			}
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new IllegalStateException("Could not read " + file, e);
		}
	}

	private HulkbusterClip(JsonObject mesh, JsonObject clips) {
		List<Bone> bs = new ArrayList<>();
		for (JsonElement e : mesh.getAsJsonArray("bones")) {
			JsonObject o = e.getAsJsonObject();
			index.put(o.get("n").getAsString(), bs.size());
			bs.add(new Bone(o.get("n").getAsString(), o.get("p").getAsInt(), floats(o.getAsJsonArray("v"), 0, 3)));
		}
		bones = List.copyOf(bs);
		List<Quad> qs = new ArrayList<>();
		for (JsonElement e : mesh.getAsJsonArray("quads")) {
			JsonArray a = e.getAsJsonArray();
			qs.add(new Quad(a.get(0).getAsInt(), a.get(1).getAsInt(), floats(a, 2, 12), floats(a, 14, 3), floats(a, 17, 8)));
		}
		quads = List.copyOf(qs);
		rate = clips.get("rate").getAsFloat();
		length = clips.get("len").getAsFloat();
		behind = clips.get("z0").getAsFloat();
		clips.getAsJsonObject("beats").entrySet().forEach(e -> beats.put(e.getKey(), e.getValue().getAsFloat()));
		List<Hit> hs = new ArrayList<>();
		for (JsonElement e : clips.getAsJsonArray("hits")) {
			JsonArray a = e.getAsJsonArray();
			hs.add(new Hit(a.get(0).getAsFloat(), bone(a.get(1).getAsString()), a.get(2).getAsFloat(), a.get(3).getAsString()));
		}
		hits = List.copyOf(hs);
		List<Cue> cs = new ArrayList<>();
		for (JsonElement e : clips.getAsJsonArray("sounds")) {
			JsonArray a = e.getAsJsonArray();
			cs.add(new Cue(a.get(0).getAsFloat(), a.get(1).getAsString(), bone(a.get(2).getAsString()), a.get(3).getAsFloat()));
		}
		cues = List.copyOf(cs);
		up = track(clips.getAsJsonObject("up"));
		upAir = track(clips.getAsJsonObject("up_air"));
		down = track(clips.getAsJsonObject("down"));
		downAir = track(clips.getAsJsonObject("down_air"));
	}

	private Track track(JsonObject o) {
		JsonObject tracks = o.getAsJsonObject("tracks");
		Span[][] spans = new Span[bones.size()][];
		for (int i = 0; i < spans.length; i++) {
			JsonArray list = tracks.getAsJsonArray(bones.get(i).name());
			spans[i] = new Span[list.size()];
			for (int k = 0; k < spans[i].length; k++) {
				JsonArray s = list.get(k).getAsJsonArray();
				float[][] ch = new float[9][];
				s.get(2).getAsJsonObject().entrySet().forEach(e -> ch[Integer.parseInt(e.getKey())] = all(e.getValue().getAsJsonArray()));
				spans[i][k] = new Span(s.get(0).getAsFloat(), s.get(1).getAsFloat(), ch);
			}
		}
		return new Track(spans, keys(o.getAsJsonArray("pilot")), keys(o.getAsJsonArray("lights")));
	}

	private static float[][] keys(JsonArray a) {
		float[][] out = new float[a.size()][];
		for (int i = 0; i < out.length; i++) {
			out[i] = all(a.get(i).getAsJsonArray());
		}
		return out;
	}

	private static float[] all(JsonArray a) {
		return floats(a, 0, a.size());
	}

	private static float[] floats(JsonArray a, int from, int n) {
		float[] out = new float[n];
		for (int i = 0; i < n; i++) {
			out[i] = a.get(from + i).getAsFloat();
		}
		return out;
	}

	public int bone(String name) {
		Integer i = index.get(name);
		if (i == null) {
			throw new IllegalArgumentException("No bone " + name);
		}
		return i;
	}

	/** The clip time of a named moment ({@code visor}, {@code eyes}, {@code stamp}...). */
	public float beat(String name) {
		return beats.get(name);
	}

	public Track track(boolean goingUp, boolean air) {
		return goingUp ? air ? upAir : up : air ? downAir : down;
	}

	/** Real ticks the whole suit-up takes at normal speed. */
	public int ticks() {
		return Math.round(length / rate);
	}

	// ------------------------------------------------------------------ playing it

	private static float at(float[] k, float t) {
		if (t <= k[0]) {
			return k[1];
		}
		int n = k.length;
		if (t >= k[n - 2]) {
			return k[n - 1];
		}
		int lo = 0, hi = n / 2 - 1;
		while (hi - lo > 1) {
			int mid = lo + hi >>> 1;
			if (k[mid * 2] < t) {
				lo = mid;
			} else {
				hi = mid;
			}
		}
		return k[lo * 2 + 1] + (k[hi * 2 + 1] - k[lo * 2 + 1]) * (t - k[lo * 2]) / (k[hi * 2] - k[lo * 2]);
	}

	/** The preview's own rotation: +x tips the top forward, -90 on a limb raises it to the front, +z swings a right arm out. */
	public static float[] rotation(float rx, float ry, float rz) {
		double x = -rx * RAD, y = -ry * RAD, z = rz * RAD;
		double cx = Math.cos(x), sx = Math.sin(x), cy = Math.cos(y), sy = Math.sin(y), cz = Math.cos(z), sz = Math.sin(z);
		// mirror * Rz * Ry * Rx * mirror
		return new float[] {
				(float) (cz * cy), (float) -(cz * sy * sx - sz * cx), (float) -(cz * sy * cx + sz * sx),
				(float) -(sz * cy), (float) (sz * sy * sx + cz * cx), (float) (sz * sy * cx - cz * sx),
				(float) sy, (float) (cy * sx), (float) (cy * cx) };
	}

	/** a * b for two 3x4 matrices. */
	public static float[] mul(float[] a, float[] b) {
		float[] o = new float[12];
		for (int r = 0; r < 3; r++) {
			for (int c = 0; c < 4; c++) {
				o[r * 4 + c] = a[r * 4] * b[c] + a[r * 4 + 1] * b[4 + c] + a[r * 4 + 2] * b[8 + c] + (c == 3 ? a[r * 4 + 3] : 0f);
			}
		}
		return o;
	}

	/** Rotation {@code m} (scaled per column) about {@code pivot}, then moved by x y z. */
	public static float[] about(float[] m, float sx, float sy, float sz, float[] pivot, float x, float y, float z) {
		float[] o = new float[12];
		float[] move = { x, y, z };
		for (int r = 0; r < 3; r++) {
			o[r * 4] = m[r * 3] * sx;
			o[r * 4 + 1] = m[r * 3 + 1] * sy;
			o[r * 4 + 2] = m[r * 3 + 2] * sz;
			o[r * 4 + 3] = pivot[r] + move[r] - (o[r * 4] * pivot[0] + o[r * 4 + 1] * pivot[1] + o[r * 4 + 2] * pivot[2]);
		}
		return o;
	}

	public static float[] apply(float[] m, float x, float y, float z) {
		return new float[] { m[0] * x + m[1] * y + m[2] * z + m[3], m[4] * x + m[5] * y + m[6] * z + m[7], m[8] * x + m[9] * y + m[10] * z + m[11] };
	}

	/** Extra turns laid over a bone (degrees, the preview's convention), for the last ticks' hand-over to the worn suit; null = none. */
	public interface Extra {
		float[] of(int bone);
	}

	public Frame play(Track track, float t, Extra extra) {
		Frame f = new Frame(bones.size());
		float[] v = new float[9];
		for (int i = 0; i < f.bones.length; i++) {
			Bone b = bones.get(i);
			Span span = null;
			for (Span s : track.spans[i]) {
				if (t >= s.from && t <= s.to) {
					span = s;
					break;
				}
			}
			if (span == null || b.parent >= 0 && f.bones[b.parent] == null) {
				continue;
			}
			for (int k = 0; k < 9; k++) {
				v[k] = span.channels[k] == null ? k < 6 ? 0f : 1f : at(span.channels[k], t);
			}
			float[] r = rotation(v[3], v[4], v[5]);
			float[] local = about(r, v[6], v[7], v[8], b.pivot, v[0], v[1], v[2]);
			float[] more = extra == null ? null : extra.of(i);
			if (more != null) {
				local = mul(about(rotation(more[0], more[1], more[2]), 1f, 1f, 1f, b.pivot, 0f, 0f, 0f), local);
			}
			f.bones[i] = b.parent < 0 ? local : mul(f.bones[b.parent], local);
		}
		for (int k = 0; k < 21; k++) {
			f.pilot[k] = at(track.pilot[k], t);
		}
		for (int k = 0; k < 4; k++) {
			f.lights[k] = at(track.lights[k], t);
		}
		f.closed = at(track.lights[4], t) > 0.5f;
		return f;
	}

	/** Where a bone's joint is at that moment (units), or null while it isn't there. */
	public float[] joint(Frame f, int bone) {
		float[] p = bones.get(bone).pivot;
		return f.bones[bone] == null ? null : apply(f.bones[bone], p[0], p[1], p[2]);
	}

	/** How high the pilot sits in the shut suit (units). */
	public float seat() {
		return at(track(true, false).pilot[1], length);
	}

	/** The pilot's own frame (they are drawn at half the suit's scale, so in their own pixels * 0.5). */
	public static float[] pilotFrame(Frame f) {
		float[] r = rotation(f.pilot[3], f.pilot[4], f.pilot[5]);
		return about(r, 1f, 1f, 1f, new float[3], f.pilot[0], f.pilot[1], f.pilot[2]);
	}

	/** The pilot's eyes (units). */
	public static float[] pilotEyes(Frame f) {
		return apply(pilotFrame(f), 0f, 1.62f / UNIT, 0f);
	}
}
