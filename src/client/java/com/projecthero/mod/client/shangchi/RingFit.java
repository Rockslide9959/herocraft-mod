package com.projecthero.mod.client.shangchi;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.mixin.ModelPartCubeAccessor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;

/**
 * v0.18.11 (user: "the rings should fit snugly whether you have regular body or thin arms"): how thick an arm is where a ring sits, measured on
 * what is really drawn there: the arm, the skin's outer layer, a costume's sleeve, armour. Everything that draws a sleeve on somebody
 * {@linkplain #note notes} it between {@link #begin} and {@link #take}, so it is always the arm of the one being drawn, never the viewer's own.
 * A pixel the texture leaves empty doesn't count. In model pixels, in the arm's own space.
 */
public final class RingFit {
	/** The daylight between the arm and a ring: too little to see, enough not to flicker. */
	static final float CLEAR = 0.07f;
	private static final float TOP = -4, BIN = 0.25f, FAR = 4.5f;
	private static final int BINS = 76;
	private static final Map<Key, Profile> CACHE = new HashMap<>();
	private static final List<Profile> RIGHT = new ArrayList<>(), LEFT = new ArrayList<>();
	private static @Nullable Entity now;

	private RingFit() {
	}

	private record Key(Object shape, @Nullable ResourceLocation texture) {
	}

	/** One surface on an arm: from where to where it reaches, for each quarter pixel down it (min x, max x, min z, max z; nothing there: min over max). */
	private static final class Profile {
		final float[] at = new float[BINS * 4];
		final long born = System.currentTimeMillis();
		boolean checked;

		Profile() {
			for (int i = 0; i < BINS; i++) {
				at[i * 4] = at[i * 4 + 2] = 99;
				at[i * 4 + 1] = at[i * 4 + 3] = -99;
			}
		}

		void add(Vector3f[] p) {
			float y0 = 99, y1 = -99, x0 = 99, x1 = -99, z0 = 99, z1 = -99;
			for (Vector3f q : p) {
				y0 = Math.min(y0, q.y);
				y1 = Math.max(y1, q.y);
				x0 = Math.min(x0, q.x);
				x1 = Math.max(x1, q.x);
				z0 = Math.min(z0, q.z);
				z1 = Math.max(z1, q.z);
			}
			int a = Math.max(0, Mth.floor((y0 - TOP) / BIN + 0.01f)), b = Math.min(BINS - 1, Math.max(a, Mth.ceil((y1 - TOP) / BIN - 0.01f) - 1));
			for (int i = a; i <= b; i++) {
				at[i * 4] = Math.min(at[i * 4], Math.max(x0, -FAR - 1));
				at[i * 4 + 1] = Math.max(at[i * 4 + 1], Math.min(x1, FAR + 1));
				at[i * 4 + 2] = Math.min(at[i * 4 + 2], Math.max(z0, -FAR));
				at[i * 4 + 3] = Math.max(at[i * 4 + 3], Math.min(z1, FAR));
			}
		}
	}

	/** A box round the arm: its middle and its half widths. */
	record Box(float x, float z, float hx, float hz) {
	}

	/** One arm as it is drawn this time. */
	static final class Arm {
		private final Profile[] on;
		private final boolean right, slim;

		private Arm(List<Profile> on, boolean right, boolean slim) {
			this.on = on.toArray(new Profile[0]);
			this.right = right;
			this.slim = slim;
		}

		/** What a band reaching {@code half} up and down from {@code y} has to go round. */
		Box at(float y, float half) {
			float x0 = right ? slim ? -2 : -3 : -1, x1 = right ? 1 : slim ? 2 : 3, z0 = -2, z1 = 2;
			// off the end of the hand it keeps the width it had there
			y = Math.min(y, 10 - half);
			int a = Mth.clamp(Mth.floor((y - half - TOP) / BIN + 0.01f), 0, BINS - 1), b = Mth.clamp(Mth.ceil((y + half - TOP) / BIN - 0.01f) - 1, a, BINS - 1);
			for (Profile p : on) {
				for (int i = a; i <= b; i++) {
					x0 = Math.min(x0, p.at[i * 4]);
					x1 = Math.max(x1, p.at[i * 4 + 1]);
					z0 = Math.min(z0, p.at[i * 4 + 2]);
					z1 = Math.max(z1, p.at[i * 4 + 3]);
				}
			}
			return new Box((x0 + x1) / 2, (z0 + z1) / 2, (x1 - x0) / 2, (z1 - z0) / 2);
		}
	}

	// ---------------------------------------------------------------- who is being drawn, and what on him

	/** {@code e} is about to be drawn. */
	public static void begin(Entity e) {
		RIGHT.clear();
		LEFT.clear();
		now = e;
	}

	public static void end() {
		RIGHT.clear();
		LEFT.clear();
		now = null;
	}

	/** Somebody whose sleeves matter is being drawn. */
	public static boolean wants() {
		return now != null;
	}

	public static @Nullable Entity who() {
		return now;
	}

