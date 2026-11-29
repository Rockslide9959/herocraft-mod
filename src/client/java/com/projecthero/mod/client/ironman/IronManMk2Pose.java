package com.projecthero.mod.client.ironman;

import com.projecthero.mod.client.HipBend;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.7 (user) Mk II Golden Avenger moveset, third person: the MK2_* move poses (driven by the server pose clock,
 * {@link IronManAbilityPose}, which hands them over here) and the skating stride while the Jet Skates are out and the
 * wearer is moving on the ground with no move playing (round 2: alternating push-offs, counter-swinging arms, a glide between
 * pushes, the lean into turns and the high-speed tuck).
 */
public final class IronManMk2Pose {
	private IronManMk2Pose() {
	}

	/** The skating stride's cycle length against the walk cycle (one push per leg per cycle; slower than walking). */
	public static final float STRIDE_RATE = 0.32f;
	/** Horizontal speed (blocks a tick) where the crouch-tuck starts, and where it is full. */
	static final float TUCK_FROM = 0.28f, TUCK_FULL = 0.5f;
	/** Per player: the eased turn lean (radians of roll) and the game time it was last sampled. */
	private static final Map<Integer, float[]> LEAN = new HashMap<>();

	/**
	 * Where {@code player} is in the skating stride: the cycle phase (radians, one push per leg per 2 pi). Shared with the
	 * skates layer so the push-off sparks and scrape land on the stride.
	 */
	public static float stridePhase(Player player, float partial) {
		return player.walkAnimation.position(partial) * STRIDE_RATE;
	}

	/**
	 * How hard leg {@code right} is pushing at phase {@code ph}, 0..1: a quick push-off that extends the leg out and back over
	 * the first part of its half of the cycle, then a long glide with it drawn back in under the hips.
	 */
	public static float pushOf(float ph, boolean right) {
		float half = Mth.positiveModulo(ph + (right ? 0f : Mth.PI), Mth.TWO_PI);
		if (half >= Mth.PI) {
			return 0f; // the other leg's half: this one glides
		}
		float k = half / Mth.PI; // 0..1 through its half
		// out fast (first 45%), held a moment, drawn back in (to 75%), then gliding
		if (k < 0.45f) {
			float e = k / 0.45f;
			return e * e * (3f - 2f * e);
		}
		if (k < 0.75f) {
			float e = (k - 0.45f) / 0.3f;
			return 1f - e * e * (3f - 2f * e);
		}
		return 0f;
	}

