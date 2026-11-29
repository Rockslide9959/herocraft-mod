package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * v0.17.7 (user) Mk III Classic moveset, first person: both empty hands play each move ({@code mixin.ItemInHandRendererIronManMk3Mixin},
 * the Mk I pattern) -- the Repulsor Ray (the right palm snapped up with a kick), the Barrage (both palms, alternating kicks),
 * the Servo Punch (drawn back, then a straight right into the middle of the view), the flying punch (the fist locked out ahead),
 * the dive (the right fist pointing down out of view) and slam (both hands down at the ground), the Oil Slick (the arms out for
 * balance), the Radar Pulse (two fingers to the temple at the top right), the Jet Boost (both hands pushed down and back out of
 * view), the Hover Lock (palms down at the bottom corners), the Grapple (the left forearm out, the right hand hauling), the
 * Power Tap (both palms down, trembling), the Turbo Ram (both arms swept back out of view) and the overload charge (the right
 * hand pulled in to the chest). Driven by the same server pose clock as the third-person model, only while the Mk III is worn
 * and the main hand is empty.
 */
public final class IronManMk3FirstPerson {
	private IronManMk3FirstPerson() {
	}

	/** {dx, dy, dz, pitch, yaw, roll} for the lead (main, right) hand and the off hand. */
	private static float[] f(float dx, float dy, float dz, float rx, float ry, float rz) {
		return new float[] { dx, dy, dz, rx, ry, rz };
	}

	private static final float[] REST = f(0, 0, 0, 0, 0, 0);

	/** How much a Mk III move owns the hands right now (0 = none plays). */
	public static float weight(AbstractClientPlayer player) {
		IronManAbilityPose.Play play = play(player);
		if (play == null) {
			return 0f;
		}
		float t = IronManAbilityPose.age(play);
		return Mth.clamp(Math.min(t / 2f, (play.ticks() - t) / 3f), 0f, 1f);
	}

	private static IronManAbilityPose.Play play(AbstractClientPlayer player) {
		if (!EraOneMk3Moves.SUIT.equals(IronManArmor.wornSuitId(player))) {
			return null;
		}
		IronManAbilityPose.Play play = IronManAbilityPose.current(player);
		return play != null && IronManAbilityFx.isMkThreePose(play.anim()) && play.anim() != IronManAbilityFx.MK3_ATTACHE ? play : null;
	}

	/** Moves the first-person hand {@code arm} for the Mk III move playing now; true if anything was applied. */
	public static boolean apply(AbstractClientPlayer player, HumanoidArm arm, float partial, PoseStack pose) {
		IronManAbilityPose.Play play = play(player);
		if (play == null) {
			return false;
		}
		float t = IronManAbilityPose.age(play);
		float w = Mth.clamp(Math.min(t / 2f, (play.ticks() - t) / 3f), 0f, 1f);
		if (w <= 0.001f) {
			return false;
		}
		boolean lead = arm == HumanoidArm.RIGHT;
		float side = lead ? 1f : -1f;
		float[] v = sample(play.anim(), t, lead, player.tickCount + partial);
		pose.translate(side * v[0] * w, v[1] * w, v[2] * w);
		float px = side * 0.45f;
		pose.translate(px, -0.45f, -0.7f);
		pose.mulPose(Axis.ZP.rotationDegrees(side * v[5] * w));
		pose.mulPose(Axis.YP.rotationDegrees(side * v[4] * w));
		pose.mulPose(Axis.XP.rotationDegrees(v[3] * w));
		pose.translate(-px, 0.45f, 0.7f);
		return true;
	}

	private static float[] mix(float[] a, float[] b, float k) {
		float[] o = new float[6];
		for (int i = 0; i < 6; i++) {
			o[i] = Mth.lerp(k, a[i], b[i]);
		}
		return o;
	}

	private static float ease(float k) {
		k = Mth.clamp(k, 0f, 1f);
		return k * k * (3f - 2f * k);
	}

