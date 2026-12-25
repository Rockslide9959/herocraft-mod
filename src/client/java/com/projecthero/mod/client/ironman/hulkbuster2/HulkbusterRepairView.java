package com.projecthero.mod.client.ironman.hulkbuster2;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterClip;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Hulkbuster V2: the chest is mended where it is, by a pod with jointed arms ({@link HulkbusterRepairClip}). The front of the
 * chest is left out of the worn suit's picture meanwhile ({@link HulkbusterPlateSkin}); what is drawn there -- wrecked plates, the closed
 * machinery bay, new plates -- is the clip's. The wearer is never drawn.
 */
final class HulkbusterRepairView {
	private static final ResourceLocation ATLAS = ProjectHeroMod.id("textures/armor/hulkbuster_2_build.png");
	private static final ResourceLocation ATLAS_GLOW = ProjectHeroMod.id("textures/armor/hulkbuster_2_build_glowmask.png");
	private static final ResourceLocation SKIN_GLOW = ProjectHeroMod.id("textures/armor/hulkbuster_2_glowmask.png");
	/** The plates and when each wrecked one is let go. */
	static final String[] PLATES = { "r", "l", "b", "c" };
	static final float[] LET_GO = { 35f, 39f, 53f, 56f };
	/** The slots of the suit-up's sounds this uses, and when. */
	private static final Object[][] CUES = { { 2f, "pod_arrive" }, { 18f, "clamp" }, { 20f, "arm_lock" }, { 23f, "plate_ripple" }, { 27f, "plate_ripple" },
			{ 29f, "cradle_out" }, { 33f, "belt_lock" }, { 38f, "plate_ripple" }, { 48f, "belt_lock" }, { 57f, "reactor_twist" }, { 62f, "lift" },
			{ 68f, "chest_close" }, { 73f, "chest_close" }, { 81f, "belly_close" }, { 85f, "helmet_part" }, { 94f, "power_up" }, { 99f, "clamp" }, { 101f, "pod_leave" } };
	/** Something heavy meets the suit. */
	private static final float[] THUMPS = { 19f, 29f, 33f, 48f, 52f, 69f, 74f, 82f, 86f };

	private HulkbusterRepairView() {
	}

	/** One tick of the repair's sounds, from {@code was} to {@code now} (clip ticks). */
	static void sounds(AbstractClientPlayer p, float was, float now) {
		Vec3 at = p.position().add(p.getForward().multiply(1, 0, 1).normalize().scale(0.6)).add(0, 2.3, 0);
		for (Object[] cue : CUES) {
			float when = (Float) cue[0];
			if (when > was && when <= now) {
				HulkbusterSounds.play(p, (String) cue[1], at, true);
			}
		}
		if (p == Minecraft.getInstance().player) {
			for (float hit : THUMPS) {
				if (hit > was && hit <= now) {
					com.projecthero.mod.client.quirk.QuirkCameraFx.shake(0.12f, 4);
				}
			}
		}
	}

	/** Degrees the suit rocks at {@code t}: every pull and every press is felt. */
	static float rock(float t) {
		float r = 0f;
		for (float hit : THUMPS) {
			float d = t - hit;
			if (d > 0f && d < 14f) {
				r += (hit < 60f && hit > 20f ? 1.6f : -1.6f) * (float) Math.exp(-d * 0.35f) * Mth.sin(d * 0.9f);
			}
		}
		return r;
	}

