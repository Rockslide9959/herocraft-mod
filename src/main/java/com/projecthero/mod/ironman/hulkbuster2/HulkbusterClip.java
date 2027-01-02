package com.projecthero.mod.ironman.hulkbuster2;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * v0.18.12 Hulkbuster V2: one of its two suit-ups, baked from the approved films by {@code scratchpad/v01812/hb2/export.js}: on the ground (built behind
 * the pilot, who is lifted in) and in the air (every part circles in to them). Coming off is the same one backwards.
 *
 * <p>Times are the film's own ticks ({@link #rate} of them to a game tick). Everything is in {@link HulkbusterMesh}'s space, standing where the pilot
 * stood when it began. A piece is its bone's place, and while it is still on its way its own flight on top of that.
 */
public final class HulkbusterClip {
	public static final float UNIT = HulkbusterMesh.UNIT;
	/** The pilot's parts, in the order of {@link Frame#pilot}. */
	public static final String[] PILOT = { "head", "body", "arm_r", "arm_l", "leg_r", "leg_l" };

	/** Something meets the suit or the ground: {@code kind} slam, step, stamp, dock or clank. */
	public record Hit(float at, int piece, float power, String kind) {
	}

	/** A sound: which ({@code HulkbusterSounds}), from which piece. */
	public record Cue(float at, String slot, int piece, float volume) {
	}

	/** A piece that leaves a trail of fire from {@code from} to {@code to}. */
	public record Trail(int piece, float from, float to) {
	}

	/** A flight: seven channels (place, turn), an eighth stretches it along its own z. */
	private record Move(float from, float to, float[][] channels) {
	}

	/** One moment. */
	public static final class Frame {
		public float t;
		/** The suit's joints. */
		public Matrix4f[] bones;
		/** Every piece; null = not there yet. */
		public Matrix4f[] pieces;
		public Matrix4f[] pilot;
		/** How big the pilot's head is drawn: it has to fit the helmet. */
		public float pilotHead;
		/** The faceplate is shut: nobody is seen inside. */
		public boolean closed;
	}

	public final HulkbusterMesh mesh = HulkbusterMesh.get();
	/** Film ticks to a game tick, its length, and how far behind the pilot (units) it is built. */
	public final float rate, length, behind;
	public final List<Hit> hits = new ArrayList<>();
	public final List<Cue> cues = new ArrayList<>();
	public final List<Trail> trails = new ArrayList<>();
	/** Time, degrees to the right, degrees down, how much of the view: where the pilot's eyes are led. */
	public final float[][] glances;
	/** Time / length pairs: the flames under its back and its soles. */
	private final float[] jets, soles;
	private final float[] lamps;
	private final float[] headSize;
	private final float[][][] bones, pilot;
	private final Move[] moves;
	private final int[] of;
	private final Map<Integer, Move> tools = new HashMap<>();
	private final Map<String, Float> beats = new HashMap<>();

	private static HulkbusterClip ground, air;

	/** The one on the ground; {@link #of} for either. */
	public static HulkbusterClip get() {
		return of(false);
	}

	public static synchronized HulkbusterClip of(boolean inAir) {
		if (ground == null) {
			ground = new HulkbusterClip("ground.json");
			air = new HulkbusterClip("air.json");
		}
		return inAir ? air : ground;
	}

	private HulkbusterClip(String file) {
		JsonObject o = HulkbusterMesh.read(file);
		rate = o.get("rate").getAsFloat();
		length = o.get("len").getAsFloat();
		behind = o.get("behind").getAsFloat();
		o.getAsJsonObject("beats").entrySet().forEach(e -> beats.put(e.getKey(), e.getValue().getAsFloat()));
		for (JsonElement e : o.getAsJsonArray("hits")) {
			JsonArray a = e.getAsJsonArray();
			hits.add(new Hit(a.get(0).getAsFloat(), a.get(1).getAsInt(), a.get(2).getAsFloat(), a.get(3).getAsString()));
		}
		for (JsonElement e : o.getAsJsonArray("cues")) {
			JsonArray a = e.getAsJsonArray();
			cues.add(new Cue(a.get(0).getAsFloat(), a.get(1).getAsString(), a.get(2).getAsInt(), a.get(3).getAsFloat()));
		}
		for (JsonElement e : o.getAsJsonArray("trails")) {
			JsonArray a = e.getAsJsonArray();
			trails.add(new Trail(a.get(0).getAsInt(), a.get(1).getAsFloat(), a.get(2).getAsFloat()));
		}
		glances = channels(o.getAsJsonArray("glance"));
		jets = all(o.getAsJsonArray("jets"));
		soles = all(o.getAsJsonArray("soles"));
		lamps = all(o.getAsJsonArray("lamps"));
		headSize = all(o.getAsJsonArray("head"));
		JsonArray b = o.getAsJsonArray("bones");
		bones = new float[b.size()][][];
		for (int i = 0; i < bones.length; i++) {
			bones[i] = channels(b.get(i).getAsJsonArray());
		}
		pilot = new float[PILOT.length][][];
		for (int i = 0; i < pilot.length; i++) {
			pilot[i] = channels(o.getAsJsonObject("pilot").getAsJsonArray(PILOT[i]));
		}
		JsonArray m = o.getAsJsonArray("moves");
		moves = new Move[m.size()];
		for (int i = 0; i < moves.length; i++) {
			JsonArray a = m.get(i).getAsJsonArray();
			moves[i] = new Move(a.get(0).getAsFloat(), a.get(1).getAsFloat(), channels(a.get(2).getAsJsonArray()));
		}
		JsonArray f = o.getAsJsonArray("of");
		of = new int[f.size()];
		for (int i = 0; i < of.length; i++) {
			of[i] = f.get(i).getAsInt();
		}
		for (JsonElement e : o.getAsJsonArray("extra")) {
			JsonArray a = e.getAsJsonArray();
			tools.put(a.get(0).getAsInt(), new Move(a.get(1).getAsFloat(), a.get(2).getAsFloat(), channels(a.get(3).getAsJsonArray())));
		}
	}

