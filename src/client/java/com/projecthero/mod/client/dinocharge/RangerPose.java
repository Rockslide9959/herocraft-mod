package com.projecthero.mod.client.dinocharge;

import com.projecthero.mod.dinocharge.kit.RangerKit;
import com.projecthero.mod.miraculous.Miraculous;
import com.projecthero.mod.miraculous.data.MiraculousState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** v0.18.2: the Rangers' move poses (ids 215..229, {@link RangerKit}). Negative {@code xRot} swings a limb forward / up. */
public final class RangerPose {
	private RangerPose() {
	}

	public static int length(int id) {
		return switch (id) {
			case RangerKit.ANIM_SLASH, RangerKit.ANIM_SLASH2 -> 6;
			case RangerKit.ANIM_BLAST -> 5;
			case RangerKit.ANIM_SUPER -> 24;
			case RangerKit.ANIM_ZORD -> 20;
			case RangerKit.ANIM_THROW -> 9;
			case RangerKit.ANIM_PUNCH -> 7;
			case RangerKit.ANIM_DASH -> 10;
			case RangerKit.ANIM_SPIN -> 10;
			case RangerKit.ANIM_SLAM, RangerKit.ANIM_STOMP -> 9;
			case RangerKit.ANIM_GUARD -> 14;
			case RangerKit.ANIM_ROAR -> 16;
			case RangerKit.ANIM_LEAP -> 12;
			case RangerKit.ANIM_THRUST -> 8;
			default -> 0;
		};
	}

	public static void apply(Player player, HumanoidModel<?> m) {
		MiraculousState s = Miraculous.peek(player);
		if (s == null || player.level() == null || s.animId < 215 || s.animId > 229) {
			return;
		}
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		float age = player.level().getGameTime() - s.animStart + partial;
		int len = length(s.animId);
		if (age < 0f || age >= len) {
			return;
		}
		float t = age / len;
		float w = Mth.sin(t * Mth.PI);
		float aim = m.head.xRot - 1.55f;
		switch (s.animId) {
			case RangerKit.ANIM_SLASH -> set(m.rightArm, 1f, Mth.lerp(t, -2.6f, -0.5f), Mth.lerp(t, 0.6f, -0.5f), 0f);
			case RangerKit.ANIM_SLASH2 -> set(m.rightArm, 1f, Mth.lerp(t, -1.5f, -1.3f), Mth.lerp(t, -1.0f, 0.9f), 0f);
			case RangerKit.ANIM_BLAST -> set(m.rightArm, 1f, aim, m.head.yRot, 0f);
			case RangerKit.ANIM_SUPER -> {
				// the Charger slotted into the Morpher, then both arms thrown out
				float k = Mth.clamp(t * 2f, 0f, 1f);
				set(m.rightArm, w, Mth.lerp(k, -1.3f, -2.8f), Mth.lerp(k, -0.6f, 0f), Mth.lerp(k, 0f, 0.5f));
				set(m.leftArm, w, Mth.lerp(k, -1.2f, -2.8f), Mth.lerp(k, 0.5f, 0f), Mth.lerp(k, 0f, -0.5f));
			}
			case RangerKit.ANIM_ZORD -> {
				set(m.rightArm, w, -2.9f, 0f, 0.2f);
				set(m.leftArm, w, -1.4f, 0.6f, 0f);
			}
			case RangerKit.ANIM_THROW -> set(m.rightArm, 1f, Mth.lerp(t, -2.9f, -0.8f), 0f, 0f);
			case RangerKit.ANIM_PUNCH -> {
				set(m.rightArm, w, aim, m.head.yRot, 0f);
				set(m.leftArm, w, 0.6f, 0f, -0.2f);
			}
			case RangerKit.ANIM_DASH -> {
				set(m.rightArm, w, 1.1f, 0f, 0.2f);
				set(m.leftArm, w, 1.1f, 0f, -0.2f);
				set(m.rightLeg, w, -0.5f, 0f, 0f);
				set(m.leftLeg, w, 0.5f, 0f, 0f);
			}
			case RangerKit.ANIM_SPIN -> {
				set(m.rightArm, w, 0f, 0f, 1.5f);
				set(m.leftArm, w, 0f, 0f, -1.5f);
			}
			case RangerKit.ANIM_SLAM, RangerKit.ANIM_STOMP -> {
				set(m.rightArm, w, Mth.lerp(t, -2.8f, 0.2f), 0f, 0.3f);
				set(m.leftArm, w, Mth.lerp(t, -2.8f, 0.2f), 0f, -0.3f);
				if (s.animId == RangerKit.ANIM_STOMP) {
					set(m.rightLeg, w, -1.1f, 0f, 0f);
				}
			}
			case RangerKit.ANIM_GUARD -> {
				set(m.rightArm, w, -1.5f, -0.6f, 0f);
				set(m.leftArm, w, -1.5f, 0.6f, 0f);
			}
			case RangerKit.ANIM_ROAR -> {
				set(m.rightArm, w, -0.4f, 0f, 1.1f);
				set(m.leftArm, w, -0.4f, 0f, -1.1f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, -0.6f);
			}
			case RangerKit.ANIM_LEAP -> {
				set(m.rightArm, w, -2.6f, 0f, 0.4f);
				set(m.leftArm, w, -2.6f, 0f, -0.4f);
				set(m.rightLeg, w, -0.9f, 0f, 0f);
				set(m.leftLeg, w, 0.3f, 0f, 0f);
			}
			case RangerKit.ANIM_THRUST -> {
				set(m.rightArm, w, aim, m.head.yRot, 0f);
				set(m.leftArm, w, 0.9f, 0f, -0.3f);
				set(m.rightLeg, w, -0.7f, 0f, 0f);
				set(m.leftLeg, w, 0.6f, 0f, 0f);
			}
			default -> {
			}
		}
	}

	private static void set(ModelPart part, float weight, float x, float y, float z) {
		part.xRot = Mth.lerp(weight, part.xRot, x);
		part.yRot = Mth.lerp(weight, part.yRot, y);
		part.zRot = Mth.lerp(weight, part.zRot, z);
	}
}
