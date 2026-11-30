package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * v0.17.7 (user) Mk IV Hydro moveset, first person: both empty hands play each move ({@code mixin.ItemInHandRendererIronManMk4Mixin},
 * the Mk III pattern) -- the air blast (a flat palm shoved into view, either hand), the Pressure Cannon (both palms cupped low,
 * then thrust out together), the Eel Lash (a whip across the view), the Discharge (both fists in, then flung out of view), the
 * Harpoon (the right forearm up level) and its hand-over-hand reel, the Abyssal Crush (fists up, then hammered down), the Hydro
 * Jets (both hands pushed down and back), the Depth Dive (both arms locked forward), the Ink Screen (the left forearm across), the
 * Tractor Beam (the right palm locked out, the left on its wrist), the Sonar Ping and the overload charge. Driven by the same
 * server pose clock as the third-person model, only while the Mk IV is worn and the main hand is empty.
 */
public final class IronManMk4FirstPerson {
	private IronManMk4FirstPerson() {
	}

	/** {dx, dy, dz, pitch, yaw, roll} for the lead (main, right) hand and the off hand. */
	private static float[] f(float dx, float dy, float dz, float rx, float ry, float rz) {
		return new float[] { dx, dy, dz, rx, ry, rz };
	}

	private static final float[] REST = f(0, 0, 0, 0, 0, 0);

	/** How much a Mk IV move owns the hands right now (0 = none plays). */
	public static float weight(AbstractClientPlayer player) {
		IronManAbilityPose.Play play = play(player);
		if (play == null) {
			return 0f;
		}
		float t = IronManAbilityPose.age(play);
		return Mth.clamp(Math.min(t / 2f, (play.ticks() - t) / 3f), 0f, 1f);
	}

	private static IronManAbilityPose.Play play(AbstractClientPlayer player) {
		String worn = IronManArmor.wornSuitId(player);
		// v0.17.7 (user): the Mk VIII's Gravity Tether is the same beam -- its hands too
		boolean mk3 = com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.SUIT.equals(worn)
				|| com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.SUIT.equals(worn);
		if (!EraOneMk4Moves.SUIT.equals(worn) && !mk3) {
			return null;
		}
		IronManAbilityPose.Play play = IronManAbilityPose.current(player);
		// v0.17.7 (user): the Mk III's V is the Mk IV's Tractor Beam -- its hands too
		return play != null && IronManAbilityFx.isMkFourPose(play.anim()) && (!mk3 || play.anim() == IronManAbilityFx.MK4_TRACTOR) ? play : null;
	}

