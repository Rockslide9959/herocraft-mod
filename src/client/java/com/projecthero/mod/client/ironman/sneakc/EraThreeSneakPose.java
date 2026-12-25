package com.projecthero.mod.client.ironman.sneakc;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.HipBend;
import com.projecthero.mod.client.ironman.IronManAbilityPose;
import com.projecthero.mod.ironman.ability.era3.sneakc.EraThreeSneakC;
import com.projecthero.mod.ironman.ability.era3.sneakc.Mk11FortressFall;
import com.projecthero.mod.ironman.ability.era3.sneakc.Mk14WarpPunch;
import com.projecthero.mod.ironman.ability.era3.sneakc.Mk15HulkbusterHurl;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * v0.18.11: how the body (third person) and the two hands (first person) play the Sentry Age suits' Sneak + C moves. The beats are the
 * server's own numbers, so a blow lands on the tick it hurts.
 */
public final class EraThreeSneakPose {
	private static final float[] REST = new float[6];

	private EraThreeSneakPose() {
	}

	public static boolean owns(int anim) {
		return anim >= EraThreeSneakC.POSE_FORTRESS && anim <= EraThreeSneakC.POSE_SQUEEZE;
	}

	static float smooth(float k) {
		k = Mth.clamp(k, 0f, 1f);
		return k * k * (3f - 2f * k);
	}

	/** Warp Punch: 0 = cocked, 1 = through the portal. */
	static float punch(float t) {
		return t < Mk14WarpPunch.HIT_TICK - 2 ? 0f : t < Mk14WarpPunch.HIT_TICK ? smooth((t - Mk14WarpPunch.HIT_TICK + 2) / 2f)
				: 1f - smooth((t - Mk14WarpPunch.HIT_TICK - 4) / 4f);
	}

	/** The squeeze: 0 = hands open, 1 = shut, full on each crush. */
	private static float crush(float t) {
		int first = Mk15HulkbusterHurl.SQUEEZE_FIRST, every = Mk15HulkbusterHurl.SQUEEZE_EVERY;
		if (t < first) {
			return smooth((t - first + 3) / 3f);
		}
		float since = t - first - every * Math.min(Mk15HulkbusterHurl.SQUEEZES - 1, (int) ((t - first) / every));
		return since < 2f ? 1f : since < every - 2f ? 1f - 0.7f * smooth((since - 2f) / (every - 4f)) : Mth.lerp(smooth((since - every + 2f) / 2f), 0.3f, 1f);
	}

