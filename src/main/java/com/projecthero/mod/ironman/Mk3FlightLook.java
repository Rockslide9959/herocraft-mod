package com.projecthero.mod.ironman;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.item.IronManArmorItem;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.7 (user: "Improve the flying animations for the mark 3 armour, make it look cool and immersive similar to how shazams feels,
 * also make the vfx for the flight look better please, make the repulsor beams reactive to how the player flies"): the pure numbers
 * of the Mk III flight look -- the body lean / bank, the pose weights and how hard each of the four thrusters (two boots, two palms)
 * burns for a given motion. Common code so the gametests can pin them; the client side is {@code client.ironman.IronManMk3Flight}
 * (per-player easing, limbs, first person) and {@code client.IronManFlightFxClient} (the thrusters).
 *
 * <p>Everything is driven by what every client knows about every flier: the synced flight flag, the worn boots, the synced sprint
 * flag, the look pitch, the yaw and the interpolated position (velocity and acceleration are per-tick deltas), so other players see
 * the same flight. Body-frame axes: forward along the body yaw, right, up; speeds in blocks a tick.
 *
 * <p>v0.17.7 (user: "Give the mark 3s improved flight to every iron man armour please"): no longer Mk III only -- every suit flies
 * with this model ({@link #appliesTo} is true for any suit), each in its own thruster style / colour ({@code IronManFlightLook}) and
 * tuned by {@link #tuning}: the speeds the pose weights are normalised against (the suit's own cruise / sprint), whether it has a
 * sprint pose at all, and how far the body leans / banks (the Hulkbuster and the Mk I prototype stay stiffer). Mechanics are untouched.
 */
public final class Mk3FlightLook {
	private Mk3FlightLook() {
	}

	/** The suit this flight look was first made for (its X Jet Boost still drives the boost weight). */
	public static final String SUIT = "mark_iii";
	/** The Hulkbuster (a GeckoLib body: the lean / bank / bob turn the whole body, the limbs go on as offsets over its hover clip). */
	public static final String HULKBUSTER = "mark_8";

	/** Nozzle indices (same order as the thruster FX): right boot, left boot, right palm, left palm. */
	public static final int R_BOOT = 0, L_BOOT = 1, R_PALM = 2, L_PALM = 3;

	/** The Mk III's cruise (16 b/s) and sprint (36 b/s), which the weights are normalised against, blocks a tick. */
	public static final double CRUISE = 0.8;
	public static final double SPRINT = 1.8;
	/** Below this horizontal speed he counts as hovering. */
	public static final double HOVER_SPEED = 0.06;
	/** A change of forward speed of this much in a tick is a full-strength acceleration / brake. */
	public static final double FULL_ACCEL = 0.08;
	/** Degrees a tick of yaw at which the turn bank is at full strength. */
	public static final float FULL_TURN_RATE = 9.0f;

	/** Body lean (degrees, + = forward): a hover leans with the drift, cruising ~30, sprint-flight flat out. */
	public static final float LEAN_HOVER_MAX = 9.0f;
	public static final float LEAN_SLOW = 22.0f;
	public static final float LEAN_SLOW_MAX = 38.0f;
	public static final float LEAN_SPRINT = 88.0f;
	public static final float LEAN_BRAKE = -22.0f;
	public static final float LEAN_FLARE = -12.0f;

	/** Bank (degrees, + = right side down): the most a turn / a slide may roll him, hovering and flat out. */
	public static final float BANK_HOVER_MAX = 16.0f;
	public static final float BANK_FAST_MAX = 48.0f;
	/** How much of the body bank the first-person camera rolls (gentle), and its cap. */
	public static final float CAMERA_ROLL_SHARE = 0.18f;
	public static final float CAMERA_ROLL_MAX = 6.0f;

	/** Easing rates a tick. */
	public static final float VELOCITY_EASE = 0.35f;
	public static final float ACCEL_EASE = 0.25f;
	public static final float BODY_EASE = 0.18f;
	public static final float POSE_EASE = 0.16f;
	public static final float THRUST_EASE = 0.3f;

	/** The take-off launch: how long it lasts (ticks). */
	public static final float LAUNCH_TICKS = 12.0f;
	/** Within this height over the ground, sinking, he flares for the landing. */
	public static final double FLARE_HEIGHT = 3.2;
	/** Sinking at least this fast (blocks a tick) counts as coming in to land. */
	public static final double FLARE_SINK = 0.08;

	/** True while {@code player} flies in an Iron Man suit (synced flag + worn suit boots: right on every client and the server). */
	public static boolean flying(Player player) {
		return player.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false) && wears(player);
	}

	/** True if {@code player}'s boots are an Iron Man suit's (any suit flies with this look since the v0.17.7 all-suits round). */
	public static boolean wears(Player player) {
		return (player.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof IronManArmorItem piece ? appliesTo(piece.suitId())
				: com.projecthero.mod.ironman.suit.MicroRepeaterCall.active(player) && appliesTo(com.projecthero.mod.ironman.suit.SuitParts.jets(player)));
	}

	/** True if this suit id flies with the Mk III look: every suit (null = bare Repulsor Boots, which keep their own pose). */
	public static boolean appliesTo(String suitId) {
		return suitId != null && !suitId.isEmpty();
	}

	/**
	 * Per-suit tuning of the shared flight look. {@code cruise} / {@code sprint}: the speeds (blocks a tick) the forward speed is
	 * normalised against (the suit's own flight speeds, so a 10 b/s Hulkbuster at full speed reads as full cruise);
	 * {@code sprintPose}: whether sprint-flight lays the body flat (suits without sprint flight / the Mk II glide never do);
	 * {@code lean} / {@code bank}: scale on the body lean and bank; {@code limbs}: scale on the limb offsets (the Hulkbuster's go on
	 * over its own hover clip).
	 */
	public record Tuning(double cruise, double sprint, boolean sprintPose, float lean, float bank, float limbs) {
	}

	private static final Tuning DEFAULT = new Tuning(CRUISE, SPRINT, true, 1f, 1f, 1f);

	/** The tuning for {@code suitId} (the Mk III's numbers for an unknown / null suit). */
	public static Tuning tuning(String suitId) {
		if (suitId == null) {
			return DEFAULT;
		}
		switch (suitId) {
			case "mark_1": // the cave prototype: no sustained flight, rocket hops only -- stiff, never laid flat
				return new Tuning(0.4, 0.8, false, 0.6f, 0.7f, 1f);
			case "mark_1_v2": // the Mk II: its boot-jet glide (0.5 b/t, a dive 0.85) -- a cruise lean, never the sprint pose
				return new Tuning(0.6, 0.9, false, 1f, 0.9f, 1f);
			case HULKBUSTER: // the Hulkbuster: 15 b/s, 25 sprinting (v0.17.7 user) -- never laid flat, a heavy, shallow lean and bank
				return new Tuning(0.75, 1.25, false, 0.5f, 0.55f, 0.6f);
			default:
				break;
		}
		com.projecthero.mod.ironman.suit.IronManSuit suit = com.projecthero.mod.ironman.suit.IronManSuits.byId(suitId);
		if (suit == null) {
			return DEFAULT;
		}
		double cruise = suit.flightNormalBps() > 0.0 ? suit.flightNormalBps() / 20.0 : CRUISE;
		double sprint = suit.flightSprintBps() > 0.0 ? suit.flightSprintBps() / 20.0 : SPRINT;
		return new Tuning(cruise, Math.max(cruise, sprint), suit.sprintFlight(), 1f, 1f, 1f);
	}

	/** 0..1, how much of the hover pose applies for this horizontal speed (1 = dead still). */
	public static float hoverWeight(double horizontal) {
		float k = (float) Mth.clamp((horizontal - HOVER_SPEED * 0.5) / (0.35 - HOVER_SPEED * 0.5), 0.0, 1.0);
		return 1f - smooth(k);
	}

	/**
	 * v0.17.7 (user: "players stand up straight when flying straight down instead of leaning down, please fix that"): a steep, fast
	 * path lays the body along it whatever the forward speed or sprint -- a straight-down dive used to read as a hover (no
	 * horizontal speed, so no cruise / sprint lean) and stood him upright. From this total speed (blocks a tick) up to
	 * {@link #PATH_SPEED_FULL} the path weight swells in; below {@link #PATH_STEEP_MIN} degrees of path pitch it is off, full by
	 * {@code PATH_STEEP_MIN + PATH_STEEP_RANGE}.
	 */
	public static final double PATH_SPEED_MIN = 0.15;
	public static final double PATH_SPEED_FULL = 0.45;
	public static final float PATH_STEEP_MIN = 15.0f;
	public static final float PATH_STEEP_RANGE = 50.0f;
	/** The most the body tips along a straight-down dive (head-first, 180 = exactly upside down). */
	public static final float LEAN_DIVE_MAX = 170.0f;

	/**
	 * 0..1, how much the flight path's own pitch lays the body along it (a steep, fast dive or climb): 0 level or slow, 1 a fast
	 * vertical path. Smooth in both the speed and the pitch, so a dive tips him over gradually from level to straight down.
	 */
	public static float pathWeight(double horizontal, double vy) {
		double speed = Math.hypot(horizontal, vy);
		float fast = smooth((float) ((speed - PATH_SPEED_MIN) / (PATH_SPEED_FULL - PATH_SPEED_MIN)));
		float steep = smooth((Math.abs(pathDive(horizontal, vy)) - PATH_STEEP_MIN) / PATH_STEEP_RANGE);
		return fast * steep;
	}

	/** The lean (degrees, + = forward) that lays the body along a path of this pitch ({@code dive} + down): 0 straight up, 90 level, 170 straight down. */
	public static float alongPath(float dive) {
		return Mth.clamp(90.0f + dive, 0.0f, LEAN_DIVE_MAX);
	}

	/** The pitch of the flight path, degrees: + = diving, - = climbing. */
	public static float pathDive(double horizontal, double vy) {
		return (float) Math.toDegrees(Math.atan2(-vy, Math.max(horizontal, 1.0e-3)));
	}

	/**
	 * Target body lean (degrees, + = forward). {@code fwdN} -1..1 (normalised forward speed), {@code sprint} / {@code brake} / {@code flare}
	 * 0..1 pose weights, {@code dive} the flight path's pitch (+ down). Flat out the body lies along the path: a dive tips it head-down
	 * past 90, a climb stands it up; a brake throws the body back, a landing flare stands it up.
	 */
	public static float targetLean(float fwdN, float sprint, float brake, float flare, float dive) {
		return targetLean(fwdN, sprint, brake, flare, dive, 0f);
	}

	/**
	 * {@link #targetLean(float, float, float, float, float)} plus {@code path} 0..1 ({@link #pathWeight}): a steep, fast path lays the
	 * body along it ({@link #alongPath}) -- a straight-down dive goes head-first instead of standing upright. The brake and the landing
	 * flare still win over it.
	 */
	public static float targetLean(float fwdN, float sprint, float brake, float flare, float dive, float path) {
		float slow = fwdN > 0f ? LEAN_SLOW + (LEAN_SLOW_MAX - LEAN_SLOW) * Mth.clamp(fwdN, 0f, 1f) + Mth.clamp(dive * 0.3f, -15f, 20f)
				: fwdN * 10f; // drifting back: a little lean back
		float hoverPart = Mth.clamp(fwdN * 3f, -1f, 1f) * LEAN_HOVER_MAX;
		float cruise = Mth.clamp(Math.abs(fwdN) * 2.5f, 0f, 1f);
		float lean = Mth.lerp(cruise, hoverPart, slow);
		float flat = Mth.clamp(LEAN_SPRINT + dive * 0.95f, 12f, 168f);
		lean = Mth.lerp(sprint, lean, flat);
		lean = Mth.lerp(Mth.clamp(path, 0f, 1f), lean, alongPath(dive));
		lean = Mth.lerp(brake, lean, LEAN_BRAKE);
		return Mth.lerp(flare, lean, LEAN_FLARE);
	}

	/**
	 * Target bank (degrees, + = right side down) from the yaw rate (degrees a tick, + = turning right) and the sideways speed
	 * ({@code rightN} -1..1, + = sliding right). Banks harder the faster he goes ({@code pace} 0..1).
	 */
	public static float targetBank(float yawRate, float rightN, float pace) {
		float turn = Mth.clamp(yawRate / FULL_TURN_RATE, -1f, 1f);
		float max = Mth.lerp(pace, BANK_HOVER_MAX, BANK_FAST_MAX);
		float want = turn * max * (0.35f + 0.65f * pace) + response(rightN) * 20f;
		return Mth.clamp(want, -max, max);
	}

	/** The share of the body bank the first-person camera rolls (gentle, capped). */
	public static float cameraRoll(float bank) {
		return Mth.clamp(bank * CAMERA_ROLL_SHARE, -CAMERA_ROLL_MAX, CAMERA_ROLL_MAX);
	}

	/**
	 * How hard each thruster burns (1 = a normal flight jet, up to ~2.2 = full afterburner), written into {@code out[4]} in nozzle order.
	 * Inputs (all body frame, eased): {@code fwdN} / {@code rightN} / {@code upN} -1..1 speeds, {@code accF} / {@code accR} -1..1
	 * accelerations (+ = speeding up forward / to the right), {@code turn} -1..1 (+ = turning right), {@code hover}, {@code sprint},
	 * {@code brake}, {@code flare}, {@code launch} 0..1 pose weights, {@code boost} 0..1 the X Jet Boost.
	 * <ul>
	 *   <li>hovering: palms and boots both steady (the palms are the stabilisers);</li>
	 *   <li>accelerating forward: the boots and palms (now pointing back) longer and brighter;</li>
	 *   <li>braking: the palms (thrown forward) blaze, the boots back off;</li>
	 *   <li>turning / strafing: the outer hand (and boot) burns harder, the inner one backs off;</li>
	 *   <li>climbing: everything harder; sinking: everything backs off; a take-off launch or a landing flare: full blast.</li>
	 * </ul>
	 */
	public static void thrust(float fwdN, float rightN, float upN, float accF, float accR, float turn, float hover, float sprint, float brake,
			float flare, float launch, float boost, float[] out) {
		float climb = Math.max(0f, upN);
		float sink = Math.max(0f, -upN);
		float push = Math.max(0f, accF);
		float speed = Mth.clamp(Math.max(Math.abs(fwdN), Math.abs(rightN)), 0f, 1f);
		float boot = 0.6f * hover + (0.75f + 0.35f * speed) * (1f - hover) + 0.45f * sprint + 0.55f * climb + 0.6f * push - 0.35f * sink
				- 0.45f * brake + 0.9f * launch + 0.4f * flare + 0.7f * boost;
		float palm = 0.85f * hover + 0.5f * (1f - hover) + 0.15f * sprint + 0.3f * climb + 0.55f * push - 0.25f * sink + 1.1f * brake
				+ 0.8f * launch + 0.9f * flare + 0.45f * boost;
		// the outer side works harder: turning / sliding / pushing right means the LEFT hand and boot push
		float side = Mth.clamp(turn * 0.8f + response(rightN) * 0.5f + accR * 0.6f, -1f, 1f);
		out[R_BOOT] = clampThrust(boot * (1f - 0.22f * side));
		out[L_BOOT] = clampThrust(boot * (1f + 0.22f * side));
		out[R_PALM] = clampThrust(palm * (1f - 0.45f * side));
		out[L_PALM] = clampThrust(palm * (1f + 0.45f * side));
	}

	private static float clampThrust(float t) {
		return Mth.clamp(t, 0.18f, 2.2f);
	}

	/** Ease-out, sign-keeping: 0 -> 0, +-1 -> +-1. */
	public static float response(float n) {
		float a = Math.min(1.0f, Math.abs(n));
		return Math.copySign(1.0f - (1.0f - a) * (1.0f - a), n);
	}

	public static float smooth(float k) {
		k = Mth.clamp(k, 0f, 1f);
		return k * k * (3f - 2f * k);
	}

	/** One tick of exponential easing. */
	public static float ease(float current, float target, float rate) {
		float next = current + (target - current) * rate;
		return Math.abs(target - next) < 1.0e-4f ? target : next;
	}

	/** 0..1, the take-off launch envelope {@code t} ticks after the flight started: a fast swell, held, then released. */
	public static float launch(float t) {
		if (t < 0f || t >= LAUNCH_TICKS) {
			return 0f;
		}
		if (t < 2f) {
			return smooth(t / 2f);
		}
		return 1f - smooth((t - 5f) / (LAUNCH_TICKS - 5f));
	}

	/** 0..1, how hard he flares for a landing: sinking ({@code vy} < 0) within {@link #FLARE_HEIGHT} of the ground ({@code height}). */
	public static float flare(double height, double vy) {
		if (height < 0.0 || height > FLARE_HEIGHT || vy > -FLARE_SINK) {
			return 0f;
		}
		float near = 1f - (float) (height / FLARE_HEIGHT);
		float sink = (float) Mth.clamp((-vy - FLARE_SINK) / 0.25, 0.0, 1.0);
		return smooth(near) * (0.4f + 0.6f * sink);
	}
}
