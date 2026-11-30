package com.projecthero.mod.client.ironman;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * v0.17.7 (user) Mk II Golden Avenger moveset, first person: both empty hands play each new move
 * ({@code mixin.ItemInHandRendererIronManMk2Mixin}, the Mk I's pattern) -- the Charged Repulsor wind-up (the right palm out,
 * the left hand on the wrist, trembling) and blast (both palms, a big recoil), the Skate Charge (both arms swept back out of
 * view), the Boot Jets (down, then flung back) and their glide (spread out wide), the Searchlight flick, the Image Reproducer
 * (hands to the chest, then swept apart), Reverse Magnetism (crossed, then thrown out), the Ground Pound dive and slam, the
 * Overload charge and the skates' heel click. Driven by the same server pose clock as the third-person model
 * ({@link IronManAbilityPose}), only while the Mk II is worn and the main hand is empty.
 */
public final class IronManMk2FirstPerson {
	private IronManMk2FirstPerson() {
	}

	private static float[] f(float dx, float dy, float dz, float rx, float ry, float rz) {
		return new float[] { dx, dy, dz, rx, ry, rz };
	}

	private static final float[] REST = f(0, 0, 0, 0, 0, 0);

	/** How much a Mk II MOVE owns the hands right now (0 = none plays; the skating sway does not count). */
	public static float moveWeight(AbstractClientPlayer player) {
		IronManAbilityPose.Play play = play(player);
		if (play == null) {
			return 0f;
		}
		float t = IronManAbilityPose.age(play);
		return Mth.clamp(Math.min(t / 2f, (play.ticks() - t) / 3f), 0f, 1f);
	}