	/** A model has just been drawn on him with that texture: its arms count, where they show. */
	public static void note(ResourceLocation texture, HumanoidModel<?> m) {
		if (now == null) {
			return;
		}
		if (m.rightArm.visible) {
			note(texture, m.rightArm, true);
		}
		if (m.leftArm.visible) {
			note(texture, m.leftArm, false);
		}
		if (m instanceof PlayerModel<?> p) {
			if (p.rightSleeve.visible) {
				note(texture, p.rightSleeve, true);
			}
			if (p.leftSleeve.visible) {
				note(texture, p.leftSleeve, false);
			}
		}
	}

	/** One part of an arm (null texture: solid). */
	public static void note(@Nullable ResourceLocation texture, ModelPart part, boolean right) {
		if (now != null) {
			(right ? RIGHT : LEFT).add(part(texture, part));
		}
	}

	/** Faces in the arm's own space, in blocks: x, y, z, u, v first in every {@code stride} floats, four corners a face. */
	public static void note(ResourceLocation texture, float[] faces, int stride, boolean right) {
		if (now == null || faces == null) {
			return;
		}
		Key key = new Key(faces, texture);
		Profile p = known(key, false);
		if (p == null) {
			p = new Profile();
			Bits bits = Bits.of(texture);
			for (int q = 0; q + stride * 4 <= faces.length; q += stride * 4) {
				Vector3f[] at = new Vector3f[4];
				float[] uv = new float[8];
				for (int i = 0; i < 4; i++) {
					int o = q + i * stride;
					at[i] = new Vector3f(faces[o], faces[o + 1], faces[o + 2]).mul(16);
					uv[i * 2] = faces[o + 3];
					uv[i * 2 + 1] = faces[o + 4];
				}
				face(p, at, uv, bits);
			}
			keep(key, p);
		}
		(right ? RIGHT : LEFT).add(p);
	}

	/** A GeckoLib suit's arm. */
	public static void note(ResourceLocation texture, @Nullable GeoBone arm, boolean right) {
		if (now == null || arm == null || arm.isHidden()) {
			return;
		}
		Key key = new Key(arm, texture);
		Profile p = known(key, true);
		if (p == null) {
			p = new Profile();
			// from GeckoLib's blocks (feet at 0, y up, x the other way) to pixels from the shoulder
			bone(p, arm, new Matrix4f().translate(right ? 5 : -5, 22, 0).scale(-16, -16, 16), Bits.of(texture), true);
			keep(key, p);
		}
		(right ? RIGHT : LEFT).add(p);
	}

	/** The arm as it was drawn: {@code m}'s own (with the skin's outer layer, if that shows) and all that was noted on it. */
	static Arm take(@Nullable ResourceLocation skin, PlayerModel<?> m, boolean right, boolean slim) {
		List<Profile> on = right ? RIGHT : LEFT;
		on.add(part(null, right ? m.rightArm : m.leftArm));
		ModelPart sleeve = right ? m.rightSleeve : m.leftSleeve;
		if (sleeve.visible && skin != null) {
			on.add(part(skin, sleeve));
		}
		return new Arm(on, right, slim);
	}

	/** The arm of somebody who wears nothing but his skin. */
	static Arm bare(ResourceLocation skin, PlayerModel<?> m, boolean right) {
		return new Arm(List.of(part(null, right ? m.rightArm : m.leftArm), part(skin, right ? m.rightSleeve : m.leftSleeve)), right, false);
	}

	/** Skins and models may have changed. */
	static void reset() {
		CACHE.clear();
		SEEN.clear();
		end();
	}

	// ---------------------------------------------------------------- measuring

	/** A skin is looked at once more after a while, in case it was still loading; a suit's parts come and go. */
	private static @Nullable Profile known(Key key, boolean changes) {
		Profile p = CACHE.get(key);
		if (p == null || changes && System.currentTimeMillis() - p.born > 700) {
			return null;
		}
		if (!p.checked && !changes && key.texture != null && System.currentTimeMillis() - p.born > 5000) {
			CACHE.remove(key);
			return null;
		}
		return p;
	}

	private static void keep(Key key, Profile p) {
		if (CACHE.size() > 400) {
			CACHE.clear();
		}
		Profile old = SEEN.put(key, p);
		p.checked = old != null;
		if (SEEN.size() > 400) {
			SEEN.clear();
		}
		CACHE.put(key, p);
	}

	private static final Map<Key, Profile> SEEN = new HashMap<>();

	private static Profile part(@Nullable ResourceLocation texture, ModelPart part) {
		Key key = new Key(part, texture);
		Profile known = known(key, false);
		if (known != null) {
			return known;
		}
		Profile p = new Profile();
		Bits bits = texture == null ? null : Bits.of(texture);
		PoseStack own = new PoseStack();
		part.translateAndRotate(own);
		Matrix4f back = new Matrix4f(own.last().pose()).invert();
		part.visit(new PoseStack(), (pose, path, index, cube) -> {
			Matrix4f m = new Matrix4f(back).mul(pose.pose());
			for (ModelPart.Polygon f : ((ModelPartCubeAccessor) (Object) cube).projecthero$polygons()) {
				Vector3f[] at = new Vector3f[4];
				float[] uv = new float[8];
				for (int i = 0; i < 4; i++) {
					at[i] = m.transformPosition(new Vector3f(f.vertices[i].pos).div(16)).mul(16);
					uv[i * 2] = f.vertices[i].u;
					uv[i * 2 + 1] = f.vertices[i].v;
				}
				face(p, at, uv, bits);
			}
		});
		keep(key, p);
		return p;
	}

