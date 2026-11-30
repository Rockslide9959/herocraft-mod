package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * v0.17.7 (user) Mk V Stealth moveset, first person: both empty hands play each move ({@code mixin.ItemInHandRendererIronManMk5Mixin},
 * the Mk III pattern) -- the Air Repulsor (an open palm pushed out softly, either hand), the Repulsor Blast (a sharp palm snap with a
 * kick), the Silent Takedown (the left hand reaching, the right chopping down across the view), the Silenced Darts (the right forearm
 * levelled, three small wrist flicks), the Holo Decoy (the right hand sweeping out to the side), the Phantom Strike (both hands low
 * and ready, a quick slash every blink), the Shadow Dash (both arms swept back out of view), Active Camo (both hands drawn down out
 * of view), the Surveillance Scan (two fingers up to the temple), the Signal Jammer (the left palm turned up and out), the Smoke
 * Pellet (a flick down at the feet) and the overload charge (the right hand pulled in to the chest). Driven by the same server pose
 * clock as the third-person model, only while the Mk V is worn and the main hand is empty.
 */
public final class IronManMk5FirstPerson {
	private IronManMk5FirstPerson() {
	}

	/** {dx, dy, dz, pitch, yaw, roll} for the lead (main, right) hand and the off hand. */
	private static float[] f(float dx, float dy, float dz, float rx, float ry, float rz) {
		return new float[] { dx, dy, dz, rx, ry, rz };
	}

	private static final float[] REST = f(0, 0, 0, 0, 0, 0);

	/** How much a Mk V move owns the hands right now (0 = none plays). */
	public static float weight(AbstractClientPlayer player) {
		IronManAbilityPose.Play play = play(player);
		if (play == null) {
			return 0f;
		}
		float t = IronManAbilityPose.age(play);
		return Mth.clamp(Math.min(t / 2f, (play.ticks() - t) / 3f), 0f, 1f);
	}

	private static IronManAbilityPose.Play play(AbstractClientPlayer player) {
		if (!EraOneMk5Moves.SUIT.equals(IronManArmor.wornSuitId(player))) {
			return null;
		}
		IronManAbilityPose.Play play = IronManAbilityPose.current(player);
		return play != null && IronManAbilityFx.isMkFivePose(play.anim()) ? play : null;
	}

	/** Moves the first-person hand {@code arm} for the Mk V move playing now; true if anything was applied. */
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
			case IronManAbilityFx.MK5_AIR_REPULSOR, IronManAbilityFx.MK5_AIR_REPULSOR_LEFT -> {
				// a soft open-palm push (fingers spread, wrist up), much gentler than a repulsor kick
				boolean firing = lead == (anim == IronManAbilityFx.MK5_AIR_REPULSOR);
				if (!firing) {
					return REST;
				}
				float push = t < 3f ? ease(t / 3f) : 1f - ease((t - 3f) / 5f) * 0.6f;
				return f(-0.12f, 0.12f, -0.15f - push * 0.18f, 22f, 5f, 0f);
			}
			case IronManAbilityFx.MK5_BLAST, IronManAbilityFx.MK5_BLAST_LEFT -> {
				boolean firing = lead == (anim == IronManAbilityFx.MK5_BLAST);
				if (!firing) {
					return REST;
				}
				float kick = t < 4 ? (4 - t) / 4f : 0f;
				return f(-0.15f, 0.15f + kick * 0.06f, -0.2f + kick * 0.24f, 15f + kick * 26f, 6f, 0f);
			}
			case IronManAbilityFx.MK5_TAKEDOWN -> {
				if (!lead) {
					// the left hand reaches out to grab the neck, then pulls in
					return mix(REST, f(-0.12f, 0.1f, -0.35f, 15f, 15f, 0f), ease(t / 2f) * (1f - ease((t - 7f) / 5f)));
				}
				// the right hand raised, then a short downward chop across the middle of the view
				float[] up = f(-0.05f, 0.25f, -0.1f, 45f, 10f, -20f);
				float[] down = f(-0.25f, -0.1f, -0.35f, -30f, 20f, -35f);
				if (t < 3f) {
					return mix(REST, up, ease(t / 3f));
				}
				return mix(mix(up, down, ease((t - 3f) / 2f)), REST, ease((t - 7f) / 5f));
			}
			case IronManAbilityFx.MK5_DARTS -> {
				if (!lead) {
					return REST;
				}
				// the forearm levelled in the middle, three small upward wrist flicks
				float flick = 0f;
				for (int i = 0; i < 3; i++) {
					float k = t - (2f + i * 2f);
					if (k >= 0f && k < 2f) {
						flick = 1f - k / 2f;
					}
				}
				return mix(REST, f(-0.2f, 0.08f, -0.2f, 8f + flick * 14f, 12f, 0f), ease(t / 2f) * (1f - ease((t - 9f) / 3f)));
			}
			case IronManAbilityFx.MK5_DECOY -> {
				if (!lead) {
					return REST;
				}
				// the right hand swept out to the side, palm open, projecting
				float sweep = ease(t / 6f);
				return mix(REST, f(0.1f + sweep * 0.15f, 0.05f, -0.2f, 10f, -30f * sweep, 0f), ease(t / 2f) * (1f - ease((t - 10f) / 4f)));
			}
			case IronManAbilityFx.MK5_PHANTOM -> {
				// held: both hands low and ready, a quick slash every blink
				float beat = (clock % 7f) / 7f;
				float slash = beat < 0.3f ? 1f - beat / 0.3f : 0f;
				return lead ? f(-0.1f - slash * 0.15f, -0.08f, -0.15f - slash * 0.2f, -10f + slash * 25f, 15f, -20f * slash)
						: f(0.1f, -0.2f, 0.05f, -25f, -10f, 10f);
			}
			case IronManAbilityFx.MK5_DASH -> {
				return mix(REST, f(0.25f, -0.5f, 0.35f, -45f, -15f, 20f), ease(t / 2f) * (1f - ease((t - 5f) / 3f)));
			}
			case IronManAbilityFx.MK5_CAMO -> {
				// both hands drawn down over the chest and out of view (the light bending over the suit)
				float k = ease(t / 8f);
				return mix(REST, f(-0.1f + k * 0.3f, 0.05f - k * 0.5f, -0.1f, 10f - k * 40f, 20f, 0f), ease(t / 2f) * (1f - ease((t - 9f) / 3f)));
			}
			case IronManAbilityFx.MK5_SCAN -> {
				if (!lead) {
					return REST;
				}
				return mix(REST, f(-0.05f, 0.4f, 0.15f, 70f, 20f, -10f), ease(t / 3f) * (1f - ease((t - 12f) / 4f)));
			}
			case IronManAbilityFx.MK5_JAMMER -> {
				if (lead) {
					return REST;
				}
				// the left palm turned up and pushed out low, a slight tremble while the field spreads
				float tremble = Mth.sin(clock * 2.8f) * 0.006f;
				return mix(REST, f(-0.15f, 0.05f + tremble, -0.25f, 30f, 10f, 55f), ease(t / 3f) * (1f - ease((t - 12f) / 4f)));
			}
			case IronManAbilityFx.MK5_SMOKE -> {
				if (!lead) {
					return REST;
				}
				float flick = ease((t - 2f) / 2f);
				return mix(REST, f(-0.05f, -0.15f - flick * 0.2f, -0.1f, -20f - flick * 30f, 5f, 0f), ease(t / 2f) * (1f - ease((t - 6f) / 4f)));
			}
			case IronManAbilityFx.MK5_OVERLOAD_CHARGE -> {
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
