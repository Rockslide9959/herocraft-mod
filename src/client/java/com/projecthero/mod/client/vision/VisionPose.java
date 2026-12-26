package com.projecthero.mod.client.vision;

import com.projecthero.mod.vision.Vision;
import com.projecthero.mod.vision.VisionConfig;
import com.projecthero.mod.vision.data.VisionState;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11: the body and first-person hand for the density moves: short plain clips (a jab, a slam, a brace, a lift, a throw) on the
 * player model, read from the synced marks of {@link VisionState}, so every viewer sees the same. Armour and cape follow the model.
 * Negative {@code xRot} swings an arm forward and up.
 */
public final class VisionPose {
	private VisionPose() {
	}

	private static float partial() {
		return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
	}

	static int length(int id) {
		return switch (id) {
			case VisionState.ANIM_SHOT, VisionState.ANIM_LIGHT -> 8;
			case VisionState.ANIM_PHASED, VisionState.ANIM_DASH, VisionState.ANIM_THROW -> 10;
			case VisionState.ANIM_LANCE, VisionState.ANIM_REACH, VisionState.ANIM_BLAST -> 12;
			case VisionState.ANIM_SLAM, VisionState.ANIM_LAND -> 14;
			case VisionState.ANIM_DIAMOND, VisionState.ANIM_ENTOMB, VisionState.ANIM_VEIL -> 16;
			case VisionState.ANIM_MIND -> 20;
			case VisionState.ANIM_DIVE -> 24;
			case VisionState.ANIM_FINISH -> VisionConfig.UNLEASH_FINISH_TICKS + 8;
			default -> 0;
		};
	}

	/** Ticks into the clip, or -1 when none plays. */
	private static float age(Player player, VisionState s, float partial) {
		int id = (int) s.mark(VisionState.ANIM);
		float age = player.level().getGameTime() - s.mark(VisionState.ANIM_START) + partial;
		return id == 0 || age < 0f || age >= length(id) ? -1f : age;
	}

	/** Eased in over the first ticks and out over the last four. */
	private static float weight(float age, int length) {
		float w = Math.min(1f, age / 1.6f) * Math.min(1f, (length - age) / 4f);
		return w * w * (3f - 2f * w);
	}

	/** 0..1 over {@code ticks}, fast out and settling. */
	private static float snap(float age, float ticks) {
		float t = Mth.clamp(age / ticks, 0f, 1f);
		return 1f - (1f - t) * (1f - t);
	}