	/** The hand's offset for move {@code anim} at {@code t} ticks in (mirrored for the left hand by {@link #apply}). */
	static float[] sample(int anim, float t, boolean lead, float clock) {
		switch (anim) {
			case IronManAbilityFx.MK3_REPULSOR -> {
				if (!lead) {
					return REST;
				}
				float kick = t < 4 ? (4 - t) / 4f : 0f;
				return f(-0.15f, 0.15f + kick * 0.05f, -0.2f + kick * 0.2f, 15f + kick * 22f, 6f, 0f);
			}
			case IronManAbilityFx.MK3_REPULSOR_LEFT -> {
				// v0.17.7 (user): the left hand fires (apply() mirrors the offsets for the left arm)
				if (lead) {
					return REST;
				}
				float kick = t < 4 ? (4 - t) / 4f : 0f;
				return f(-0.15f, 0.15f + kick * 0.05f, -0.2f + kick * 0.2f, 15f + kick * 22f, 6f, 0f);
			}
			case IronManAbilityFx.MK3_BARRAGE -> {
				boolean rightBeat = ((int) (t / 4f)) % 2 == 0;
				float beat = t % 4f;
				float kick = (lead == rightBeat) && beat < 2f ? (2f - beat) / 2f : 0f;
				return f(-0.18f, 0.14f + kick * 0.04f, -0.25f + kick * 0.18f, 14f + kick * 20f, 6f, 0f);
			}
			case IronManAbilityFx.MK3_SERVO_PUNCH -> {
				if (!lead) {
					return mix(REST, f(0.1f, -0.1f, 0.1f, -10f, 0f, 0f), ease(t / 3f));
				}
				float[] back = f(0.05f, -0.15f, 0.25f, -20f, -10f, 0f);
				float[] out = f(-0.3f, 0.1f, -0.5f, 10f, 12f, 0f);
				if (t < 3f) {
					return mix(REST, back, ease(t / 3f));
				}
				return mix(mix(back, out, ease((t - 3f) / 1.5f)), REST, ease((t - 6f) / 4f));
			}
			case IronManAbilityFx.MK3_FLYING_PUNCH -> {
				return lead ? f(-0.3f, 0.12f, -0.5f, 10f, 12f, 0f) : f(0.2f, -0.35f, 0.2f, -35f, -10f, 15f);
			}
			case IronManAbilityFx.MK3_DIVE -> {
				return lead ? f(-0.15f, -0.4f, -0.2f, -60f, 5f, 0f) : f(0.15f, -0.3f, 0.15f, -20f, -10f, 20f);
			}
			case IronManAbilityFx.MK3_DIVE_SLAM -> {
				float k = ease(t / 2f) * (1f - ease((t - 9f) / 6f));
				return mix(REST, lead ? f(-0.15f, -0.5f, -0.35f, -55f, 5f, 0f) : f(0.25f, -0.25f, 0.1f, -15f, -20f, 25f), k);
			}
			case IronManAbilityFx.MK3_OIL_SLICK -> {
				// round 3 (held): the right palm pointed down ahead into view, spraying, with a small wobble; the left hand low
				if (lead) {
					float wob = Mth.sin(clock * 1.7f) * 0.006f;
					return mix(REST, f(-0.12f, -0.18f + wob, -0.25f, -35f, 8f, 0f), ease(t / 3f));
				}
				return mix(REST, f(0.3f, -0.1f, 0.05f, -10f, -25f, 35f), ease(t / 3f));
			}
			case IronManAbilityFx.MK3_UNIBEAM -> {
				// round 3 (held): both hands drop away low to the sides, out of the beam's way, shuddering
				float shake = Mth.sin(clock * 3.1f) * 0.006f;
				return mix(REST, f(0.3f, -0.42f + shake, 0.15f, -50f, -15f, 25f), ease(t / 3f));
			}
			case IronManAbilityFx.MK3_JET_BOOST -> {
				return mix(REST, f(0.12f, -0.45f, 0.25f, -60f, -10f, 15f), ease(t / 2f) * (1f - ease((t - 8f) / 4f)));
			}
			case IronManAbilityFx.MK3_HOVER_STRIKE -> {
				float bob = Mth.sin(clock * 0.25f) * 0.01f;
				return mix(REST, f(0.2f, -0.28f + bob, 0.05f, -45f, -10f, 25f), ease(t / 4f));
			}
			case IronManAbilityFx.MK3_MAGNETIC_PULL -> {
				// round 3: both palms thrown out on the aim, then hauled back in toward the chest
				float haul = ease((t - 4f) / 6f);
				float[] out = f(-0.18f, 0.12f, -0.4f, 15f, 10f, 0f);
				float[] in = f(-0.05f, -0.05f, 0.05f, -10f, 20f, 0f);
				return mix(mix(REST, out, ease(t / 2f)), in, haul * (1f - ease((t - 11f) / 3f)));
			}
			case IronManAbilityFx.MK3_POWER_TAP -> {
				float tremble = Mth.sin(clock * 2.6f) * 0.008f;
				return mix(REST, f(0.15f, -0.32f + tremble, -0.05f, -50f, -8f, 15f), ease(t / 4f));
			}
			case IronManAbilityFx.MK3_TURBO_RAM -> {
				return mix(REST, f(0.25f, -0.5f, 0.35f, -40f, -20f, 20f), ease(t / 2f) * (1f - ease((t - 10f) / 4f)));
			}
			case IronManAbilityFx.MK3_OVERLOAD_CHARGE -> {
				if (lead) {
					float tremble = Mth.sin(clock * 2.7f) * 0.008f;
					return mix(REST, f(-0.3f, -0.18f + tremble, 0.2f, -10f, 35f, 0f), ease(t / 4f));
				}
				return mix(REST, f(0.25f, -0.35f, 0.1f, -30f, -20f, 20f), ease(t / 4f));
			}
			default -> {
				return REST;
			}
		}
	}
}
