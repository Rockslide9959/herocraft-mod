package com.projecthero.mod.client.ironman.hulkbuster1;

import java.util.HashMap;
import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.ironman.IronManBattleDamage;
import com.projecthero.mod.client.ironman.IronManHulkbusterModel;
import com.projecthero.mod.ironman.IronManFoldingHelmet;
import com.projecthero.mod.ironman.hulkbuster1.WorkshopClip;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.12: the classic Hulkbuster's dome folded away on H. It parts where its suit-up joined it: the face slides up over the crown, the two
 * sides go round to the back, and the back shell tips over the nape with all of them on it and shrinks down behind the neck. The lowest ring
 * of the dome stays on the breast as a collar. The same numbers as {@code scratchpad/v01812/hb_classic/fold.js}, in model pixels.
 */
public final class DomeFold {
	private static final ResourceLocation ATLAS = ProjectHeroMod.id("textures/armor/hulkbuster_1_build.png"),
			RING_ATLAS = ProjectHeroMod.id("textures/armor/hulkbuster_1_repair.png");
	private static final float PX = 1f / 16f;
	/** The middle of the dome, the hinge at the nape, and what the head turns about. */
	private static final Vector3f MIDDLE = new Vector3f(0f, 42.66f, -1.8f), HINGE = new Vector3f(0f, 40.14f, 3.06f), TURN = new Vector3f(0f, 42.84f, -1.8f);
	private static final Map<String, WorkshopClip.Shape> SHAPES = new HashMap<>();

	private DomeFold() {
	}

	private static WorkshopClip.Shape shape(String name) {
		return SHAPES.computeIfAbsent(name, n -> {
			if (n.equals("collar")) {
				return WorkshopClip.repair(com.projecthero.mod.ironman.HulkbusterParts.HEAD).play(0f).stream().map(WorkshopClip.Placed::shape)
						.filter(s -> s.name().equals("bay_collar")).findFirst().orElseThrow();
			}
			return WorkshopClip.get().shapes.stream().filter(s -> s.name().equals(n)).findFirst().orElseThrow();
		});
	}

	private static float beat(float f, float from, float to) {
		return IronManFoldingHelmet.smooth((f - from) / (to - from));
	}

	private static Matrix4f about(Matrix4f m, Vector3f p, float pitch, float yaw, float scale) {
		return m.translate(p.x, p.y, p.z).rotateY(yaw * Mth.DEG_TO_RAD).rotateX(pitch * Mth.DEG_TO_RAD).scale(scale).translate(-p.x, -p.y, -p.z);
	}

	/** After the body. {@code head} and {@code chest}: those bones' space as drawn (model blocks). {@code f} 0 shut .. 1 packed. */
	public static void draw(Matrix4f head, Matrix4f chest, float f, int tier, MultiBufferSource buffers, int light) {
		float open = beat(f, 0.05f, 0.15f), face = beat(f, 0.10f, 0.42f), side = beat(f, 0.24f, 0.54f), tip = beat(f, 0.42f, 0.82f), small = beat(f, 0.56f, 0.92f);
		float rise = IronManFoldingHelmet.smooth(face * 2.6f); // the top is nearly flat and further out than the face: the face is lifted over it
		// it starts on the turned head and ends on the back: the turn goes out of it as it tips
		Matrix4f body = new Matrix4f(chest).scale(PX), at = new Matrix4f(head).scale(PX), rel = new Matrix4f(body).invert().mul(at);
		float straight = beat(f, 0.38f, 0.70f);
		Vector3f mid = rel.transformPosition(new Vector3f(TURN)).lerp(TURN, straight);
		Quaternionf turn = rel.getUnnormalizedRotation(new Quaternionf()).normalize().slerp(new Quaternionf(), straight);
		Matrix4f pack = new Matrix4f(body).translate(mid.x, mid.y, mid.z).rotate(turn).translate(-TURN.x, -TURN.y, -TURN.z).translate(0f, 2.34f * small, 1.44f * small);
		about(pack, HINGE, 104f * tip, 0f, 1f - 0.4f * small);
		float sides = 1f - 0.09f * side + 0.05f * open * (1f - side);
		Matrix4f[] m = { about(new Matrix4f(pack).translate(0f, 2.61f * rise, -0.63f * open * (1f - face) - 1.71f * rise * (1f - face)), MIDDLE, 112f * face + 40f * tip, 0f, 1f + 0.07f * open - 0.05f * tip),
				about(new Matrix4f(pack), MIDDLE, 0f, -88f * side, sides), about(new Matrix4f(pack), MIDDLE, 0f, 88f * side, sides), pack };
		for (Matrix4f q : m) {
			q.scale(-1f, 1f, 1f); // the clip's right is -x
		}
		WorkshopClip.Shape[] s = { shape("visor"), shape("helmS_r"), shape("helmS_l"), shape("helmB") };
		ResourceLocation worn = IronManBattleDamage.hulkbusterBody(tier, false);
		RenderType skin = RenderType.entityCutoutNoCull(worn == null ? IronManHulkbusterModel.TEXTURE : worn);
		WorkshopRenderer.pass(s, m, s.length, buffers.getBuffer(skin), light, true, null, 0f);
		WorkshopRenderer.pass(s, m, s.length, buffers.getBuffer(RenderType.entityCutoutNoCull(ATLAS)), light, false, null, 0f);
		WorkshopClip.Shape[] ring = { shape("collar") };
		Matrix4f[] on = { at.scale(-1f, 1f, 1f) };
		WorkshopRenderer.pass(ring, on, 1, buffers.getBuffer(skin), light, true, null, 0f);
		WorkshopRenderer.pass(ring, on, 1, buffers.getBuffer(RenderType.entityCutoutNoCull(RING_ATLAS)), light, false, null, 0f);
	}
}