	/** One move's body, {@code t} ticks in, weight {@code w}. */
	public static void apply(HumanoidModel<?> m, int anim, float t, float w, float age) {
		float aimX = -Mth.HALF_PI + m.head.xRot, aimY = m.head.yRot;
		switch (anim) {
			case EraThreeSneakC.POSE_FORTRESS -> {
				// both hands lift the shield out of the sky, then drag it down with the whole body into a kneel
				int fall = Mk11FortressFall.FORM_TICKS;
				float up = smooth(t / 6f), down = smooth((t - fall) / Mk11FortressFall.FALL_TICKS);
				float strain = Mth.sin(age * 1.7f) * 0.03f * up * (1f - down);
				float x = Mth.lerp(down, Mth.lerp(up, -0.6f, -2.95f), -0.7f) + strain;
				set(m.rightArm, w, x, 0f, Mth.lerp(down, 0.42f * up, 0.12f));
				set(m.leftArm, w, x, 0f, Mth.lerp(down, -0.42f * up, -0.12f));
				HipBend.pitch(m, w, Mth.lerp(down, -0.12f * up, 0.5f));
				set(m.leftLeg, w, Mth.lerp(down, -0.15f, -0.75f), 0f, -0.08f);
				set(m.rightLeg, w, Mth.lerp(down, 0.15f, 0.65f), 0f, 0.08f);
				m.head.xRot = Mth.lerp(w * (1f - down) * up, m.head.xRot, -0.55f);
			}
			case EraThreeSneakC.POSE_CUTS_END -> {
				// out of the blur in a low lunge, the cutting arm swept through, the other thrown back; then up
				float k = smooth((t - 6f) / 7f);
				set(m.rightArm, w, Mth.lerp(k, -1.25f, -0.2f), Mth.lerp(k, -0.95f, 0f), Mth.lerp(k, 0.2f, 0.1f));
				set(m.leftArm, w, Mth.lerp(k, 0.95f, 0.1f), 0f, Mth.lerp(k, -0.6f, -0.1f));
				m.body.yRot = Mth.lerp(w, m.body.yRot, Mth.lerp(k, -0.5f, 0f));
				HipBend.pitch(m, w, Mth.lerp(k, 0.48f, 0f));
				set(m.rightLeg, w, Mth.lerp(k, -0.8f, 0f), 0f, 0.05f);
				set(m.leftLeg, w, Mth.lerp(k, 0.8f, 0f), 0f, -0.05f);
			}
			case EraThreeSneakC.POSE_WARP -> {
				// wound right back, the open left hand marking the spot, then straight through
				float k = punch(t);
				set(m.rightArm, w, Mth.lerp(k, 0.85f, aimX), Mth.lerp(k, 0.45f, aimY - 0.05f), Mth.lerp(k, 0.25f, 0f));
				set(m.leftArm, w, Mth.lerp(k, aimX, 0.5f), Mth.lerp(k, aimY + 0.1f, 0f), Mth.lerp(k, 0f, -0.35f));
				m.body.yRot = Mth.lerp(w, m.body.yRot, Mth.lerp(k, 0.5f, -0.35f));
				HipBend.pitch(m, w, Mth.lerp(k, -0.05f, 0.2f));
				set(m.leftLeg, w, -0.4f, 0f, -0.05f);
				set(m.rightLeg, w, 0.4f, 0f, 0.05f);
			}
			case EraThreeSneakC.POSE_TWIN, EraThreeSneakC.POSE_TWIN_LEFT -> twin(m, w, t, age, anim == EraThreeSneakC.POSE_TWIN ? 1 : -1, aimX, aimY);
			case EraThreeSneakC.POSE_HURL -> {
				// a hand out, up over the helmet with them in it, and an overarm throw off the back foot
				float reach = smooth(t / Mk15HulkbusterHurl.GRAB_TICK);
				float up = smooth((t - Mk15HulkbusterHurl.GRAB_TICK) / (Mk15HulkbusterHurl.UP_TICK - Mk15HulkbusterHurl.GRAB_TICK));
				float cock = smooth((t - Mk15HulkbusterHurl.THROW_TICK + 7) / 5f), go = smooth((t - Mk15HulkbusterHurl.THROW_TICK + 1) / 2f);
				float x = Mth.lerp(up, Mth.lerp(reach, 0f, -1.2f), -2.95f);
				x = Mth.lerp(go, x - 0.35f * cock, -0.75f);
				set(m.rightArm, w, x, Mth.lerp(go, 0f, -0.35f), 0.06f);
				set(m.leftArm, w, Mth.lerp(go, Mth.lerp(cock, -0.25f, -1.5f), 0.7f), 0f, -0.3f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, Mth.lerp(go, 0.35f * cock, -0.45f));
				HipBend.pitch(m, w, Mth.lerp(go, 0.2f * reach * (1f - up) - 0.2f * cock, 0.42f));
				set(m.leftLeg, w, Mth.lerp(cock, 0f, -0.5f), 0f, -0.1f);
				set(m.rightLeg, w, Mth.lerp(cock, 0f, 0.45f), 0f, 0.1f);
			}
			case EraThreeSneakC.POSE_SQUEEZE -> {
				// arms round it, closing three times
				float in = crush(t);
				set(m.rightArm, w, -1.45f, Mth.lerp(in, 0.55f, -0.5f), 0f);
				set(m.leftArm, w, -1.45f, Mth.lerp(in, -0.55f, 0.5f), 0f);
				HipBend.pitch(m, w, Mth.lerp(in, 0.02f, 0.26f));
				set(m.leftLeg, w, -0.4f, 0f, -0.12f);
				set(m.rightLeg, w, 0.35f, 0f, 0.12f);
			}
			default -> {
			}
		}
	}

	/** Twin Beam, for the wearer and (mirrored) the hologram: the arm on side {@code arm} on the target, the other thrown out behind. */
	static void twin(HumanoidModel<?> m, float w, float t, float age, int arm, float aimX, float aimY) {
		float k = smooth((t - 3f) / 5f), shake = t > 8f ? Mth.sin(age * 2.7f + arm) * 0.02f : 0f;
		ModelPart aim = arm > 0 ? m.rightArm : m.leftArm, back = arm > 0 ? m.leftArm : m.rightArm;
		set(aim, w, Mth.lerp(k, 0.3f, aimX) + shake, Mth.lerp(k, 0f, aimY), Mth.lerp(k, 0.5f * arm, 0f));
		set(back, w, 0.35f, 0f, -0.75f * arm);
		m.body.yRot = Mth.lerp(w, m.body.yRot, -0.3f * arm * k);
		HipBend.pitch(m, w, 0.08f * k);
		set(m.rightLeg, w, arm > 0 ? 0.35f : -0.35f, 0f, 0.12f);
		set(m.leftLeg, w, arm > 0 ? -0.35f : 0.35f, 0f, -0.12f);
	}

	private static void set(ModelPart part, float w, float x, float y, float z) {
		part.xRot = Mth.lerp(w, part.xRot, x);
		part.yRot = Mth.lerp(w, part.yRot, y);
		part.zRot = Mth.lerp(w, part.zRot, z);
	}

	// ------------------------------------------------------------------ first person

	private static IronManAbilityPose.Play play(AbstractClientPlayer p) {
		IronManAbilityPose.Play play = IronManAbilityPose.current(p);
		return play != null && owns(play.anim()) ? play : null;
	}

