package com.projecthero.mod.client;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.power.ThorPowers;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * Drives the whole flight pose, for every player the client can see. Three speed tiers:
 * <ul>
 *   <li>{@link Tier#HOVER} -- little/no horizontal movement: upright, normal grip -- standing still
 *   in the air looks exactly like standing still on the ground, arm untouched.</li>
 *   <li>{@link Tier#SLOW} -- moving but not sprinting: a slight forward lean, arms normal.</li>
 *   <li>{@link Tier#FAST} -- sprinting: flat horizontal "superman" pose, hammer arm extended
 *   straight ahead along the direction of travel.</li>
 *   <li>{@link Tier#BACK} -- v0.14.16, flying backward (S -- every flight is directional now): a slight lean
 *   <em>back</em>, arms normal -- never the dive-forward lean, which read as flying face-first the wrong way.</li>
 * </ul>
 *
 * <p>Rather than reading the tier straight off the entity at render time (which snapped the model
 * between poses the instant a speed threshold was crossed), each player gets a small animation
 * state here that eases toward the current tier's target every client tick. Renderers read the
 * eased values -- {@link #lean} and {@link #armRaise} -- interpolated across the partial tick, so
 * hover/walk/sprint transitions and take-off/landing all blend smoothly.
 *
 * <p>Speed comes from the per-tick change in position rather than {@code getDeltaMovement()}: for
 * <em>other</em> players the client only receives velocity sporadically, so the delta-movement
 * vector is unreliable for remote entities, while their interpolated position is not.
 */
public final class FlightPoseHelper {
	public enum Tier { HOVER, SLOW, FAST, BACK }

	/** Blocks per tick below which the player counts as hovering rather than flying somewhere. */
	private static final double HOVER_SPEED_THRESHOLD = 0.03;

	public static final float LEAN_HOVER_DEGREES = 0.0f;
	public static final float LEAN_SLOW_DEGREES = 25.0f;
	/** Fully horizontal -- the superman pose, body laid out flat along the direction of travel. */
	public static final float LEAN_FAST_DEGREES = 90.0f;
	/** v0.14.16: flying backward leans back a touch (negative = away from the facing direction). */
	public static final float LEAN_BACK_DEGREES = -12.0f;
	/** v0.17.5: the Symbiote wings' slight forward tilt (degrees), at most. */
	public static final float SYMBIOTE_WINGS_MAX_LEAN = 15.0f;

	/** Fraction of the remaining distance to the target pose covered per tick (~0.5s to settle). */
	private static final float APPROACH_PER_TICK = 0.22f;
	/** v0.16.2 Physics Flight: the body follows the flight path's pitch a little faster than the speed tiers blend. */
	private static final float PHYSICS_APPROACH_PER_TICK = 0.35f;

	private static final Map<UUID, PoseAnim> ANIMS = new HashMap<>();

	/** v0.17.3: the shared flight feel on (FlightFeel); off only for before / after comparison films. */
	public static volatile boolean FEEL_ENABLED = true;
	/** v0.17.4: the in-flight walk-cycle fix on ({@code FlightWalkCycleMixin}); off only for before / after comparison films. */
	public static volatile boolean WALK_FIX_ENABLED = true;

	private FlightPoseHelper() {
	}

	private static final class PoseAnim {
		private double lastX;
		private double lastZ;
		private boolean hasLast;

		private Tier tier = Tier.HOVER;
		private boolean heroOnly;
		private float lean;
		private float leanPrev;
		/** 0 = whatever vanilla's animation did with the arms, 1 = fully raised/extended. */
		private float raise;
		private float raisePrev;
		/** v0.16.2 Physics Flight: the eased roll (degrees, + = right wing down), for other players. */
		private float roll;
		private float rollPrev;
		private double lastY;
		/** v0.17.3 flight feel ({@link com.projecthero.mod.client.flight.FlightFeel}): the bank into turns and slides, eased. */
		private float bank;
		private float bankPrev;
		private float lastYaw;
		private boolean hasYaw;
		/** 0..1, eased: how much the feel is on (it fades in at take-off and out on landing). */
		private float feel;
		private float feelPrev;
		/** 0..1, eased: how fast he is going (for the limbs: dangling in a hover, trailing at speed). */
		private float pace;
		private float pacePrev;
		/**
		 * v0.17.5 (Sentry round 3, user: "the players arms and legs shake when starting to fly, beginning to move while flying or coming to
		 * a stop while flying"): the phases of the leg scissor and the arm flutter, integrated a tick at a time. The limbs used
		 * {@code sin(ageInTicks * (0.16 + 0.22 * pace))}: a frequency that changes with the pace, multiplied by the whole age of the
		 * player, so every change of pace (take-off, setting off, stopping) jumped the phase by {@code age * dPace} -- tens of radians a
		 * tick once a player had been in the world a while -- and the legs and arms shook until the pace settled.
		 */
		private float scissorPhase;
		private float scissorPhasePrev;
		private float flutterPhase;
		private float flutterPhasePrev;
		/** The last feel flown with (kept while it fades out). */
		private com.projecthero.mod.client.flight.FlightFeel tune = com.projecthero.mod.client.flight.FlightFeel.GENERIC;
		/** v0.17.4: 0..1, eased: how airborne-flying he is (any power's flight) -- scales vanilla's walk cycle out. */
		private float air;
		private float airPrev;
		/** v0.17.4: 0..1, eased: flying along forward (SLOW or FAST). */
		private float cruise;
		private float cruisePrev;
		/** v0.17.4: 0..1, eased: sprint-flying ({@link Tier#FAST}). */
		private float sprint;
		private float sprintPrev;
	}

	/** Called once per client tick (see {@code ProjectHeroModClient}) for every player in the level. */
	public static void clientTick(ClientLevel level) {
		if (level == null) {
			ANIMS.clear();
			return;
		}

		Set<UUID> present = new HashSet<>();
		for (Player player : level.players()) {
			present.add(player.getUUID());
			tickPlayer(player, ANIMS.computeIfAbsent(player.getUUID(), id -> new PoseAnim()));
		}
		ANIMS.keySet().retainAll(present);
	}

	private static void tickPlayer(Player player, PoseAnim anim) {
		double dx = anim.hasLast ? player.getX() - anim.lastX : 0.0;
		double dz = anim.hasLast ? player.getZ() - anim.lastZ : 0.0;
		double dy = anim.hasLast ? player.getY() - anim.lastY : 0.0;
		anim.lastY = player.getY();
		double speed = Math.hypot(dx, dz);
		// v0.14.16: the signed component of that movement along the body's facing -- negative = flying backward
		float bodyYaw = player.yBodyRot * Mth.DEG_TO_RAD;
		double forwardSpeed = -dx * Mth.sin(bodyYaw) + dz * Mth.cos(bodyYaw);
		anim.lastX = player.getX();
		anim.lastZ = player.getZ();
		anim.hasLast = true;

		// v0.17.7 Thor x Super Soldier: a Super Soldier flying with a lent weapon gets Thor's flight pose (weapon raised) too
		boolean thorFlying = (player.getAttachedOrElse(ModAttachments.FLYING, false) || com.projecthero.mod.worthy.WorthyFlight.isFlying(player))
				&& ThorPowers.isHoldingThorWeapon(player);
		// Experimental hero flight (Wind Flight etc.) and Iron Man repulsor flight both get the same
		// forward-lean "superman" body pose with the arms left at the player's sides -- so no arm raise
		// for either. (Iron Man's own IRON_MAN_FLYING flag is synced to everyone, like HERO_FLYING.)
		boolean ironManFlying = player.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false);
		// v0.6.17: Max Steel's Turbo Flight gets the same forward-lean "superman" body pose.
		boolean maxSteelFlying = player.getAttachedOrElse(ModAttachments.MAX_STEEL_FLYING, false);
		// v0.11.2: Green Lantern's Ring Flight gets the same pose too -- this is also what keeps the
		// skin's hat layer glued to the head while flying (see HumanoidModelMixin#levelHead), which was
		// never happening for Ring Flight before since it never drove a body lean at all.
		boolean greenLanternFlying = player.getAttachedOrElse(ModAttachments.GREEN_LANTERN_FLYING, false);
		// v0.14.8: the Kryptonian leans into his flight too (his own arm pose is KryptonianPose)
		boolean kryptonianFlying = com.projecthero.mod.kryptonian.Kryptonian.isFlying(player)
				|| com.projecthero.mod.viltrumitepower.ViltrumitePower.isFlying(player); // v0.18.11: the same lean
		// v0.15.13: Nova too (his own arm pose is NovaPose)
		boolean novaFlying = com.projecthero.mod.nova.Nova.isFlying(player);
		boolean otherHeroFlying = player.getAttachedOrElse(ModAttachments.HERO_FLYING, false)
				|| maxSteelFlying || greenLanternFlying || kryptonianFlying || novaFlying
				// v0.16.5: Cyborg's Jet Flight leans in too
				|| com.projecthero.mod.cyborg.Cyborg.flying(player)
				// v0.16.5 (user): Blue Beetle leans forward flying, lies flat sprint-flying, arms and legs down
				|| com.projecthero.mod.bluebeetle.BlueBeetle.flying(player)
				// v0.17.1: the Falcon's jet flight (flat out while the jets burn)
				|| com.projecthero.mod.falcon.Falcon.flying(player)
				// v0.17.3: the Saiyan's flight
				|| com.projecthero.mod.saiyan.Saiyan.isFlying(player)
				// v0.17.3: Starfire's double-tap-Space flight
				|| com.projecthero.mod.starfire.Starfire.isFlying(player)
				// v0.17.3: Shazam's double-tap-Space flight
				|| com.projecthero.mod.shazam.Shazam.isFlying(player)
				// v0.17.3: Doctor Fate's hover flight
				|| com.projecthero.mod.doctorfate.DoctorFate.isFlying(player)
				|| com.projecthero.mod.doomarmour.DoomArmour.flying(player) // v0.18.11
				// v0.17.3: Vision's double-tap-Space flight
				|| com.projecthero.mod.vision.Vision.isFlying(player)
				// v0.18.2: Adam Warlock's double-tap-Space flight
				|| com.projecthero.mod.rogue.Rogue.isFlying(player) && !com.projecthero.mod.rogue.RogueMoves.carriesHerself(player) // v0.18.2: Rogue
				|| com.projecthero.mod.adamwarlock.AdamWarlock.isFlying(player)
				// v0.17.5: Sentry's X flight
				|| com.projecthero.mod.sentry.Sentry.selfFlying(player)
				// v0.17.5 (user: tilt forward in flight): the Symbiote wings lean in like every other flight, arms at the sides
				|| com.projecthero.mod.symbiote.SymbioteWings.airborne(player)
				// v0.17.4: Raven's levitation (her own gentler lean and limbs: client.raven.RavenPose)
				|| com.projecthero.mod.raven.Raven.isFlying(player);
		// (v0.17.2: Heatblast's Fire Jet lean is gone with the Fire Jet -- he surfs his Rock Ride in his own stance, HeatblastClient)
		boolean heroFlying = otherHeroFlying || ironManFlying;
		boolean flying = thorFlying || heroFlying;
		// v0.14.21: Iron Man keeps the body lean from here but has his own limb poses (client.ironman.IronManFlightPose),
		// so he no longer gets the generic arms-pinned-at-the-sides hero pose -- nor Thor's raised hammer arm.
		anim.heroOnly = otherHeroFlying && !thorFlying;
		boolean ironManOnly = ironManFlying && !otherHeroFlying && !thorFlying;
		if (flying) {
			anim.tier = tierFor(player, speed, forwardSpeed);
		}
		// v0.17.4 (user: "when the player moves around his arms move as if hes walking"): vanilla's walk cycle is driven by
		// horizontal speed whether or not the feet touch anything, so every flight swung its arms (and legs) like a walk. Any
		// power's flight -- the leaning ones above plus the ones with their own poses -- eases it out (FlightWalkCycleMixin).
		boolean anyFlight = flying && !player.onGround() || otherFlight(player);
		anim.airPrev = anim.air;
		anim.cruisePrev = anim.cruise;
		anim.sprintPrev = anim.sprint;
		anim.air = approach(anim.air, anyFlight ? 1.0f : 0.0f, 0.002f, anyFlight ? 0.3f : 0.2f);
		anim.cruise = approach(anim.cruise, flying && (anim.tier == Tier.SLOW || anim.tier == Tier.FAST) ? 1.0f : 0.0f, 0.002f, 0.16f);
		anim.sprint = approach(anim.sprint, flying && anim.tier == Tier.FAST ? 1.0f : 0.0f, 0.002f, 0.16f);

		// Mark 1 never does the sprint "superman" lean, per its own suit definition (spec "changes
		// 12") -- checked via the target-synced Tony Stark state so this reads correctly for every
		// player the client can see, not just the local one.
		boolean noLean = ironManFlying && noFlightLean(player);
		// v0.17.7 (user): every suit (the Mk III look, all suits since the all-suits round) drives its own continuous lean (client.ironman.IronManMk3Flight, added in through #lean via
		// IronManFlightPose#bootsLean), so the tier lean stays out of it
		if (ironManFlying && com.projecthero.mod.ironman.Mk3FlightLook.wears(player)) {
			noLean = true;
		}

		// Targets fall back to "stand normally" when not flying, so landing eases out of the pose
		// instead of snapping upright the frame flight ends. The raised/extended arm is FAST
		// (sprint) only now -- HOVER used to raise it too (an overhead whirl pose), but that read as
		// an unnatural "backwards" grip while just standing still in the air, so hovering now keeps
		// the ordinary grip untouched, same as standing on the ground.
		float targetLean = flying && !noLean ? leanDegrees(anim.tier) : 0.0f;
		float targetRaise = flying && !anim.heroOnly && !ironManOnly && anim.tier == Tier.FAST ? 1.0f : 0.0f;

		// v0.16.2 Physics Flight: the body lies along the flight path -- level flight is the flat superman pose, a dive
		// tips it head-down, a climb stands it up -- and rolls with the flier (PlayerRendererMixin applies the roll)
		boolean physics = flying && physicsFlier(player);
		float leanRate = APPROACH_PER_TICK;
		if (physics && !noLean && Math.sqrt(speed * speed + dy * dy) >= HOVER_SPEED_THRESHOLD) {
			targetLean = Mth.clamp(90.0f + player.getXRot(), 0.0f, 180.0f);
			leanRate = PHYSICS_APPROACH_PER_TICK;
		}
		feel(player, anim, FEEL_ENABLED && flying && !ironManFlying && !physics ? com.projecthero.mod.client.flight.FlightFeel.of(player, thorFlying) : null,
				speed, dy, dx, dz, bodyYaw);
		// v0.17.3 flight feel: flying along, the body lies along the actual path -- a climb stands it up, a dive tips it over
		if (anim.feel > 0.0f && flying && !noLean && !physics && (anim.tier == Tier.SLOW || anim.tier == Tier.FAST)) {
			float dive = (float) Math.toDegrees(Math.atan2(-dy, Math.max(speed, 1.0e-3))) * anim.tune.pitchFollow();
			float feltLean = anim.tier == Tier.FAST ? Mth.clamp(LEAN_FAST_DEGREES + dive, 20.0f, 160.0f)
					: LEAN_SLOW_DEGREES * Mth.clamp((float) (speed / 0.7), 0.5f, 1.35f) + Mth.clamp(dive * 0.4f, -20.0f, 30.0f);
			// v0.18.5 (user: flying forward and a little down showed the Saiyan "flipped", legs up and head hidden): 90 + the path's
			// pitch put any descent past flat (a 40 degree glide down = 128, head below the feet). The Saiyan leans in Goku-style
			// instead and only goes head-first in a real dive (#saiyanLean)
			if (anim.tier == Tier.FAST && com.projecthero.mod.saiyan.Saiyan.isFlying(player)) {
				feltLean = saiyanLean((float) Math.toDegrees(Math.atan2(-dy, Math.max(speed, 1.0e-3))));
			}
			targetLean = Mth.lerp(anim.feel, targetLean, feltLean);
		}
		anim.rollPrev = anim.roll;
		float targetRoll = physics ? physicsRoll(player) : 0.0f;
		anim.roll += (float) com.projecthero.mod.flight.PhysicsFlightModel.wrap(targetRoll - anim.roll) * 0.5f;
		if (Math.abs(com.projecthero.mod.flight.PhysicsFlightModel.wrap(targetRoll - anim.roll)) < 0.05f) {
			anim.roll = targetRoll;
		}

		// v0.17.5 (user: "they arent flying that fast so just leaning forward slightly is fine"): the Symbiote wings only ever tip the
		// body forward a little, flying or gliding, sprinting or not
		if (flying && !thorFlying && !ironManFlying && com.projecthero.mod.symbiote.SymbioteWings.airborne(player)) {
			targetLean = Mth.clamp(targetLean, -8.0f, SYMBIOTE_WINGS_MAX_LEAN);
		}
		anim.leanPrev = anim.lean;
		anim.raisePrev = anim.raise;
		anim.lean = approach(anim.lean, targetLean, 0.05f, leanRate);
		anim.raise = approach(anim.raise, targetRaise, 0.001f);
		// v0.14.21: an Iron Man superhero landing snaps the body upright fast -- the kneeling pose must not be tipped over
		// by the lean still easing out of the flight.
		if (com.projecthero.mod.client.ironman.IronManFlightPose.settleLean(player)) {
			anim.lean *= 0.35f;
			if (Math.abs(anim.lean) < 0.5f) {
				anim.lean = 0.0f;
			}
		}
	}

	/** v0.17.3 flight feel: how quickly the bank follows the turn (Undead's 0.25, a touch softer for a body that isn't a torpedo). */
	private static final float BANK_APPROACH_PER_TICK = 0.2f;
	/** Blocks a tick at which the turn bank is at full strength (it fades out toward a hover). */
	private static final double FULL_BANK_SPEED = 0.5;

	/**
	 * v0.17.3 (tester: "apply that sort of flight to the other flying powers"): one tick of the shared flight feel -- the bank
	 * into turns (yaw rate) and slides (sideways speed), a slow sway in a hover, and how much of all of it is on. {@code tune}
	 * null: not flying with a feel, everything eases back out.
	 */
	private static void feel(Player player, PoseAnim anim, com.projecthero.mod.client.flight.FlightFeel tune, double speed, double dy,
			double dx, double dz, float bodyYawRad) {
		if (tune != null) {
			anim.tune = tune;
		}
		anim.feelPrev = anim.feel;
		anim.bankPrev = anim.bank;
		anim.pacePrev = anim.pace;
		anim.feel = approach(anim.feel, tune != null ? 1.0f : 0.0f, 0.002f, tune != null ? 0.15f : 0.12f);
		float yaw = player.getYHeadRot();
		float rate = anim.hasYaw ? Mth.wrapDegrees(yaw - anim.lastYaw) : 0.0f;
		anim.lastYaw = yaw;
		anim.hasYaw = true;
		float move = (float) Mth.clamp(speed / FULL_BANK_SPEED, 0.0, 1.0);
		anim.pace = approach(anim.pace, tune != null ? (float) Mth.clamp(Math.sqrt(speed * speed + dy * dy) / 1.2, 0.0, 1.0) : 0.0f, 0.002f, 0.15f);
		// v0.17.5: the limb phases advance by the current frequency each tick (smooth through any change of pace)
		anim.scissorPhasePrev = anim.scissorPhase;
		anim.flutterPhasePrev = anim.flutterPhase;
		anim.scissorPhase += 0.16f + 0.22f * anim.pace;
		anim.flutterPhase += 0.11f + 0.2f * anim.pace;
		if (anim.scissorPhase > 2000.0f * Mth.PI) {
			anim.scissorPhase -= 2000.0f * Mth.PI;
			anim.scissorPhasePrev -= 2000.0f * Mth.PI;
		}
		if (anim.flutterPhase > 2000.0f * Mth.PI) {
			anim.flutterPhase -= 2000.0f * Mth.PI;
			anim.flutterPhasePrev -= 2000.0f * Mth.PI;
		}
		float want = 0.0f;
		if (tune != null) {
			com.projecthero.mod.client.flight.FlightFeel f = tune;
			// sideways speed (blocks a tick, + = to his left): a slide right drops the right side (+ roll)
			float left = (float) (dx * Mth.cos(bodyYawRad) + dz * Mth.sin(bodyYawRad));
			want = rate * f.bankPerDegree() * move - left * f.strafeBank();
			// a hover sways gently from side to side
			want += Mth.sin((player.tickCount) * f.bobRate() * 0.5f) * 2.5f * (1.0f - move) * (f.bobAmp() > 0.0f ? 1.0f : 0.0f);
			want = Mth.clamp(want, -f.maxBank(), f.maxBank());
		}
		anim.bank += (want - anim.bank) * BANK_APPROACH_PER_TICK;
		if (tune == null && Math.abs(anim.bank) < 0.05f) {
			anim.bank = 0.0f;
		}
	}

	/**
	 * v0.17.4: the flights that don't drive the shared lean (they pose the body themselves) but still must not walk-cycle
	 * their limbs in the air. Every read is client-safe (synced flags / state). Pegasus's Sky Gallop runs on the air on
	 * purpose and sets its own legs, so it is not here.
	 */
	private static boolean otherFlight(Player player) {
		if (player.onGround() || player.isPassenger()) {
			return false;
		}
		if (player.getAttachedOrElse(ModAttachments.REPULSOR_BOOTS_FLYING, false)
				|| com.projecthero.mod.undead.UndeadFlight.isFlying(player)
				|| com.projecthero.mod.raven.Raven.isFlying(player)
				|| com.projecthero.mod.beastboy.BeastBoy.isFlying(player)
				|| com.projecthero.mod.quirk.hellflame.Hellflame.flying(player)
				|| com.projecthero.mod.miraculous.hawkmoth.HawkMothKit.flying(player)
				|| com.projecthero.mod.miraculous.queenbee.QueenBee.copter(player)
				|| com.projecthero.mod.omnitrix.alien.jetray.JetrayKit.flyingNow(player)) {
			return true;
		}
		// a power flight built on vanilla flying (Stinkfly, Ghostfreak, Cyborg's jets, timed self-flight...): only the flier's
		// own client knows the abilities, so this covers your own body in third person; other viewers rely on the flags above
		return player.getAbilities().flying && !player.isCreative() && !player.isSpectator();
	}

	/** v0.17.4: 0..1, eased: how airborne-flying the player is (any power). Vanilla's walk cycle is scaled by 1 minus this. */
	public static float airborne(Player player, float partialTick) {
		PoseAnim anim = ANIMS.get(player.getUUID());
		return anim == null ? 0.0f : Mth.lerp(partialTick, anim.airPrev, anim.air);
	}

	/** v0.17.4: 0..1, eased: flying along rather than hanging still (a leaning flight only). */
	public static float cruise(Player player, float partialTick) {
		PoseAnim anim = ANIMS.get(player.getUUID());
		return anim == null ? 0.0f : Mth.lerp(partialTick, anim.cruisePrev, anim.cruise);
	}

	/** v0.17.4: 0..1, eased: sprint-flying (a leaning flight only). */
	public static float sprint(Player player, float partialTick) {
		PoseAnim anim = ANIMS.get(player.getUUID());
		return anim == null ? 0.0f : Mth.lerp(partialTick, anim.sprintPrev, anim.sprint);
	}

	/** v0.17.3 flight feel: the bank (degrees, + = right side down), eased and interpolated; 0 with no feel. */
	public static float bank(Player player, float partialTick) {
		PoseAnim anim = ANIMS.get(player.getUUID());
		return anim == null ? 0.0f : Mth.lerp(partialTick, anim.bankPrev, anim.bank);
	}

	/**
	 * v0.17.3 flight feel: the hover bob (blocks, up), strongest hanging still and gone once the body leans into the flight;
	 * 0 with no feel.
	 */
	public static float bob(Player player, float partialTick) {
		PoseAnim anim = ANIMS.get(player.getUUID());
		if (anim == null) {
			return 0.0f;
		}
		float feel = Mth.lerp(partialTick, anim.feelPrev, anim.feel);
		if (feel <= 0.001f || anim.tune.bobAmp() <= 0.0f) {
			return 0.0f;
		}
		float hover = 1.0f - Mth.clamp(Math.abs(Mth.lerp(partialTick, anim.leanPrev, anim.lean)) / 35.0f, 0.0f, 1.0f);
		float t = player.tickCount + partialTick;
		return feel * hover * anim.tune.bobAmp() * (Mth.sin(t * anim.tune.bobRate()) + 0.25f * Mth.sin(t * anim.tune.bobRate() * 2.3f));
	}

	/** v0.17.3 flight feel: how much the limb motion is on (0..1, already scaled by the power's {@code limbWave}). */
	public static float limbWave(Player player, float partialTick) {
		PoseAnim anim = ANIMS.get(player.getUUID());
		return anim == null ? 0.0f : Mth.lerp(partialTick, anim.feelPrev, anim.feel) * anim.tune.limbWave();
	}

	/** v0.17.5: the leg scissor's phase (radians), integrated per tick and interpolated -- never a jump when the pace changes. */
	public static float scissorPhase(Player player, float partialTick) {
		PoseAnim anim = ANIMS.get(player.getUUID());
		return anim == null ? 0.0f : Mth.lerp(partialTick, anim.scissorPhasePrev, anim.scissorPhase);
	}

	/** v0.17.5: the arm flutter's phase (radians), likewise. */
	public static float flutterPhase(Player player, float partialTick) {
		PoseAnim anim = ANIMS.get(player.getUUID());
		return anim == null ? 0.0f : Mth.lerp(partialTick, anim.flutterPhasePrev, anim.flutterPhase);
	}

	/**
	 * v0.17.5: 0..1, how much of the hero-flight arm pin applies -- {@link #heroFlight} as a ramp (3..9 degrees of lean) instead of a
	 * switch at 5, so the arms never snap as the lean passes it.
	 */
	public static float heroFlightWeight(Player player, float partialTick) {
		PoseAnim anim = ANIMS.get(player.getUUID());
		return anim == null || !anim.heroOnly ? 0.0f : Mth.clamp((Math.abs(lean(player, partialTick)) - 3.0f) / 6.0f, 0.0f, 1.0f);
	}

	/** v0.17.3 flight feel: 0 hanging still .. 1 at full tilt (eased), for the limbs. */
	public static float pace(Player player, float partialTick) {
		PoseAnim anim = ANIMS.get(player.getUUID());
		return anim == null ? 0.0f : Mth.lerp(partialTick, anim.pacePrev, anim.pace);
	}

	private static float approach(float current, float target, float snapEpsilon) {
		return approach(current, target, snapEpsilon, APPROACH_PER_TICK);
	}

	private static float approach(float current, float target, float snapEpsilon, float rate) {
		float next = current + (target - current) * rate;
		return Math.abs(target - next) < snapEpsilon ? target : next;
	}

	/** v0.16.2: does this flier fly in Physics mode? The local player's own setting, everyone else's synced attitude. */
	private static boolean physicsFlier(Player player) {
		if (player instanceof net.minecraft.client.player.LocalPlayer local
				&& local == net.minecraft.client.Minecraft.getInstance().player) {
			return com.projecthero.mod.client.flight.PhysicsFlight.active(local);
		}
		return player.getAttachedOrElse(ModAttachments.FLIGHT_ATTITUDE,
				com.projecthero.mod.flight.FlightAttitude.NONE).physics();
	}

	private static float physicsRoll(Player player) {
		if (player == net.minecraft.client.Minecraft.getInstance().player) {
			return com.projecthero.mod.client.flight.PhysicsFlight.roll();
		}
		return player.getAttachedOrElse(ModAttachments.FLIGHT_ATTITUDE, com.projecthero.mod.flight.FlightAttitude.NONE).roll();
	}

	/**
	 * v0.16.2 Physics Flight: the flier's roll for rendering, degrees (+ = right wing down); 0 for everyone else. The
	 * local player's comes straight from the frame-rate attitude, everyone else's is the synced roll, eased and
	 * interpolated across the partial tick.
	 */
	public static float roll(Player player, float partialTick) {
		// v0.17.1: the Falcon banks into his turns (every client works it out from the flier's own yaw)
		float falcon = com.projecthero.mod.client.falcon.FalconFlightClient.bodyRoll(player, partialTick);
		if (falcon != 0.0f) {
			return falcon;
		}
		// v0.17.3 flight feel: the bank into turns and slides, on top (it is 0 in Physics Flight, which rolls on its own)
		float bank = bank(player, partialTick);
		if (player == net.minecraft.client.Minecraft.getInstance().player) {
			return com.projecthero.mod.client.flight.PhysicsFlight.roll() + bank;
		}
		PoseAnim anim = ANIMS.get(player.getUUID());
		if (anim == null) {
			return 0.0f;
		}
		return anim.rollPrev + (float) com.projecthero.mod.flight.PhysicsFlightModel.wrap(anim.roll - anim.rollPrev) * partialTick + bank;
	}

	/**
	 * Reads the suit straight off the worn boots (equipment is ordinary synced entity data, unlike a
	 * custom attachment, so this is reliable for remote players too) rather than the synced
	 * {@code TonyStarkState.activeSuit} -- simpler, and correct even in the moment a suit is coming off.
	 */
	private static boolean noFlightLean(Player player) {
		if (!(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET)
				.getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem piece)) {
			return false;
		}
		com.projecthero.mod.ironman.suit.IronManSuit suit = com.projecthero.mod.ironman.suit.IronManSuits.byId(piece.suitId());
		return suit != null && suit.noFlightLean();
	}

	private static Tier tierFor(Player player, double horizontalSpeed, double forwardSpeed) {
		if (horizontalSpeed < HOVER_SPEED_THRESHOLD) {
			return Tier.HOVER;
		}
		if (com.projecthero.mod.flight.DirectionalFlightModel.backward(horizontalSpeed, forwardSpeed)) {
			return Tier.BACK;
		}
		// Reuses the entity's own sprint flag (the same walking-vs-sprinting distinction ground
		// movement uses, and one that's synced for remote players) rather than a second speed cutoff.
		// v0.17.1: the Falcon's jet burn drives him flat out whether or not he sprints
		return player.isSprinting() || com.projecthero.mod.falcon.Falcon.boosting(player) ? Tier.FAST : Tier.SLOW;
	}

	/**
	 * v0.18.5 the Saiyan's flat-out flight lean (degrees from upright) for a path pitch {@code m} (-90 straight up, 0 level, +90
	 * straight down): head-first and upright climbing (0 at -90), leaning into it Goku-style flying level (75), no further than flat
	 * gliding down to 45 degrees, and head-first only in a steep dive (170 at +90). Continuous, so no snap between them.
	 */
	public static float saiyanLean(float m) {
		m = Mth.clamp(m, -90.0f, 90.0f);
		if (m <= 0.0f) {
			return 75.0f + m * (75.0f / 90.0f);
		}
		if (m <= 45.0f) {
			return 75.0f + m * (15.0f / 45.0f);
		}
		return 90.0f + (m - 45.0f) * (80.0f / 45.0f);
	}

	public static float leanDegrees(Tier tier) {
		return switch (tier) {
			case HOVER -> LEAN_HOVER_DEGREES;
			case SLOW -> LEAN_SLOW_DEGREES;
			case FAST -> LEAN_FAST_DEGREES;
			case BACK -> LEAN_BACK_DEGREES;
		};
	}

	/** The tier being animated toward. Only meaningful while {@link #armRaise} is non-zero. */
	public static Tier tier(Player player) {
		PoseAnim anim = ANIMS.get(player.getUUID());
		return anim == null ? Tier.HOVER : anim.tier;
	}

	/**
	 * True while the player is in experimental hero flight (Wind/rock/flame flight) with a meaningful
	 * body lean -- the pose that leans like Thor but keeps the arms pinned at the sides.
	 */
	public static boolean heroFlight(Player player, float partialTick) {
		PoseAnim anim = ANIMS.get(player.getUUID());
		return anim != null && anim.heroOnly && Math.abs(lean(player, partialTick)) > 5.0f;
	}

	/**
	 * Smoothed forward body tilt, in degrees. 0 while upright. v0.15.9: includes the Repulsor Boots' continuous lean
	 * ({@code client.ironman.IronManFlightPose#bootsLean}), which this helper's tiers never drive -- so the head
	 * levelling, cape and thruster FX all follow the boots' lean like every other flight's.
	 */
	public static float lean(Player player, float partialTick) {
		PoseAnim anim = ANIMS.get(player.getUUID());
		float boots = com.projecthero.mod.client.ironman.IronManFlightPose.bootsLean(player, partialTick);
		float base = (anim == null ? 0.0f : Mth.lerp(partialTick, anim.leanPrev, anim.lean)) + boots;
		// v0.17.3 animation round: Starfire's moves lean her body (laid along a dash, into a throw, the beams' thrust, the recoil)
		base = com.projecthero.mod.client.starfire.StarfirePose.adjustLean(player, base, partialTick);
		// v0.17.4: Raven's flight lean eased to a sorceress's (never flat out) and her moves' leans
		base = com.projecthero.mod.client.raven.RavenPose.adjustLean(player, base, partialTick);
		// v0.18.11: the Kryptonian laid along a flying punch or a fast pass
		base = com.projecthero.mod.client.kryptonian.KryptonianPose.adjustLean(player, base, partialTick);
		base = com.projecthero.mod.client.viltrumitepower.VpPose.adjustLean(player, base, partialTick); // v0.18.11
		// v0.18.11: the Sentry's own (and the Void, who never leans)
		base = com.projecthero.mod.client.sentry.SentryFlightPose.adjustLean(player, base, partialTick);
		base = com.projecthero.mod.client.sentry.SentryClipPose.adjustLean(player, base, partialTick); // moveset 3: laid along a Comet, a Chase
		// v0.16.5 Flight rework: a Dive Bomb lies head-first along the dive, a dash / punch along its line
		// v0.17.1: a superhero landing straightens the body out of the dive at once (its pose takes over)
		return com.projecthero.mod.client.mutation.FlightClient.adjustLean(player, base, partialTick)
				* com.projecthero.mod.client.flight.HeroLandingClient.flightPoseFactor(player, partialTick);
	}

	/** Smoothed 0..1 blend from the vanilla arm animation into the raised/extended hammer pose. */
	public static float armRaise(Player player, float partialTick) {
		PoseAnim anim = ANIMS.get(player.getUUID());
		return anim == null ? 0.0f : Mth.lerp(partialTick, anim.raisePrev, anim.raise)
				* com.projecthero.mod.client.flight.HeroLandingClient.flightPoseFactor(player, partialTick);
	}
}
