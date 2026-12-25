package com.projecthero.mod.client.ghostrider;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.client.HipBend;
import com.projecthero.mod.client.quirk.QuirkFirstPersonPose;
import com.projecthero.mod.client.quirk.QuirkKeyframes;
import com.projecthero.mod.ghostrider.GhostRiderChainWear;
import com.projecthero.mod.ghostrider.data.GhostRiderState;
import com.projecthero.mod.ghostrider.entity.HellCycleEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11: how Ghost Rider's body does the chain, breath and shotgun moves, in third person (on the humanoid model, mirrored for
 * left-handers) and in first person (the shared arm clips of {@link QuirkFirstPersonPose}). The chain arm follows
 * {@link GhostRiderMotion}; the other arm, the torso and the legs carry the weight of the swing.
 */
public final class GhostRiderMovePose {
	private static final float HALF_PI = Mth.HALF_PI;

	private GhostRiderMovePose() {
	}

	private static void set(ModelPart part, float w, float x, float y, float z) {
		part.xRot = Mth.lerp(w, part.xRot, x);
		part.yRot = Mth.lerp(w, part.yRot, y);
		part.zRot = Mth.lerp(w, part.zRot, z);
	}

	/** Turns the torso and carries both shoulders round with it, so the arms stay on. */
	private static void twist(HumanoidModel<?> m, float w, float yaw) {
		float y = yaw * w;
		m.body.yRot += y;
		m.rightArm.z += Mth.sin(y) * 5f;
		m.rightArm.x += (1f - Mth.cos(y)) * 5f;
		m.leftArm.z -= Mth.sin(y) * 5f;
		m.leftArm.x -= (1f - Mth.cos(y)) * 5f;
	}

	/** A wide, planted stance; {@code front} = how far the off-side foot is forward. */
	private static void stance(HumanoidModel<?> m, float w, float front, float side) {
		ModelPart mainLeg = side > 0 ? m.rightLeg : m.leftLeg, offLeg = side > 0 ? m.leftLeg : m.rightLeg;
		set(mainLeg, w, front, 0f, 0.1f * side);
		set(offLeg, w, -front, 0f, -0.1f * side);
	}

	private static void head(HumanoidModel<?> m, float w, float add) {
		m.head.xRot += add * w;
		m.hat.copyFrom(m.head);
	}

	private static void lean(HumanoidModel<?> m, float w, float pitch) {
		if (!m.crouching) {
			HipBend.pitch(m, w, pitch);
		}
	}

	/** v0.18.11: the chain hanging in his fist after a move, ready; then two swings of the arm wind it back round him. */
	static void carry(Player p, GhostRiderState s, HumanoidModel<?> m, ModelPart fist, ModelPart other, float side, float partial) {
		if (s.chainHold <= 0L) {
			return;
		}
		double t = p.level().getGameTime() + (double) partial;
		boolean riding = p.isPassenger();
		float in = GhostRiderMotion.smooth((float) (t - (s.chainHold - GhostRiderChainWear.HOLD_TICKS)) / 5f);
		float wrap = GhostRiderChainWear.wrapping(s, t);
		float w = (wrap < 0f ? t < s.chainHold ? in : 0f : 1f - GhostRiderMotion.smooth(wrap / 4f)) * (m.attackTime > 0f ? 0.2f : p.getMainHandItem().isEmpty() ? 0.75f : 0.3f) * GhostRiderChainWear.there(s, t);
		if (w > 0f) {
			set(fist, w, riding ? -0.25f : -0.42f, 0f, (riding ? 0.6f : 0.22f) * side);
		}
		if (wrap >= 0f) {
			float a = wrap / GhostRiderChainWear.WRAP_TICKS * Mth.TWO_PI * 2f;
			float k = Math.min(1f, wrap / 3f) * GhostRiderMotion.smooth((GhostRiderChainWear.WRAP_TICKS - wrap) / 5f) * GhostRiderChainWear.there(s, t);
			set(fist, k, -1.55f - 0.65f * Mth.cos(a), (-0.45f - 0.6f * Mth.sin(a)) * side, 0.1f * side);
			set(other, k * 0.8f, -0.15f, 0f, -0.6f * side);
			if (!riding) {
				twist(m, k, 0.16f * Mth.sin(a) * side);
			}
		}
	}