	private static void bone(Profile p, GeoBone b, Matrix4f m, @Nullable Bits bits, boolean root) {
		if (b.isHidden()) {
			return;
		}
		if (!root) { // (the arm's own turn is the pose)
			float x = b.getPivotX() / 16, y = b.getPivotY() / 16, z = b.getPivotZ() / 16;
			m = new Matrix4f(m).translate(-b.getPosX() / 16, b.getPosY() / 16, b.getPosZ() / 16).translate(x, y, z).rotateZ(b.getRotZ()).rotateY(b.getRotY()).rotateX(b.getRotX())
					.scale(b.getScaleX(), b.getScaleY(), b.getScaleZ()).translate(-x, -y, -z);
		}
		for (GeoCube c : b.getCubes()) {
			float x = (float) c.pivot().x / 16, y = (float) c.pivot().y / 16, z = (float) c.pivot().z / 16;
			Matrix4f q = new Matrix4f(m).translate(x, y, z).rotateZ((float) c.rotation().z).rotateY((float) c.rotation().y).rotateX((float) c.rotation().x).translate(-x, -y, -z);
			for (GeoQuad f : c.quads()) {
				if (f == null) {
					continue;
				}
				Vector3f[] at = new Vector3f[4];
				float[] uv = new float[8];
				for (int i = 0; i < 4; i++) {
					at[i] = q.transformPosition(new Vector3f(f.vertices()[i].position()));
					uv[i * 2] = f.vertices()[i].texU();
					uv[i * 2 + 1] = f.vertices()[i].texV();
				}
				face(p, at, uv, bits);
			}
		}
		if (!b.isHidingChildren()) {
			for (GeoBone k : b.getChildBones()) {
				bone(p, k, m, bits, false);
			}
		}
	}

	/** One face, texture pixel by texture pixel. */
	private static void face(Profile p, Vector3f[] at, float[] uv, @Nullable Bits bits) {
		if (bits == null) {
			p.add(at);
			return;
		}
		int n = steps(uv, 0, 1, bits), m = steps(uv, 0, 3, bits);
		for (int i = 0; i < n; i++) {
			for (int j = 0; j < m; j++) {
				float s = (i + 0.5f) / n, t = (j + 0.5f) / m;
				float u = uv[0] + (uv[2] - uv[0]) * s + (uv[6] - uv[0]) * t, v = uv[1] + (uv[3] - uv[1]) * s + (uv[7] - uv[1]) * t;
				if (bits.at(u, v)) {
					p.add(new Vector3f[] { on(at, i, j, n, m), on(at, i + 1, j, n, m), on(at, i + 1, j + 1, n, m), on(at, i, j + 1, n, m) });
				}
			}
		}
	}

	private static Vector3f on(Vector3f[] at, int i, int j, int n, int m) {
		float s = (float) i / n, t = (float) j / m;
		return new Vector3f(at[0]).add(new Vector3f(at[1]).sub(at[0]).mul(s)).add(new Vector3f(at[3]).sub(at[0]).mul(t));
	}

	private static int steps(float[] uv, int a, int b, Bits bits) {
		return Mth.clamp(Math.round(Math.max(Math.abs(uv[a * 2] - uv[b * 2]) * bits.w, Math.abs(uv[a * 2 + 1] - uv[b * 2 + 1]) * bits.h)), 1, 256);
	}

	/** Which pixels of a texture show. */
	private record Bits(int w, int h, BitSet on) {
		boolean at(float u, float v) {
			return on.get(Mth.clamp(Mth.floor(v * h), 0, h - 1) * w + Mth.clamp(Mth.floor(u * w), 0, w - 1));
		}

		/** Null when it can't be read: then all of it counts. */
		static @Nullable Bits of(ResourceLocation id) {
			try {
				AbstractTexture t = Minecraft.getInstance().getTextureManager().getTexture(id);
				t.bind();
				int w = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH), h = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
				if (w < 16 || h < 16) {
					return null;
				}
				BitSet on = new BitSet(w * h);
				try (NativeImage img = new NativeImage(w, h, false)) {
					img.downloadTexture(0, false);
					for (int y = 0; y < h; y++) {
						for (int x = 0; x < w; x++) {
							on.set(y * w + x, (img.getPixelRGBA(x, y) >>> 24) > 25); // as the shaders cut it
						}
					}
				}
				return new Bits(w, h, on);
			} catch (RuntimeException e) {
				return null;
			}
		}
	}
}
