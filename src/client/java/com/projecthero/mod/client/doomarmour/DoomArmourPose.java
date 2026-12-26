package com.projecthero.mod.client.doomarmour;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.blackpanther.BlackPantherPose;
import com.projecthero.mod.client.doctorfate.FatePose;
import com.projecthero.mod.doomarmour.DoomArmour;
import com.projecthero.mod.doomarmour.DoomArmourConfig;
import com.projecthero.mod.doomarmour.DoomSuitUp;
import com.projecthero.mod.doomarmour.data.DoomArmourState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11: how a player in Doom's Armour moves: the boss's poses ({@code DoctorDoomRenderer.Model}) by {@link DoomArmourState#animId}, eased in
 * and out, the shared levitation in flight, and the suit-up's ritual. {@link #firstPerson} raises the same hands in his own view.
 */
public final class DoomArmourPose {
	private DoomArmourPose() {
	}

	/** How long a move holds its pose (ticks); 0 = until it is let go (the beam). */
	private static int length(int anim) {
		return switch (anim) {
			case DoomArmourState.ANIM_BEAM -> 0;
			case DoomArmourState.ANIM_FIELD -> 14;
			case DoomArmourState.ANIM_MISSILES -> 30;
			case DoomArmourState.ANIM_GRAB -> DoomArmourConfig.GRAB_HOLD;
			case DoomArmourState.ANIM_ORBITAL -> DoomArmourConfig.ORBITAL_WARN + 6;
			case DoomArmourState.ANIM_REPULSE -> 14;
			case DoomArmourState.ANIM_BOLTS -> 12;
			case DoomArmourState.ANIM_BIND, DoomArmourState.ANIM_BANDS -> 18;
			case DoomArmourState.ANIM_CLONES, DoomArmourState.ANIM_DEMONS -> 24;
			case DoomArmourState.ANIM_TELEPORT, DoomArmourState.ANIM_MODE -> 10;
			case DoomArmourState.ANIM_HEX -> 40;
			case DoomArmourState.ANIM_LEGION -> 40;
			default -> -1;
		};
	}

	private static float age(Player player, DoomArmourState s, float partial) {
		return player.level().getGameTime() - s.animStart + partial;
	}

	/** 0..1: how much of the move's pose is on. */
	static float weight(Player player, float partial) {
		DoomArmourState s = DoomArmour.peek(player);
		int len = s == null || !s.worn ? -1 : length(s.animId);
		if (len < 0) {
			return 0f;
		}
		float a = age(player, s, partial), in = Mth.clamp(a / 3f, 0f, 1f);
		return len == 0 ? in : Math.min(in, Mth.clamp((len + 5 - a) / 5f, 0f, 1f));
	}

	/** 0..1: he is gathering something big, and the cape knows it. */
	static float billow(Player player, float partial) {
		DoomArmourState s = DoomArmour.peek(player);
		if (s == null) {
			return 0f;
		}
		float k = DoomArmour.progress(player, partial);
		if (s.worn && k < 1f) {
			return Mth.clamp((k - DoomSuitUp.CAPE) * 12f, 0f, 1f);
		}
		return switch (s.animId) {
			case DoomArmourState.ANIM_LEGION, DoomArmourState.ANIM_HEX, DoomArmourState.ANIM_ORBITAL, DoomArmourState.ANIM_CLONES, DoomArmourState.ANIM_DEMONS,
					DoomArmourState.ANIM_REPULSE, DoomArmourState.ANIM_FIELD, DoomArmourState.ANIM_MODE -> weight(player, partial);
			default -> 0f;
		};
	}

	public static void apply(Player player, HumanoidModel<?> m, float ageInTicks) {
		DoomArmourState s = DoomArmour.peek(player);
		if (s == null || !s.hasPower || player.level() == null || BlackPantherPose.inFirstPersonHand) {
			return;
		}
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		if (s.worn) {
			FatePose.levitate(player, m, ageInTicks, partial, s.flying);
		}
		float k = DoomArmour.progress(player, partial);
		if (s.worn && k < 1f) {
			ritual(m, k);
			return;
		}
		float w = weight(player, partial);
		if (w > 0.001f) {
			move(m, s.animId, age(player, s, partial), w);
		}
	}

	private static void ritual(HumanoidModel<?> m, float k) {
		float w = Math.min(Mth.clamp(k * 20f, 0f, 1f), Mth.clamp((1f - k) * 12f, 0f, 1f));
		if (k < DoomSuitUp.FIRE) { // the mask rises from the open hand
			set(m.rightArm, w, -1.25f - k * 2f, -0.35f, 0.05f);
			set(m.leftArm, w, 0.05f, 0f, -0.12f);
		} else if (k < DoomSuitUp.CAPE) { // arms held out while it closes round him
			float o = Mth.clamp((k - DoomSuitUp.FIRE) * 8f, 0f, 1f);
			set(m.rightArm, w, Mth.lerp(o, -1.4f, -0.1f), 0f, 0.7f * o);
			set(m.leftArm, w, -0.1f * o, 0f, -0.7f * o);
		} else if (k < DoomSuitUp.SLAM) { // chin down, arms back
			set(m.rightArm, w, 0.35f, 0f, 0.45f);
			set(m.leftArm, w, 0.35f, 0f, -0.45f);
			m.head.xRot = Mth.lerp(w, m.head.xRot, 0.15f);
		} else {
			set(m.rightArm, w, 0.1f, 0f, 0.3f);
			set(m.leftArm, w, 0.1f, 0f, -0.3f);
			m.head.xRot = Mth.lerp(w, m.head.xRot, -0.1f);
		}
		m.head.yRot = Mth.lerp(w, m.head.yRot, 0f);
		m.hat.copyFrom(m.head);
	}

	private static void move(HumanoidModel<?> m, int anim, float el, float w) {
		float forward = -Mth.HALF_PI + m.head.xRot, yaw = m.head.yRot;
		switch (anim) {
			case DoomArmourState.ANIM_BEAM, DoomArmourState.ANIM_GRAB -> {
				set(m.rightArm, w, forward, -0.1f + yaw, 0f);
				set(m.leftArm, w, 0.1f, 0f, -0.25f);
			}
			case DoomArmourState.ANIM_BOLTS -> {
				float a = Mth.sin(el * 1.05f) * 0.35f; // hand after hand
				set(m.rightArm, w, forward - a, -0.25f + yaw, 0f);
				set(m.leftArm, w, forward + a, 0.25f + yaw, 0f);
			}
			case DoomArmourState.ANIM_BIND, DoomArmourState.ANIM_DEMONS, DoomArmourState.ANIM_CLONES -> {
				float wave = Mth.sin(el * 0.4f) * 0.25f;
				set(m.rightArm, w, -1.2f + wave, 0f, 0.5f);
				set(m.leftArm, w, -1.2f - wave, 0f, -0.5f);
			}
			case DoomArmourState.ANIM_MISSILES, DoomArmourState.ANIM_FIELD -> {
				set(m.rightArm, w, -0.3f, 0f, 0.9f);
				set(m.leftArm, w, -0.3f, 0f, -0.9f);
			}
			case DoomArmourState.ANIM_REPULSE -> {
				set(m.rightArm, w, forward, -0.05f + yaw, 0.15f);
				set(m.leftArm, w, forward, 0.05f + yaw, -0.15f);
			}
			case DoomArmourState.ANIM_ORBITAL -> {
				set(m.rightArm, w, -3.0f, 0f, 0.15f);
				set(m.leftArm, w, -0.2f, 0f, -0.5f);
			}
			case DoomArmourState.ANIM_BANDS, DoomArmourState.ANIM_HEX, DoomArmourState.ANIM_MODE -> {
				float wave = Mth.sin(el * 0.35f) * 0.3f;
				set(m.rightArm, w, -1.4f + wave, -0.4f, 0f);
				set(m.leftArm, w, -1.4f - wave, 0.4f, 0f);
			}
			case DoomArmourState.ANIM_TELEPORT -> {
				set(m.rightArm, w, -1.9f, 0f, 0f);
				set(m.leftArm, w, 0.3f, 0f, 0f);
			}
			case DoomArmourState.ANIM_LEGION -> { // arms raised wide: "Doom wills it"
				set(m.rightArm, w, -2.6f + Mth.sin(el * 0.2f) * 0.05f, 0f, 0.45f);
				set(m.leftArm, w, -2.6f - Mth.sin(el * 0.2f) * 0.05f, 0f, -0.45f);
			}
			default -> {
			}
		}
	}

	private static void set(ModelPart part, float w, float x, float y, float z) {
		part.xRot = Mth.lerp(w, part.xRot, x);
		part.yRot = Mth.lerp(w, part.yRot, y);
		part.zRot = Mth.lerp(w, part.zRot, z);
	}

	/** First person, both hands empty: moves {@code pose} for this hand. False: vanilla's hand stays as it is. */
	public static boolean firstPerson(Player player, HumanoidArm arm, float partial, PoseStack pose) {
		float w = weight(player, partial);
		if (w <= 0.001f) {
			return false;
		}
		DoomArmourState s = DoomArmour.peek(player);
		boolean right = arm == HumanoidArm.RIGHT;
		float side = right ? 1f : -1f, el = age(player, s, partial), wave = Mth.sin(el * 0.4f) * 0.06f * side;
		float x = 0f, y = 0f, z = 0f, pitch = 0f;
		switch (s.animId) {
			case DoomArmourState.ANIM_BEAM, DoomArmourState.ANIM_GRAB -> {
				if (!right) {
					return false; // his right gauntlet does it
				}
				x = -0.18f;
				y = 0.14f + Mth.sin(el * 2.1f) * 0.006f;
				z = -0.25f;
			}
			case DoomArmourState.ANIM_BOLTS -> {
				x = -0.12f * side;
				y = 0.12f;
				z = -0.12f - 0.22f * Math.max(0f, Mth.sin(el * 1.05f) * side);
			}
			case DoomArmourState.ANIM_REPULSE -> {
				x = -0.2f * side;
				y = 0.16f;
				z = el < DoomArmourConfig.REPULSE_WIND ? 0.12f : -0.3f;
			}
			case DoomArmourState.ANIM_ORBITAL, DoomArmourState.ANIM_LEGION -> {
				if (!right && s.animId == DoomArmourState.ANIM_ORBITAL) {
					return false; // one hand calls it down
				}
				y = 0.2f;
				z = -0.1f;
				pitch = 6f;
			}
			default -> { // the signs of sorcery, hands turning before the chest
				x = -0.16f * side;
				y = 0.12f + wave * 1.6f;
				z = -0.06f + wave;
				pitch = 10f;
			}
		}
		pose.translate(x * w, y * w, z * w);
		pose.mulPose(Axis.XP.rotationDegrees(pitch * w));
		return true;
	}
}