	/** v0.18.11: as a chain move begins his hand is at his hip, on the loose end; it is off again before the move is properly under way. */
	static void grab(Player p, GhostRiderState s, HumanoidModel<?> m) {
		float w = grabbing(s, p.level().getGameTime() + (double) Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
		if (w > 0f) {
			boolean right = p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
			set(right ? m.rightArm : m.leftArm, w, 0.4f, 0f, right ? 0.06f : -0.06f);
		}
	}

	/** How much his hand is still on the worn chain, 0..1. */
	private static float grabbing(GhostRiderState s, double t) {
		return s.chainHold != GhostRiderChainWear.IN_USE ? 0f : (1f - s.chainFrom) * (1f - GhostRiderMotion.smooth((float) (t - s.chainAt) / (GhostRiderChainWear.GRAB_TICKS - 0.5f)));
	}

	/** The moves that run for as long as a key (or the chain) holds. */
	static void held(Player p, GhostRiderState s, HumanoidModel<?> m, ModelPart fist, ModelPart other, float side, float partial) {
		long now = p.level().getGameTime();
		float t = (now % 100000L) + partial;
		boolean riding = p.isPassenger();
		if (s.stareTarget != -1) {
			float in = GhostRiderMotion.smooth((now - s.stareAt + partial) / 5f);
			float press = GhostRiderMotion.smooth((now - s.stareAt + partial - 8f) / 14f), shake = 0.025f * Mth.sin(t * 2.4f) * press;
			if (s.stareLift) {
				// one fist round its throat, straight-armed; the other clenched low; the skull pushed into its face
				set(fist, in, -HALF_PI - 0.78f + shake, -0.66f * side, 0f);
				twist(m, in, -0.5f * side);
				m.head.xRot = Mth.lerp(in, m.head.xRot, -0.32f);
			} else {
				// too big to lift: he points it out and stares it down
				set(fist, in, m.head.xRot - HALF_PI + shake, m.head.yRot, 0f);
			}
			set(other, in, 0.25f, 0f, (-0.5f - shake * 2f) * side);
			m.head.yRot = Mth.lerp(in, m.head.yRot, s.stareLift ? 0f : m.head.yRot);
			m.hat.copyFrom(m.head);
			stance(m, in, 0.32f, side);
			return;
		}
		if (s.blasting) {
			// leaning into the stream, arms thrown back
			float shake = 0.04f * Mth.sin(t * 2.6f);
			set(m.rightArm, 1f, 0.55f + shake, 0f, 0.45f);
			set(m.leftArm, 1f, 0.55f - shake, 0f, -0.45f);
			if (!riding) {
				lean(m, 1f, 0.28f);
				stance(m, 1f, 0.35f, side);
			}
			return;
		}
		if (s.spinUntil > now) {
			float a = GhostRiderMotion.spin(p, partial);
			set(fist, 1f, -2.85f + 0.2f * Mth.cos(a), 0f, 0.28f * Mth.sin(a));
			set(other, 1f, -0.35f, 0f, -0.75f * side);
			if (!riding) {
				lean(m, 1f, 0.08f * Mth.cos(a));
				stance(m, 1f, 0.3f, side);
			}
			return;
		}
		if (s.guardUntil > now) {
			float a = GhostRiderMotion.spin(p, partial) * 1.8f;
			float in = Math.min(1f, (now - s.guardAt + partial) / 2.5f);
			set(fist, in, m.head.xRot - HALF_PI + 0.08f * Mth.sin(a), m.head.yRot + 0.08f * Mth.cos(a), 0f);
			set(other, in, m.head.xRot - 1.1f, m.head.yRot + 0.55f * side, 0f);
			if (!riding) {
				lean(m, in, 0.1f);
				stance(m, in, 0.3f, side);
			}
			return;
		}
		if (s.hookTarget == -1) {
			return;
		}
		float age = now - s.hookAt + partial;
		switch (s.hookMode) {
			case GhostRiderState.HOOK_HAUL -> {
				float k = GhostRiderMotion.smooth(age / 6f);
				set(fist, 1f, Mth.lerp(k, -1.2f, -3.0f), 0f, 0f);
				set(other, 1f, Mth.lerp(k, -1.2f, -2.8f), 0.3f * side, 0f);
				lean(m, riding ? 0f : 1f, Mth.lerp(k, 0.1f, -0.25f));
			}
			case GhostRiderState.HOOK_SLAM -> {
				float k = GhostRiderMotion.smooth(age / 4f);
				set(fist, 1f, Mth.lerp(k, -3.0f, -0.75f), 0f, 0f);
				set(other, 1f, Mth.lerp(k, -2.8f, -0.75f), 0.3f * side, 0f);
				lean(m, riding ? 0f : 1f, Mth.lerp(k, -0.25f, 0.5f));
				stance(m, riding ? 0f : 1f, 0.45f, side);
			}
			case GhostRiderState.HOOK_SWING -> {
				float a = t * 0.42f;
				set(fist, 1f, -2.7f + 0.25f * Mth.cos(a), 0f, 0.35f * Mth.sin(a));
				set(other, 1f, -2.5f + 0.25f * Mth.cos(a), 0.4f * side, 0.35f * Mth.sin(a));
				lean(m, riding ? 0f : 1f, -0.12f);
				stance(m, riding ? 0f : 1f, 0.35f, side);
			}
			default -> {
				// hauling on a taut chain: both hands on it, weight back
				float tug = 0.07f * Mth.sin(t * 0.8f);
				if (com.projecthero.mod.ghostrider.GhostRiderRide.mounted(p)) {
					set(fist, 1f, 0.85f + tug, 0f, 0.4f * side); // reaching back to what he drags
					return;
				}
				set(fist, 1f, m.head.xRot - 1.35f + tug, m.head.yRot, 0f);
				set(other, 1f, m.head.xRot - 1.15f + tug, m.head.yRot + 0.6f * side, 0f);
				if (!riding) {
					lean(m, 1f, -0.14f);
					stance(m, 1f, -0.4f, side);
				}
			}
		}
	}

	/** The one-off moves. True if {@code animId} was one of these. */
	static boolean play(int animId, float age, float w0, HumanoidModel<?> m, ModelPart fist, ModelPart other, float side) {
		float len = GhostRiderMotion.length(animId);
		float w = Mth.clamp(age / 1.5f, 0f, 1f) * Mth.clamp((len - age) / 3.5f, 0f, 1f); // (a lash starts at once)
		float legs = m.riding ? 0f : w;
		switch (animId) {
			case GhostRiderState.ANIM_LASH_1, GhostRiderState.ANIM_LASH_2 -> {
				float yaw = GhostRiderMotion.lashYaw(animId, age) * side;
				set(fist, w, m.head.xRot * 0.7f - HALF_PI, Mth.clamp(yaw + m.head.yRot, -1.7f, 1.7f), 0f);
				set(other, w, 0.35f, 0f, -0.6f * side);
				twist(m, legs, yaw * 0.28f);
				lean(m, legs, 0.15f);
				stance(m, legs, animId == GhostRiderState.ANIM_LASH_1 ? 0.45f : -0.45f, side);
			}
			case GhostRiderState.ANIM_RIDE_LASH_RIGHT, GhostRiderState.ANIM_RIDE_LASH_LEFT ->
				set(fist, w, m.head.xRot * 0.5f - HALF_PI + 0.25f, Mth.clamp(GhostRiderMotion.lashYaw(animId, age) + m.head.yRot, side > 0 ? -1.2f : -1.9f, side > 0 ? 1.9f : 1.2f), 0f);
			case GhostRiderState.ANIM_SUMMON -> {
				// two fingers to the mouth, the head tipped back into it; then the hand thrown out to where it will come
				float k = GhostRiderMotion.smooth((age - 8f) / 4f);
				set(fist, w, Mth.lerp(k, -2.15f, -1.5f), Mth.lerp(k, -0.62f, 0.7f) * side, 0f);
				head(m, w, Mth.lerp(k, -0.18f, 0f));
			}
			case GhostRiderState.ANIM_DRIFT -> {
				// hanging into the circle, a boot out to the ground
				head(m, w, 0.1f);
			}
			case GhostRiderState.ANIM_LASH_3 -> {
				// drawn back past the hip, then cracked straight out
				float k = GhostRiderMotion.smooth((age - 0.5f) / 2.5f);
				set(fist, w, Mth.lerp(k, 0.8f, m.head.xRot - HALF_PI), Mth.lerp(k, 0.3f * side, m.head.yRot), 0f);
				set(other, w, Mth.lerp(k, -1.3f, 0.5f), 0f, -0.35f * side);
				twist(m, legs, Mth.lerp(k, 0.45f, -0.4f) * side);
				lean(m, legs, 0.22f * k);
				stance(m, legs, 0.5f * k, side);
			}
			case GhostRiderState.ANIM_LASH_4 -> {
				float pitch = GhostRiderMotion.slamPitch(age);
				float k = GhostRiderMotion.smooth((age - 1f) / 5f);
				float x = Math.max(-3.3f, -HALF_PI - pitch); // (no further back than straight up)
				set(fist, w, x, 0f, 0f);
				set(other, w, x + 0.15f, 0.25f * side, 0f);
				lean(m, legs, Mth.lerp(k, -0.3f, 0.55f));
				head(m, w, Mth.lerp(k, -0.2f, 0.2f));
				stance(m, legs, 0.5f * k, side);
			}
			case GhostRiderState.ANIM_SHOTGUN -> {
				// up from the hip, braced in both hands, kicked back by the shot at tick 4
				float up = GhostRiderMotion.smooth(age / 3f);
				float kick = age < 4f ? 0f : Mth.clamp(1f - (age - 4f) / 6f, 0f, 1f);
				set(fist, w, Mth.lerp(up, -0.4f, m.head.xRot - HALF_PI) - 0.45f * kick, m.head.yRot, 0f);
				set(other, w, Mth.lerp(up, -0.4f, m.head.xRot - 1.45f) - 0.4f * kick, m.head.yRot + 0.65f * side, 0f);
				lean(m, legs, 0.1f - 0.3f * kick);
				stance(m, legs, 0.4f, side);
			}
			case GhostRiderState.ANIM_BREATH_END -> head(m, w, -0.15f);
			case GhostRiderState.ANIM_HOOK -> {
				float k = GhostRiderMotion.smooth(age / 3f);
				set(fist, w, Mth.lerp(k, -2.6f, m.head.xRot - HALF_PI), m.head.yRot, 0f);
				set(other, w, 0.4f, 0f, -0.4f * side);
				twist(m, legs, -0.3f * k * side);
				stance(m, legs, 0.4f * k, side);
			}
			case GhostRiderState.ANIM_HOOK_SLAM -> {
				set(fist, w, -0.75f, 0f, 0f);
				set(other, w, -0.75f, 0.3f * side, 0f);
				lean(m, legs, 0.5f);
				stance(m, legs, 0.45f, side);
			}
			case GhostRiderState.ANIM_HOOK_THROW -> {
				float k = GhostRiderMotion.smooth(age / 4f);
				set(fist, w, Mth.lerp(k, -2.7f, m.head.xRot - 1.3f), m.head.yRot, 0f);
				set(other, w, Mth.lerp(k, -2.5f, -0.6f), 0.3f * side, 0f);
				twist(m, legs, -0.35f * k * side);
				lean(m, legs, 0.25f * k);
			}
			case GhostRiderState.ANIM_HOOK_ZIP -> {
				float k = GhostRiderMotion.smooth((age - 2f) / 4f);
				set(fist, w, Mth.lerp(k, m.head.xRot - 1.7f, -0.9f), Mth.lerp(k, 0f, -0.6f * side), 0f);
				set(other, w, 0.7f, 0f, -0.4f * side);
				lean(m, legs, 0.35f);
			}
			case GhostRiderState.ANIM_CYCLONE_BURST -> {
				float k = GhostRiderMotion.smooth(age / 3f);
				set(m.rightArm, w, Mth.lerp(k, -2.8f, -0.25f), 0f, 1.35f * k);
				set(m.leftArm, w, Mth.lerp(k, -2.8f, -0.25f), 0f, -1.35f * k);
				lean(m, legs, 0.2f);
				head(m, w, -0.25f);
				stance(m, legs, 0.3f, side);
			}
			case GhostRiderState.ANIM_JUDGEMENT -> {
				// both fists wrenched up to the sky, then driven into the ground; he drags them back up as the chains rise
				float up = GhostRiderMotion.smooth(age / 5f), down = GhostRiderMotion.smooth((age - 6f) / 4f), rise = GhostRiderMotion.smooth((age - 15f) / 8f);
				float x = Mth.lerp(rise, Mth.lerp(down, -3.0f * up, -0.7f), -1.9f);
				float z = Mth.lerp(rise, Mth.lerp(down, 0.25f, 0.1f), 0.7f);
				set(m.rightArm, w, x, 0f, z);
				set(m.leftArm, w, x, 0f, -z);
				lean(m, legs, Mth.lerp(rise, Mth.lerp(down, -0.25f * up, 0.75f), -0.15f));
				head(m, w, Mth.lerp(rise, Mth.lerp(down, -0.4f, 0.1f), -0.3f));
				stance(m, legs, 0.55f * Math.max(down, 0.4f), side);
			}
			case GhostRiderState.ANIM_DEFLECT -> {
				float k = GhostRiderMotion.smooth(age / 2.5f);
				set(fist, w, m.head.xRot - HALF_PI, Mth.lerp(k, -0.9f, 1.1f) * side + m.head.yRot, 0f);
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	// ---------------------------------------------------------------- first person

	private static float[] f(float tick, float mp, float my, float mr, float mx, float mY, float mz, float op, float oy, float or, float ox,
			float oY, float oz) {
		return QuirkFirstPersonPose.f(tick, mp, my, mr, mx, mY, mz, op, oy, or, ox, oY, oz);
	}

	private static final float[][] FP_LASH_1 = {
			f(0, -14, -24, 0, -0.18f, 0.12f, 0, 0, 0, 0, 0, 0, 0), f(2.5f, -20, 20, 0, 0.22f, 0.16f, -0.2f, 0, 0, 0, 0, 0, 0),
			f(5, -10, 50, 0, 0.5f, 0.04f, -0.1f, 0, 0, 0, 0, 0, 0), f(11, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) };
	private static final float[][] FP_LASH_2 = {
			f(0, -12, 52, 0, 0.5f, 0.08f, 0, 0, 0, 0, 0, 0, 0), f(2.5f, -20, 14, 0, 0.12f, 0.16f, -0.22f, 0, 0, 0, 0, 0, 0),
			f(5, -10, -22, 0, -0.18f, 0.06f, 0, 0, 0, 0, 0, 0, 0), f(11, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) };
	private static final float[][] FP_LASH_3 = {
			f(0, 8, -6, 0, -0.1f, -0.1f, 0.3f, 0, 0, 0, 0, 0, 0), f(3, -18, 18, 0, 0.16f, 0.14f, -0.45f, 0, 0, 0, 0, 0, 0),
			f(6, -14, 14, 0, 0.1f, 0.1f, -0.25f, 0, 0, 0, 0, 0, 0), f(11, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) };
	private static final float[][] FP_LASH_4 = {
			f(0, -20, 8, 0, 0.05f, 0.2f, 0, -20, 8, 0, 0.05f, 0.2f, 0), f(3, -55, 14, 0, 0.14f, 0.42f, 0.05f, -55, 14, 0, 0.14f, 0.42f, 0.05f),
			f(6, -2, 20, 0, 0.18f, -0.05f, -0.3f, -2, 20, 0, 0.18f, -0.05f, -0.3f),
			f(11, 2, 18, 0, 0.14f, -0.1f, -0.2f, 2, 18, 0, 0.14f, -0.1f, -0.2f), f(17, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) };
	private static final float[][] FP_SHOTGUN = {
			f(0, 10, 0, 0, 0, -0.3f, 0, 10, 0, 0, 0, -0.3f, 0), f(3, -10, 12, 0, 0.1f, 0.06f, -0.12f, -10, 34, 0, 0.12f, -0.02f, -0.3f),
			f(4, -10, 12, 0, 0.1f, 0.06f, -0.12f, -10, 34, 0, 0.12f, -0.02f, -0.3f),
			f(5.5f, -26, 10, 0, 0.08f, 0.16f, 0.2f, -24, 32, 0, 0.12f, 0.08f, 0.02f),
			f(11, -10, 12, 0, 0.1f, 0.05f, -0.1f, -10, 34, 0, 0.12f, -0.02f, -0.28f), f(18, 10, 0, 0, 0, -0.3f, 0, 10, 0, 0, 0, -0.3f, 0) };
	private static final float[][] FP_THROW = {
			f(0, -50, 10, 0, 0.08f, 0.35f, 0, 0, 0, 0, 0, 0, 0), f(3, -16, 20, 0, 0.18f, 0.1f, -0.4f, 0, 0, 0, 0, 0, 0),
			f(12, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) };
	private static final float[][] FP_SLAMMED = {
			f(0, 0, 18, 0, 0.16f, -0.08f, -0.25f, 0, 18, 0, 0.16f, -0.08f, -0.25f), f(12, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) };
	private static final float[][] FP_BURST = {
			f(0, -50, 10, 0, 0.05f, 0.35f, 0, -50, 10, 0, 0.05f, 0.35f, 0), f(3, -12, -26, 0, -0.16f, 0.1f, -0.2f, -12, -26, 0, -0.16f, 0.1f, -0.2f),
			f(12, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) };

	private static final float[][] FP_WHISTLE = {
			f(0, 0, 0, 0, 0, -0.1f, 0, 0, 0, 0, 0, 0, 0), f(2, -30, 48, 0, 0.5f, 0.26f, 0.05f, 0, 0, 0, 0, 0, 0),
			f(8, -30, 48, 0, 0.5f, 0.26f, 0.05f, 0, 0, 0, 0, 0, 0), f(14, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) };
	private static final float[][] FP_JUDGEMENT = {
			f(0, 0, 0, 0, 0, -0.1f, 0, 0, 0, 0, 0, -0.1f, 0), f(5, -58, 6, 0, 0.04f, 0.4f, 0, -58, 6, 0, 0.04f, 0.4f, 0),
			f(10, 6, 16, 0, 0.16f, -0.18f, -0.3f, 6, 16, 0, 0.16f, -0.18f, -0.3f), f(15, 6, 16, 0, 0.16f, -0.2f, -0.28f, 6, 16, 0, 0.16f, -0.2f, -0.28f),
			f(23, -34, -10, 0, -0.06f, 0.2f, -0.1f, -34, -10, 0, -0.06f, 0.2f, -0.1f), f(30, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) };

	/** What the local player's own arms do, or null (nothing of his is running). */
	/** The change: both arms up to watch the leather come round them, either side of a burning face, coiled, flung out. */
	private static final float[][] FP_CHANGE = {
			f(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.25f, 0), f(9, -20, 20, 0, 0.1f, 0.16f, -0.1f, -18, 24, 0, 0.08f, 0.12f, -0.1f),
			f(24, -28, 26, 24, 0.14f, 0.2f, -0.14f, -24, 28, -10, 0.1f, 0.18f, -0.14f), f(42, -24, 22, -18, 0.12f, 0.2f, -0.12f, -28, 26, 24, 0.12f, 0.2f, -0.12f),
			f(52, -46, 4, 0, -0.06f, 0.3f, -0.05f, -46, 4, 0, -0.06f, 0.3f, -0.05f), f(74, -44, 6, 6, -0.05f, 0.28f, -0.08f, -44, 6, 6, -0.05f, 0.28f, -0.08f),
			f(84, -14, 14, 0, 0, 0.08f, 0, -14, 14, 0, 0, 0.08f, 0), f(93, -20, 34, 0, 0.2f, 0.06f, 0, -20, 34, 0, 0.2f, 0.06f, 0),
			f(97, -30, -16, 0, -0.2f, 0.2f, -0.1f, -30, -16, 0, -0.2f, 0.2f, -0.1f), f(114, -26, -12, 0, -0.16f, 0.16f, -0.08f, -26, -12, 0, -0.16f, 0.16f, -0.08f),
			f(128, -4, 0, 0, 0, 0, 0, -4, 0, 0, 0, -0.2f, 0), f(138, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.35f, 0) };

	private static QuirkFirstPersonPose.@Nullable Sample change(GhostRiderState s, float age) {
		float t = s.halfShift || s.animId == GhostRiderState.ANIM_REVERT ? Math.min(age, 40f) : com.projecthero.mod.ghostrider.GhostRiderConfig.changeAge(s.half, age);
		int i = 0;
		while (i < FP_CHANGE.length - 2 && t >= FP_CHANGE[i + 1][0]) {
			i++;
		}
		float k = GhostRiderFlames.smooth((t - FP_CHANGE[i][0]) / (FP_CHANGE[i + 1][0] - FP_CHANGE[i][0]));
		float[] v = new float[QuirkFirstPersonPose.COLS];
		for (int c = 0; c < v.length; c++) {
			v[c] = Mth.lerp(k, FP_CHANGE[i][c], FP_CHANGE[i + 1][c]);
		}
		float shake = t > 8f && t < 116f && Math.abs(t - 90f) > 4f ? 1.1f : 0.2f;
		v[1] += shake * Mth.sin(age * 2.7f);
		v[7] += shake * Mth.sin(age * 3.1f + 1f);
		float out = GhostRiderMotion.length(s.animId) - age;
		return new QuirkFirstPersonPose.Sample(v, Mth.clamp(Math.min(age / 5f, out / 8f), 0f, 1f), true);
	}

	public static QuirkFirstPersonPose.@Nullable Sample firstPerson(Player p, float partial) {
		if (p != Minecraft.getInstance().player) {
			return null;
		}
		GhostRiderState s = GhostRiderMotion.state(p);
		if (s == null) {
			return null;
		}
		QuirkFirstPersonPose.Sample at = arms(p, s, partial);
		double t = p.level().getGameTime() + (double) partial;
		float grab = grabbing(s, t);
		if (grab > 0f) {
			// down to his hip and up again with the chain
			float[] v = at == null ? new float[QuirkFirstPersonPose.COLS] : at.v().clone();
			float w = at == null ? 1f : Math.max(0.01f, at.weight());
			v[1] = Mth.lerp(grab, v[1], 14f / w);
			v[2] = Mth.lerp(grab, v[2], 10f / w);
			v[5] -= 0.34f * grab / w;
			return new QuirkFirstPersonPose.Sample(v, at == null ? 1f : w, at != null && at.twoHanded());
		}
		float wrap = GhostRiderChainWear.wrapping(s, t);
		if (at == null && s.chainHold > 0L && t < s.chainHold + GhostRiderChainWear.WRAP_TICKS && !p.isPassenger()) {
			// his fist low by the middle of the view with the chain hanging from it, swaying a little; to wind it on it goes across him and back, twice
			float n = (float) (t % 100000.0), a = Math.max(0f, wrap) / GhostRiderChainWear.WRAP_TICKS * Mth.TWO_PI * 2f, k = wrap < 0f ? 0f : Math.min(1f, wrap / 3f);
			float in = GhostRiderMotion.smooth((float) (t - (s.chainHold - GhostRiderChainWear.HOLD_TICKS)) / 5f), off = GhostRiderMotion.smooth((GhostRiderChainWear.WRAP_TICKS - wrap) / 5f);
			return new QuirkFirstPersonPose.Sample(f(0, -4 + 1.5f * Mth.sin(n * 0.09f) - 6 * k * Mth.sin(a * 0.5f), 0, 52 + 16 * k * Mth.sin(a),
					-0.02f + 0.16f * k * Mth.sin(a), 0.24f + 0.008f * Mth.sin(n * 0.13f) + 0.06f * k * (1f - Mth.cos(a)), -0.2f, 0, 0, 0, 0, 0, 0), (wrap < 0f ? in : off) * GhostRiderChainWear.there(s, t), false);
		}
		return at;
	}

	private static QuirkFirstPersonPose.@Nullable Sample arms(Player p, GhostRiderState s, float partial) {
		long now = p.level().getGameTime();
		float t = (now % 100000L) + partial;
		if (s.blasting) {
			// both fists low at the edges, shaking with the force of it
			float n = 1.2f * Mth.sin(t * 2.6f);
			return new QuirkFirstPersonPose.Sample(f(0, 4 + n, -8, 0, -0.06f, -0.08f, 0.1f, 4 - n, -8, 0, -0.06f, -0.08f, 0.1f), 1f, true);
		}
		if (s.guardUntil > now) {
			float a = GhostRiderMotion.spin(p, partial) * 1.8f;
			float in = Math.min(1f, (now - s.guardAt + partial) / 2.5f);
			return new QuirkFirstPersonPose.Sample(f(0, -14 + 3 * Mth.sin(a), 20 + 3 * Mth.cos(a), 0, 0.2f, 0.08f, -0.3f, 0, 0, 0, 0, 0, 0), in, false);
		}
		if (s.hookTarget != -1 && s.hookMode == GhostRiderState.HOOK_HELD && com.projecthero.mod.ghostrider.GhostRiderRide.mounted(p)) {
			return null; // (it is behind him)
		}
		boolean swing = s.hookTarget != -1 && s.hookMode == GhostRiderState.HOOK_SWING;
		if (s.spinUntil > now || swing) {
			float a = swing ? t * 0.42f : GhostRiderMotion.spin(p, partial);
			return new QuirkFirstPersonPose.Sample(f(0, -48 + 7 * Mth.sin(a), 12 + 9 * Mth.cos(a), 0, 0.1f, 0.34f, -0.05f, 0, 0, 0, 0, 0, 0), 1f, false);
		}
		if (s.hookTarget != -1) {
			float age = now - s.hookAt + partial;
			float k = switch (s.hookMode) {
				case GhostRiderState.HOOK_HAUL -> GhostRiderMotion.smooth(age / 6f);
				case GhostRiderState.HOOK_SLAM -> 1f - GhostRiderMotion.smooth(age / 4f);
				default -> 0f;
			};
			float tug = 1.5f * Mth.sin(t * 0.8f);
			float mp = Mth.lerp(k, -12 + tug, -52), dy = Mth.lerp(k, 0.06f, 0.4f);
			return new QuirkFirstPersonPose.Sample(f(0, mp, 18, 0, 0.16f, dy, -0.15f, mp, 26, 0, 0.12f, dy - 0.05f, -0.05f),
					s.hookMode == GhostRiderState.HOOK_HELD ? Math.min(1f, age / 2f) : 1f, true);
		}
		float age = GhostRiderMotion.age(p, s, partial);
		if ((s.animId == GhostRiderState.ANIM_TRANSFORM || s.animId == GhostRiderState.ANIM_REVERT) && age >= 0f && age < GhostRiderMotion.length(s.animId)) {
			return change(s, age);
		}
		float[][] clip = switch (s.animId) {
			case GhostRiderState.ANIM_LASH_1, GhostRiderState.ANIM_DEFLECT -> FP_LASH_1;
			case GhostRiderState.ANIM_RIDE_LASH_LEFT -> p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? FP_LASH_1 : FP_LASH_2;
			case GhostRiderState.ANIM_RIDE_LASH_RIGHT -> p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? FP_LASH_2 : FP_LASH_1;
			case GhostRiderState.ANIM_SUMMON -> FP_WHISTLE;
			case GhostRiderState.ANIM_LASH_2 -> FP_LASH_2;
			case GhostRiderState.ANIM_LASH_3, GhostRiderState.ANIM_HOOK -> FP_LASH_3;
			case GhostRiderState.ANIM_LASH_4 -> FP_LASH_4;
			case GhostRiderState.ANIM_SHOTGUN -> FP_SHOTGUN;
			case GhostRiderState.ANIM_HOOK_SLAM, GhostRiderState.ANIM_POSSESS -> FP_SLAMMED;
			case GhostRiderState.ANIM_HOOK_THROW, GhostRiderState.ANIM_HOOK_ZIP -> FP_THROW;
			case GhostRiderState.ANIM_CYCLONE_BURST, GhostRiderState.ANIM_FIRE_WALK -> FP_BURST;
			case GhostRiderState.ANIM_JUDGEMENT -> FP_JUDGEMENT;
			default -> null;
		};
		float[] v = clip == null ? null : QuirkKeyframes.sampleN(clip, age, QuirkFirstPersonPose.COLS);
		if (v == null) {
			return null;
		}
		float len = QuirkKeyframes.length(clip);
		boolean two = clip == FP_LASH_4 || clip == FP_SHOTGUN || clip == FP_SLAMMED || clip == FP_BURST || clip == FP_JUDGEMENT;
		return new QuirkFirstPersonPose.Sample(v, Mth.clamp(Math.min((age + 0.5f) / 1.2f, (len - age) / 3f), 0f, 1f), two);
	}
}
