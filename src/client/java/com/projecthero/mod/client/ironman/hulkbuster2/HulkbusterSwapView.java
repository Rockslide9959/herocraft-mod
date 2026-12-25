package com.projecthero.mod.client.ironman.hulkbuster2;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.joml.Matrix4f;
import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.quirk.QuirkCameraFx;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterClip;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterSwap;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Hulkbuster V2: a wrecked part drops off the worn suit and Veronica's new one closes round the limb -- that part's own stretch
 * of the suit-up, played on the suit as it stands or walks (measured from the part it hangs on, so it moves with the body).
 */
final class HulkbusterSwapView {
	private static final Map<UUID, Seen> SEEN = new HashMap<>();
	private static final float DROP_TICKS = 22f, BLEND = 8f;

	/** One swap as this client sees it. */
	private static final class Seen {
		long start;
		double clock;
		float heard;
	}

	/** What is played: the bones, what they hang on, the clip's stretch, whose pilot limb shows. */
	private record Stretch(String bones, String anchor, float from, float to, int pilotAt) {
	}

	private static final Stretch[] STRETCHES = new Stretch[HulkbusterPlates.COUNT];
	static {
		STRETCHES[HulkbusterPlates.HEAD] = new Stretch("head|helm_.*|visor", "torso", 155f, 197f, 6);
		STRETCHES[HulkbusterPlates.TORSO] = new Stretch("torso|chest_.|side_.|fl_back.*|collar_.*|belly|spine|reactor|belt_.", "hips", 12f, 117f, -1);
		STRETCHES[HulkbusterPlates.RARM] = new Stretch("(arm|fore|fist|upper|ring|fl_fore|fl_upper|pauld)_r|pod_r.*", "torso", 64f, 160f, 9);
		STRETCHES[HulkbusterPlates.LARM] = new Stretch("(arm|fore|fist|upper|ring|fl_fore|fl_upper|pauld)_l|pod_l.*", "torso", 73f, 164f, 12);
		STRETCHES[HulkbusterPlates.RLEG] = new Stretch(leg("r"), "hips", 7f, 62f, 15);
		STRETCHES[HulkbusterPlates.LLEG] = new Stretch(leg("l"), "hips", 12f, 64f, 18);
	}

	private HulkbusterSwapView() {
	}

	private static String leg(String s) {
		return "(thigh|shin|foot|toe|heel|sole|frame_s|frame_t|shinF|shinB|knee|thighF|thighB|gus|fl_shin|fl_thighA|fl_thighB)_" + s;
	}

	private static double age(Player p, HulkbusterSwap swap, float partial) {
		Seen s = SEEN.get(p.getUUID());
		return s != null && s.start == swap.start() ? s.clock + partial : p.level().getGameTime() + partial - swap.start();
	}

	/** Is the part off the worn suit's own picture now? */
	static boolean off(Player p, HulkbusterSwap swap) {
		return age(p, swap, 0f) >= HulkbusterSwap.DROP;
	}

	/** First person: how far the hand of a changing arm is out of view, 0..1. */
	static float handAway(Player p, boolean right, float partial) {
		HulkbusterSwap swap = HulkbusterPlates.swap(p);
		if (!swap.active() || swap.part() != (right ? HulkbusterPlates.RARM : HulkbusterPlates.LARM)) {
			return 0f;
		}
		double a = age(p, swap, partial);
		return HulkbusterBuildView.ease((float) a, 0f, HulkbusterSwap.DROP) * (1f - HulkbusterBuildView.ease((float) a, HulkbusterSwap.TICKS - 9f, HulkbusterSwap.TICKS));
	}

	private static float clipTime(Stretch s, double age) {
		float k = Mth.clamp((float) (age - HulkbusterSwap.DROP) / (HulkbusterSwap.TICKS - HulkbusterSwap.DROP), 0f, 1f);
		return Mth.lerp(k, s.from, s.to);
	}

	static void clear() {
		SEEN.clear();
	}