	/**
	 * v0.17.7 round 2 (user) "make the skating animations better": a proper speed-skating stride while the Jet Skates are out
	 * and the wearer is moving on the ground with no move playing (moves win).
	 * <ul>
	 * <li>Push-offs alternate: the pushing leg extends out to the side and back (fully at the end of the push), then draws back in
	 * under the hips; the gliding leg stays bent under the body carrying the weight.</li>
	 * <li>The arms swing counter to the legs (the arm on the pushing side swings forward and across, the other back), the hips
	 * sit low over bent knees and the body shifts its weight over the gliding leg.</li>
	 * <li>Between pushes (coasting, slow) a glide pose: both legs under, knees bent, arms easy at the sides.</li>
	 * <li>The body leans into turns (roll from the yaw rate, eased), and at high speed tucks into a deep crouch with both arms
	 * swept back behind like a speed skater, the strokes shortening.</li>
	 * </ul>
	 * Eased in by speed so it settles to a stand at a stop.
	 */
	public static void skating(Player player, HumanoidModel<?> m, float ageInTicks) {
		if (!EraOneMk2Moves.SUIT.equals(IronManArmor.wornSuitId(player)) || !EraOneMk2Moves.skatesOn(player) || !player.onGround()
				|| player.isPassenger() || player.isSwimming()) {
			return;
		}
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		float walk = player.walkAnimation.speed(partial);
		float hs = (float) player.getDeltaMovement().horizontalDistance();
		// the stance comes in with any motion; the pushing only while the legs are actually driving (the walk animation)
		float w = Mth.clamp(Math.max(walk * 2.2f, hs * 6f), 0f, 1f);
		if (w <= 0.01f) {
			return;
		}
		float drive = Mth.clamp(walk * 2.4f, 0f, 1f);
		float tuck = Mth.clamp((hs - TUCK_FROM) / (TUCK_FULL - TUCK_FROM), 0f, 1f);
		float stroke = drive * (1f - 0.45f * tuck);
		float ph = stridePhase(player, partial);
		float pr = pushOf(ph, true) * stroke;
		float pl = pushOf(ph, false) * stroke;
		// which leg carries the weight right now (-1 left .. +1 right): the one not pushing
		float weight = Mth.clamp(pl - pr, -1f, 1f);
		float lean = turnLean(player, ageInTicks);

		// body: low over the knees, deeper in the tuck; weight shifted over the gliding leg; leaning into the turn
		HipBend.pitch(m, w, 0.34f + 0.32f * tuck);
		roll(m, w, weight * 0.08f + lean);
		m.body.yRot = Mth.lerp(w, m.body.yRot, weight * 0.12f);
		m.head.xRot = Mth.lerp(w, m.head.xRot, m.head.xRot - 0.3f - 0.3f * tuck); // eyes stay up the track
		m.head.zRot = Mth.lerp(w, m.head.zRot, -lean * 0.5f);

		// legs: the gliding one bent forward under the hips; the pushing one extended out to its side and back
		float bend = -0.42f - 0.15f * tuck;
		set(m.rightLeg, w, bend + pr * 0.95f, -pr * 0.15f, 0.06f + pr * 0.5f + lean * 0.4f);
		set(m.leftLeg, w, bend + pl * 0.95f, pl * 0.15f, -0.06f - pl * 0.5f + lean * 0.4f);

		// arms: counter to the legs -- the pushing side's arm swings forward and across, the other back; in the tuck both are
		// swept back behind the hips
		float swing = (pr - pl) * (0.9f * (1f - tuck));
		float rx = Mth.lerp(tuck, 0.15f - swing, 1.15f);
		float lx = Mth.lerp(tuck, 0.15f + swing, 1.15f);
		set(m.rightArm, w, rx, Mth.lerp(tuck, Math.max(0f, swing) * 0.35f, 0f), Mth.lerp(tuck, 0.22f, 0.12f));
		set(m.leftArm, w, lx, Mth.lerp(tuck, -Math.max(0f, -swing) * 0.35f, 0f), Mth.lerp(tuck, -0.22f, -0.12f));
	}

	/** The eased lean into a turn (roll, radians): from the body's yaw rate, smoothed per player so it never snaps. */
	private static float turnLean(Player player, float ageInTicks) {
		float[] st = LEAN.computeIfAbsent(player.getId(), k -> new float[] { 0f, ageInTicks });
		float dt = Mth.clamp(ageInTicks - st[1], 0f, 5f);
		st[1] = ageInTicks;
		float yawRate = Mth.wrapDegrees(player.yBodyRot - player.yBodyRotO); // degrees a tick, + = turning right
		float want = Mth.clamp(-yawRate * 0.025f, -0.3f, 0.3f);
		st[0] += (want - st[0]) * Mth.clamp(dt * 0.25f, 0f, 1f);
		if (LEAN.size() > 64) {
			LEAN.keySet().removeIf(id -> id != player.getId());
		}
		return st[0];
	}

	/**
	 * Roll the torso by {@code target} (z, radians) about the hips (blend {@code w}): the neck, head and shoulders move with
	 * it so nothing comes apart (the sideways twin of {@link HipBend#pitch}; small angles only).
	 */
	private static void roll(HumanoidModel<?> m, float w, float target) {
		float a = Mth.lerp(w, m.body.zRot, target) - m.body.zRot;
		if (Math.abs(a) < 1.0e-5f) {
			return;
		}
		float s = Mth.sin(a), c = Mth.cos(a);
		// the hip point (12 px down the torso) stays put: the neck swings over by 12 sin a
		float dx = 12f * s, dy = 12f * (1f - c);
		m.body.zRot += a;
		m.body.x += dx;
		m.body.y += dy;
		m.head.x += dx;
		m.head.y += dy;
		m.hat.x = m.head.x;
		m.hat.y = m.head.y;
		// the shoulders (5 px out, 2 down from the neck) turn about the moved neck
		m.rightArm.x += dx + (-5f * c - 2f * s) - (-5f);
		m.rightArm.y += dy + (-5f * s + 2f * c) - 2f;
		m.leftArm.x += dx + (5f * c - 2f * s) - 5f;
		m.leftArm.y += dy + (5f * s + 2f * c) - 2f;
		m.rightArm.zRot += a;
		m.leftArm.zRot += a;
	}

