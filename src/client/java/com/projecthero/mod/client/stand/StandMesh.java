package com.projecthero.mod.client.stand;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.maxsteel.TurboDraw;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.2 round 2: a smooth, boned mesh ({@code assets/projecthero/stand_mesh/<name>.mesh}, built with its texture by
 * {@code scratchpad/stands_v0182/tusk_models/build.js}) -- Tusk's four Acts and the tea cup. Units are model px, y up, +z the front,
 * +x the figure's left. Set the bones' rotations each frame, then {@link #render}: the textured surface, then a manga ink outline
 * (the same surface pushed out along its normals, inside out, in near-black).
 */
public final class StandMesh {
	private static final int INK = 0xFF1C0818;
	private static final Map<String, StandMesh> CACHE = new HashMap<>();

	/** One bone: its rest pivot and this frame's turn (radians, applied z-y-x) and shift. */
	public static final class Bone {
		final int parent;
		final float px, py, pz;
		final float[] v; // 4 vertices a quad, 8 floats a vertex: position, normal, uv
		final boolean[] line;
		public float x, y, z, dx, dy, dz;
		final Matrix4f m = new Matrix4f();
		final Matrix3f n = new Matrix3f();

		Bone(int parent, float px, float py, float pz, float[] v, boolean[] line) {
			this.parent = parent;
			this.px = px;
			this.py = py;
			this.pz = pz;
			this.v = v;
			this.line = line;
		}

		public Bone rot(float rx, float ry, float rz) {
			x = rx;
			y = ry;
			z = rz;
			return this;
		}

		/** On top of the turn it has. */
		public Bone add(float rx, float ry, float rz) {
			return rot(x + rx, y + ry, z + rz);
		}

		public Bone move(float mx, float my, float mz) {
			dx = mx;
			dy = my;
			dz = mz;
			return this;
		}
	}

	private static final Bone NONE = new Bone(-1, 0f, 0f, 0f, new float[0], new boolean[0]);

	/** A plane in the space it is drawn in (a, b, c, d): whatever is behind it is left out. Null: all of it. */
	public org.joml.Vector4f cut;

	/** {@link #renderPart}: the bones drawn (null: all). */
	private boolean[] only;

	private final ResourceLocation texture;
	/** How far the light is taken to come from all round (the normals lean up by this much): Acts 1 and 4 stay one even pink, with no dark underside. */
	private final float soft;
	private final Bone[] bones;
	private final Map<String, Bone> byName = new HashMap<>();

	private StandMesh(String name) throws IOException {
		soft = name.equals("tusk_act1") || name.equals("tusk_act4") ? 0.6f : 0f;
		texture = ProjectHeroMod.id("textures/entity/stand/" + name + ".png");
		try (DataInputStream in = new DataInputStream(new BufferedInputStream(
				Minecraft.getInstance().getResourceManager().open(ProjectHeroMod.id("stand_mesh/" + name + ".mesh"))))) {
			bones = new Bone[in.readInt()];
			for (int i = 0; i < bones.length; i++) {
				String bone = in.readUTF();
				int parent = in.readInt();
				float px = in.readFloat(), py = in.readFloat(), pz = in.readFloat();
				int quads = in.readInt();
				float[] v = new float[quads * 32];
				boolean[] line = new boolean[quads];
				for (int q = 0, o = 0; q < quads; q++) {
					line[q] = in.readByte() != 0;
					for (int k = 0; k < 4; k++) {
						v[o++] = in.readShort() / 400f;
						v[o++] = in.readShort() / 400f;
						v[o++] = in.readShort() / 400f;
						v[o++] = in.readByte() / 127f;
						v[o++] = in.readByte() / 127f;
						v[o++] = in.readByte() / 127f;
						v[o++] = in.readUnsignedShort() / 65535f;
						v[o++] = in.readUnsignedShort() / 65535f;
					}
				}
				bones[i] = new Bone(parent, px, py, pz, v, line);
				byName.put(bone, bones[i]);
			}
		}
	}

	/** The mesh, loaded on first use; null if it can't be read. */
	public static StandMesh get(String name) {
		return CACHE.computeIfAbsent(name, n -> {
			try {
				return new StandMesh(n);
			} catch (IOException e) {
				ProjectHeroMod.LOGGER.error("Stand mesh {} could not be read", n, e);
				return null;
			}
		});
	}

	/** The named bone (a harmless stand-in if the mesh has none of that name). */
	public Bone bone(String name) {
		return byName.getOrDefault(name, NONE);
	}

	/** Every bone back to rest. */
	public StandMesh reset() {
		for (Bone b : bones) {
			b.rot(0f, 0f, 0f).move(0f, 0f, 0f);
		}
		return this;
	}

	private boolean behind(Bone b, int o, Vector3f p) {
		if (cut == null) {
			return false;
		}
		b.m.transformPosition(b.v[o], b.v[o + 1], b.v[o + 2], p);
		return cut.x * p.x + cut.y * p.y + cut.z * p.z + cut.w < 0f;
	}

	/** The point (px, at rest) carried along by the named bone, in the space it was last drawn in. */
	public Vector3f point(String name, float x, float y, float z) {
		return bone(name).m.transformPosition(x, y, z, new Vector3f());
	}

	/** Draws only the named bone (one without a parent) and whatever hangs on it. */
	public void renderPart(String name, PoseStack pose, MultiBufferSource buffers, int light) {
		Bone top = bone(name);
		only = new boolean[bones.length];
		for (int i = 0; i < bones.length; i++) {
			only[i] = bones[i] == top || bones[i].parent >= 0 && only[bones[i].parent];
		}
		try {
			render(pose, buffers, light, 0f);
		} finally {
			only = null;
		}
	}

	/** Draws it at {@code pose} (already scaled to px, y up). {@code line}: outline width in px, 0 for none. */
	public void render(PoseStack pose, MultiBufferSource buffers, int light, float line) {
		for (int i = 0; i < bones.length; i++) {
			Bone b = bones[i];
			if (only != null && !only[i]) {
				continue;
			}
			if (b.parent >= 0) {
				b.m.set(bones[b.parent].m);
				b.n.set(bones[b.parent].n);
			} else {
				b.m.set(pose.last().pose());
				b.n.set(pose.last().normal());
			}
			b.m.translate(b.px + b.dx, b.py + b.dy, b.pz + b.dz).rotateZYX(b.z, b.y, b.x).translate(-b.px, -b.py, -b.pz);
			b.n.rotateZYX(b.z, b.y, b.x);
		}
		Vector3f p = new Vector3f();
		Vector3f n = new Vector3f();
		VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
		for (int i = 0; i < bones.length; i++) {
			if (only != null && !only[i]) {
				continue;
			}
			Bone b = bones[i];
			float[] v = b.v;
			for (int o = 0; o < v.length; o += 8) {
				if (o % 32 == 0 && behind(b, o, p)) {
					o += 24;
					continue;
				}
				b.m.transformPosition(v[o], v[o + 1], v[o + 2], p);
				b.n.transform(v[o + 3], v[o + 4], v[o + 5], n).normalize().add(0f, soft, 0f).normalize();
				out.addVertex(p.x, p.y, p.z, -1, v[o + 6], v[o + 7], OverlayTexture.NO_OVERLAY, light, n.x, n.y, n.z);
			}
		}
		if (line <= 0f) {
			return;
		}
		out = buffers.getBuffer(RenderType.entityCutout(TurboDraw.WHITE));
		for (Bone b : bones) {
			float[] v = b.v;
			for (int q = 0; q < b.line.length; q++) {
				if (!b.line[q] || behind(b, q * 32, p)) {
					continue;
				}
				for (int k = 3; k >= 0; k--) { // wound backwards: only the far side of the shell shows
					int o = q * 32 + k * 8;
					b.m.transformPosition(v[o] + v[o + 3] * line, v[o + 1] + v[o + 4] * line, v[o + 2] + v[o + 5] * line, p);
					b.n.transform(v[o + 3], v[o + 4], v[o + 5], n).normalize();
					out.addVertex(p.x, p.y, p.z, INK, 0.5f, 0.5f, OverlayTexture.NO_OVERLAY, light, n.x, n.y, n.z);
				}
			}
		}
	}
}
