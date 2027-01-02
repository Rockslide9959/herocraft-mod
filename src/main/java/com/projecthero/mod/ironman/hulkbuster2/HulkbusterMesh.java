package com.projecthero.mod.ironman.hulkbuster2;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * v0.18.12 Hulkbuster V2, the new body (the user's own design): every plate of it, baked by {@code scratchpad/v01812/hb2/export.js}.
 *
 * <p>One unit is a pixel of a player's model at the suit's size, y up from the soles; it faces -z and its right hand is at -x. A piece's corners are
 * where they are on the suit standing at rest, so a piece that is home needs no move of its own, only its bone's.
 */
public final class HulkbusterMesh {
	/** Blocks to a unit: the worn suit is a player (15/16) at twice the size. */
	public static final float UNIT = 0.9375f / 16f * 2f;

	/** A joint: whose child it is (-1 = nobody's) and where it turns, on the standing suit. */
	public record Bone(String name, int parent, float[] pivot) {
	}

	/** A plate: the bone that carries it, which of the six parts ({@link HulkbusterPlates}) it belongs to, its middle. */
	public record Piece(String name, int bone, int part, float[] mid) {
	}

	/** {@code pos} four corners, {@code uv} theirs (0..1); {@code lamp}: some of it shines. */
	public record Quad(int piece, boolean lamp, float[] pos, float[] normal, float[] uv) {
	}

	public final List<Bone> bones = new ArrayList<>();
	public final List<Piece> pieces = new ArrayList<>();
	/** By piece. */
	public final List<Quad> quads = new ArrayList<>();
	public final int root, hips, torso, head, paulR, paulL, armR, armL, foreR, foreL, fistR, fistL, thighR, thighL, shinR, shinL, footR, footL;

	private static HulkbusterMesh mesh;

	public static synchronized HulkbusterMesh get() {
		if (mesh == null) {
			mesh = new HulkbusterMesh();
		}
		return mesh;
	}

	static JsonObject read(String file) {
		try (InputStream in = HulkbusterMesh.class.getResourceAsStream("/assets/projecthero/hulkbuster_2/" + file)) {
			return JsonParser.parseReader(new InputStreamReader(java.util.Objects.requireNonNull(in, file), StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new IllegalStateException("Could not read " + file, e);
		}
	}

	static float[] floats(JsonArray a, int from, int n) {
		float[] out = new float[n];
		for (int i = 0; i < n; i++) {
			out[i] = a.get(from + i).getAsFloat();
		}
		return out;
	}

	private HulkbusterMesh() {
		JsonObject o = read("mesh.json");
		for (JsonElement e : o.getAsJsonArray("bones")) {
			JsonObject b = e.getAsJsonObject();
			bones.add(new Bone(b.get("n").getAsString(), b.get("p").getAsInt(), floats(b.getAsJsonArray("v"), 0, 3)));
		}
		for (JsonElement e : o.getAsJsonArray("pieces")) {
			JsonObject p = e.getAsJsonObject();
			pieces.add(new Piece(p.get("n").getAsString(), p.get("b").getAsInt(), p.get("part").getAsInt(), floats(p.getAsJsonArray("c"), 0, 3)));
		}
		for (JsonElement e : o.getAsJsonArray("quads")) {
			JsonArray a = e.getAsJsonArray();
			quads.add(new Quad(a.get(0).getAsInt(), a.get(1).getAsInt() != 0, floats(a, 2, 12), floats(a, 14, 3), floats(a, 17, 8)));
		}
		root = bone("root");
		hips = bone("hips");
		torso = bone("torso");
		head = bone("head");
		paulR = bone("pauld_r");
		paulL = bone("pauld_l");
		armR = bone("arm_r");
		armL = bone("arm_l");
		foreR = bone("fore_r");
		foreL = bone("fore_l");
		fistR = bone("fist_r");
		fistL = bone("fist_l");
		thighR = bone("thigh_r");
		thighL = bone("thigh_l");
		shinR = bone("shin_r");
		shinL = bone("shin_l");
		footR = bone("foot_r");
		footL = bone("foot_l");
	}

	public int bone(String name) {
		for (int i = 0; i < bones.size(); i++) {
			if (bones.get(i).name().equals(name)) {
				return i;
			}
		}
		throw new IllegalArgumentException("no bone " + name);
	}

	public int piece(String name) {
		for (int i = 0; i < pieces.size(); i++) {
			if (pieces.get(i).name().equals(name)) {
				return i;
			}
		}
		throw new IllegalArgumentException("no piece " + name);
	}

	/** One flag a piece. */
	public boolean[] which(Predicate<Piece> p) {
		boolean[] out = new boolean[pieces.size()];
		for (int i = 0; i < out.length; i++) {
			out[i] = p.test(pieces.get(i));
		}
		return out;
	}

	/** The suit itself: not the dark frame that only shows where a part is off ({@code core_*}), nor the boom of its suit-up. */
	public static boolean plate(Piece p) {
		return !p.name().startsWith("core_") && !tool(p);
	}

	/** The boom that lifts the pilot in. */
	public static boolean tool(Piece p) {
		return p.name().startsWith("boom") || p.name().startsWith("cla");
	}
}