	/** Moves the first-person hand {@code arm} for the Mk IV move playing now; true if anything was applied. */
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
			case IronManAbilityFx.MK4_AIR_BLAST, IronManAbilityFx.MK4_AIR_BLAST_LEFT -> {
				boolean mine = lead == (anim == IronManAbilityFx.MK4_AIR_BLAST);
				if (!mine) {
					return REST;
				}
				// a flat palm shoved out into the middle of the view, the wrist bent back, then a soft recoil
				float kick = t < 5 ? (5 - t) / 5f : 0f;
				return f(-0.18f, 0.18f + kick * 0.04f, -0.32f + kick * 0.22f, 30f + kick * 18f, 8f, 0f);
			}
			case IronManAbilityFx.MK4_CANNON_CHARGE -> {
				float tremble = Mth.sin(clock * 2.4f) * 0.006f;
				return mix(REST, f(-0.2f, -0.28f + tremble, 0.05f, -25f, 30f, 0f), ease(t / 4f));
			}
			case IronManAbilityFx.MK4_CANNON_BLAST -> {
				float kick = t < 6 ? (6 - t) / 6f : 0f;
				return mix(REST, f(-0.22f, 0.12f + kick * 0.05f, -0.45f + kick * 0.3f, 25f + kick * 25f, 14f, 0f), 1f - ease((t - 9f) / 5f));
			}
			case IronManAbilityFx.MK4_MISSILE -> {
				// round 2: the forearm launcher up in the view, a hard kick as it fires
				if (!lead) {
					return mix(REST, f(-0.2f, -0.1f, -0.05f, 10f, 30f, 0f), ease(t / 3f));
				}
				float kick = t < 5 ? (5 - t) / 5f : 0f;
				return mix(REST, f(-0.1f, 0.06f + kick * 0.06f, -0.3f + kick * 0.25f, 15f + kick * 28f, 0f, 0f), 1f - ease((t - 8f) / 4f));
			}
			case IronManAbilityFx.MK4_WHIRLPOOL -> {
				// round 2: the palm turned down, stirring a circle
				float a = Math.min(1f, t / 14f) * Mth.TWO_PI;
				if (!lead) {
					return mix(REST, f(0.1f, -0.15f, 0.05f, -10f, 0f, 0f), ease(t / 3f));
				}
				return mix(REST, f(-0.15f + Mth.cos(a) * 0.12f, -0.12f + Mth.sin(a) * 0.06f, -0.3f, -60f, 0f, 20f), 1f - ease((t - 14f) / 4f));
			}
			case IronManAbilityFx.MK4_HARPOON -> {
				if (!lead) {
					return mix(REST, f(-0.25f, -0.05f, -0.1f, 5f, 30f, 0f), ease(t / 2f));
				}
				float kick = t < 4 ? (4 - t) / 4f : 0f;
				return f(-0.12f, 0.1f + kick * 0.04f, -0.3f + kick * 0.18f, 12f + kick * 20f, 4f, 0f);
			}
			case IronManAbilityFx.MK4_HARPOON_REEL -> {
				float ph = clock * 0.6f;
				float pull = Mth.sin(ph + (lead ? 0f : Mth.PI)) * 0.5f + 0.5f;
				return f(-0.12f, -0.05f + pull * 0.05f, -0.25f + pull * 0.3f, 10f - pull * 20f, 10f, 0f);
			}
			case IronManAbilityFx.MK4_CRUSH_CHARGE -> {
				float tremble = Mth.sin(clock * 3f) * 0.008f;
				return mix(REST, f(-0.15f, 0.05f + tremble, 0.1f, 20f, 25f, 0f), ease(t / 5f));
			}
			case IronManAbilityFx.MK4_CRUSH_SLAM, IronManAbilityFx.MK4_DIVE_SLAM -> {
				float k = ease(t / 2f) * (1f - ease((t - 9f) / 6f));
				return mix(REST, f(-0.12f, -0.5f, -0.35f, -55f, 10f, 0f), k);
			}
			case IronManAbilityFx.MK4_HYDRO_JETS -> {
				return mix(REST, f(0.12f, -0.45f, 0.25f, -60f, -10f, 15f), ease(t / 2f) * (1f - ease((t - 8f) / 4f)));
			}
			case IronManAbilityFx.MK4_DEPTH_DIVE -> {
				return mix(REST, f(-0.2f, 0.15f, -0.45f, 25f, 15f, 0f), ease(t / 2f));
			}
			case IronManAbilityFx.MK4_INK -> {
				if (lead) {
					return mix(REST, f(0.2f, -0.35f, 0.05f, -35f, -25f, 20f), ease(t / 3f) * (1f - ease((t - 11f) / 5f)));
				}
				return mix(REST, f(-0.4f, 0.2f, -0.1f, 20f, 50f, 0f), ease(t / 3f) * (1f - ease((t - 11f) / 5f)));
			}
			case IronManAbilityFx.MK4_TRACTOR -> {
				float hum = Mth.sin(clock * 2.2f) * 0.004f;
				return lead ? mix(REST, f(-0.15f, 0.12f + hum, -0.3f, 18f, 6f, 0f), ease(t / 3f))
						: mix(REST, f(-0.3f, 0.02f, -0.2f, 10f, 35f, 0f), ease(t / 3f));
			}
			case IronManAbilityFx.MK4_SONAR -> {
				if (lead) {
					return mix(REST, f(0.05f, 0.35f, 0.15f, 50f, -20f, -20f), ease(t / 3f) * (1f - ease((t - 11f) / 5f)));
				}
				return mix(REST, f(-0.1f, 0.05f, -0.2f, 20f, 15f, 0f), ease(t / 3f) * (1f - ease((t - 11f) / 5f)));
			}
			case IronManAbilityFx.MK4_OVERLOAD_CHARGE -> {
				if (lead) {
					float tremble = Mth.sin(clock * 2.7f) * 0.008f;
					return mix(REST, f(-0.3f, -0.18f + tremble, 0.2f, -10f, 35f, 0f), ease(t / 4f));
				}
				return mix(REST, f(0.25f, -0.35f, 0.1f, -30f, -20f, 20f), ease(t / 4f));
			}
			case IronManAbilityFx.MK4_DOME_OFF -> {
				// v0.17.7 (user: the dome falls off forwards): the hands at the dome above the view push it out forwards and down
				float k = t / com.projecthero.mod.ironman.ability.era1.EraOneEject.DOME_RELEASE_TICK;
				return mix(f(-0.12f, 0.45f, 0.05f, 55f, 12f, 0f), f(-0.12f, 0.2f, -0.35f, 25f, 12f, 0f), ease(k));
			}
			case IronManAbilityFx.MK4_DOME_ON -> {
				// v0.17.7 (user): the hands come up from low in front with the dome rising off the ground and press it on overhead
				float k = t / com.projecthero.mod.ironman.ability.era1.EraOneEject.DOME_ON_TICKS;
				return mix(f(-0.12f, 0.05f, -0.35f, 15f, 12f, 0f), f(-0.12f, 0.45f, 0.05f, 55f, 12f, 0f), ease(k / 0.85f));
			}
			default -> {
				return REST;
			}
		}
	}
}