	/** How much a Mk II move owns the hands right now (0 = none plays; round 2: the skating sway when no move plays). */
	public static float weight(AbstractClientPlayer player) {
		IronManAbilityPose.Play play = play(player);
		if (play == null) {
			return skateSway(player, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
		}
		float t = IronManAbilityPose.age(play);
		return Mth.clamp(Math.min(t / 2f, (play.ticks() - t) / 3f), 0f, 1f);
	}

	private static IronManAbilityPose.Play play(AbstractClientPlayer player) {
		if (!EraOneMk2Moves.SUIT.equals(IronManArmor.wornSuitId(player))) {
			return null;
		}
		IronManAbilityPose.Play play = IronManAbilityPose.current(player);
		// v0.17.7 (all suits): the boot-jet launch / glide hand the hands over to the shared flight's first-person pose
		if (play != null && IronManFlightPose.airMoveBlend(player, play.anim()) > 0.5f) {
			return null;
		}
		return play != null && IronManAbilityFx.isMkTwoPose(play.anim()) ? play : null;
	}

	/**
	 * v0.17.7 round 2 (user): how much the skating sway shows (0..1) -- Jet Skates out, on the ground, moving, no move playing.
	 */
	static float skateSway(AbstractClientPlayer player, float partial) {
		if (!EraOneMk2Moves.SUIT.equals(IronManArmor.wornSuitId(player)) || !EraOneMk2Moves.skatesOn(player) || !player.onGround()
				|| player.isPassenger() || player.isSwimming()) {
			return 0f;
		}
		float hs = (float) player.getDeltaMovement().horizontalDistance();
		return Mth.clamp(Math.max(player.walkAnimation.speed(partial) * 2.2f, hs * 6f), 0f, 1f) * 0.999f;
	}

	/**
	 * The skating sway on hand {@code arm}: a gentle bob with the stride -- the hand on the pushing leg's side swings forward
	 * and up a little, the other back and down -- and in the high-speed tuck both hands drop back out of the bottom of the view.
	 */
	private static boolean applySway(AbstractClientPlayer player, HumanoidArm arm, float partial, PoseStack pose, float w) {
		if (w <= 0.001f) {
			return false;
		}
		boolean right = arm == HumanoidArm.RIGHT;
		float side = right ? 1f : -1f;
		float ph = IronManMk2Pose.stridePhase(player, partial);
		float drive = Mth.clamp(player.walkAnimation.speed(partial) * 2.4f, 0f, 1f);
		float hs = (float) player.getDeltaMovement().horizontalDistance();
		float tuck = Mth.clamp((hs - IronManMk2Pose.TUCK_FROM) / (IronManMk2Pose.TUCK_FULL - IronManMk2Pose.TUCK_FROM), 0f, 1f);
		float mine = IronManMk2Pose.pushOf(ph, right), theirs = IronManMk2Pose.pushOf(ph, !right);
		float swing = (mine - theirs) * drive * (1f - tuck);
		pose.translate(side * 0.02f * swing * w, (0.05f * swing - 0.35f * tuck) * w, (-0.08f * swing + 0.25f * tuck) * w);
		pose.mulPose(Axis.XP.rotationDegrees((8f * swing - 35f * tuck) * w));
		pose.mulPose(Axis.ZP.rotationDegrees(side * 3f * Mth.sin(ph * 2f) * drive * w));
		return true;
	}

	/** Moves the first-person hand {@code arm} for the Mk II move playing now; true if anything was applied. */
	public static boolean apply(AbstractClientPlayer player, HumanoidArm arm, float partial, PoseStack pose) {
		IronManAbilityPose.Play play = play(player);
		if (play == null) {
			return applySway(player, arm, partial, pose, skateSway(player, partial));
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
			case IronManAbilityFx.MK2_CHARGING -> {
				float k = ease(t / 4f);
				float tremble = Mth.sin(clock * 2.2f) * 0.01f * Mth.clamp(t / 20f, 0.3f, 1f);
				// v0.17.7 round 2 (user): both palms pushed out side by side into the middle of the view, trembling as they charge
				return mix(REST, f(-0.2f, 0.1f + (lead ? tremble : -tremble), -0.15f, 15f, 8f, 0f), k);
			}
			case IronManAbilityFx.MK2_CHARGED_BLAST -> {
				float kick = t < 6 ? (6 - t) / 6f : 0f;
				float k = kick * kick;
				return f(-0.22f, 0.12f + k * 0.1f, -0.25f + k * 0.4f, 12f + k * 35f, 8f, 0f);
			}
			case IronManAbilityFx.MK2_SKATE_CHARGE -> {
				// both arms swept down and back, out of the bottom of the view
				return mix(REST, f(0.1f, -0.55f, 0.35f, -60f, -10f, 10f), ease(t / 2f));
			}
			case IronManAbilityFx.MK2_BOOT_JETS -> {
				if (t < 3f) {
					return mix(REST, f(-0.05f, -0.2f, 0.1f, -15f, 10f, 0f), ease(t / 2f));
				}
				return mix(f(-0.05f, -0.2f, 0.1f, -15f, 10f, 0f), f(0.15f, -0.6f, 0.3f, -55f, -15f, 15f), ease((t - 3f) / 3f));
			}
			case IronManAbilityFx.MK2_GLIDE -> {
				// spread out wide at the edges of the view
				float sway = Mth.sin(clock * 0.25f) * 0.02f;
				return mix(REST, f(0.35f, -0.05f + sway, 0.05f, 5f, -25f, 55f), ease(t / 4f));
			}
			case IronManAbilityFx.MK2_SEARCHLIGHT -> {
				if (!lead) {
					return REST;
				}
				// the right hand drawn in to the chest, then flicked back out
				float in = ease(t / 3f) * (1f - ease((t - 4f) / 4f));
				return mix(REST, f(-0.32f, -0.2f, 0.2f, -10f, 40f, 0f), in);
			}
			case IronManAbilityFx.MK2_IMAGE_REPRODUCER -> {
				float[] gather = f(-0.3f, -0.15f, 0.15f, -5f, 35f, 0f);
				float[] apart = f(0.35f, -0.02f, -0.05f, 10f, -30f, 50f);
				if (t < 5f) {
					return mix(REST, gather, ease(t / 3f));
				}
				return mix(mix(gather, apart, ease((t - 5f) / 3f)), REST, ease((t - 11f) / 5f));
			}
			case IronManAbilityFx.MK2_REVERSE_MAGNET -> {
				float[] crossed = f(-0.32f, 0.25f, 0.1f, 50f, lead ? 30f : 34f, -25f);
				float[] out = f(0.3f, 0.05f, -0.15f, 20f, -25f, 35f);
				if (t < 3f) {
					return mix(REST, crossed, ease(t / 2f));
				}
				return mix(mix(crossed, out, ease((t - 3f) / 2f)), REST, ease((t - 9f) / 5f));
			}
			case IronManAbilityFx.MK2_POUND_DIVE -> {
				// both fists locked together up at the top of the view (overhead as the suit drops)
				return mix(REST, f(-0.2f, 0.55f, 0.1f, 65f, 8f, -10f), ease(t / 3f));
			}
			case IronManAbilityFx.MK2_POUND_SLAM -> {
				if (lead) {
					// the right fist driven down into the ground at the bottom of the view
					float[] down = f(-0.15f, -0.5f, -0.35f, -45f, 6f, -6f);
					float bounce = t < 6f ? Mth.sin(t / 6f * Mth.PI) * 0.05f : 0f;
					return mix(f(down[0], down[1] + bounce, down[2], down[3], down[4], down[5]), REST, ease((t - 9f) / 6f));
				}
				// the left arm out to the side
				return mix(f(0.3f, -0.2f, 0.05f, -10f, -20f, 45f), REST, ease((t - 9f) / 6f));
			}
			case IronManAbilityFx.MK2_OVERLOAD_CHARGE -> {
				if (lead) {
					float tremble = Mth.sin(clock * 2.7f) * 0.008f;
					return mix(REST, f(-0.3f, -0.18f + tremble, 0.2f, -10f, 35f, 0f), ease(t / 4f));
				}
				return mix(REST, f(0.25f, -0.35f, 0.1f, -30f, -20f, 20f), ease(t / 4f));
			}
			case IronManAbilityFx.MK2_SKATES_TOGGLE -> {
				// a hand dips down toward the boots and back
				if (!lead) {
					return REST;
				}
				float dip = Mth.sin(Mth.clamp(t / 8f, 0f, 1f) * Mth.PI);
				return mix(REST, f(-0.05f, -0.4f, 0.15f, -40f, 10f, 0f), dip);
			}
			case IronManAbilityFx.MK2_SKATES_HOLD -> {
				// v0.17.7 round 2 (user): the right hand reaches down toward the boots (out of the bottom of the view) and works
				if (!lead) {
					return mix(REST, f(0.05f, -0.15f, 0.05f, -10f, 0f, 5f), ease(t / 4f));
				}
				float work = Mth.sin(clock * 3.1f) * 0.015f;
				return mix(REST, f(-0.05f, -0.5f + work, 0.15f, -45f, 10f, 0f), ease(t / 4f));
			}
			case IronManAbilityFx.MK2_SWING -> {
				// v0.17.7 round 2 (user) on the tether: the right hand up at the top of the view, the left out to the side
				if (lead) {
					return mix(REST, f(-0.1f, 0.55f, -0.1f, 70f, 5f, -5f), ease(t / 3f));
				}
				return mix(REST, f(0.3f, -0.1f, 0.05f, 0f, -20f, 40f), ease(t / 3f));
			}
			case IronManAbilityFx.MK2_SWING_RELEASE -> {
				// v0.17.7 round 2 (user) letting go: both hands pulled in to the chest, then opened out
				float in = t < 6f ? ease(t / 4f) : 1f - ease((t - 6f) / 6f);
				return mix(REST, f(-0.25f, -0.2f, 0.15f, -15f, 30f, 0f), in);
			}
			default -> {
				return REST;
			}
		}
	}
}
