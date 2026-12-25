package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.Mk3FlightLook;
import com.projecthero.mod.ironman.data.TonyStarkState;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user: "Improve the flying animations for the mark 3 armour, make it look cool and immersive similar to how shazams feels
 * ... make the repulsor beams reactive to how the player flies"): the Mk III's own flight animation, per player, for every flier the
 * client can see. Replaces {@link IronManFlightPose}'s four speed tiers for the Mk III with a continuous model eased every tick from
 * the body-frame velocity, acceleration and yaw rate ({@link Mk3FlightLook} has the numbers):
 * <ul>
 *   <li><b>hover</b> -- upright with a slow bob, arms down and a little out and back, palms to the ground (the stabilising
 *   repulsors), small corrections with every drift: pushing off forward the arms swing back, a slide flares the outer arm;</li>
 *   <li><b>cruise</b> -- leaning ~22-38 degrees with the speed, arms back along the body, palms aft, legs trailing;</li>
 *   <li><b>sprint</b> -- laid flat along the flight path (a dive tips him head-down, a climb stands him up), arms tucked back at the
 *   sides like the films, legs together with a fine flutter;</li>
 *   <li><b>banking</b> -- rolls into turns with the yaw rate (up to 48 degrees flat out, 16 hovering) and into slides;</li>
 *   <li><b>take-off launch</b> -- body snapped upright, arms driven straight down, legs locked together, full blast (no knee tuck:
 *   the v0.15.1 user note against the take-off crouch still stands);</li>
 *   <li><b>braking</b> -- slowing hard or flying backward: body thrown back, arms still low at the sides, the palms tilted forward;</li>
 *   <li><b>landing flare</b> -- sinking within ~3 blocks of the ground: stood up, legs forward, palms pushing down hard; the shared
 *   superhero landing ({@link IronManFlightPose}) takes it from the touch-down.</li>
 * </ul>
 * It also eases how hard each thruster burns ({@link #thrust}, for {@code IronManFlightFxClient}), keeps the light-trail history of
 * the four nozzles, and poses the first-person hands. Client-only, keyed by UUID, trimmed to the players present and cleared with
 * {@link IronManFlightPose#clear()} (no worlds or entities held).
 *
 * <p>v0.17.7 (user: "Give the mark 3s improved flight to every iron man armour please"): every suit now flies with this model, tuned
 * per suit ({@link Mk3FlightLook#tuning}: its own cruise / sprint speeds, no sprint pose without sprint flight, a stiffer lean for
 * the Hulkbuster and the Mk I). The suits without sustained flight get it for their air moves ({@link IronManFlightPose.Anim#airMove}):
 * the Mk I's Rocket Jump / Leap (the rocket burn, then ballistic -- the boots go dark after the burn) and the Mk II's Boot Jets
 * launch and glide. The boost weight follows every suit's flight boost: the Mk III X Jet Boost, the supersonic burst / boost, the
 * Mk VIII Flight Boost and the Mk IV Hydro Boost.
 */
public final class IronManMk3Flight {

	/** Light-trail history length (ticks) per nozzle. */
	public static final int TRAIL = 12;

	private static final Map<UUID, State> STATES = new HashMap<>();

	private IronManMk3Flight() {
	}

	public static final class State {
		public boolean active;
		/** v0.17.7: driven by an air move (Mk I rocket hop, Mk II boot jets), not sustained flight. */
		public boolean air;
		/** v0.17.7: how much the air move's jets burn (1 = the rocket / boot jets firing, 0 = ballistic, dark). */
		float burn = 1f, burnPrev = 1f;
		float fwd, fwdPrev, right, rightPrev, up, upPrev;
		float accF, accR;
		double rawFwdPrev, rawRightPrev;
		boolean hasRaw;
		float yawRate;
		float lastYaw;
		boolean hasYaw;
		float hover = 1f, hoverPrev = 1f;
		float sprint, sprintPrev;
		float brake, brakePrev;
		float flare, flarePrev;
		float launch, launchPrev;
		float boost, boostPrev;
		/** v0.17.7: 0..1, a steep, fast path laying the body along it (Mk3FlightLook#pathWeight). */
		float path, pathPrev;
		float lean, leanPrev, roll, rollPrev;
		float turn;
		public final float[] thrust = { 0.6f, 0.6f, 0.85f, 0.85f };
		public final float[] thrustPrev = { 0.6f, 0.6f, 0.85f, 0.85f };
		/** Height over the ground below (blocks), or -1 if none within reach. */
		public double height = -1.0;
		/** The X Jet Boost kicked in this tick (the burst + FOV kick). */
		public boolean evJetBoost;
		long jetBoostStart = Long.MIN_VALUE / 4;
		boolean jetBoosting;
		/** v0.17.7: a boost this class gives the FOV kick for (the Jet Boost, a supersonic burst / boost); the Mk VIII / Mk IV have their own. */
		boolean fovBoosting;
		long fovBoostStart = Long.MIN_VALUE / 4;
		/** World positions of the four nozzles over the last {@link #TRAIL} ticks (newest at {@code trailHead - 1}). */
		public final double[][] trail = new double[4][TRAIL * 3];
		public int trailHead;
		public int trailCount;
	}

	public static State state(Player player) {
		return STATES.get(player.getUUID());
	}

	/** The flight state for a flier who flies (or last flew, still fading) in any suit; null otherwise (bare Repulsor Boots, no flight). */
	static State shown(Player player, IronManFlightPose.Anim a) {
		return suited(a) ? STATES.get(player.getUUID()) : null;
	}

	/** v0.17.7: true when {@code a} is (or was last) a suit flight / air move -- not bare Repulsor Boots. */
	private static boolean suited(IronManFlightPose.Anim a) {
		if (a == null || !Mk3FlightLook.appliesTo(a.suitId)) {
			return false;
		}
		IronManFlightPose.Kind k = a.flying ? a.kind : a.shownKind;
		return k != IronManFlightPose.Kind.BOOTS && k != IronManFlightPose.Kind.NONE;
	}

	/** True when the Mk III look drives this flier's flight pose. */
	public static boolean owns(Player player) {
		IronManFlightPose.Anim a = IronManFlightPose.anim(player);
		return shown(player, a) != null;
	}

	static void retain(Set<UUID> present) {
		STATES.keySet().retainAll(present);
	}

	public static void clear() {
		STATES.clear();
	}

	// ---------------------------------------------------------------- per tick

	/** From {@link IronManFlightPose}'s tick, after its own state, for every player ({@code d*} = this tick's position delta). */
	static void tick(ClientLevel level, Player player, IronManFlightPose.Anim a, double dx, double dy, double dz, long now) {
		boolean suitFlight = a.flying && a.kind != IronManFlightPose.Kind.BOOTS && a.kind != IronManFlightPose.Kind.NONE;
		boolean active = (suitFlight || a.airMove) && Mk3FlightLook.appliesTo(a.suitId);
		State s = STATES.get(player.getUUID());
		if (s == null) {
			if (!active) {
				return;
			}
			s = new State();
			STATES.put(player.getUUID(), s);
		}
		s.active = active;
		s.air = active && !suitFlight;
		s.evJetBoost = false;
		Mk3FlightLook.Tuning tu = Mk3FlightLook.tuning(a.suitId);

		float yaw = player.yBodyRot;
		double rawFwd = com.projecthero.mod.ironman.RepulsorFlightLook.forward(dx, dz, yaw);
		double rawRight = com.projecthero.mod.ironman.RepulsorFlightLook.right(dx, dz, yaw);
		double horizontal = Math.hypot(dx, dz);
		double fullSpeed = a.sprinting && tu.sprintPose() ? tu.sprint() : tu.cruise();
		s.fwdPrev = s.fwd;
		s.rightPrev = s.right;
		s.upPrev = s.up;
		s.fwd = Mk3FlightLook.ease(s.fwd, active ? (float) Mth.clamp(rawFwd / fullSpeed, -1.0, 1.0) : 0f, Mk3FlightLook.VELOCITY_EASE);
		s.right = Mk3FlightLook.ease(s.right, active ? (float) Mth.clamp(rawRight / tu.cruise(), -1.0, 1.0) : 0f, Mk3FlightLook.VELOCITY_EASE);
		s.up = Mk3FlightLook.ease(s.up, active ? (float) Mth.clamp(dy / 0.6, -1.0, 1.0) : 0f, Mk3FlightLook.VELOCITY_EASE);
		float af = s.hasRaw ? (float) Mth.clamp((rawFwd - s.rawFwdPrev) / Mk3FlightLook.FULL_ACCEL, -1.0, 1.0) : 0f;
		float ar = s.hasRaw ? (float) Mth.clamp((rawRight - s.rawRightPrev) / Mk3FlightLook.FULL_ACCEL, -1.0, 1.0) : 0f;
		s.rawFwdPrev = rawFwd;
		s.rawRightPrev = rawRight;
		s.hasRaw = true;
		s.accF = Mk3FlightLook.ease(s.accF, active ? af : 0f, Mk3FlightLook.ACCEL_EASE);
		s.accR = Mk3FlightLook.ease(s.accR, active ? ar : 0f, Mk3FlightLook.ACCEL_EASE);
		float headYaw = player.getYHeadRot();
		float rate = s.hasYaw ? Mth.wrapDegrees(headYaw - s.lastYaw) : 0f;
		s.lastYaw = headYaw;
		s.hasYaw = true;
		s.yawRate = Mk3FlightLook.ease(s.yawRate, active ? rate : 0f, 0.3f);
		s.turn = Mth.clamp(s.yawRate / Mk3FlightLook.FULL_TURN_RATE, -1f, 1f);

		// ground below (for the landing flare): one short ray a tick per Mk III flier
		s.height = -1.0;
		if (active) {
			Vec3 feet = player.position();
			BlockHitResult hit = level.clip(new ClipContext(feet, feet.add(0, -Mk3FlightLook.FLARE_HEIGHT - 1.0, 0), ClipContext.Block.COLLIDER,
					ClipContext.Fluid.ANY, player));
			if (hit.getType() == HitResult.Type.BLOCK) {
				s.height = feet.y - hit.getLocation().y;
			}
		}

		// the boosts (all synced, so others see them too): the Mk III X Jet Boost and the supersonic boost get the Jet Boost burst
		// here; the supersonic burst, the Mk VIII Flight Boost and the Mk IV Hydro Boost have their own bursts -- every one of them
		// drives the boost weight (full blast, flat out)
		TonyStarkState ts = player.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		boolean jet = active && !s.air && ts != null
				&& (com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.flightBoostMultiplier(ts, a.suitId, now) > 1.0
						|| com.projecthero.mod.ironman.ability.IronManFlares.boosting(ts, a.suitId, now));
		// (v0.17.7 Mk VI round, user: the Mk VI's X dash no longer kicks the flight -- its boost is the double-tap sprint only)
		boolean boostOn = jet || active && !s.air && (a.supersonic
				|| com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.waterBoosting(player)
				|| com.projecthero.mod.flight.FlightBoost.on(player)); // v0.18.2: the shared flight boost
		if (jet && !s.jetBoosting) {
			s.evJetBoost = true;
			s.jetBoostStart = now;
		}
		s.jetBoosting = jet;
		boolean fovBoost = jet || active && !s.air && (a.supersonic);
		if (fovBoost && !s.fovBoosting) {
			s.fovBoostStart = now;
		}
		s.fovBoosting = fovBoost;
		// an air move's burn (the Mk I's rocket only burns for the launch; the Mk II's boot jets hold the glide up)
		s.burnPrev = s.burn;
		s.burn = Mk3FlightLook.ease(s.burn, s.air ? a.airBurn : 1f, 0.35f);

		// pose weights
		float tFlight = a.flightStart == Long.MIN_VALUE / 4 ? 1.0e6f : now - a.flightStart;
		// v0.17.7 (user: "players stand up straight when flying straight down instead of leaning down"): a steep, fast path (a dive
		// straight down, a steep climb) is never a hover, whatever the horizontal speed -- the body lies along it (Mk3FlightLook#pathWeight)
		float pathT = active && !s.air ? Mk3FlightLook.pathWeight(horizontal, dy) : 0f;
		float hoverT = active ? Mk3FlightLook.hoverWeight(horizontal) * (1f - pathT) : 1f;
		float sprintT;
		if (s.air) {
			// a fast dive out of a glide / leap lies him out along the path
			sprintT = dy < -0.15 && Math.sqrt(horizontal * horizontal + dy * dy) > 0.7 && rawFwd > 0.2 ? 1f : 0f;
		} else {
			sprintT = active && tu.sprintPose() && (a.sprinting || boostOn) && rawFwd > 0.3 * Math.min(1.0, tu.cruise()) ? 1f : 0f;
		}
		float brakeT = 0f;
		if (active) {
			float slowing = Mth.clamp(-s.accF * 1.6f, 0f, 1f) * (float) Mth.clamp(rawFwd / 0.25, 0.0, 1.0);
			float backing = Mth.clamp((-s.fwd - 0.12f) * 3f, 0f, 1f);
			brakeT = Math.max(slowing, backing);
		}
		float launchT = active ? Mk3FlightLook.launch(tFlight) : 0f;
		float flareT = active ? Mk3FlightLook.flare(s.height, dy) * (1f - launchT) : 0f;
		s.hoverPrev = s.hover;
		s.sprintPrev = s.sprint;
		s.brakePrev = s.brake;
		s.flarePrev = s.flare;
		s.launchPrev = s.launch;
		s.boostPrev = s.boost;
		s.hover = Mk3FlightLook.ease(s.hover, hoverT, Mk3FlightLook.POSE_EASE);
		s.sprint = Mk3FlightLook.ease(s.sprint, sprintT, sprintT > s.sprint ? 0.13f : 0.1f);
		s.brake = Mk3FlightLook.ease(s.brake, brakeT, brakeT > s.brake ? 0.3f : 0.12f);
		s.flare = Mk3FlightLook.ease(s.flare, flareT, 0.25f);
		s.launch = Mk3FlightLook.ease(s.launch, launchT, 0.45f);
		s.boost = Mk3FlightLook.ease(s.boost, boostOn ? 1f : 0f, boostOn ? 0.4f : 0.12f);

		// body lean / bank
		double vh = horizontal;
		float dive = Mk3FlightLook.pathDive(vh, dy);
		s.pathPrev = s.path;
		s.path = Mk3FlightLook.ease(s.path, pathT, pathT > s.path ? 0.2f : 0.14f);
		// a heavy suit (the Hulkbuster, lean x0.5) still dives head-first: its shallow lean scale gives way to the path
		float leanScale = Mth.lerp(s.path, tu.lean(), 1f);
		float leanT = active ? Mk3FlightLook.targetLean(s.fwd, s.sprint, s.brake, s.flare, dive, s.path) * (1f - s.launch) * leanScale : 0f;
		s.leanPrev = s.lean;
		s.lean = Mk3FlightLook.ease(s.lean, leanT, s.sprint > 0.5f || s.path > 0.5f || s.brake > 0.3f ? 0.24f : Mk3FlightLook.BODY_EASE);
		if (IronManFlightPose.settleLean(player)) {
			s.lean *= 0.35f; // a superhero landing straightens him at once
		}
		float pace = (float) Mth.clamp(Math.sqrt(vh * vh + dy * dy) / tu.sprint(), 0.0, 1.0);
		float rollT = active ? Mk3FlightLook.targetBank(s.yawRate, s.right, Math.max(pace, s.sprint * 0.8f)) * (1f - s.launch) * tu.bank() : 0f;
		s.rollPrev = s.roll;
		s.roll = Mk3FlightLook.ease(s.roll, rollT, 0.2f);

		// the four thrusters
		float[] want = new float[4];
		Mk3FlightLook.thrust(s.fwd, s.right, s.up, s.accF, s.accR, s.turn, s.hover, s.sprint, s.brake, s.flare, s.launch, s.boost, want);
		for (int i = 0; i < 4; i++) {
			s.thrustPrev[i] = s.thrust[i];
			s.thrust[i] = Mk3FlightLook.ease(s.thrust[i], active ? want[i] * s.burn : 0f, Mk3FlightLook.THRUST_EASE);
		}
	}

	/** Pushes this tick's four nozzle world positions onto the light trail (from the thruster FX, which has just placed them). */
	public static void recordTrail(Player player, double[] xyz4) {
		State s = STATES.get(player.getUUID());
		if (s == null) {
			return;
		}
		int at = s.trailHead * 3;
		for (int i = 0; i < 4; i++) {
			s.trail[i][at] = xyz4[i * 3];
			s.trail[i][at + 1] = xyz4[i * 3 + 1];
			s.trail[i][at + 2] = xyz4[i * 3 + 2];
		}
		s.trailHead = (s.trailHead + 1) % TRAIL;
		s.trailCount = Math.min(TRAIL, s.trailCount + 1);
	}

	/** Forgets the light trail (out of flight / a teleport), so a new one never joins on to an old one. */
	public static void resetTrail(Player player) {
		State s = STATES.get(player.getUUID());
		if (s != null) {
			s.trailCount = 0;
		}
	}

	// ---------------------------------------------------------------- read by the renderers

	private static float lerp(float partial, float a, float b) {
		return Mth.lerp(partial, a, b);
	}

	/** v0.18.11: on the boot jets alone (a call's gauntlets still on their way) the body rocks to keep its balance. */
	private static float wobble(Player player, float partial, float rate, float size) {
		float loose = com.projecthero.mod.ironman.suit.MicroRepeaterCall.unsteady(player);
		if (loose <= 0f || !player.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.IRON_MAN_FLYING, false)) {
			return 0f;
		}
		float t = player.tickCount + partial;
		return loose * size * (Mth.sin(t * rate) + 0.5f * Mth.sin(t * rate * 2.3f + 1f));
	}

	/** Body lean (degrees, + = forward), added into {@code FlightPoseHelper#lean}; 0 when not a Mk III flier. */
	public static float lean(Player player, float partial) {
		State s = STATES.get(player.getUUID());
		return s == null ? 0f : lerp(partial, s.leanPrev, s.lean) + wobble(player, partial, 0.17f, 5f);
	}

	/** Body bank (degrees, + = right side down), applied with the Repulsor Boots roll by {@code PlayerRendererMixin}. */
	public static float roll(Player player, float partial) {
		State s = STATES.get(player.getUUID());
		return s == null ? 0f : lerp(partial, s.rollPrev, s.roll) + wobble(player, partial, 0.23f, 7f);
	}

	/** The hover bob (blocks), fading with speed. */
	public static float bob(Player player, float partial) {
		State s = STATES.get(player.getUUID());
		if (s == null) {
			return 0f;
		}
		float h = lerp(partial, s.hoverPrev, s.hover) * (1f - lerp(partial, s.launchPrev, s.launch)) * (1f - lerp(partial, s.flarePrev, s.flare));
		if (h <= 0.001f || !s.active || s.air) { // an air move (a rocket hop, a glide) never bobs
			return 0f;
		}
		float t = player.tickCount + partial;
		return h * (0.045f * Mth.sin(t * 0.13f) + 0.012f * Mth.sin(t * 0.37f + 1.3f));
	}

	/**
	 * How hard nozzle {@code i} (0/1 boots, 2/3 palms) burns right now, with a small idle flicker hovering (the stabilisers
	 * trimming): 0.18 .. ~2.4. 1 = an ordinary flight jet.
	 */
	public static float thrust(Player player, int i, float partial, float time) {
		State s = STATES.get(player.getUUID());
		if (s == null) {
			return 1f;
		}
		float t = lerp(partial, s.thrustPrev[i], s.thrust[i]);
		float h = lerp(partial, s.hoverPrev, s.hover);
		float trim = 1f + h * (0.13f * Mth.sin(time * 0.83f + i * 2.1f) + 0.07f * Mth.sin(time * 2.7f + i * 1.3f)
				+ (Mth.sin(time * 0.31f + i * 4.7f) > 0.93f ? 0.25f : 0f));
		return t * trim;
	}

	public static float sprint(Player player, float partial) {
		State s = STATES.get(player.getUUID());
		return s == null ? 0f : lerp(partial, s.sprintPrev, s.sprint);
	}

	// ---------------------------------------------------------------- limbs (third person + the jet positions)

	/** {rArmX, armY, rArmZ(out), lArmX, lArmZ(out), rLegX, lLegX, legZ(out)} for each pose. */
	private static final float[] HOVER = { 0.14f, 0f, 0.4f, 0.14f, 0.4f, 0.05f, -0.03f, 0.065f };
	private static final float[] CRUISE = { 0.6f, 0f, 0.17f, 0.6f, 0.17f, 0.14f, 0.24f, 0.03f };
	private static final float[] SPRINT = { 0.2f, 0f, 0.13f, 0.2f, 0.13f, 0.03f, 0.07f, 0.012f };
	// v0.17.7 (user: "players arms should be down next to them when doing repulsor flight"): braking keeps the arms low, only the
	// palms tilt forward (a small forward swing), never raised out in front
	private static final float[] BRAKE = { -0.32f, -0.12f, 0.34f, -0.32f, 0.34f, -0.4f, -0.22f, 0.08f };
	private static final float[] FLARE = { -0.08f, 0f, 0.45f, -0.08f, 0.45f, -0.3f, -0.12f, 0.11f };
	private static final float[] LAUNCH = { 0.05f, 0f, 0.1f, 0.05f, 0.1f, 0f, 0f, 0.01f };

	private static void mix(float[] acc, float[] pose, float k) {
		if (k <= 0f) {
			return;
		}
		for (int i = 0; i < acc.length; i++) {
			acc[i] = Mth.lerp(k, acc[i], pose[i]);
		}
	}

	/**
	 * Writes the Mk III limb rotations into {@code out} (the {@link IronManFlightPose#targets} layout), so the model and the thruster
	 * jets agree. Returns false if this flier isn't flying the Mk III.
	 */
	static boolean targets(UUID id, IronManFlightPose.Anim a, float partial, float age, float[] out) {
		State s = suited(a) ? STATES.get(id) : null;
		if (s == null) {
			return false;
		}
		float h = lerp(partial, s.hoverPrev, s.hover);
		float sp = lerp(partial, s.sprintPrev, s.sprint);
		float br = lerp(partial, s.brakePrev, s.brake);
		float fl = lerp(partial, s.flarePrev, s.flare);
		float la = lerp(partial, s.launchPrev, s.launch);
		float fwd = lerp(partial, s.fwdPrev, s.fwd);
		float right = lerp(partial, s.rightPrev, s.right);
		float up = lerp(partial, s.upPrev, s.up);
		float climb = Math.max(0f, up);
		float sink = Math.max(0f, -up);

		float[] p = HOVER.clone();
		// hover corrections: drifting / pushing forward swings the arms back (palms aft), drifting back brings them forward;
		// climbing tucks them straight down (pushing), sinking flares them out
		float acc = s.accF;
		p[0] += h * (Mth.clamp(fwd * 1.4f, -0.4f, 0.5f) + acc * 0.3f - climb * 0.1f);
		p[3] += h * (Mth.clamp(fwd * 1.4f, -0.4f, 0.5f) + acc * 0.3f - climb * 0.1f);
		p[2] += h * (-climb * 0.2f + sink * 0.28f);
		p[4] += h * (-climb * 0.2f + sink * 0.28f);
		mix(p, CRUISE, 1f - h);
		mix(p, SPRINT, sp);
		mix(p, BRAKE, br);
		mix(p, FLARE, fl);
		mix(p, LAUNCH, la);

		// turning / sliding: the outer arm flares out (its palm pushing), the inner one tucks in; flat out the inner arm also
		// draws in a touch further back
		float side = Mth.clamp(s.turn * 0.8f + Mk3FlightLook.response(right) * 0.6f, -1f, 1f);
		float rArmZ = p[2] - side * (0.16f + 0.08f * sp);
		float lArmZ = p[4] + side * (0.16f + 0.08f * sp);
		float rArmX = p[0] - side * 0.06f * sp;
		float lArmX = p[3] + side * 0.06f * sp;
		float rLegZ = p[7] - side * 0.05f;
		float lLegZ = p[7] + side * 0.05f;

		// micro-motion: slow stabilising trims hovering, a fine wind flutter flat out
		float mv = 1f - h;
		rArmX += Mth.sin(age * 0.12f) * 0.05f * h + Mth.sin(age * 1.9f) * 0.012f * sp;
		lArmX += Mth.sin(age * 0.12f + 2.1f) * 0.05f * h + Mth.sin(age * 1.7f + 1.0f) * 0.012f * sp;
		rArmZ += Mth.sin(age * 0.17f + 1.3f) * 0.035f * h;
		lArmZ += Mth.sin(age * 0.17f + 0.4f) * 0.035f * h;
		float rLegX = p[5] + Mth.sin(age * 0.1f) * 0.04f * h + Mth.sin(age * 2.1f) * 0.014f * mv;
		float lLegX = p[6] + Mth.sin(age * 0.1f + 2.6f) * 0.04f * h + Mth.sin(age * 2.1f + 2.0f) * 0.014f * mv;

		out[0] = rArmX;
		out[1] = p[1];
		out[2] = rArmZ;
		out[3] = lArmX;
		out[4] = -p[1];
		out[5] = -lArmZ;
		out[6] = rLegX;
		out[7] = 0f;
		out[8] = rLegZ;
		out[9] = lLegX;
		out[10] = 0f;
		out[11] = -lLegZ;
		return true;
	}

	// ---------------------------------------------------------------- the local player's view

	/** The camera roll for the local player (first person only, gentle; {@code FlightSettings.cameraRoll} gates it upstream). */
	public static float cameraRoll() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.getCameraEntity() != mc.player || mc.options.getCameraType() != CameraType.FIRST_PERSON) {
			return 0f;
		}
		State s = STATES.get(mc.player.getUUID());
		if (s == null) {
			return 0f;
		}
		return Mk3FlightLook.cameraRoll(roll(mc.player, mc.getTimer().getGameTimeDeltaPartialTick(false)));
	}

	/** The local player's FOV multiplier from the X Jet Boost: a hard kick as it fires, then a little wider while it runs. */
	public static float fovFactor() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) {
			return 1f;
		}
		State s = STATES.get(mc.player.getUUID());
		if (s == null || !s.fovBoosting) {
			return 1f;
		}
		long age = mc.level.getGameTime() - s.fovBoostStart;
		return age < 5 ? 1.14f : 1.07f;
	}

	/** 0..1, how much the flight owns the local first-person hands (0 = vanilla's hands). */
	public static float firstPersonWeight(Player player, float partial) {
		State s = STATES.get(player.getUUID());
		if (s == null) {
			return 0f;
		}
		IronManFlightPose.Anim a = IronManFlightPose.anim(player);
		if (a == null || shown(player, a) == null || Mk3FlightLook.HULKBUSTER.equals(a.suitId)) {
			return 0f; // the Hulkbuster draws its own first-person arms
		}
		return Mth.lerp(partial, a.blendPrev, a.blend);
	}

	/** The hover pose's limb targets with no motion at all -- the Hulkbuster's offsets are measured from it (its clip is the hover). */
	private static final float[] HOVER_TARGETS = { HOVER[0], HOVER[1], HOVER[2], HOVER[3], -HOVER[1], -HOVER[4], HOVER[5], 0f, HOVER[7],
			HOVER[6], 0f, -HOVER[7] };
	private static final float[] HB_SCRATCH = new float[12];

	/**
	 * v0.17.7 (user: "fix the arms in the flying animations please"): the Hulkbuster's hover clip holds its arms flared about 30 degrees
	 * with the elbows bent 32 degrees forward. Flying, the arms come in to the Mk III's "down at the sides, a touch back" (this much
	 * tucked in and swept back, vanilla radians: + back / + out) and the forearms straighten -- more once it is moving.
	 */
	static final float HB_ARM_IN = 0.15f, HB_ARM_BACK = 0.12f, HB_FOREARM_HOVER = 0.35f, HB_FOREARM_MOVING = 0.18f;
	/** {@link #hulkbusterOffsets}' output size: the 12 limb offsets, then the right / left forearm straightening. */
	public static final int HB_OFFSETS = 14;

	/**
	 * v0.17.7 (all suits): the Hulkbuster's flight limb offsets -- what the shared flight pose does beyond a still hover (the sweep back
	 * cruising, the flare into a bank, the launch, the brake, the landing flare), scaled by its tuning, plus the arms-down trim above,
	 * times the flight blend. Written into {@code out} ({@link #HB_OFFSETS} long) in the {@link IronManFlightPose#targets} layout
	 * (vanilla model-space radians), then [12] / [13] the right / left forearm straightening (+ = back); false (and zeros) when none.
	 */
	public static boolean hulkbusterOffsets(Player player, float partial, float[] out) {
		java.util.Arrays.fill(out, 0f);
		IronManFlightPose.Anim a = IronManFlightPose.anim(player);
		if (a == null || !Mk3FlightLook.HULKBUSTER.equals(a.suitId)) {
			return false;
		}
		float blend = Mth.lerp(partial, a.blendPrev, a.blend);
		if (blend <= 0.001f || !targets(player.getUUID(), a, partial, player.tickCount + partial, HB_SCRATCH)) {
			return false;
		}
		float k = blend * Mk3FlightLook.tuning(a.suitId).limbs();
		for (int i = 0; i < 12; i++) {
			out[i] = (HB_SCRATCH[i] - HOVER_TARGETS[i]) * k;
		}
		State s = STATES.get(player.getUUID());
		float moving = s == null ? 0f : 1f - lerp(partial, s.hoverPrev, s.hover);
		out[0] += HB_ARM_BACK * blend;
		out[3] += HB_ARM_BACK * blend;
		out[2] -= HB_ARM_IN * blend; // right arm: + = out
		out[5] += HB_ARM_IN * blend; // left arm: - = out
		float fore = (HB_FOREARM_HOVER + HB_FOREARM_MOVING * moving) * blend;
		out[12] = fore;
		out[13] = fore;
		return true;
	}

	/**
	 * First-person poses, the hands stay low (no hands thrust out in front: user, v0.17.7), turned about the arm base: {x (+ = out, mirrored), y, z,
	 * xDeg (- = tipped forward along the view), yDeg (+ = turned in), zDeg}, turned about the base of vanilla's arm ({@link #FP_PIVOT}).
	 */
	private static final float[] FP_HOVER = { 0.03f, -0.12f, 0.05f, 0f, -4f, 6f };
	private static final float[] FP_BACK = { 0.18f, -0.22f, 0.12f, 15f, -20f, 30f };
	private static final float[] FP_BRAKE = { 0.1f, -0.14f, 0.02f, -12f, -10f, 16f };
	private static final float[] FP_LAUNCH = { 0.08f, -0.4f, 0.1f, 20f, 0f, 10f };
	/** Where the hand turns about: the base of vanilla's first-person arm, low at the edge of the view (x mirrored). */
	private static final float[] FP_PIVOT = { 0.64f, -0.6f, -0.72f };

	/**
	 * First person, in the hand's space before the arm is drawn: the Mk III flight hand (hover trims, the sprint pose, the brake's
	 * palms tilting forward low, the launch's hands driven down), weight {@code w}.
	 */
	public static void firstPerson(Player player, HumanoidArm arm, float partial, float w, PoseStack pose) {
		State s = STATES.get(player.getUUID());
		if (s == null || w <= 0.001f) {
			return;
		}
		float h = lerp(partial, s.hoverPrev, s.hover);
		float sp = lerp(partial, s.sprintPrev, s.sprint);
		float br = lerp(partial, s.brakePrev, s.brake);
		float la = lerp(partial, s.launchPrev, s.launch);
		float[] cruise = FP_BACK;
		float[] v = new float[6];
		for (int i = 0; i < 6; i++) {
			v[i] = Mth.lerp(h, cruise[i] * 0.5f, FP_HOVER[i]); // cruising: halfway to the sprint pose
		}
		mix(v, cruise, sp);
		mix(v, FP_BRAKE, br);
		mix(v, FP_LAUNCH, la);
		boolean right = arm == HumanoidArm.RIGHT;
		float sg = right ? 1f : -1f;
		float t = player.tickCount + partial;
		float tremble = Mth.sin(t * (right ? 0.93f : 0.81f)) * (0.004f + 0.006f * sp) + Mth.sin(t * 0.13f + (right ? 0f : 1.7f)) * 0.012f * h;
		// turning: the outer hand pushes out a little
		float out = Math.max(0f, s.turn * (right ? -1f : 1f)) * 0.05f;
		pose.translate(sg * (v[0] + out) * w, (v[1] + tremble) * w, v[2] * w);
		pose.translate(sg * FP_PIVOT[0], FP_PIVOT[1], FP_PIVOT[2]);
		pose.mulPose(Axis.YP.rotationDegrees(sg * v[4] * w));
		pose.mulPose(Axis.XP.rotationDegrees(v[3] * w));
		pose.mulPose(Axis.ZP.rotationDegrees(sg * v[5] * w));
		pose.translate(-sg * FP_PIVOT[0], -FP_PIVOT[1], -FP_PIVOT[2]);
	}
}