	public static void apply(Player player, HumanoidModel<?> m) {
		VisionState s = Vision.peek(player);
		if (s == null || !s.hasPower || player.level() == null) {
			return;
		}
		float pt = partial();
		boolean right = player.getMainArm() == HumanoidArm.RIGHT;
		ModelPart fist = right ? m.rightArm : m.leftArm;
		ModelPart other = right ? m.leftArm : m.rightArm;
		float side = right ? 1f : -1f;

		// ---- held: channelling, charging, a creature on the arm
		if (s.unleash) {
			float w = Math.min(1f, (Vision.unleashAge(player) + pt) / 5f);
			set(m.rightArm, w, 0.45f, 0f, 0.75f);
			set(m.leftArm, w, 0.45f, 0f, -0.75f);
		} else if (s.lanceStart > 0L) {
			float t = Mth.clamp((player.level().getGameTime() - s.lanceStart + pt) / VisionConfig.LANCE_FULL_TICKS, 0f, 1f);
			float shake = Mth.sin((player.tickCount + pt) * 2.4f) * 0.03f * t;
			float w = Math.min(1f, t * 6f);
			set(m.rightArm, w, 0.3f + 0.35f * t + shake, 0f, 0.3f);
			set(m.leftArm, w, 0.3f + 0.35f * t - shake, 0f, -0.3f);
		}
		if (s.mark(VisionState.HELD) > 0L) {
			set(fist, 1f, -1.75f, -0.05f * side, 0f);
			set(other, 1f, 0.25f, 0f, -0.15f * side);
		}

		// ---- clips
		float age = age(player, s, pt);
		if (age < 0f) {
			return;
		}
		int id = (int) s.mark(VisionState.ANIM);
		float w = weight(age, length(id));
		switch (id) {
			case VisionState.ANIM_SHOT, VisionState.ANIM_LANCE -> {
				float kick = 1f - snap(age, 5f);
				set(m.rightArm, w * 0.7f, 0.35f, 0f, 0.25f);
				set(m.leftArm, w * 0.7f, 0.35f, 0f, -0.25f);
				head(m, w * kick * -0.25f);
			}
			case VisionState.ANIM_LIGHT -> {
				float out = snap(age, 2.5f);
				twist(m, side, w * Mth.lerp(out, 0.35f, -0.45f));
				set(fist, w, Mth.lerp(out, 0.4f, -1.55f), 0f, 0f);
				set(other, w, Mth.lerp(out, -0.9f, 0.3f), 0f, -0.15f * side);
			}
			case VisionState.ANIM_PHASED -> { // the open other hand, straight through
				float out = snap(age, 3f);
				twist(m, side, w * Mth.lerp(out, -0.3f, 0.55f));
				set(other, w, -1.6f, Mth.lerp(out, -0.5f, 0.15f) * side, 0f);
				set(fist, w, 0.4f, 0f, 0.2f * side);
			}
			case VisionState.ANIM_SLAM -> { // both fists up, then down
				float down = snap(age - 3f, 3f);
				float x = Mth.lerp(down, -2.9f, -0.55f);
				set(m.rightArm, w, x, -0.15f, 0f);
				set(m.leftArm, w, x, 0.15f, 0f);
				bend(m, w * down * 0.35f);
			}
			case VisionState.ANIM_REACH -> {
				float out = snap(age, 4f);
				twist(m, side, w * -0.3f * out);
				set(fist, w, Mth.lerp(out, -0.6f, -1.6f), -0.05f * side, 0f);
			}
			case VisionState.ANIM_THROW -> {
				float out = snap(age, 4f);
				twist(m, side, w * Mth.lerp(out, 0.5f, -0.6f));
				set(fist, w, Mth.lerp(out, -2.7f, -0.9f), 0f, 0f);
			}
			case VisionState.ANIM_BLAST -> {
				set(fist, w, -1.6f, 0f, 0f);
				set(other, w, 0.6f, 0f, -0.4f * side);
				head(m, w * -0.2f);
			}
			case VisionState.ANIM_MIND -> set(fist, w, -1.45f + 0.06f * Mth.sin(age * 0.8f), 0.25f * side, 0f);
			case VisionState.ANIM_DASH -> {
				set(m.rightArm, w, 0.9f, 0f, 0.15f);
				set(m.leftArm, w, 0.9f, 0f, -0.15f);
				bend(m, w * 0.3f);
			}
			case VisionState.ANIM_DIVE -> {
				set(fist, w, -2.95f, 0f, 0f);
				set(other, w, 0.35f, 0f, -0.15f * side);
			}
			case VisionState.ANIM_ENTOMB -> { // palm out, pressed down
				float down = snap(age - 2f, 7f);
				set(fist, w, Mth.lerp(down, -1.9f, -0.75f), 0f, 0f);
				set(other, w, 0.2f, 0f, -0.2f * side);
			}
			case VisionState.ANIM_DIAMOND -> { // arms crossed, then thrown down to the sides
				float open = snap(age - 5f, 4f);
				set(m.rightArm, w, Mth.lerp(open, -1.1f, 0.1f), Mth.lerp(open, -0.7f, 0f), Mth.lerp(open, 0f, 0.35f));
				set(m.leftArm, w, Mth.lerp(open, -1.1f, 0.1f), Mth.lerp(open, 0.7f, 0f), Mth.lerp(open, 0f, -0.35f));
			}
			case VisionState.ANIM_VEIL -> {
				float open = snap(age, 6f);
				set(m.rightArm, w, -0.6f, 0f, Mth.lerp(open, 0.1f, 1.35f));
				set(m.leftArm, w, -0.6f, 0f, -Mth.lerp(open, 0.1f, 1.35f));
			}
			case VisionState.ANIM_LAND -> {
				set(fist, w, -0.75f, 0f, 0f);
				set(other, w, 0.7f, 0f, -0.5f * side);
				bend(m, w * 0.45f);
			}
			case VisionState.ANIM_FINISH -> {
				set(m.rightArm, w, 0.7f, 0f, 1.15f);
				set(m.leftArm, w, 0.7f, 0f, -1.15f);
			}
			default -> {
			}
		}
		m.hat.copyFrom(m.head);
	}

