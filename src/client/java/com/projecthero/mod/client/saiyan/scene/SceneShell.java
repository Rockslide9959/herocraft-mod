package com.projecthero.mod.client.saiyan.scene;

import static com.projecthero.mod.saiyan.scene.SaiyanScenes.B_BOOM;
import static com.projecthero.mod.saiyan.scene.SaiyanScenes.B_CRACK;
import static com.projecthero.mod.saiyan.scene.SaiyanScenes.B_SWEEP;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.cinematic.SceneDraw;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.5 (user): the Blue awakening's crystal shell, fitted to the player model -- every face of the head, body, arms (wide or slim)
 * and legs built from texel-sized cells a little proud of the skin, solid bright light blue (the reference video's crystal) with
 * faint facets, never see-through. From the transform it covers him at once; from {@link SaiyanScenes#B_CRACK} it comes away one
 * texel at a time from the feet up ({@link #breakAt}), each piece popping off as a small falling, shrinking shard with a white
 * glint. The hair is covered too (in {@code SaiyanHairRenderer}, through {@link #hairColour}) and goes last.
 */
public final class SceneShell {
	private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath("projecthero", "textures/entity/saiyan/white.png");
	/** The crystal: its body colour, the bright facets, the shadowed edges (matched to the reference's shards). */
	public static final int CRYSTAL = 0x9EE2FF, FACET = 0xEAFBFF, DEEP = 0x5AB6F2;
	/** The tallest thing the sweep reaches (the hair's tips), model units from the feet. */
	private static final float TOP = 2.5f;
	/** A shard's life once it breaks off, ticks. */
	static final float SHARD = 18f;
	private static final float PX = 1f / 16f;

	private SceneShell() {
	}

	/** Shown at all ({@code t} in scene ticks)? From the explosion's peak until the last shard has fallen. */
	static boolean on(float t) {
		return t >= B_BOOM + 2 && t < B_CRACK + B_SWEEP + SHARD + 4;
	}

	/** When the piece at {@code height} (model units above the feet) breaks off: the sweep rises from the feet, a little ragged. */
	static float breakAt(float height, long cell) {
		float k = Mth.clamp(height / TOP, 0f, 1f);
		return B_CRACK + 6 + (B_SWEEP - 14) * k + ((float) SceneDraw.hash(cell * 0x9E37L + 11) - 0.5f) * 10f;
	}

	/** One hair cube's colour under the shell, or -1 to draw it as it is; {@code height} model units above the feet. */
	public static int hairColour(float t, float height, int index, int faceShade) {
		if (!on(t)) {
			return -1;
		}
		float age = t - breakAt(height, index * 31L + 7);
		if (age >= 0f) {
			return age < 4f ? SceneDraw.mix(0xFFFFFF, 0x7AD8FF, age / 4f) : -1; // a white glint as the piece comes away, then the Blue hair
		}
		return crystal(index * 13L, faceShade);
	}

	/** The crystal at one cell: body colour, a little variation, now and then a bright facet; {@code shade} 0..5 by the way it faces. */
	private static int crystal(long cell, int face) {
		float[] faceK = { 0.95f, 1.06f, 1.0f, 0.88f, 0.78f, 0.92f };
		float k = faceK[Math.floorMod(face, 6)] * (0.95f + 0.1f * (float) SceneDraw.hash(cell + 3));
		int c = SceneDraw.shade(CRYSTAL, k);
		double h = SceneDraw.hash(cell * 7 + 1);
		if (h < 0.09) {
			c = SceneDraw.mix(c, FACET, 0.65f);
		} else if (h > 0.94) {
			c = SceneDraw.mix(c, DEEP, 0.5f);
		}
		return c;
	}

	/** From SaiyanLayer (through SaiyanSceneFx.shell): the shell over {@code model}'s parts at scene time {@code t}. */
	static void render(PoseStack pose, MultiBufferSource buffers, AbstractClientPlayer player, PlayerModel<?> model, float t) {
		if (!on(t)) {
			return;
		}
		boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		int aw = slim ? 3 : 4;
		// part, cube origin and size in pixels (as PlayerModel builds them), the pixel height of the part's pivot above the feet, a seed
		box(pose, vc, model.head, -4, -8, -4, 8, 8, 8, 24, 1, 0.9f, t);
		box(pose, vc, model.body, -4, 0, -2, 8, 12, 4, 24, 2, 0.7f, t);
		box(pose, vc, model.rightArm, slim ? -2 : -3, -2, -2, aw, 12, 4, 22, 3, 0.7f, t);
		box(pose, vc, model.leftArm, -1, -2, -2, aw, 12, 4, 22, 4, 0.7f, t);
		box(pose, vc, model.rightLeg, -2, 0, -2, 4, 12, 4, 12, 5, 0.7f, t);
		box(pose, vc, model.leftLeg, -2, 0, -2, 4, 12, 4, 12, 6, 0.7f, t);
	}

	private static final Vector3f V = new Vector3f(), N = new Vector3f();

	/**
	 * One cube of the model as cells: each face divided into its texels, the whole box {@code inflate} pixels proud. {@code pivot}: the
	 * pivot's height above the feet in pixels (the cutscene stands him upright, so height = pivot - local y).
	 */
	private static void box(PoseStack pose, VertexConsumer vc, ModelPart part, float ox, float oy, float oz, int w, int h, int d, float pivot, int seed,
			float inflate, float t) {
		pose.pushPose();
		part.translateAndRotate(pose);
		Matrix4f m = pose.last().pose();
		Matrix3f nm = pose.last().normal();
		float x0 = ox - inflate, y0 = oy - inflate, z0 = oz - inflate;
		float x1 = ox + w + inflate, y1 = oy + h + inflate, z1 = oz + d + inflate;
		float sx = (x1 - x0) / w, sy = (y1 - y0) / h, sz = (z1 - z0) / d;
		// faces: 0 +x, 1 -y (top, model y is down), 2 +z, 3 -x, 4 +y (bottom), 5 -z
		for (int f = 0; f < 6; f++) {
			int nu = f % 3 == 0 ? d : w, nv = f % 3 == 1 ? d : h;
			for (int u = 0; u < nu; u++) {
				for (int v = 0; v < nv; v++) {
					long cell = seed * 100003L + f * 10007L + u * 101L + v;
					// the cell's centre in pixels, to know its height
					float cy = f % 3 == 1 ? (f == 1 ? y0 : y1) : y0 + (v + 0.5f) * sy;
					float height = (pivot - cy) * PX;
					float at = breakAt(height, cell);
					float age = t - at;
					if (age >= SHARD) {
						continue;
					}
					float a0, a1, b0, b1, plane;
					switch (f) {
						case 0, 3 -> {
							a0 = z0 + u * sz;
							a1 = a0 + sz;
							b0 = y0 + v * sy;
							b1 = b0 + sy;
							plane = f == 0 ? x1 : x0;
						}
						case 1, 4 -> {
							a0 = x0 + u * sx;
							a1 = a0 + sx;
							b0 = z0 + v * sz;
							b1 = b0 + sz;
							plane = f == 1 ? y0 : y1;
						}
						default -> {
							a0 = x0 + u * sx;
							a1 = a0 + sx;
							b0 = y0 + v * sy;
							b1 = b0 + sy;
							plane = f == 2 ? z1 : z0;
						}
					}
					int colour = crystal(cell, f);
					float off = 0f, drop = 0f, shrink = 0f;
					if (age >= 0f) { // broken off: out along the face, falling, shrinking, a white glint first
						float k = age / SHARD;
						off = (0.4f + 1.6f * (float) SceneDraw.hash(cell + 5)) * age * 0.18f;
						drop = 0.045f * age * age;
						shrink = k;
						colour = age < 3f ? SceneDraw.mix(colour, 0xFFFFFF, 1f - age / 3f) : colour;
					}
					float ca = (a0 + a1) / 2, cb = (b0 + b1) / 2, ha = (a1 - a0) / 2 * (1 - shrink), hb = (b1 - b0) / 2 * (1 - shrink);
					cell(vc, m, nm, f, plane + (f < 3 ? off : -off), ca - ha, ca + ha, cb - hb, cb + hb, drop, colour);
				}
			}
		}
		pose.popPose();
	}

	/** One face cell: in pixels, {@code drop} pixels further down (model +y). */
	private static void cell(VertexConsumer vc, Matrix4f m, Matrix3f nm, int f, float plane, float a0, float a1, float b0, float b1, float drop, int rgb) {
		float[][] c = new float[4][];
		switch (f) {
			case 0 -> c = new float[][] { { plane, b0, a0 }, { plane, b1, a0 }, { plane, b1, a1 }, { plane, b0, a1 } };
			case 3 -> c = new float[][] { { plane, b0, a1 }, { plane, b1, a1 }, { plane, b1, a0 }, { plane, b0, a0 } };
			case 1 -> c = new float[][] { { a0, plane, b1 }, { a1, plane, b1 }, { a1, plane, b0 }, { a0, plane, b0 } };
			case 4 -> c = new float[][] { { a0, plane, b0 }, { a1, plane, b0 }, { a1, plane, b1 }, { a0, plane, b1 } };
			case 2 -> c = new float[][] { { a0, b0, plane }, { a0, b1, plane }, { a1, b1, plane }, { a1, b0, plane } };
			default -> c = new float[][] { { a1, b0, plane }, { a1, b1, plane }, { a0, b1, plane }, { a0, b0, plane } };
		}
		nm.transform(f == 0 ? 1 : f == 3 ? -1 : 0, f == 1 ? -1 : f == 4 ? 1 : 0, f == 2 ? 1 : f == 5 ? -1 : 0, N);
		int argb = 0xFF000000 | rgb;
		for (float[] p : c) {
			m.transformPosition(p[0] * PX, (p[1] + drop) * PX, p[2] * PX, V);
			vc.addVertex(V.x, V.y, V.z, argb, 0.5f, 0.5f, OverlayTexture.NO_OVERLAY, 0xF000F0, N.x, N.y, N.z);
		}
	}
}
