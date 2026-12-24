package com.projecthero.mod.client.kryptonian;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.flight.FistsForwardFlight;
import com.projecthero.mod.kryptonian.KryptonianConfig;
import com.projecthero.mod.kryptonian.data.KryptonianState;

import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11: the Kryptonian's hands in first person for the moves of the revamp (the combo, the charged punch, the air moves, and
 * whatever he does to someone he holds). A blow is vanilla's own punch swing on whichever arm throws it, with a little of our own reach
 * on top; a hand that was not on screen rises from under the view, and a held item dips away for as long as fists are up.
 */
public final class KryptonianHands {
	/** The base of vanilla's first-person arm, low at the edge of the view (x mirrored): what an arm turns about. */
	private static final float[] PIVOT = { 0.64f, -0.6f, -0.72f };
	private static final float RISE = 0.75f;

	private KryptonianHands() {
	}

	private static KryptonianState state(Player p) {
		KryptonianState s = p.getAttachedOrElse(ModAttachments.KRYPTONIAN_STATE, null);
		return s != null && s.hasPower ? s : null;
	}

	/** The move whose hands are on screen, or {@code ANIM_NONE}. */
	private static int move(Player p, KryptonianState s, float partial) {
		float age = p.level().getGameTime() - s.animStart + partial;
		return s.animId >= KryptonianState.ANIM_JAB && age >= 0f && age < KryptonianPose.length(s.animId) ? s.animId : KryptonianState.ANIM_NONE;
	}

	/** 0..1: this move's share of the arm ({@code main} or the other one). */
	private static float weight(Player p, KryptonianState s, boolean main, float partial) {
		int id = move(p, s, partial);
		float w = 0f;
		if (id != KryptonianState.ANIM_NONE) {
			float age = p.level().getGameTime() - s.animStart + partial;
			boolean uses = switch (id) {
				case KryptonianState.ANIM_JAB, KryptonianState.ANIM_HOOK, KryptonianState.ANIM_UPPERCUT, KryptonianState.ANIM_CHARGED,
						KryptonianState.ANIM_FLY_PUNCH, KryptonianState.ANIM_PUMMEL -> main;
				case KryptonianState.ANIM_CROSS -> !main;
				case KryptonianState.ANIM_SWEEP -> false; // (Heat Vision keeps his hands out of the beams)
				case KryptonianState.ANIM_MOONSHOT -> main;
				default -> true;
			};
			if (uses) {
				w = Math.min(1f, age / 1.5f) * Math.min(1f, (KryptonianPose.length(id) - age) / 3f);
			}
		}
		w = Math.max(w, KryptonianPose.carryHands(p, partial) * (main && s.grabEnds > 0L ? 0f : 1f));
		w = Math.max(w, KryptonianPose.moonHands(p, partial));
		return Math.max(w, KryptonianPose.chargeHands(p, partial));
	}

	/** How far a held item has dipped out of the way of his fists. */
	public static float itemDip(Player p, float partial) {
		KryptonianState s = state(p);
		return s == null ? 0f : Mth.clamp(Math.max(weight(p, s, true, partial), weight(p, s, false, partial)) * 2f, 0f, 1f);
	}

	/** Whether this arm is ours to draw this frame. */
	public static boolean draws(Player p, InteractionHand hand, float partial) {
		KryptonianState s = state(p);
		return s != null && weight(p, s, hand == InteractionHand.MAIN_HAND, partial) > 0.001f;
	}