	/** {@code base}: the chest's own space (suit units, y up from the soles, facing -z); {@code dropped}: the same as it stood when a plate was let go. */
	static void draw(AbstractClientPlayer p, float clock, Matrix4f base, ResourceLocation wrecked, ResourceLocation fresh, MultiBufferSource buffers, int light,
			Matrix4f[] dropped, boolean inside) {
		HulkbusterRepairClip c = HulkbusterRepairClip.chest();
		float t = Mth.clamp(clock, 0f, c.length); // its first and last instant can fall just outside
		Matrix4f[] at = c.at(t, base);
		if (base.getScale(new Vector3f()).x > 1f) { // the small figure in the visor: just the state of the chest
			dropped = new Matrix4f[PLATES.length];
			for (int i = 0; i < at.length; i++) {
				String n = c.bones.get(i);
				boolean plate = n.startsWith("old_") || n.startsWith("new_");
				if (at[i] != null && !n.equals("bay") && !n.equals("core") && !(plate && seated(at[i], base))) {
					at[i] = null;
				}
			}
		}
		for (int i = 0; i < at.length; i++) {
			String n = c.bones.get(i);
			if (at[i] != null && n.startsWith("old_")) {
				Matrix4f where = dropped[java.util.Arrays.asList(PLATES).indexOf(n.substring(4))];
				if (where != null) { // it stays where it fell, whoever walks on
					at[i] = new Matrix4f(where).mul(new Matrix4f(base).invert()).mul(at[i]);
				}
			}
		}
		if (inside) { // from his own eyes: the pod, its arms and the plates they carry, not the chest right under the chin
			for (int i = 0; i < at.length; i++) {
				String n = c.bones.get(i);
				if (at[i] != null && (n.equals("bay") || n.equals("core") || n.equals("gear") || (n.startsWith("old_") || n.startsWith("new_")) && seated(at[i], base))) {
					at[i] = null;
				}
			}
		}
		float lit = c.beat("lit"), core = core(c, t), reactor = t < lit ? 0f : t < lit + 1f ? 1f : t < lit + 2f ? 0.2f : 1f;
		c.draw(at, buffers.getBuffer(RenderType.armorCutoutNoCull(wrecked)), light, (n, skin) -> skin && n.startsWith("old_") ? 1f : 0f);
		c.draw(at, buffers.getBuffer(RenderType.armorCutoutNoCull(fresh)), light, (n, skin) -> skin && n.startsWith("new_") ? 1f : 0f);
		c.draw(at, buffers.getBuffer(RenderType.armorCutoutNoCull(ATLAS)), light, (n, skin) -> skin ? 0f : 1f);
		c.draw(at, buffers.getBuffer(RenderType.eyes(ATLAS_GLOW)), LightTexture.FULL_BRIGHT, (n, skin) -> skin ? 0f : n.equals("core") ? core : n.startsWith("old_") ? 0f : 1f);
		c.draw(at, buffers.getBuffer(RenderType.eyes(SKIN_GLOW)), LightTexture.FULL_BRIGHT, (n, skin) -> skin && n.equals("new_c") ? reactor : 0f);
		if (base.getScale(new Vector3f()).x > 1f) {
			return;
		}
		sparks(c, t, base, at, buffers.getBuffer(RenderType.debugQuads()));
	}

	/** Is a plate still (or again) on the chest? */
	private static boolean seated(Matrix4f plate, Matrix4f base) {
		Vector3f mid = new Vector3f(0f, 20f, -2.4f);
		return plate.transformPosition(mid, new Vector3f()).distance(base.transformPosition(mid, new Vector3f())) < 0.9f * base.getScale(new Vector3f()).x;
	}

	private static float core(HulkbusterRepairClip c, float t) {
		float k = c.beat("core");
		return t < k ? 0.16f + (HulkbusterCracks.hash((int) (t * 0.9f), 3, 1) > 0.5f ? 0.12f : 0f) : t < c.beat("coreEnd") ? 0.2f + 0.35f * Math.min(1f, (t - k) / 6f) : 0.5f;
	}

	// ------------------------------------------------------------------ sparks, the weld, the pod's burners: from the clip time alone

	private record Bit(Vector3f at, float size, float r, float g, float b, float a) {
	}

