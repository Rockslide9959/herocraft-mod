package com.projecthero.mod.client.ironman.hulkbuster2;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * v0.18.11 Hulkbuster V2: a repair on the worn suit, baked by {@code scratchpad/v01812/hb2/repair.js} -- the pod, its jointed arms, the
 * machinery behind the plates, and where the wrecked pieces ({@code old_*}) and the new ones ({@code new_*}) of {@link HulkbusterMesh} are against the
 * standing suit. Everything is in the suit's own space (units, y up, faces -z).
 */
final class HulkbusterRepairClip {
	/** A bone's stretch of being there: place xyz and turn (quaternion), each as time/value pairs. */
	private record Span(float from, float to, float[][] channels) {
	}

	/** Sparks: when, where, how many, blue-white or orange. */
	record Burst(float at, float x, float y, float z, int count, boolean cold) {
	}

	private record Quad(int bone, int flags, float[] pos, float[] normal, float[] uv) {
	}

	final float length;
	final List<String> bones = new ArrayList<>();
	private final List<Span[]> tracks = new ArrayList<>();
	private final List<Quad> quads = new ArrayList<>();
	final List<Burst> bursts = new ArrayList<>();
	private final List<float[]> seams = new ArrayList<>();
	private static final int[] NONE = {};
	private final java.util.Map<String, int[]> pieces = new java.util.HashMap<>();
	private final java.util.Map<String, Float> beats = new java.util.HashMap<>();
	/** By part ({@link HulkbusterPlates}' numbers). */
	private static final String[] FILES = { "head", "chest", "arm_l", "arm_r", "leg_l", "leg_r" };
	private static final @Nullable HulkbusterRepairClip[] CLIPS = new HulkbusterRepairClip[FILES.length];
	/** The plates it changes, and when each wrecked one is let go. */
	final List<String> plates = new ArrayList<>();
	final List<Float> letGo = new ArrayList<>();
	/** Out of the worked side of the suit. */
	final float[] out;

	static HulkbusterRepairClip of(int part) {
		if (CLIPS[part] == null) {
			CLIPS[part] = new HulkbusterRepairClip("repair_" + FILES[part] + ".json");
		}
		return CLIPS[part];
	}

