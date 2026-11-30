package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * v0.17.7 (user) Mk VI Suitcase moveset, first person: both empty hands play each move ({@code mixin.ItemInHandRendererIronManMk6Mixin},
 * the Mk III / Mk V pattern) -- the repulsor snap (either hand), both palms forward for the charge and a big double kick on the
 * release, both forearms levelled with the wrists cocked for the twin lasers, the arms swept out and round for the Laser Slice, both
 * hands pulled down and back for the Unibeam, the Overcharge's clench then fling, thrusters-back for the Jet Boost, a tuck for the
 * roll, a shrug for the rockets, two fingers to the temple for Targeting, the shoulder ram and the overload charge. Driven by the same
 * server pose clock as the third-person model, only while the Mk VI is worn and the main hand is empty.
 */
public final class IronManMk6FirstPerson {
	private IronManMk6FirstPerson() {
	}

	/** {dx, dy, dz, pitch, yaw, roll} for the lead (main, right) hand and the off hand. */
	private static float[] f(float dx, float dy, float dz, float rx, float ry, float rz) {
		return new float[] { dx, dy, dz, rx, ry, rz };
	}

	private static final float[] REST = f(0, 0, 0, 0, 0, 0);

	/** How much a Mk VI move owns the hands right now (0 = none plays). */
	public static float weight(AbstractClientPlayer player) {
		IronManAbilityPose.Play play = play(player);
		if (play == null) {
			return 0f;
		}
		float t = IronManAbilityPose.age(play);
		return Mth.clamp(Math.min(t / 2f, (play.ticks() - t) / 3f), 0f, 1f);
	}

	private static IronManAbilityPose.Play play(AbstractClientPlayer player) {
		if (!EraTwoMk6Moves.SUIT.equals(IronManArmor.wornSuitId(player))) {
			return null;
		}
		IronManAbilityPose.Play play = IronManAbilityPose.current(player);
		return play != null && IronManAbilityFx.isMkSixPose(play.anim()) ? play : null;
	}

	/** Moves the first-person hand {@code arm} for the Mk VI move playing now; true if anything was applied. */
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
			case IronManAbilityFx.MK6_REPULSOR, IronManAbilityFx.MK6_REPULSOR_LEFT -> {
				boolean firing = lead == (anim == IronManAbilityFx.MK6_REPULSOR);
				if (!firing) {
					return REST;
				}
				float kick = t < 3 ? (3 - t) / 3f : 0f;
				return f(-0.16f, 0.16f + kick * 0.06f, -0.22f + kick * 0.24f, 18f + kick * 28f, 6f, 0f);
			}
			case IronManAbilityFx.MK6_CHARGING -> {
				float tremble = Mth.sin(clock * 2.3f) * 0.006f;
				return mix(REST, f(-0.28f, 0.14f + tremble, -0.25f, 20f, 18f, 0f), ease(t / 3f));
			}
			case IronManAbilityFx.MK6_CHARGED_BLAST -> {
				float kick = t < 6 ? (6 - t) / 6f : 0f;
				// both palms out together, a big kick back, then down
				float[] held = mix(f(-0.28f, 0.14f, -0.25f, 20f, 18f, 0f), REST, ease((t - 8f) / 6f));
				return add(held, f(0f, kick * 0.08f, kick * 0.3f, kick * 34f, 0f, 0f));
			}
			case IronManAbilityFx.MK6_WRIST_LASERS -> {
				// both forearms levelled in towards the middle, wrists cocked up, a fine buzz
				float buzz = Mth.sin(clock * 3.1f) * 0.004f;
				return mix(REST, f(-0.22f, 0.1f + buzz, -0.2f, 12f, 14f, -8f), ease(t / 2f));
			}
			case IronManAbilityFx.MK6_LASER_SLICE -> {
				// both arms swept out wide, then round across the view and away
				float k = ease(t / 8f);
				float[] wide = f(0.3f, 0.05f, -0.1f, 10f, -40f, 20f);
				float[] across = f(-0.45f, 0.05f, -0.3f, 10f, 45f, -15f);
				return mix(mix(REST, mix(wide, across, k), ease(t / 2f)), REST, ease((t - 9f) / 3f));
			}
			case IronManAbilityFx.MK6_UNIBEAM -> {
				// both hands pulled down and back out of the chest beam's way
				return mix(REST, f(0.12f, -0.3f, 0.25f, -35f, -12f, 12f), ease(t / 3f));
			}
			case IronManAbilityFx.MK6_OVERCHARGE -> {
				// clenched in to the chest, then flung out wide and down out of view
				float[] clench = f(-0.3f, -0.1f, 0.15f, 10f, 35f, 0f);
				float[] fling = f(0.45f, -0.25f, 0.1f, -20f, -50f, 35f);
				float[] v = t < 4f ? mix(REST, clench, ease(t / 4f)) : mix(clench, fling, ease((t - 4f) / 3f));
				return mix(v, REST, ease((t - 14f) / 6f));
			}
			case IronManAbilityFx.MK6_JET_BOOST -> {
				return mix(REST, f(0.25f, -0.5f, 0.35f, -45f, -15f, 20f), ease(t / 2f) * (1f - ease((t - 8f) / 4f)));
			}
			case IronManAbilityFx.MK6_BARREL_ROLL, IronManAbilityFx.MK6_BARREL_ROLL_LEFT -> {
				// tucked in to the chest, the view rolls with the body
				float roll = (anim == IronManAbilityFx.MK6_BARREL_ROLL_LEFT ? -1f : 1f) * Mth.sin(ease(t / 7f) * Mth.PI) * 40f;
				return mix(REST, f(-0.2f, -0.15f, 0.1f, -10f, 25f, roll * (lead ? 1f : -1f)), ease(t / 2f) * (1f - ease((t - 7f) / 3f)));
			}
			case IronManAbilityFx.MK6_MINI_ROCKETS -> {
				float shrug = t < 4f ? (4f - t) / 4f : 0f;
				return mix(REST, f(0.1f, -0.18f + shrug * 0.06f, 0.1f, -20f, -8f, 8f), ease(t / 2f) * (1f - ease((t - 8f) / 4f)));
			}
			case IronManAbilityFx.MK6_TARGETING -> {
				if (!lead) {
					return REST;
				}
				return mix(REST, f(-0.05f, 0.4f, 0.15f, 70f, 20f, -10f), ease(t / 3f) * (1f - ease((t - 12f) / 4f)));
			}
			case IronManAbilityFx.MK6_TURBO_RAM -> {
				if (lead) {
					return mix(REST, f(0.2f, -0.35f, 0.2f, -30f, -10f, 15f), ease(t / 2f) * (1f - ease((t - 8f) / 4f)));
				}
				// the leading (left) shoulder and forearm brought across the view
				return mix(REST, f(-0.3f, 0.05f, -0.15f, 25f, 30f, -25f), ease(t / 2f) * (1f - ease((t - 8f) / 4f)));
			}
			case IronManAbilityFx.MK6_OVERLOAD_CHARGE -> {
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

	private static float[] add(float[] a, float[] b) {
		float[] o = new float[6];
		for (int i = 0; i < 6; i++) {
			o[i] = a[i] + b[i];
		}
		return o;
	}
}
