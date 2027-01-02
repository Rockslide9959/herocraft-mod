package com.projecthero.mod.client.ironman.hulkbuster1;

import java.io.IOException;
import java.io.InputStream;
import java.util.IdentityHashMap;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.RenderUtil;

/**
 * v0.18.12: the classic Hulkbuster body is 537 turned boxes, and GeckoLib sets up a matrix of its own for every one of them in every pass.
 * Here each bone's faces are worked out once, in the bone's own space, so drawing a bone is one matrix and its corners. The lights' pass
 * only goes over the faces that have a lit texel on them.
 */
public final class HulkbusterMesh {
	private static final ResourceLocation GLOW = ProjectHeroMod.id("textures/armor/hulkbuster_body_glowmask.png");
	/** Floats a face: its normal, then x y z u v for each corner. */
	private static final int FACE = 3 + 4 * 5;

	private record Faces(float[] all, float[] lit) {
	}

	/** Per baked bone; let go when the renderers are made anew (a resource reload bakes new ones). Render thread only. */
	private static final Map<GeoBone, Faces> BAKED = new IdentityHashMap<>();
	private static boolean lights;

	private HulkbusterMesh() {
	}

	public static void clear() {
		BAKED.clear();
	}

	/** All of {@code bone}'s faces; {@code pose} is in the bone's space (where GeckoLib calls {@code renderCubesOfBone}). */
	public static void draw(PoseStack pose, GeoBone bone, VertexConsumer buffer, int light, int overlay, int colour) {
		draw(pose.last().pose(), pose.last().normal(), bone, buffer, light, overlay, colour);
	}

	public static void draw(Matrix4f m, Matrix3f nm, GeoBone bone, VertexConsumer buffer, int light, int overlay, int colour) {
		if (bone.getCubes().isEmpty()) {
			return;
		}
		Faces faces = BAKED.get(bone);
		if (faces == null) {
			BAKED.put(bone, faces = bake(bone));
		}
		float[] f = lights ? faces.lit : faces.all;
		float a = m.m00(), b = m.m10(), c = m.m20(), d = m.m30(), e = m.m01(), g = m.m11(), h = m.m21(), i = m.m31(), j = m.m02(), k = m.m12(), l = m.m22(), o = m.m32();
		Vector3f n = new Vector3f();
		for (int q = 0; q < f.length; q += FACE) {
			nm.transform(f[q], f[q + 1], f[q + 2], n).normalize();
			for (int v = q + 3; v < q + FACE; v += 5) {
				float x = f[v], y = f[v + 1], z = f[v + 2];
				buffer.addVertex(a * x + b * y + c * z + d, e * x + g * y + h * z + i, j * x + k * y + l * z + o, colour, f[v + 3], f[v + 4], overlay, light, n.x, n.y, n.z);
			}
		}
	}

	private static Faces bake(GeoBone bone) {
		int count = 0;
		for (GeoCube cube : bone.getCubes()) {
			for (GeoQuad quad : cube.quads()) {
				count += quad == null ? 0 : 1;
			}
		}
		float[] all = new float[count * FACE], lit = new float[count * FACE];
		int at = 0, on = 0;
		NativeImage glow = glow();
		try {
			for (GeoCube cube : bone.getCubes()) {
				PoseStack pose = new PoseStack();
				RenderUtil.translateToPivotPoint(pose, cube);
				RenderUtil.rotateMatrixAroundCube(pose, cube);
				RenderUtil.translateAwayFromPivotPoint(pose, cube);
				for (GeoQuad quad : cube.quads()) {
					if (quad == null) {
						continue;
					}
					int from = at;
					Vector3f n = pose.last().normal().transform(new Vector3f(quad.normal())).normalize();
					all[at++] = n.x;
					all[at++] = n.y;
					all[at++] = n.z;
					float u0 = 1f, v0 = 1f, u1 = 0f, v1 = 0f;
					for (GeoVertex vertex : quad.vertices()) {
						Vector3f p = pose.last().pose().transformPosition(new Vector3f(vertex.position()));
						all[at++] = p.x;
						all[at++] = p.y;
						all[at++] = p.z;
						all[at++] = vertex.texU();
						all[at++] = vertex.texV();
						u0 = Math.min(u0, vertex.texU());
						u1 = Math.max(u1, vertex.texU());
						v0 = Math.min(v0, vertex.texV());
						v1 = Math.max(v1, vertex.texV());
					}
					if (glow == null || lit(glow, u0, v0, u1, v1)) {
						System.arraycopy(all, from, lit, on, FACE);
						on += FACE;
					}
				}
			}
		} finally {
			if (glow != null) {
				glow.close();
			}
		}
		return new Faces(all, java.util.Arrays.copyOf(lit, on));
	}

	private static NativeImage glow() {
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(GLOW)) {
			return NativeImage.read(in);
		} catch (IOException e) {
			return null; // every face, then
		}
	}

	private static boolean lit(NativeImage glow, float u0, float v0, float u1, float v1) {
		int w = glow.getWidth(), h = glow.getHeight();
		for (int y = Math.max(0, Math.round(v0 * h)); y < Math.min(h, Math.round(v1 * h)); y++) {
			for (int x = Math.max(0, Math.round(u0 * w)); x < Math.min(w, Math.round(u1 * w)); x++) {
				if (glow.getPixelRGBA(x, y) >>> 24 > 8) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * The body's lights, over only the faces that have any. Not GeckoLib's own glow layer: that one cuts the lit texels out of the plain
	 * texture, so the eyes and pod discs of an empty, unpowered suit were holes.
	 */
	public static class Lights<T extends GeoAnimatable> extends GeoRenderLayer<T> {
		/** How much of their colour the lamps keep when the suit has no power. */
		private static final int OFF = 0xFF5A5A5A;

		public Lights(GeoRenderer<T> renderer) {
			super(renderer);
		}

		@Override
		public void render(PoseStack pose, T animatable, BakedGeoModel model, RenderType type, MultiBufferSource buffers, VertexConsumer buffer, float partial, int light,
				int overlay) {
			pass(pose, animatable, model, buffers, RenderType.eyes(GLOW), partial, LightTexture.FULL_BRIGHT, overlay, 0xFFFFFFFF);
		}

		/** The same spots with the power off: dark eyes, dull discs. */
		protected void off(PoseStack pose, T animatable, BakedGeoModel model, MultiBufferSource buffers, float partial, int light, int overlay) {
			pass(pose, animatable, model, buffers, RenderType.entityCutoutNoCull(GLOW), partial, light, overlay, OFF);
		}

		private void pass(PoseStack pose, T animatable, BakedGeoModel model, MultiBufferSource buffers, RenderType type, float partial, int light, int overlay, int colour) {
			lights = true;
			try {
				getRenderer().reRender(model, pose, buffers, animatable, type, buffers.getBuffer(type), partial, light, overlay, colour);
			} finally {
				lights = false;
			}
		}
	}
}