	static float[] all(JsonArray a) {
		return HulkbusterMesh.floats(a, 0, a.size());
	}

	static float[][] channels(JsonArray a) {
		float[][] out = new float[a.size()][];
		for (int i = 0; i < out.length; i++) {
			out[i] = all(a.get(i).getAsJsonArray());
		}
		return out;
	}

	public float beat(String name) {
		return beats.get(name);
	}

	/** Game ticks it takes, undisturbed. */
	public int ticks() {
		return (int) Math.ceil(length / rate);
	}

	/** How high over the soles the seated pilot's feet are, units. */
	public float seat() {
		Vector3f v = new Vector3f();
		new Matrix4f().set(matrix(pilot[1], length, new Matrix4f())).transformPosition(0f, 0f, 0f, v);
		return v.y;
	}

	// ------------------------------------------------------------------ playing

	/** time, value, time, value ...: held at both ends, straight in between. */
	public static float value(float[] k, float t) {
		int n = k.length / 2, lo = 0, hi = n - 1;
		if (t <= k[0]) {
			return k[1];
		}
		if (t >= k[hi * 2]) {
			return k[hi * 2 + 1];
		}
		while (hi - lo > 1) {
			int mid = lo + hi >>> 1;
			if (k[mid * 2] <= t) {
				lo = mid;
			} else {
				hi = mid;
			}
		}
		float a = k[lo * 2], b = k[hi * 2];
		return k[lo * 2 + 1] + (k[hi * 2 + 1] - k[lo * 2 + 1]) * (t - a) / (b - a);
	}

	/** Seven (or eight) channels at {@code t}. */
	public static Matrix4f matrix(float[][] c, float t, Matrix4f out) {
		out.translation(value(c[0], t), value(c[1], t), value(c[2], t));
		out.rotate(new Quaternionf(value(c[3], t), value(c[4], t), value(c[5], t), value(c[6], t)).normalize());
		return c.length > 7 ? out.scale(1f, 1f, value(c[7], t)) : out;
	}

	public Frame play(float t) {
		Frame f = new Frame();
		f.t = t;
		f.bones = new Matrix4f[bones.length];
		for (int i = 0; i < bones.length; i++) {
			f.bones[i] = matrix(bones[i], t, new Matrix4f());
		}
		f.pilot = new Matrix4f[pilot.length];
		for (int i = 0; i < pilot.length; i++) {
			f.pilot[i] = matrix(pilot[i], t, new Matrix4f());
		}
		f.pilotHead = value(headSize, t);
		f.closed = t >= beat("shut");
		place(f);
		return f;
	}

	/** Puts every piece of {@code f} where its joints are (again, once those were moved). */
	public void place(Frame f) {
		f.pieces = new Matrix4f[mesh.pieces.size()];
		Matrix4f[] flown = new Matrix4f[moves.length];
		for (int i = 0; i < f.pieces.length; i++) {
			Move tool = tools.get(i);
			if (tool != null && f.t >= tool.from && f.t <= tool.to) {
				f.pieces[i] = matrix(tool.channels, f.t, new Matrix4f());
			}
			int k = of[i];
			if (k < 0 || f.t < moves[k].from) {
				continue;
			}
			Matrix4f m = new Matrix4f(f.bones[mesh.pieces.get(i).bone()]);
			if (f.t < moves[k].to) {
				if (flown[k] == null) {
					flown[k] = matrix(moves[k].channels, f.t, new Matrix4f());
				}
				m.mul(flown[k]);
			}
			f.pieces[i] = m;
		}
	}

	/** Pieces that fly as one have the same number; -1 = it never flies. */
	public int flight(int piece) {
		return of[piece];
	}

	/** Is this piece still on its way? */
	public boolean flying(int piece, float t) {
		return of[piece] >= 0 && t < moves[of[piece]].to;
	}

	/** The middle of a piece, or null while it is not there. */
	public float[] joint(Frame f, int piece) {
		return f.pieces[piece] == null ? null : apply(f.pieces[piece], mesh.pieces.get(piece).mid());
	}

	public static float[] apply(Matrix4f m, float... p) {
		Vector3f v = m.transformPosition(p[0], p[1], p[2], new Vector3f());
		return new float[] { v.x, v.y, v.z };
	}

	/** Where the pilot looks out of: two pixels of their own in front of the middle of their head. */
	public float[] pilotEyes(Frame f) {
		return apply(f.pilot[0], 0f, 13.6f, -2f); // (a pixel of theirs is half a unit)
	}

	/** Does this piece's light burn yet? */
	public boolean lit(int piece, float t) {
		float eyes = beat("eyes");
		return t >= lamps[piece] && !(lamps[piece] == eyes && t > eyes + 1f && t < eyes + 2f); // the eyes blink once
	}

	public float jet(float t) {
		return value(jets, t);
	}

	public float sole(float t) {
		return value(soles, t);
	}
}