	private HulkbusterRepairClip(String file) {
		JsonObject o;
		try (InputStream in = HulkbusterRepairClip.class.getResourceAsStream("/assets/projecthero/hulkbuster_2/" + file)) {
			o = JsonParser.parseReader(new InputStreamReader(java.util.Objects.requireNonNull(in, file), StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new IllegalStateException("Could not read " + file, e);
		}
		length = o.get("len").getAsFloat();
		o.getAsJsonObject("beats").entrySet().forEach(e -> beats.put(e.getKey(), e.getValue().getAsFloat()));
		o.getAsJsonArray("seams").forEach(e -> seams.add(floats(e.getAsJsonArray(), 0, 6)));
		out = floats(o.getAsJsonArray("out"), 0, 3);
		o.getAsJsonObject("drops").entrySet().forEach(e -> {
			plates.add(e.getKey());
			letGo.add(e.getValue().getAsJsonArray().get(1).getAsFloat());
		});
		for (JsonElement e : o.getAsJsonArray("bursts")) {
			float[] b = floats(e.getAsJsonArray(), 0, 6);
			bursts.add(new Burst(b[0], b[1], b[2], b[3], Math.round(b[4]), b[5] > 0f));
		}
		o.getAsJsonObject("plates").entrySet().forEach(e -> {
			JsonArray a = e.getValue().getAsJsonArray();
			int[] l = new int[a.size()];
			for (int i = 0; i < l.length; i++) {
				l[i] = a.get(i).getAsInt();
			}
			pieces.put(e.getKey(), l);
		});
		o.getAsJsonArray("bones").forEach(e -> bones.add(e.getAsString()));
		for (JsonElement e : o.getAsJsonArray("tracks")) {
			JsonArray list = e.getAsJsonArray();
			Span[] spans = new Span[list.size()];
			for (int i = 0; i < spans.length; i++) {
				JsonArray s = list.get(i).getAsJsonArray();
				float[][] ch = new float[7][];
				for (int k = 0; k < 7; k++) {
					JsonArray a = s.get(2 + k).getAsJsonArray();
					ch[k] = floats(a, 0, a.size());
				}
				spans[i] = new Span(s.get(0).getAsFloat(), s.get(1).getAsFloat(), ch);
			}
			tracks.add(spans);
		}
		for (JsonElement e : o.getAsJsonArray("quads")) {
			JsonArray a = e.getAsJsonArray();
			quads.add(new Quad(a.get(0).getAsInt(), a.get(1).getAsInt(), floats(a, 2, 12), floats(a, 14, 3), floats(a, 17, 8)));
		}
	}

	private static float[] floats(JsonArray a, int from, int n) {
		float[] out = new float[n];
		for (int i = 0; i < n; i++) {
			out[i] = a.get(from + i).getAsFloat();
		}
		return out;
	}

	/** The pieces of the suit a bone carries ({@code old_} or {@code new_} and its name), or none. */
	int[] carried(String bone) {
		return bone.startsWith("old_") || bone.startsWith("new_") ? pieces.getOrDefault(bone.substring(4), NONE) : NONE;
	}

	/** Every piece this clip draws instead of the worn suit. */
	boolean[] own() {
		boolean[] out = new boolean[com.projecthero.mod.ironman.hulkbuster2.HulkbusterMesh.get().pieces.size()];
		pieces.values().forEach(l -> {
			for (int i : l) {
				out[i] = true;
			}
		});
		return out;
	}

	float beat(String name) {
		return beats.get(name);
	}

	/** Where the weld is, {@code k} 0..1 along the seams. */
	float[] weld(float k) {
		float all = 0f;
		for (float[] s : seams) {
			all += Math.abs(s[3] - s[0]) + Math.abs(s[4] - s[1]);
		}
		float left = Math.min(1f, Math.max(0f, k)) * all;
		for (float[] s : seams) {
			float l = Math.abs(s[3] - s[0]) + Math.abs(s[4] - s[1]);
			if (left <= l) {
				return new float[] { s[0] + (s[3] - s[0]) * left / l, s[1] + (s[4] - s[1]) * left / l, s[2] };
			}
			left -= l;
		}
		float[] s = seams.get(seams.size() - 1);
		return new float[] { s[3], s[4], s[5] };
	}

	/** Every bone at {@code t} on a chest at {@code base}; null = not there. */
	Matrix4f[] at(float t, Matrix4f base) {
		Matrix4f[] out = new Matrix4f[bones.size()];
		float[] v = new float[7];
		for (int i = 0; i < out.length; i++) {
			for (Span s : tracks.get(i)) {
				if (t >= s.from && t <= s.to) {
					for (int k = 0; k < 7; k++) {
						v[k] = value(s.channels[k], t);
					}
					out[i] = new Matrix4f(base).translate(v[0], v[1], v[2]).rotate(new Quaternionf(v[3], v[4], v[5], v[6]).normalize());
					break;
				}
			}
		}
		return out;
	}

	private static float value(float[] k, float t) {
		int n = k.length;
		if (t <= k[0]) {
			return k[1];
		}
		for (int i = 2; i < n; i += 2) {
			if (t < k[i]) {
				return k[i - 1] + (k[i + 1] - k[i - 1]) * (t - k[i - 2]) / (k[i] - k[i - 2]);
			}
		}
		return k[n - 1];
	}

	/** Which faces a pass draws and how brightly (0..1; 0 = leave out). */
	interface Pick {
		float of(String bone);
	}

	void draw(Matrix4f[] at, VertexConsumer vc, int light, Pick pick) {
		Matrix3f[] turn = new Matrix3f[at.length];
		Vector3f v = new Vector3f(), n = new Vector3f();
		for (Quad q : quads) {
			Matrix4f m = at[q.bone];
			float k = m == null ? 0f : pick.of(bones.get(q.bone));
			if (k <= 0.01f) {
				continue;
			}
			if (turn[q.bone] == null) {
				turn[q.bone] = new Matrix3f(m).invert().transpose();
			}
			turn[q.bone].transform(n.set(q.normal[0], q.normal[1], q.normal[2])).normalize();
			if ((q.flags & 2) == 0 && m.transformPosition(q.pos[0], q.pos[1], q.pos[2], v).dot(n) > 0f) {
				continue; // a closed box: its far side is never seen
			}
			int c = Math.round(255f * Math.min(1f, k));
			for (int j = 0; j < 4; j++) {
				m.transformPosition(q.pos[j * 3], q.pos[j * 3 + 1], q.pos[j * 3 + 2], v);
				vc.addVertex(v.x, v.y, v.z).setColor(c, c, c, 255).setUv(q.uv[j * 2], q.uv[j * 2 + 1])
						.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(n.x, n.y, n.z);
			}
		}
	}
}