	public static float handWeight(AbstractClientPlayer p) {
		IronManAbilityPose.Play play = play(p);
		if (play == null) {
			return 0f;
		}
		float t = IronManAbilityPose.age(play);
		return Mth.clamp(Math.min(t / 2f, (play.ticks() - t) / 3f), 0f, 1f);
	}

	/** Moves the hand {@code arm} for the move playing now. */
	public static void hand(AbstractClientPlayer p, HumanoidArm arm, PoseStack pose, float w) {
		IronManAbilityPose.Play play = play(p);
		if (play == null) {
			return;
		}
		boolean right = arm == HumanoidArm.RIGHT;
		float side = right ? 1f : -1f;
		float[] v = sample(play.anim(), IronManAbilityPose.age(play), right);
		pose.translate(side * v[0] * w, v[1] * w, v[2] * w);
		pose.translate(side * 0.45f, -0.45f, -0.7f);
		pose.mulPose(Axis.ZP.rotationDegrees(side * v[5] * w));
		pose.mulPose(Axis.YP.rotationDegrees(side * v[4] * w));
		pose.mulPose(Axis.XP.rotationDegrees(v[3] * w));
		pose.translate(-side * 0.45f, 0.45f, 0.7f);
	}

	private static float[] f(float dx, float dy, float dz, float rx, float ry, float rz) {
		return new float[] { dx, dy, dz, rx, ry, rz };
	}

	private static float[] mix(float[] a, float[] b, float k) {
		float[] o = new float[6];
		for (int i = 0; i < 6; i++) {
			o[i] = Mth.lerp(k, a[i], b[i]);
		}
		return o;
	}

	/** The hand's offset {@code t} ticks into {@code anim}: moved (out to its side, up, back), then turned in degrees. */
	private static float[] sample(int anim, float t, boolean right) {
		switch (anim) {
			case EraThreeSneakC.POSE_FORTRESS -> {
				float up = smooth(t / 6f), down = smooth((t - Mk11FortressFall.FORM_TICKS) / Mk11FortressFall.FALL_TICKS);
				return mix(mix(REST, f(-0.02f, 0.45f, 0.1f, 58f, 0f, 0f), up), f(-0.1f, -0.2f, -0.4f, -34f, 8f, 0f), down);
			}
			case EraThreeSneakC.POSE_CUTS_END -> {
				float k = smooth((t - 6f) / 7f);
				return right ? mix(f(-0.65f, 0.05f, -0.3f, 8f, 50f, 25f), REST, k) : REST;
			}
			case EraThreeSneakC.POSE_WARP -> {
				float k = punch(t);
				return right ? mix(f(0.1f, 0.02f, 0.45f, 0f, -8f, 0f), f(-0.28f, 0.16f, -0.75f, 6f, 12f, 0f), k)
						: mix(f(-0.12f, 0.12f, -0.3f, 14f, 6f, 0f), f(0.1f, -0.25f, 0.2f, 0f, 0f, 0f), k);
			}
			case EraThreeSneakC.POSE_TWIN, EraThreeSneakC.POSE_TWIN_LEFT -> {
				float k = smooth((t - 3f) / 5f), shake = t > 8f ? Mth.sin(t * 2.7f) * 0.008f : 0f;
				return right == (anim == EraThreeSneakC.POSE_TWIN) ? mix(REST, f(-0.05f, 0.15f + shake, -0.28f, 14f, 2f, 0f), k)
						: mix(REST, f(0.25f, -0.35f, 0.2f, 0f, 0f, 0f), k);
			}
			case EraThreeSneakC.POSE_HURL -> {
				float reach = smooth(t / Mk15HulkbusterHurl.GRAB_TICK);
				float up = smooth((t - Mk15HulkbusterHurl.GRAB_TICK) / (Mk15HulkbusterHurl.UP_TICK - Mk15HulkbusterHurl.GRAB_TICK));
				float cock = smooth((t - Mk15HulkbusterHurl.THROW_TICK + 7) / 5f), go = smooth((t - Mk15HulkbusterHurl.THROW_TICK + 1) / 2f);
				return right ? mix(mix(mix(REST, f(-0.2f, 0.05f, -0.55f, 0f, 10f, 0f), reach), f(-0.05f, 0.42f, 0.05f + 0.2f * cock, 58f, 4f, 0f), up),
						f(-0.4f, -0.1f, -0.55f, -30f, 20f, 0f), go) : mix(REST, f(-0.05f, 0.1f, -0.2f, 10f, 4f, 0f), cock * (1f - go));
			}
			case EraThreeSneakC.POSE_SQUEEZE -> {
				return mix(f(0.18f, 0.1f, -0.35f, 6f, -12f, 0f), f(-0.24f, 0.08f, -0.45f, 6f, 24f, 0f), crush(t));
			}
			default -> {
				return REST;
			}
		}
	}
}