	/** First person, the main hand: moves the whole arm (from {@code VisionHandsMixin}). */
	public static void firstPerson(Player player, float pt, PoseStack pose, boolean rightHand) {
		VisionState s = Vision.peek(player);
		if (s == null || !s.hasPower) {
			return;
		}
		float side = rightHand ? 1f : -1f;
		if (s.mark(VisionState.HELD) > 0L) {
			pose.translate(-0.12f * side, 0.18f, -0.25f);
		}
		if (s.lanceStart > 0L || s.unleash) {
			pose.translate(0f, -0.25f, 0.1f);
		}
		float age = age(player, s, pt);
		if (age < 0f) {
			return;
		}
		int id = (int) s.mark(VisionState.ANIM);
		float w = weight(age, length(id));
		switch (id) {
			case VisionState.ANIM_LIGHT, VisionState.ANIM_PHASED, VisionState.ANIM_REACH, VisionState.ANIM_BLAST ->
				pose.translate(-0.25f * side * w, 0.12f * w, -0.55f * w * snap(age, 3f));
			case VisionState.ANIM_SLAM, VisionState.ANIM_THROW, VisionState.ANIM_ENTOMB -> {
				float down = snap(age - 3f, 3f);
				pose.translate(-0.2f * side * w, Mth.lerp(down, 0.5f, -0.25f) * w, -0.3f * w);
				pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(down, 35f, -40f) * w));
			}
			case VisionState.ANIM_MIND, VisionState.ANIM_VEIL, VisionState.ANIM_DIAMOND -> pose.translate(-0.15f * side * w, 0.2f * w, -0.2f * w);
			case VisionState.ANIM_DASH, VisionState.ANIM_DIVE -> pose.translate(0f, -0.2f * w, 0.2f * w);
			case VisionState.ANIM_LAND -> pose.translate(0f, -0.35f * w, 0f);
			default -> {
			}
		}
	}

	private static void set(ModelPart part, float w, float x, float y, float z) {
		part.xRot = Mth.lerp(w, part.xRot, x);
		part.yRot = Mth.lerp(w, part.yRot, y);
		part.zRot = Mth.lerp(w, part.zRot, z);
	}

	private static void head(HumanoidModel<?> m, float x) {
		m.head.xRot += x;
	}

	/** Leans the upper body forward from the hips; the head and arms go with it. */
	private static void bend(HumanoidModel<?> m, float a) {
		m.body.xRot += a;
		float drop = (1f - Mth.cos(a)) * 12f;
		float fwd = Mth.sin(a) * 12f;
		m.body.y += drop;
		m.body.z -= fwd;
		m.head.y += drop;
		m.head.z -= fwd;
		m.rightArm.y += drop;
		m.rightArm.z -= fwd;
		m.leftArm.y += drop;
		m.leftArm.z -= fwd;
	}

	/** Turns the shoulders: + draws the fist's side back. */
	private static void twist(HumanoidModel<?> m, float side, float angle) {
		float a = angle * side;
		m.body.yRot += a;
		m.rightArm.z += Mth.sin(a) * 5f;
		m.rightArm.x += (1f - Mth.cos(a)) * 5f;
		m.leftArm.z -= Mth.sin(a) * 5f;
		m.leftArm.x -= (1f - Mth.cos(a)) * 5f;
	}
}