	/** Moves the pose stack to where this arm goes; returns the swing (0..1) vanilla's arm should be drawn at. */
	public static float place(Player p, HumanoidArm arm, boolean main, float partial, boolean fromBelow, PoseStack pose) {
		KryptonianState s = state(p);
		float w = weight(p, s, main, partial);
		float drop = fromBelow ? (1f - w) * RISE : 0f;
		int id = move(p, s, partial);
		float age = p.level().getGameTime() - s.animStart + partial;
		float sg = arm == HumanoidArm.RIGHT ? 1f : -1f;
		switch (id) {
			case KryptonianState.ANIM_JAB, KryptonianState.ANIM_CROSS, KryptonianState.ANIM_PUMMEL -> {
				if (id != KryptonianState.ANIM_CROSS || !main) {
					if (id != KryptonianState.ANIM_PUMMEL || main) {
						float t = Mth.clamp(age / 7f, 0f, 1f);
						at(pose, sg, 0f, 0.05f, -0.28f * Mth.sin(t * Mth.PI), 0f, 0f, drop);
						return t;
					}
				}
			}
			case KryptonianState.ANIM_HOOK -> {
				if (main) {
					float t = Mth.clamp(age / 8f, 0f, 1f), b = Mth.sin(t * Mth.PI);
					at(pose, sg, 0.25f * (1f - 2f * t) * b, 0.12f, -0.15f * b, 0f, 28f * b, drop);
					return t;
				}
			}
			case KryptonianState.ANIM_UPPERCUT -> {
				if (main) {
					// from low by the hip, up through the middle of the view
					float t = Mth.clamp(age / 4.5f, 0f, 1f), up = 1f - (1f - t) * (1f - t);
					at(pose, sg, -0.38f * w * up, Mth.lerp(up, -0.45f, 0.62f) * w, -0.35f * w, Mth.lerp(up, -30f, 6f) * w, 8f * w, drop);
					return 0f;
				}
			}
			case KryptonianState.ANIM_CHARGED -> {
				if (main) {
					float t = Mth.clamp(age / 9f, 0f, 1f);
					at(pose, sg, -0.08f * w, 0.1f * w, -0.55f * Mth.sin((float) Math.sqrt(t) * Mth.PI), 0f, 0f, drop);
					return t;
				}
			}
			case KryptonianState.ANIM_FLY_PUNCH, KryptonianState.ANIM_PASSES -> {
				FistsForwardFlight.firstPerson(p, arm, partial, w, fromBelow, pose);
				return 0f;
			}
			case KryptonianState.ANIM_CARRY_UP -> {
				at(pose, sg, -0.1f * w, 0.5f * w, -0.2f * w, -30f * w, 14f * w, drop);
				return 0f;
			}
			case KryptonianState.ANIM_CARRY_DOWN -> {
				at(pose, sg, -0.12f * w, 0.1f * w, -0.4f * w, -62f * w, 14f * w, drop);
				return 0f;
			}
			case KryptonianState.ANIM_GUST -> {
				// both hands swept back and out by the blast
				float t = Mth.clamp((age - 1.5f) / 3f, 0f, 1f);
				at(pose, sg, 0.12f * w * t, Mth.lerp(t, 0.12f, -0.05f) * w, Mth.lerp(t, -0.2f, 0.12f) * w, Mth.lerp(t, -18f, 10f) * w, -14f * w * t, drop);
				return 0f;
			}
			case KryptonianState.ANIM_RIP -> {
				float t = Mth.clamp((age - 2f) / 7f, 0f, 1f), up = t * t * (3f - 2f * t);
				at(pose, sg, Mth.lerp(up, -0.2f, -0.06f) * w, Mth.lerp(up, 0.02f, 0.27f) * w, Mth.lerp(up, -0.35f, -0.05f) * w, Mth.lerp(up, -70f, -6f) * w, 8f * w, drop);
				return 0f;
			}
			case KryptonianState.ANIM_HEAVE -> {
				float t = Mth.clamp(age / 5f, 0f, 1f);
				at(pose, sg, Mth.lerp(t, -0.06f, -0.18f) * w, Mth.lerp(t, 0.27f, 0.1f) * w, Mth.lerp(t, -0.05f, -0.5f) * w, Mth.lerp(t, -6f, -62f) * w, 11f * w, drop);
				return 0f;
			}
			case KryptonianState.ANIM_MOONSHOT -> {
				if (main) {
					at(pose, sg, -0.24f * w, 0.27f * w, -0.05f * w, -4f * w, 8f * w, drop); // the fist, straight up through the view
					return 0f;
				}
			}
			default -> {
			}
		}
		float moon = KryptonianPose.moonHands(p, partial);
		if (moon > 0.001f) {
			float power = s.chargeStart == 0L ? 1f : Mth.clamp((p.level().getGameTime() - s.chargeStart + partial) / KryptonianConfig.MOON_CHARGE_TICKS, 0f, 1f);
			float shake = Mth.sin((p.tickCount + partial) * 2.6f) * 0.018f * power;
			at(pose, sg, 0.02f * moon, (0.1f - 0.1f * power + shake) * moon, 0.12f * power * moon, -10f * moon, 6f * moon, drop);
			return 0f;
		}
		float charge = KryptonianPose.chargeHands(p, partial);
		if (charge > 0.001f) {
			float power = Mth.clamp((p.level().getGameTime() - s.chargeStart + partial) / KryptonianConfig.CHARGE_FULL_TICKS, 0f, 1f);
			float shake = Mth.sin((p.tickCount + partial) * 2.6f) * 0.012f * power;
			if (main) {
				at(pose, sg, 0.06f * charge, (0.06f + shake) * charge, (0.12f + 0.22f * power) * charge, 0f, -6f * charge, drop); // drawn back
			} else {
				at(pose, sg, -0.2f * charge, 0.12f * charge, -0.2f * charge, -25f * charge, 30f * charge, drop); // the guard in front
			}
			return 0f;
		}
		if (s.heldChunk && !s.flying) {
			at(pose, sg, -0.06f * w, 0.27f * w, -0.05f * w, -6f * w, 8f * w, drop); // up under the ground he holds
			return 0f;
		}
		// just holding it: hands reaching in to its chest
		at(pose, sg, -0.12f * w, 0.25f * w, -0.3f * w, -48f * w, 16f * w, drop);
		return 0f;
	}

	private static void at(PoseStack pose, float sg, float x, float y, float z, float xDeg, float yDeg, float drop) {
		pose.translate(sg * x, y - drop, z);
		pose.translate(sg * PIVOT[0], PIVOT[1], PIVOT[2]);
		pose.mulPose(Axis.YP.rotationDegrees(sg * yDeg));
		pose.mulPose(Axis.XP.rotationDegrees(xDeg));
		pose.translate(-sg * PIVOT[0], -PIVOT[1], -PIVOT[2]);
	}
}