	/** Once a tick for every player in view: the clock, the sounds, a small shake for the wearer. */
	static void tick(Minecraft mc, AbstractClientPlayer p) {
		HulkbusterSwap swap = HulkbusterPlates.swap(p);
		if (!swap.active()) {
			SEEN.remove(p.getUUID());
			return;
		}
		Seen s = SEEN.get(p.getUUID());
		if (s == null || s.start != swap.start()) {
			s = new Seen();
			s.start = swap.start();
			s.clock = mc.level.getGameTime() - swap.start();
			SEEN.put(p.getUUID(), s);
		}
		s.clock += 1.0;
		double off = mc.level.getGameTime() - swap.start() - s.clock;
		s.clock += Math.abs(off) > 20 ? off : off * 0.1;
		HulkbusterClip c = HulkbusterClip.get();
		Stretch st = STRETCHES[swap.part()];
		float t = clipTime(st, s.clock);
		Vec3 at = HulkbusterPlates.at(p, swap.part());
		if (s.heard == 0f && s.clock >= HulkbusterSwap.DROP) {
			HulkbusterSounds.play(p, "arm_lock", at, false);
		}
		for (HulkbusterClip.Cue cue : c.cues) {
			float when = HulkbusterSounds.start(cue, true);
			if (when > Math.max(s.heard, st.from) && when <= t && c.bones.get(cue.bone()).name().matches(st.bones)) {
				HulkbusterSounds.play(p, cue.slot(), at, true);
			}
		}
		for (HulkbusterClip.Hit hit : c.hits) {
			if (mc.player == p && hit.power() >= 0.5f && hit.at() > Math.max(s.heard, st.from) && hit.at() <= t
					&& c.bones.get(hit.bone()).name().matches(st.bones)) {
				QuirkCameraFx.shake(0.2f * hit.power(), 6);
			}
		}
		s.heard = s.clock >= HulkbusterSwap.DROP ? Math.max(t, 0.01f) : 0f;
	}