	/** One Mk II move pose ({@code t} ticks in, weight {@code w} -- the eased in / out of {@link IronManAbilityPose}). */
	public static void apply(HumanoidModel<?> m, int anim, float t, float w, float ageInTicks) {
		float aimX = -Mth.HALF_PI + m.head.xRot;
		float aimY = m.head.yRot;
		switch (anim) {
			case IronManAbilityFx.MK2_CHARGING -> {
				// v0.17.7 round 2 (user): BOTH palms locked out on the aim side by side, crouched in, a tremble building
				float k = Mth.clamp(t / 4f, 0f, 1f);
				float tremble = Mth.sin(ageInTicks * 2.2f) * 0.025f * Mth.clamp(t / 20f, 0.3f, 1f);
				set(m.rightArm, w, aimX + tremble, aimY + 0.12f, 0f);
				set(m.leftArm, w, aimX - tremble, aimY - 0.12f, 0f);
				HipBend.pitch(m, w, 0.12f * k);
				set(m.rightLeg, w * k, 0.25f, 0f, 0.08f);
				set(m.leftLeg, w * k, -0.3f, 0f, -0.08f);
			}
			case IronManAbilityFx.MK2_CHARGED_BLAST -> {
				// both palms punched out together on the aim, then the blast throws the shoulders back
				float kick = t < 6 ? (6 - t) / 6f : 0f;
				float k = kick * kick;
				set(m.rightArm, w, aimX - 0.8f * k, aimY + 0.12f, 0f);
				set(m.leftArm, w, aimX - 0.8f * k, aimY - 0.12f, 0f);
				HipBend.pitch(m, w, -0.3f * k);
				m.head.xRot = Mth.lerp(w * k, m.head.xRot, m.head.xRot - 0.2f);
				set(m.rightLeg, w * k, -0.35f, 0f, 0.06f);
			}
			case IronManAbilityFx.MK2_SKATE_CHARGE -> {
				// low and tucked, the right shoulder leading, arms swept back like a speed skater
				HipBend.pitch(m, w, 0.55f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, m.head.xRot - 0.45f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, -0.3f);
				set(m.rightArm, w, 0.9f, 0f, 0.25f);
				set(m.leftArm, w, 0.95f, 0f, -0.25f);
				set(m.rightLeg, w, -0.55f, 0f, 0.12f);
				set(m.leftLeg, w, 0.25f, 0f, -0.12f);
			}
			case IronManAbilityFx.MK2_BOOT_JETS -> {
				if (t < 3f) {
					// the crouch
					HipBend.pitch(m, w, 0.4f);
					set(m.rightArm, w, -0.4f, 0f, 0.3f);
					set(m.leftArm, w, -0.4f, 0f, -0.3f);
					set(m.rightLeg, w, -0.7f, 0f, 0.1f);
					set(m.leftLeg, w, -0.7f, 0f, -0.1f);
				} else {
					// launched: arms flung down and back, body straight, legs together
					float k = Mth.clamp((t - 3f) / 3f, 0f, 1f);
					set(m.rightArm, w, Mth.lerp(k, -0.4f, 0.45f), 0f, Mth.lerp(k, 0.3f, 0.35f));
					set(m.leftArm, w, Mth.lerp(k, -0.4f, 0.45f), 0f, Mth.lerp(k, -0.3f, -0.35f));
					HipBend.pitch(m, w, Mth.lerp(k, 0.4f, -0.08f));
					set(m.rightLeg, w, Mth.lerp(k, -0.7f, 0.05f), 0f, 0.02f);
					set(m.leftLeg, w, Mth.lerp(k, -0.7f, 0.05f), 0f, -0.02f);
				}
			}
			case IronManAbilityFx.MK2_GLIDE -> {
				// arms out wide and a little back, legs together, leaning into the drift
				float sway = Mth.sin(ageInTicks * 0.25f) * 0.05f;
				set(m.rightArm, w, 0.25f, 0f, 1.25f + sway);
				set(m.leftArm, w, 0.25f, 0f, -1.25f + sway);
				HipBend.pitch(m, w, 0.18f);
				set(m.rightLeg, w, 0.15f, 0f, 0.03f);
				set(m.leftLeg, w, 0.15f, 0f, -0.03f);
			}
			case IronManAbilityFx.MK2_SEARCHLIGHT -> {
				// the right hand flicks at the reactor, then the chest thrust out, shoulders back
				float k = Mth.clamp((t - 3f) / 3f, 0f, 1f);
				set(m.rightArm, w, Mth.lerp(k, -1.2f, 0.3f), Mth.lerp(k, -0.7f, 0f), Mth.lerp(k, 0f, 0.35f));
				set(m.leftArm, w, 0.3f, 0f, -0.35f * k);
				HipBend.pitch(m, w, -0.15f * k);
				m.head.xRot = Mth.lerp(w * k, m.head.xRot, m.head.xRot - 0.1f);
			}
			case IronManAbilityFx.MK2_IMAGE_REPRODUCER -> {
				if (t < 5f) {
					// both hands at the reactor, gathering the light
					set(m.rightArm, w, -1.2f, -0.7f, 0f);
					set(m.leftArm, w, -1.2f, 0.7f, 0f);
					HipBend.pitch(m, w, 0.1f);
				} else {
					// swept out to the sides, palms open, the holograms stepping out of the light
					float k = Mth.clamp((t - 5f) / 3f, 0f, 1f);
					float e = 1f - (1f - k) * (1f - k);
					set(m.rightArm, w, Mth.lerp(e, -1.2f, -0.2f), Mth.lerp(e, -0.7f, 0f), Mth.lerp(e, 0f, 1.35f));
					set(m.leftArm, w, Mth.lerp(e, -1.2f, -0.2f), Mth.lerp(e, 0.7f, 0f), Mth.lerp(e, 0f, -1.35f));
					HipBend.pitch(m, w, Mth.lerp(e, 0.1f, -0.12f));
				}
			}
			case IronManAbilityFx.MK2_REVERSE_MAGNET -> {
				if (t < 3f) {
					// forearms crossed in front, hunched in
					set(m.rightArm, w, -1.5f, 0.55f, 0f);
					set(m.leftArm, w, -1.5f, -0.55f, 0f);
					HipBend.pitch(m, w, 0.25f);
				} else {
					// flung out wide, palms pushing out, chest open
					float k = Mth.clamp((t - 3f) / 2f, 0f, 1f);
					float e = 1f - (1f - k) * (1f - k);
					set(m.rightArm, w, Mth.lerp(e, -1.5f, -1.3f), Mth.lerp(e, 0.55f, -0.9f), Mth.lerp(e, 0f, 0.3f));
					set(m.leftArm, w, Mth.lerp(e, -1.5f, -1.3f), Mth.lerp(e, -0.55f, 0.9f), Mth.lerp(e, 0f, -0.3f));
					HipBend.pitch(m, w, Mth.lerp(e, 0.25f, -0.15f));
					set(m.rightLeg, w * e, -0.2f, 0f, 0.2f);
					set(m.leftLeg, w * e, -0.2f, 0f, -0.2f);
				}
			}
			case IronManAbilityFx.MK2_POUND_DIVE -> {
				// diving straight down: fists locked overhead (now under), legs together, head tucked
				set(m.rightArm, w, -2.95f, -0.22f, -0.1f);
				set(m.leftArm, w, -2.95f, 0.22f, 0.1f);
				HipBend.pitch(m, w, 0.15f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, 0.5f);
				set(m.rightLeg, w, 0.05f, 0f, 0.02f);
				set(m.leftLeg, w, 0.05f, 0f, -0.02f);
			}
			case IronManAbilityFx.MK2_POUND_SLAM -> {
				// the landing: one knee down, the right fist driven into the ground, the left arm out; a small bounce
				float bounce = t < 6f ? Mth.sin(t / 6f * Mth.PI) * 0.1f : 0f;
				set(m.rightArm, w, -0.35f - bounce, 0.1f, 0.05f);
				set(m.leftArm, w, -0.2f, 0f, -1.1f);
				HipBend.pitch(m, w, 0.55f - bounce);
				m.head.xRot = Mth.lerp(w, m.head.xRot, 0.1f);
				set(m.rightLeg, w, -1.35f, 0f, 0.15f);
				set(m.leftLeg, w, 0.45f, 0f, -0.1f);
			}
			case IronManAbilityFx.MK2_OVERLOAD_CHARGE -> {
				// the right hand pressed to the reactor, the left arm out and back, head tipped back, trembling
				float tremble = Mth.sin(ageInTicks * 2.7f) * 0.03f * Mth.clamp(t / 16f, 0.2f, 1f);
				set(m.rightArm, w, -1.15f + tremble, -0.75f, 0f);
				set(m.leftArm, w, 0.35f - tremble, 0f, -0.75f);
				HipBend.pitch(m, w, -0.12f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, -0.3f);
			}
			case IronManAbilityFx.MK2_SKATES_TOGGLE -> {
				// a heel click: the right knee up, then the left, a hand dropping to the boot
				float k = t / 10f;
				float right = Mth.sin(Mth.clamp(k * 2f, 0f, 1f) * Mth.PI);
				float left = Mth.sin(Mth.clamp(k * 2f - 1f, 0f, 1f) * Mth.PI);
				set(m.rightLeg, w, -0.9f * right, 0f, 0.05f);
				set(m.leftLeg, w, -0.9f * left, 0f, -0.05f);
				set(m.rightArm, w, -0.5f * right, 0f, 0.15f);
				HipBend.pitch(m, w, 0.25f * Math.max(right, left));
				m.head.xRot = Mth.lerp(w, m.head.xRot, 0.4f);
			}
			case IronManAbilityFx.MK2_SKATES_HOLD -> {
				// v0.17.7 round 2 (user) held: crouched on one knee-ish, the right hand down at the boot working the release, the
				// boot's servos whirring (a small tremble)
				float k = Mth.clamp(t / 4f, 0f, 1f);
				float tremble = Mth.sin(ageInTicks * 3.1f) * 0.02f;
				HipBend.pitch(m, w, 0.55f * k);
				m.head.xRot = Mth.lerp(w, m.head.xRot, 0.55f * k);
				set(m.rightArm, w, -0.35f * k + tremble, -0.2f * k, 0.05f);
				set(m.leftArm, w, -0.6f * k, 0.25f * k, -0.15f);
				set(m.rightLeg, w, -0.75f * k, 0f, 0.08f);
				set(m.leftLeg, w, 0.15f * k, 0f, -0.08f);
			}
			case IronManAbilityFx.MK2_SWING -> {
				// v0.17.7 round 2 (user) held on the tether: the right arm straight up and forward at the anchor, the left out for
				// balance, legs together and swept a little forward (a pendulum)
				float sway = Mth.sin(ageInTicks * 0.3f) * 0.08f;
				set(m.rightArm, w, -2.75f + sway * 0.5f, -0.1f, 0.15f);
				set(m.leftArm, w, 0.2f, 0f, -0.9f + sway);
				HipBend.pitch(m, w, -0.12f);
				set(m.rightLeg, w, -0.35f + sway, 0f, 0.03f);
				set(m.leftLeg, w, -0.25f + sway, 0f, -0.03f);
			}
			case IronManAbilityFx.MK2_SWING_RELEASE -> {
				// v0.17.7 round 2 (user) letting go: knees tucked to the chest and arms in, then opening out into the glide
				float tuck = t < 6f ? Mth.sin(Mth.clamp(t / 6f, 0f, 1f) * Mth.HALF_PI) : 1f - Mth.clamp((t - 6f) / 6f, 0f, 1f);
				set(m.rightLeg, w, -1.4f * tuck, 0f, 0.05f);
				set(m.leftLeg, w, -1.4f * tuck, 0f, -0.05f);
				set(m.rightArm, w, Mth.lerp(tuck, 0.25f, -1.0f), 0f, Mth.lerp(tuck, 1.1f, 0.2f));
				set(m.leftArm, w, Mth.lerp(tuck, 0.25f, -1.0f), 0f, Mth.lerp(tuck, -1.1f, -0.2f));
				HipBend.pitch(m, w, 0.4f * tuck);
				m.head.xRot = Mth.lerp(w * tuck, m.head.xRot, 0.35f);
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
}