	private static void sparks(HulkbusterRepairClip c, float t, Matrix4f base, Matrix4f[] bones, VertexConsumer vc) {
		List<Bit> out = new ArrayList<>();
		for (HulkbusterRepairClip.Burst b : c.bursts) {
			burst(out, base, b.x(), b.y(), b.z(), t - b.at(), b.count(), b.cold(), Math.round(b.at() * 10f));
		}
		float from = c.beat("weld"), to = c.beat("weldEnd");
		if (t >= from && t < to + 13f) {
			for (float at = from; at <= Math.min(t, to); at += 0.5f) { // the bead, cooling behind the tip
				float[] w = c.weld((at - from) / (to - from));
				float d = t - at, k = Math.max(0f, 1f - d / 13f);
				out.add(new Bit(base.transformPosition(w[0], w[1], -2.45f, new Vector3f()), 0.42f, 1f, 0.35f + 0.5f * k, 0.1f + 0.5f * k * k, k));
				if (d < 9f) {
					burst(out, base, w[0], w[1], -2.5f, d, 3, false, Math.round(at * 2f) + 900);
				}
			}
			if (t < to) {
				float[] w = c.weld((t - from) / (to - from));
				float k = 0.75f + 0.5f * HulkbusterCracks.hash((int) (t * 3f), 2, 9);
				Vector3f tip = base.transformPosition(w[0], w[1], -2.7f, new Vector3f());
				out.add(new Bit(tip, 2.6f * k, 0.5f, 0.75f, 1f, 0.35f));
				out.add(new Bit(tip, 1.1f * k, 0.95f, 1f, 1f, 1f));
			}
		}
		Matrix4f pod = bones[c.bones.indexOf("pod")];
		if (pod != null) {
			for (int n = 0; n < 4; n++) {
				for (int j = 0; j < 8; j++) {
					float age = ((j + t * 1.7f) % 8f) / 8f, s = 1.4f * (1f - age * 0.55f);
					int step = (int) (age * 7f), id = n * 40 + j;
					out.add(new Bit(pod.transformPosition((n < 2 ? -5.4f : 5.4f) + (HulkbusterCracks.hash(id, 0, step) - 0.5f) * age, -2.2f - age * 3.6f,
							(n % 2 == 0 ? -2.8f : 2f) + (HulkbusterCracks.hash(id, 2, step) - 0.5f) * age, new Vector3f()), s, 1f, 0.85f - 0.6f * age, 0.5f - 0.45f * age, 0.8f * (1f - age)));
				}
			}
		}
		var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
		Vector3f left = new Vector3f(camera.getLeftVector()), up = new Vector3f(camera.getUpVector());
		out.sort((a, b) -> Float.compare(b.at.lengthSquared(), a.at.lengthSquared()));
		for (Bit b : out) {
			if (b.a <= 0.01f || b.at.lengthSquared() < 0.09f) {
				continue; // never over the lens
			}
			float s = b.size * HulkbusterClip.UNIT * 0.5f;
			for (int j = 0; j < 4; j++) {
				float l = j == 0 || j == 3 ? s : -s, u = j < 2 ? s : -s;
				vc.addVertex(b.at.x + left.x * l + up.x * u, b.at.y + left.y * l + up.y * u, b.at.z + left.z * l + up.z * u).setColor(b.r, b.g, b.b, Math.min(1f, b.a));
			}
		}
	}

	private static void burst(List<Bit> out, Matrix4f base, float x, float y, float z, float d, int count, boolean cold, int id) {
		if (d < 0f || d > 13f) {
			return;
		}
		for (int i = 0; i < count; i++) {
			float life = 4f + 9f * HulkbusterCracks.hash(i, id, 1);
			if (d > life) {
				continue;
			}
			float vx = (HulkbusterCracks.hash(i, id, 2) - 0.5f) * 1f, vy = HulkbusterCracks.hash(i, id, 3) * 0.7f - 0.1f, vz = -0.75f * HulkbusterCracks.hash(i, id, 4), e = d / life;
			Vector3f at = base.transformPosition(x + vx * d, Math.max(0.15f, y + vy * d - 0.05f * d * d), z + vz * d, new Vector3f());
			out.add(new Bit(at, 0.32f * (1f - e * 0.5f), cold ? 0.75f : 1f, cold ? 0.9f : 0.9f - 0.35f * e, cold ? 1f : 0.6f - 0.5f * e, 1f - e));
		}
	}
}