	static void render(WorldRenderContext context, float partial) {
		Minecraft mc = Minecraft.getInstance();
		for (AbstractClientPlayer p : mc.level.players()) {
			HulkbusterSwap swap = HulkbusterPlates.swap(p);
			if (!swap.active() || !HulkbusterPlates.wearing(p) || p.isInvisible()) {
				continue;
			}
			boolean inside = HulkbusterBuildRenderer.ownEyes(p);
			Vec3 at = p.getPosition(partial).subtract(context.camera().getPosition());
			PoseStack pose = context.matrixStack();
			pose.pushPose();
			pose.translate(at.x, at.y, at.z);
			pose.mulPose(new Quaternionf().rotationY((180f - (inside ? p.getViewYRot(partial) : Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot))) * Mth.DEG_TO_RAD));
			pose.scale(-HulkbusterClip.UNIT, HulkbusterClip.UNIT, HulkbusterClip.UNIT);
			draw(p, swap, partial, pose, context.consumers(), mc.getEntityRenderDispatcher().getPackedLightCoords(p, partial), inside);
			pose.popPose();
		}
	}

	private static void draw(AbstractClientPlayer p, HulkbusterSwap swap, float partial, PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers, int light,
			boolean inside) {
		HulkbusterClip c = HulkbusterClip.get();
		Stretch st = STRETCHES[swap.part()];
		float age = (float) age(p, swap, partial);
		if (age < HulkbusterSwap.DROP) {
			return;
		}
		float fall = age - HulkbusterSwap.DROP;
		Matrix4f base = new Matrix4f(pose.last().pose());
		boolean arm = swap.part() == HulkbusterPlates.RARM || swap.part() == HulkbusterPlates.LARM;
		if (inside && arm) {
			reach(c, swap.part() == HulkbusterPlates.RARM, age, base);
		} else if (fall < DROP_TICKS) { // the old one: lets go, swings out and drops
			HulkbusterClip.Frame shut = c.play(c.track(true, false), c.length, null);
			float side = swap.part() == HulkbusterPlates.RARM || swap.part() == HulkbusterPlates.RLEG ? -1f : 1f;
			float[] mid = c.bones.get(c.bone(st.bones.startsWith("(arm") ? side < 0 ? "arm_r" : "arm_l" : st.bones.startsWith("(") ? side < 0 ? "shin_r" : "shin_l"
					: swap.part() == HulkbusterPlates.HEAD ? "head" : "belly")).pivot();
			boolean front = swap.part() == HulkbusterPlates.HEAD || swap.part() == HulkbusterPlates.TORSO;
			float y = Math.max(-mid[1] + 2f, -0.105f * fall * fall);
			Matrix4f gone = new Matrix4f(base).translate(front ? 0f : side * fall * 0.35f, y, front ? -fall * 0.6f : 0f)
					.translate(mid[0], mid[1], mid[2]).rotateZ(front ? 0f : side * fall * 0.05f).rotateX(front ? -fall * 0.06f : fall * 0.02f)
					.translate(-mid[0], -mid[1], -mid[2]);
			HulkbusterBuildRenderer.pieces(c, shut, st.bones, gone, HulkbusterPlateSkin.wrecked(), null, 0f, buffers, light);
		}
		float t = clipTime(st, age);
		HulkbusterClip.Frame f = c.play(c.track(true, false), t, null);
		// from the joint it hangs on: the suit's own body stands where the clip's would
		Matrix4f hung = new Matrix4f(base).mul(HulkbusterBuildRenderer.matrix(f.bones[c.bone(st.anchor)]).invert());
		float blend = Mth.clamp((age - HulkbusterSwap.TICKS + BLEND) / BLEND, 0f, 1f);
		if (swap.part() == HulkbusterPlates.TORSO) {
			HulkbusterClip.Frame collar = c.play(c.track(true, false), Math.min(171f, t + 54f), null);
			for (int i = 0; i < f.bones.length; i++) {
				if (c.bones.get(i).name().startsWith("collar") && collar.bones[i] != null) { // the collar closes much later in the suit-up
					f.bones[i] = HulkbusterClip.mul(f.bones[c.bone(st.anchor)], HulkbusterClip.mul(inverse(collar.bones[c.bone(st.anchor)]), collar.bones[i]));
				}
			}
		}
		HulkbusterClip.Frame seated = c.play(c.track(true, false), Math.max(t, 120f), null); // the pilot as they sit in it
		if (!inside || swap.part() != HulkbusterPlates.HEAD) {
			HulkbusterBuildRenderer.pilotLimb(p, seated, new Matrix4f(base).mul(HulkbusterBuildRenderer.matrix(seated.bones[c.bone(st.anchor)]).invert()), st.pilotAt,
					buffers, light);
		}
		java.util.Arrays.fill(f.lights, blend);
		HulkbusterBuildRenderer.pieces(c, f, st.bones, hung, null, base, blend, buffers, light);
	}

	/** First person: the bare arm is held out in front, so its owner sees the pod come and the new one close round it. */
	private static void reach(HulkbusterClip c, boolean right, float age, Matrix4f base) {
		float up = HulkbusterBuildView.ease(age, HulkbusterSwap.DROP, HulkbusterSwap.DROP + 10f) * (1f - HulkbusterBuildView.ease(age, HulkbusterSwap.TICKS - 7f, HulkbusterSwap.TICKS));
		float side = right ? 1f : -1f;
		float[] at = c.bones.get(c.bone(right ? "arm_r" : "arm_l")).pivot();
		base.translate(side * -1f * up, 5.5f * up - 9f * (1f - up), -9f * up).translate(at[0], at[1], at[2])
				.rotateY(side * REACH_IN * Mth.DEG_TO_RAD * up).rotateX(REACH_UP * Mth.DEG_TO_RAD * up).translate(-at[0], -at[1], -at[2]);
	}

	private static final float REACH_UP = 86f, REACH_IN = 16f;

	private static float[] inverse(float[] m) {
		Matrix4f i = HulkbusterBuildRenderer.matrix(m).invert();
		return new float[] { i.m00(), i.m10(), i.m20(), i.m30(), i.m01(), i.m11(), i.m21(), i.m31(), i.m02(), i.m12(), i.m22(), i.m32() };
	}
}
