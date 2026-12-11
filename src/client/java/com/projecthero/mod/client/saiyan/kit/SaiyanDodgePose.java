package com.projecthero.mod.client.saiyan.kit;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.quirk.QuirkKeyframes;
import com.projecthero.mod.saiyan.SaiyanUltraInstinct;
import com.projecthero.mod.saiyan.kit.SaiyanKit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 (user: "at least 10 new dodge animations... calm, lazy, never the same twice in a row"): Ultra Instinct's twelve
 * dodges. The server picks one by where the blow comes from and how high ({@code SaiyanUltraInstinct#pickDodge}) and sends it
 * as a kit anim; here each is a calm peak pose, eased in and out (smoothstep), never snapped:
 * <ul>
 *   <li>the limbs ({@link #apply}, from {@code SaiyanKitPose#apply}), not mirrored for left-handers, because the dodge's side is
 *   the world's;</li>
 *   <li>the whole body ({@link #rotate}, from {@code SaiyanKitPose#rotate}): lean, roll, turn and a little rise or sink. The
 *   moves that really carry him (the side steps, the low slides, the back glide) start drawn where he stood and ease over to
 *   where the server put him, so the teleport reads as a glide. Only on your own player: other viewers already interpolate it;</li>
 *   <li>first person ({@link #camera}, {@code mixin.SaiyanDodgeCameraMixin}): the same glide for the eye, and a soft sway of the
 *   view, scaled by "Distortion Effects".</li>
 * </ul>
 * Body values: side (+ = his right, blocks), up, forward, lean (+ = forward, degrees), roll (+ = the top to his right), turn
 * (+ = to his left). Signs into the render frame (after {@code setupRotations}: +X his right, -Z ahead) are worked out once in
 * {@link #rotate}.
 */
public final class SaiyanDodgePose {
	private SaiyanDodgePose() {
	}

	/** One dodge: its length, when the peak is reached and left, the peak body values and the peak limb pose (16 columns). */
	private record Dodge(float len, float in, float out, float side, float up, float fwd, float lean, float roll, float turn, float[] limbs,
			Vec3 carry) {
	}

	private static final Dodge[] DODGES = new Dodge[SaiyanKit.ANIM_DODGE_LAST - SaiyanKit.ANIM_DODGE_FIRST + 1];

	/** Relaxed: hands low and a little out, the Ultra Instinct stance. */
	private static float[] limbs(float rax, float ray, float raz, float lax, float lay, float laz, float bx, float by, float rlx, float rlz, float llx,
			float llz, float head) {
		return QuirkKeyframes.f(0, rax, ray, raz, lax, lay, laz, bx, by, rlx, 0, rlz, llx, 0, llz, head);
	}

	private static void put(int id, float len, float in, float out, float side, float up, float fwd, float lean, float roll, float turn, float[] limbs,
			Vec3 carry) {
		DODGES[id - SaiyanKit.ANIM_DODGE_FIRST] = new Dodge(len, in, out, side, up, fwd, lean, roll, turn, limbs, carry);
	}

	static {
		double step = SaiyanUltraInstinct.DODGE_STEP;
		// head slips: the head and shoulders tip off the line, the feet stay put
		put(SaiyanKit.ANIM_DODGE_SLIP_L, 14, 3.5f, 7.5f, -0.1f, -0.03f, 0, 5, -13, 6,
				limbs(-0.45f, -0.15f, 0.25f, -0.2f, 0.1f, -0.35f, 0.08f, 0.18f, 0.1f, 0.06f, -0.08f, -0.12f, 0.05f), null);
		put(SaiyanKit.ANIM_DODGE_SLIP_R, 14, 3.5f, 7.5f, 0.1f, -0.03f, 0, 5, 13, -6,
				limbs(-0.2f, -0.1f, 0.35f, -0.45f, 0.15f, -0.25f, 0.08f, -0.18f, -0.08f, 0.12f, 0.1f, -0.06f, 0.05f), null);
		// lean back: the trunk sways back from the hips, the chin up watching the blow go by, arms drifting forward
		put(SaiyanKit.ANIM_DODGE_LEAN_BACK, 16, 4, 8.5f, 0, -0.04f, -0.18f, -20, 0, 0,
				limbs(-0.35f, 0, 0.3f, -0.35f, 0, -0.3f, -0.12f, 0, -0.22f, 0.05f, 0.25f, -0.05f, -0.25f), null);
		// duck: down under it, a long lunge, the hands up loose
		put(SaiyanKit.ANIM_DODGE_DUCK, 14, 3, 7, 0, -0.38f, 0.05f, 16, 0, 0,
				limbs(-0.95f, -0.3f, 0.1f, -0.65f, 0.3f, -0.1f, 0.25f, 0.1f, -0.65f, 0.08f, 0.45f, -0.08f, -0.35f), null);
		// low slides: down and across, a hand out for balance
		put(SaiyanKit.ANIM_DODGE_SLIDE_L, 16, 4, 8, 0, -0.32f, 0, 10, -9, 8,
				limbs(-0.15f, 0, 0.75f, -0.35f, 0, -0.3f, 0.2f, 0.1f, -0.3f, 0.3f, 0.25f, -0.4f, -0.2f), new Vec3(step * 0.8, 0, 0));
		put(SaiyanKit.ANIM_DODGE_SLIDE_R, 16, 4, 8, 0, -0.32f, 0, 10, 9, -8,
				limbs(-0.35f, 0, 0.3f, -0.15f, 0, -0.75f, 0.2f, -0.1f, 0.25f, 0.4f, -0.3f, -0.3f, -0.2f), new Vec3(-step * 0.8, 0, 0));
		// side steps: the hips lead, a quarter turn into it, hardly a lift
		put(SaiyanKit.ANIM_DODGE_STEP_L, 14, 4, 7.5f, 0, 0.05f, 0, 3, 4, 16,
				limbs(-0.25f, 0, 0.3f, -0.3f, 0, -0.45f, 0.05f, 0.15f, 0.1f, 0.12f, -0.12f, -0.3f, 0.02f), new Vec3(step, 0, 0));
		put(SaiyanKit.ANIM_DODGE_STEP_R, 14, 4, 7.5f, 0, 0.05f, 0, 3, -4, -16,
				limbs(-0.3f, 0, 0.45f, -0.25f, 0, -0.3f, 0.05f, -0.15f, -0.12f, 0.3f, 0.1f, -0.12f, 0.02f), new Vec3(-step, 0, 0));
		// pivot: a slow turn side-on on the front foot, the blow brushing past the chest
		put(SaiyanKit.ANIM_DODGE_PIVOT, 16, 5, 8.5f, 0, 0, 0, 2, 0, -72,
				limbs(-0.2f, 0, 0.15f, -0.4f, 0.2f, -0.2f, 0, 0, -0.15f, 0.05f, 0.2f, -0.12f, 0), null);
		// back glide: feet barely off the ground, drifting back, arms trailing in front
		put(SaiyanKit.ANIM_DODGE_GLIDE_BACK, 16, 5, 9, 0, 0.1f, 0, -6, 0, 0,
				limbs(-0.4f, 0, 0.2f, -0.4f, 0, -0.2f, -0.05f, 0, 0.12f, 0.06f, 0.2f, -0.06f, -0.08f), new Vec3(0, 0, -step * 0.9));
		// rise over a low blow: up off the ground with the knees drawn, arms out
		put(SaiyanKit.ANIM_DODGE_RISE, 14, 4, 7, 0, 0.55f, 0, -5, 0, 0,
				limbs(-0.35f, 0, 0.55f, -0.35f, 0, -0.55f, -0.08f, 0, -0.85f, 0.05f, -0.35f, -0.05f, 0.15f), null);
		// shoulder roll: the near shoulder dips and turns away, the far hand comes up
		put(SaiyanKit.ANIM_DODGE_SHOULDER, 14, 3.5f, 7, 0, -0.06f, 0, 7, -9, -32,
				limbs(0.15f, 0, 0.1f, -0.75f, 0.3f, -0.2f, 0.15f, -0.3f, -0.1f, 0.06f, 0.15f, -0.06f, 0.1f), null);
	}

	private static Dodge of(int id) {
		return SaiyanKit.dodgeAnim(id) ? DODGES[id - SaiyanKit.ANIM_DODGE_FIRST] : null;
	}

	/** How far into the peak, 0..1..0, eased in to {@code in} and out from {@code out} to the end. */
	private static float weight(Dodge d, float age) {
		if (age <= 0f || age >= d.len()) {
			return 0f;
		}
		float k = age < d.in() ? age / d.in() : age > d.out() ? 1f - (age - d.out()) / (d.len() - d.out()) : 1f;
		return k * k * (3f - 2f * k);
	}

	/** The share of the carry still to come: 1 at the start (drawn where he stood), easing to 0 by the peak's end. */
	private static float carryLeft(Dodge d, float age) {
		float k = Mth.clamp(age / (d.in() + 2.5f), 0f, 1f);
		float e = k * k * (3f - 2f * k);
		return 1f - e;
	}

	/** True if this anim is a dodge and still running. */
	public static boolean running(int id, float age) {
		Dodge d = of(id);
		return d != null && age < d.len();
	}

	/** The limbs. True if a dodge posed them. */
	static boolean apply(HumanoidModel<?> model, int id, float age, float t) {
		Dodge d = of(id);
		if (d == null || age >= d.len()) {
			return false;
		}
		float w = weight(d, age);
		if (w > 0f) {
			float[] p = d.limbs().clone();
			// a breath of movement at the peak, so it never looks frozen
			p[7] += 0.02f * Mth.sin(t * 0.35f) * w;
			QuirkKeyframes.apply(model, p, w);
		}
		return true;
	}

	/** The whole body, in {@code setupRotations}' frame. */
	static void rotate(Player p, PoseStack pose, int id, float age, float partial) {
		Dodge d = of(id);
		if (d == null || age >= d.len()) {
			return;
		}
		float w = weight(d, age);
		Vec3 off = new Vec3(d.side() * w, d.up() * w, d.fwd() * w);
		if (d.carry() != null && p == Minecraft.getInstance().player) {
			off = off.add(d.carry().scale(-carryLeft(d, age))); // drawn back where he stood, gliding over
		}
		if (d.up() < 0f || id == SaiyanKit.ANIM_DODGE_RISE) {
			off = new Vec3(off.x, d.up() * Mth.sin(Mth.PI * Mth.clamp(age / d.len(), 0f, 1f)) * 1.15f, off.z);
		}
		// the carry and offsets are in the look's frame (the server stepped by the head's yaw): turn into the body's for them
		float delta = Mth.wrapDegrees(p.getViewYRot(partial) - Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot));
		pose.mulPose(Axis.YP.rotationDegrees(-delta));
		pose.translate((float) off.x, (float) off.y, (float) -off.z);
		pose.mulPose(Axis.YP.rotationDegrees(delta));
		pose.translate(0.0f, 0.9f, 0.0f);
		if (d.turn() != 0f) {
			pose.mulPose(Axis.YP.rotationDegrees(d.turn() * w));
		}
		if (d.roll() != 0f) {
			pose.mulPose(Axis.ZP.rotationDegrees(-d.roll() * w));
		}
		if (d.lean() != 0f) {
			pose.mulPose(Axis.XP.rotationDegrees(-d.lean() * w * LEAN_SIGN));
		}
		pose.translate(0.0f, -0.9f, 0.0f);
	}

	/** Vanilla's frame: a negative X turn tips the top forward (the elytra's -90). Kept as one switch in case it reads backwards. */
	private static final float LEAN_SIGN = 1f;

	/**
	 * First person: where the eye is drawn this frame relative to the body ({x right, y up, z forward} in the look's frame) and the
	 * view's sway {yaw, pitch} in degrees; null when no dodge runs.
	 */
	public static float[] camera(Player p, float partial) {
		float[] a = SaiyanKitClient.anim(p, partial);
		if (a == null) {
			return null;
		}
		int id = (int) a[0];
		float age = a[1];
		Dodge d = of(id);
		if (d == null || age >= d.len()) {
			return null;
		}
		float w = weight(d, age);
		float fx = Minecraft.getInstance().options.screenEffectScale().get().floatValue();
		Vec3 off = new Vec3(d.side() * w, d.up() * w * 0.6, d.fwd() * w);
		if (d.carry() != null) {
			off = off.add(d.carry().scale(-carryLeft(d, age)));
		}
		// the head tips with the body: a lean or roll moves the eye sideways and down a little too
		double headOff = 1.6 * Math.sin(Math.toRadians(d.roll() * w));
		off = off.add(headOff * 0.5, 0, 1.6 * Math.sin(Math.toRadians(d.lean() * w)) * 0.35);
		float yaw = -d.turn() * w * 0.12f * fx;
		float pitch = (d.lean() * w * 0.18f + (d.up() < -0.2f ? 4f * w : 0f)) * fx;
		return new float[] { (float) off.x, (float) off.y, (float) off.z, yaw, pitch };
	}
}
