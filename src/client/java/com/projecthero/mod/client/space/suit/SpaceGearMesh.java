package com.projecthero.mod.client.space.suit;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.texture.OverlayTexture;

import org.joml.Vector3f;

/**
 * v0.18.2: a mesh of free quads from {@code assets/projecthero/space_gear/<name>.json} (written by
 * {@code scratchpad/space_gear_v0182}): per "part/layer", 4 x (x, y, z, u, v) a quad, in model pixels with y down.
 */
public final class SpaceGearMesh {
	/** x, y, z, u, v, nx, ny, nz a vertex. */
	public static final int STRIDE = 8;
	private final Map<String, float[]> groups = new HashMap<>(), narrow = new HashMap<>();

	public SpaceGearMesh(String name) {
		try (Reader in = new InputStreamReader(SpaceGearMesh.class.getResourceAsStream("/assets/projecthero/space_gear/" + name + ".json"), StandardCharsets.UTF_8)) {
			for (Map.Entry<String, JsonElement> e : JsonParser.parseReader(in).getAsJsonObject().entrySet()) {
				groups.put(e.getKey(), vertices(e.getValue().getAsJsonArray()));
			}
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	private static float[] vertices(JsonArray a) {
		int quads = a.size() / 20;
		float[] out = new float[quads * 4 * STRIDE];
		for (int q = 0; q < quads; q++) {
			Vector3f[] p = new Vector3f[4];
			for (int i = 0; i < 4; i++) {
				int o = q * 20 + i * 5;
				p[i] = new Vector3f(a.get(o).getAsFloat(), a.get(o + 1).getAsFloat(), a.get(o + 2).getAsFloat()).div(16f);
			}
			Vector3f n = new Vector3f(p[2]).sub(p[0]).cross(new Vector3f(p[1]).sub(p[3]));
			if (n.lengthSquared() > 1e-12f) {
				n.normalize();
			}
			for (int i = 0; i < 4; i++) {
				int o = (q * 4 + i) * STRIDE, s = q * 20 + i * 5;
				out[o] = p[i].x;
				out[o + 1] = p[i].y;
				out[o + 2] = p[i].z;
				out[o + 3] = a.get(s + 3).getAsFloat();
				out[o + 4] = a.get(s + 4).getAsFloat();
				out[o + 5] = n.x;
				out[o + 6] = n.y;
				out[o + 7] = n.z;
			}
		}
		return out;
	}

	/** v0.18.11: a group's faces as they are drawn ({@link #STRIDE} floats a corner), or null. Not to be changed. */
	public float[] faces(String group) {
		return groups.get(group);
	}

	/** The same squeezed to {@code k} of their width and moved by {@code x}. */
	public float[] faces(String group, float k, float x) {
		return narrow.computeIfAbsent(group, g -> {
			float[] v = groups.get(g) == null ? null : groups.get(g).clone();
			for (int o = 0; v != null && o < v.length; o += STRIDE) {
				v[o] = v[o] * k + x;
			}
			return v;
		});
	}

	public void render(String group, PoseStack pose, VertexConsumer out, int light) {
		render(group, pose, out, light, -1);
	}

	public void render(String group, PoseStack pose, VertexConsumer out, int light, int colour) {
		float[] v = groups.get(group);
		if (v == null) {
			return;
		}
		PoseStack.Pose p = pose.last();
		for (int o = 0; o < v.length; o += STRIDE) {
			out.addVertex(p, v[o], v[o + 1], v[o + 2]).setColor(colour).setUv(v[o + 3], v[o + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
					.setNormal(p, v[o + 5], v[o + 6], v[o + 7]);
		}
	}
}
