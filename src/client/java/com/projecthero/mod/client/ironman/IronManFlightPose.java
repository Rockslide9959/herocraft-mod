package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.FlightPoseHelper;
import com.projecthero.mod.flight.DirectionalFlightModel;
import com.projecthero.mod.ironman.IronManFlightLook;
import com.projecthero.mod.ironman.RepulsorFlightLook;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/**
 * v0.14.21 flight revamp: Iron Man's own flight limb poses, the take-off crouch and the three-point superhero landing --
 * separate from the generic hero flight pose (other heroes are unchanged). The body lean still comes from
 * {@link FlightPoseHelper#lean} (hover 0 / slow 25 / sprint 90 / back -12 degrees); this class only poses the limbs
 * relative to the body:
 * <ul>
 *   <li><b>hover</b> -- arms held a little out from the body, hands (the repulsors) pointing down, legs slightly apart,
 *   with a small stabilising micro-motion;</li>
 *   <li><b>slow forward</b> -- arms angled back, palms back, legs trailing;</li>
 *   <li><b>sprint</b> -- with the 90-degree lean: arms tight back along the sides, palms back (the classic Iron Man
 *   pose), legs together;</li>
 *   <li><b>backward</b> -- arms thrown forward, palms out, braking; legs forward;</li>
 *   <li><b>take-off</b> -- a brief crouch (knees tucked, arms pulled back) released into the flight pose;</li>
 *   <li><b>hard landing</b> -- one knee and one fist down for ~0.6 s ({@link IronManFlightLook#isHardLanding}); soft
 *   landings just ease out of the pose.</li>
 * </ul>
 * The Mark 1 never leans and gets its own clunky upright stance (arms stiffly out for balance, a heavy sway and a
 * servo jitter). v0.15.9: Repulsor Boots wearers (no suit) get their own continuous pose instead of the tiers -- see
 * {@link com.projecthero.mod.ironman.RepulsorFlightLook}: the body leans / banks with the body-frame velocity
 * ({@link #bootsLean} / {@link #bootsRoll}, applied by {@code FlightPoseHelper} / {@code PlayerRendererMixin}), arms
 * angled down with the palms to the ground hovering and swept back along the body moving, legs together and trailing,
 * a slow bob hovering ({@link #bootsBob}).
 *
 * <p>Every input is state the client has for <em>every</em> player it can see -- the synced flight flags, the synced
 * sprint flag, worn boots, the synced {@code TonyStarkState.supersonicUntil} and the interpolated position (speed and
 * landing speed come from per-tick position deltas, like {@link FlightPoseHelper}) -- so other players see the same
 * poses. All transitions are eased per tick and interpolated across the partial tick.
 *
 * <p>v0.17.7 (user: "Give the mark 3s improved flight to every iron man armour please"): every suit's limbs now come from the
 * Mk III flight model ({@link IronManMk3Flight#targets}, tuned per suit); the four tiers below are only the fallback while no flight
 * state exists yet. The suits without sustained flight get the same look for their air moves ({@link Anim#airMove}: the Mk I's
 * Rocket Jump / Leap, the Mk II's Boot Jets launch and glide) -- a pose / thruster look only, no flight flag, no take-off or landing
 * events, no thruster loop (those moves keep their own sounds).
 */
public final class IronManFlightPose {
	public enum Kind { NONE, SUIT, MARK_ONE, BOOTS }

	/** Tier indices into the blend weights. */
	private static final int HOVER = 0;
	private static final int SLOW = 1;
	private static final int FAST = 2;
	private static final int BACK = 3;

	private static final double HOVER_SPEED_THRESHOLD = 0.03;
	private static final float TIER_EASE = 0.22f;
	private static final float BLEND_EASE = 0.25f;

	/** Model-space part pivots (px) of the default player model -- used by the thruster FX to place the jets. */
	public static final float ARM_PIVOT_X = 5.0f;
	public static final float ARM_PIVOT_Y = 2.0f;
	public static final float LEG_PIVOT_X = 1.9f;
	public static final float LEG_PIVOT_Y = 12.0f;

	private static final Map<UUID, Anim> ANIMS = new HashMap<>();

	private IronManFlightPose() {
	}

	/** Per-player animation + event state. Read by {@code IronManFlightFxClient} and the thruster sound. */
	public static final class Anim {
		/** v0.17.7: whose animation this is (the Mk III flight state is looked up by it). */
		UUID id;
		public Kind kind = Kind.NONE;
		/** The last non-NONE kind -- what to keep fading out as after flight ends. */
		public Kind shownKind = Kind.NONE;
		public boolean flying;
		public boolean supersonic;
		public boolean moving;
		public boolean backward;
		public boolean sprinting;
		/** 3D speed, blocks/tick, from the position delta. */
		public double speed;
		public double vx;
		public double vy;
		public double vz;

		public long flightStart = Long.MIN_VALUE / 4;
		public long landStart = Long.MIN_VALUE / 4;
		/**
		 * v0.16.7 (user) fall landing: how deep the landing pose goes (1 = the full superhero landing) and how fast it plays
		 * (a light touchdown is quicker); a fall landing waiting for the next tick (intensity step 0..10, -1 none).
		 */
		public float landScale = 1f;
		public float landRate = 1f;
		int pendingFall = -1;
		/** v0.16.7 (user): a light fall touchdown this tick (the hard one raises {@link #evHardLand}); its scale. */
		public boolean evFallSoft;

		// events raised this tick (consumed by the FX)
		public boolean evTakeoff;
		public boolean evHardLand;
		public boolean evSoftLand;
		public boolean evSupersonic;
		/** v0.16.7 (user): sprint-flight just kicked in (the boost burst). */
		public boolean evBoost;
		/** v0.16.7 (user): the worn boots' suit id (null = bare Repulsor Boots) -- picks the thruster style / colour. */
		public String suitId;
		private boolean sprintFlying;
		/**
		 * v0.17.7 (all suits): an air move is running without the flight flag -- the Mk I's Rocket Jump / Leap (from its
		 * {@code COMIC_LAUNCH} pose until it lands) or the Mk II's Boot Jets launch / glide ({@code MK2_BOOT_JETS} past the crouch,
		 * {@code MK2_GLIDE}). The flight pose and the drawn thrusters play for it; nothing else flight does.
		 */
		public boolean airMove;
		/** v0.17.7: how hard the air move's jets burn (the Mk I's rocket burns for the launch, then it is ballistic). */
		public float airBurn = 1f;
		private long hopStart = Long.MIN_VALUE / 4;
		private long hopPlay = Long.MIN_VALUE / 4;

		float blend;
		float blendPrev;
		final float[] w = { 1f, 0f, 0f, 0f };
		final float[] wPrev = { 1f, 0f, 0f, 0f };

		private double lastX;
		private double lastY;
		private double lastZ;
		private boolean hasLast;
		private final double[] speeds = new double[IronManFlightLook.LANDING_LOOKBACK_TICKS];
		private final double[] descents = new double[IronManFlightLook.LANDING_LOOKBACK_TICKS];
		private int histIndex;
		/** Ticks this player has been in view -- a flier that comes into range already airborne is not a take-off. */
		private int seenTicks;

		// v0.15.9 Repulsor Boots pose: eased body-frame velocity (normalised -1..1) and body lean / roll (degrees)
		float bFwd;
		float bFwdPrev;
		float bRight;
		float bRightPrev;
		float bUp;
		float bUpPrev;
		float bLean;
		float bLeanPrev;
		float bRoll;
		float bRollPrev;

		public IronManFlightLook.JetState jetState() {
			return IronManFlightLook.jetState(moving, backward, sprinting, supersonic);
		}
	}

	public static Anim anim(Player player) {
		return ANIMS.get(player.getUUID());
	}

	/** Once per client tick, for every player in the level (called from {@code IronManFlightFxClient}). */
	public static void tick(ClientLevel level) {
		if (level == null) {
			ANIMS.clear();
			return;
		}
		Set<UUID> present = new HashSet<>();
		long now = level.getGameTime();
		for (Player player : level.players()) {
			present.add(player.getUUID());
			tickPlayer(level, player, ANIMS.computeIfAbsent(player.getUUID(), id -> new Anim()), now);
		}
		ANIMS.keySet().retainAll(present);
		IronManMk3Flight.retain(present);
	}

	public static void clear() {
		ANIMS.clear();
		IronManMk3Flight.clear();
	}

	private static void tickPlayer(ClientLevel level, Player player, Anim a, long now) {
		a.id = player.getUUID();
		a.evTakeoff = a.evHardLand = a.evSoftLand = a.evSupersonic = a.evBoost = a.evFallSoft = false;
		boolean settled = a.seenTicks >= 5;
		if (a.seenTicks < 1000) {
			a.seenTicks++;
		}

		double dx = a.hasLast ? player.getX() - a.lastX : 0.0;
		double dy = a.hasLast ? player.getY() - a.lastY : 0.0;
		double dz = a.hasLast ? player.getZ() - a.lastZ : 0.0;
		a.lastX = player.getX();
		a.lastY = player.getY();
		a.lastZ = player.getZ();
		a.hasLast = true;
		// a teleport / respawn is not motion
		if (dx * dx + dy * dy + dz * dz > 64.0) {
			dx = dy = dz = 0.0;
		}
		a.vx = dx;
		a.vy = dy;
		a.vz = dz;
		a.speed = Math.sqrt(dx * dx + dy * dy + dz * dz);
		a.speeds[a.histIndex] = a.speed;
		a.descents[a.histIndex] = Math.max(0.0, -dy);
		a.histIndex = (a.histIndex + 1) % a.speeds.length;

		double horizontal = Math.hypot(dx, dz);
		float bodyYaw = player.yBodyRot * Mth.DEG_TO_RAD;
		double forwardSpeed = -dx * Mth.sin(bodyYaw) + dz * Mth.cos(bodyYaw);
		a.moving = horizontal >= HOVER_SPEED_THRESHOLD;
		a.backward = a.moving && DirectionalFlightModel.backward(horizontal, forwardSpeed);
		a.sprinting = player.isSprinting();

		Kind kind = kindOf(player);
		boolean wasFlying = a.flying;
		a.flying = kind != Kind.NONE;
		a.kind = kind;
		if (a.flying) {
			a.shownKind = kind;
			a.suitId = player.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof IronManArmorItem piece ? piece.suitId() : null;
		}
		// v0.17.7 (all suits): the Mk I / Mk II air moves fly with the shared flight look
		boolean air = !a.flying && airMove(player, a, now);
		if (air) {
			if (!a.airMove && a.flightStart < a.hopStart) {
				a.flightStart = a.hopStart; // the launch envelope (arms driven down, full blast) from the hop
			}
			a.shownKind = Kind.SUIT;
			a.suitId = player.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof IronManArmorItem piece ? piece.suitId() : null;
		}
		a.airMove = air;
		// v0.16.7 (user): the sprint-flight boost burst -- sprinting in the air after flying along without it
		boolean sprintFlying = a.flying && a.moving && a.sprinting && !a.backward;
		a.evBoost = sprintFlying && !a.sprintFlying && settled && wasFlying && now - a.flightStart > 6;
		a.sprintFlying = sprintFlying;

		if (a.flying && !wasFlying) {
			// just tracked / just joined mid-flight: no crouch, no burst
			a.flightStart = settled ? now : Long.MIN_VALUE / 4;
			a.evTakeoff = settled;
		} else if (!a.flying && wasFlying) {
			double peakSpeed = 0.0;
			double peakDescent = 0.0;
			for (int i = 0; i < a.speeds.length; i++) {
				peakSpeed = Math.max(peakSpeed, a.speeds[i]);
				peakDescent = Math.max(peakDescent, a.descents[i]);
			}
			boolean grounded = player.onGround()
					|| !level.noCollision(player, player.getBoundingBox().move(0.0, -0.5, 0.0));
			if (a.shownKind != Kind.BOOTS && IronManFlightLook.isHardLanding(peakSpeed, peakDescent, grounded)) {
				a.landStart = now;
				a.landScale = 1f;
				a.landRate = 1f;
				a.evHardLand = true;
			} else {
				a.evSoftLand = true;
			}
			a.pendingFall = -1; // the flight's own landing is THE landing
		}
		if (a.pendingFall >= 0) {
			// v0.16.7 (user): a long fall landed (the server says how hard): light touchdown .. the full slam
			int step = a.pendingFall;
			a.pendingFall = -1;
			boolean heavy = step >= FALL_HEAVY_STEP;
			a.landStart = now;
			a.landScale = fallScale(step);
			a.landRate = heavy ? 1f : 1.45f;
			if (heavy) {
				a.evHardLand = true;
			} else {
				a.evFallSoft = true;
			}
		}

		boolean supersonic = false;
		if (kind == Kind.SUIT || kind == Kind.MARK_ONE) {
			TonyStarkState ts = player.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
			supersonic = ts != null && ts.supersonicUntil > now;
		}
		if (supersonic && !a.supersonic && settled) {
			a.evSupersonic = true;
		}
		a.supersonic = supersonic;

		// tier blend weights
		int tier = !a.moving ? HOVER : a.backward ? BACK : a.sprinting || supersonic ? FAST : SLOW;
		for (int i = 0; i < 4; i++) {
			a.wPrev[i] = a.w[i];
			float target = i == tier ? 1f : 0f;
			a.w[i] += (target - a.w[i]) * TIER_EASE;
		}
		tickBoots(player, a, dx, dy, dz);
		// v0.17.7 (user): the Mk III's own continuous flight model (pose weights, lean, bank, reactive thrust)
		IronManMk3Flight.tick(level, player, a, dx, dy, dz, now);

		a.blendPrev = a.blend;
		float target = a.flying || a.airMove ? 1f : 0f;
		a.blend += (target - a.blend) * BLEND_EASE;
		if (Math.abs(a.blend - target) < 0.002f) {
			a.blend = target;
		}
	}

	/** Ticks of a Mk I rocket hop the rocket burns full, and by when it has gone dark (the server's trail runs 14). */
	private static final int ROCKET_BURN_TICKS = 14, ROCKET_DARK_TICKS = 20;
	/** The longest a Mk I hop counts as in the air (a safety net; it ends on landing). */
	private static final int ROCKET_HOP_MAX_TICKS = 100;

	/**
	 * v0.17.7 (all suits): is {@code player} in one of the air moves that fly with the shared flight look? The Mk I: from 2 ticks
	 * into its {@code COMIC_LAUNCH} pose (Rocket Jump / Rocket Leap) until it lands or touches water. The Mk II: its
	 * {@code MK2_BOOT_JETS} pose past the 3-tick crouch (the launch, a re-boost, the Ground Pound's launch) and its
	 * {@code MK2_GLIDE}, until it lands. Sets {@link Anim#airBurn} and, on a new launch, {@link Anim#flightStart}.
	 */
	private static boolean airMove(Player player, Anim a, long now) {
		String suit = player.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof IronManArmorItem piece ? piece.suitId() : null;
		IronManAbilityPose.Play play = suit == null ? null : IronManAbilityPose.current(player);
		if ("mark_1".equals(suit)) {
			if (play != null && play.anim() == com.projecthero.mod.ironman.IronManAbilityFx.COMIC_LAUNCH && play.start() != a.hopPlay) {
				a.hopPlay = play.start();
				a.hopStart = play.start();
				a.flightStart = play.start();
			}
			long t = now - a.hopStart;
			boolean on = a.hopStart != Long.MIN_VALUE / 4 && t >= 2 && t < ROCKET_HOP_MAX_TICKS && !player.isInWater()
					&& (t < 6 || !player.onGround());
			if (!on && t >= 6) {
				a.hopStart = Long.MIN_VALUE / 4;
			}
			a.airBurn = t < ROCKET_BURN_TICKS ? 1f : t < ROCKET_DARK_TICKS ? 1f - (t - ROCKET_BURN_TICKS) / (float) (ROCKET_DARK_TICKS - ROCKET_BURN_TICKS) : 0f;
			return on;
		}
		if ("mark_1_v2".equals(suit) && play != null && !player.isInWater()) {
			long age = now - play.start();
			boolean launch = play.anim() == com.projecthero.mod.ironman.IronManAbilityFx.MK2_BOOT_JETS && age >= 3;
			boolean glide = play.anim() == com.projecthero.mod.ironman.IronManAbilityFx.MK2_GLIDE;
			if ((launch || glide) && (age < 6 || !player.onGround())) {
				if (launch && play.start() != a.hopPlay) {
					a.hopPlay = play.start();
					a.hopStart = now;
					a.flightStart = now; // a launch / re-boost drives the arms down again
				}
				a.airBurn = launch ? 1f : 0.7f;
				return true;
			}
		}
		return false;
	}

	/**
	 * v0.17.7 (all suits): how much the shared flight pose has taken over this ability pose (0 = not at all) -- the Mk I's
	 * {@code COMIC_LAUNCH} and the Mk II's {@code MK2_BOOT_JETS} / {@code MK2_GLIDE} fade out under it ({@code IronManAbilityPose},
	 * {@code IronManMk2FirstPerson}).
	 */
	public static float airMoveBlend(Player player, int anim) {
		Anim a = ANIMS.get(player.getUUID());
		if (a == null || a.flying || (anim != com.projecthero.mod.ironman.IronManAbilityFx.COMIC_LAUNCH
				&& anim != com.projecthero.mod.ironman.IronManAbilityFx.MK2_BOOT_JETS && anim != com.projecthero.mod.ironman.IronManAbilityFx.MK2_GLIDE)) {
			return 0f;
		}
		if (!a.airMove && a.blend <= 0.001f) {
			return 0f;
		}
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		return Mth.lerp(partial, a.blendPrev, a.blend);
	}

	/** v0.15.9: eases the Repulsor Boots body-frame velocity and the lean / roll it drives (both toward 0 off the boots). */
	private static void tickBoots(Player player, Anim a, double dx, double dy, double dz) {
		boolean boots = a.flying && a.kind == Kind.BOOTS;
		float yaw = player.yBodyRot;
		float fwd = boots ? RepulsorFlightLook.normalise(RepulsorFlightLook.forward(dx, dz, yaw), RepulsorFlightLook.FULL_SPEED) : 0f;
		float right = boots ? RepulsorFlightLook.normalise(RepulsorFlightLook.right(dx, dz, yaw), RepulsorFlightLook.FULL_SPEED) : 0f;
		float up = boots ? RepulsorFlightLook.normalise(dy, RepulsorFlightLook.FULL_VERTICAL) : 0f;
		a.bFwdPrev = a.bFwd;
		a.bRightPrev = a.bRight;
		a.bUpPrev = a.bUp;
		a.bLeanPrev = a.bLean;
		a.bRollPrev = a.bRoll;
		a.bFwd = RepulsorFlightLook.ease(a.bFwd, fwd, RepulsorFlightLook.VELOCITY_EASE);
		a.bRight = RepulsorFlightLook.ease(a.bRight, right, RepulsorFlightLook.VELOCITY_EASE);
		a.bUp = RepulsorFlightLook.ease(a.bUp, up, RepulsorFlightLook.VELOCITY_EASE);
		a.bLean = RepulsorFlightLook.ease(a.bLean, boots ? RepulsorFlightLook.targetLean(a.bFwd) : 0f, RepulsorFlightLook.BODY_EASE);
		a.bRoll = RepulsorFlightLook.ease(a.bRoll, boots ? RepulsorFlightLook.targetRoll(a.bRight) : 0f, RepulsorFlightLook.BODY_EASE);
	}

	/** v0.15.9: the Repulsor Boots body lean (degrees, + = forward), added into {@link FlightPoseHelper#lean}. */
	public static float bootsLean(Player player, float partial) {
		Anim a = ANIMS.get(player.getUUID());
		// v0.17.7: plus the Mk III flight's lean (FlightPoseHelper drives no tier lean for a Mk III flier)
		return (a == null ? 0f : Mth.lerp(partial, a.bLeanPrev, a.bLean)) + IronManMk3Flight.lean(player, partial);
	}

	/** v0.15.9: the Repulsor Boots body bank (degrees, + = toward the flier's right), applied by {@code PlayerRendererMixin}. */
	public static float bootsRoll(Player player, float partial) {
		Anim a = ANIMS.get(player.getUUID());
		// v0.17.7: plus the Mk III flight's bank into turns and slides
		return (a == null ? 0f : Mth.lerp(partial, a.bRollPrev, a.bRoll)) + IronManMk3Flight.roll(player, partial);
	}

	/** v0.15.9: the Repulsor Boots hover bob (blocks), fading out with speed and with the flight blend. */
	public static float bootsBob(Player player, float partial) {
		Anim a = ANIMS.get(player.getUUID());
		if (a != null && a.shownKind != Kind.BOOTS && a.shownKind != Kind.NONE) {
			return IronManMk3Flight.bob(player, partial); // v0.17.7: the shared (Mk III) hover bob, every suit
		}
		if (a == null || a.shownKind != Kind.BOOTS) {
			return 0f;
		}
		float blend = Mth.lerp(partial, a.blendPrev, a.blend);
		if (blend <= 0.001f) {
			return 0f;
		}
		float hover = RepulsorFlightLook.hoverWeight(Mth.lerp(partial, a.bFwdPrev, a.bFwd), Mth.lerp(partial, a.bRightPrev, a.bRight));
		float age = player.tickCount + partial;
		return Mth.sin(age * RepulsorFlightLook.BOB_SPEED) * RepulsorFlightLook.BOB_AMPLITUDE * hover * blend;
	}

	public static Kind kindOf(Player player) {
		if (player.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false)) {
			IronManSuit suit = player.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof IronManArmorItem piece
					? IronManSuits.byId(piece.suitId()) : null;
			return suit != null && suit.noFlightLean() ? Kind.MARK_ONE : Kind.SUIT;
		}
		if (player.getAttachedOrElse(ModAttachments.REPULSOR_BOOTS_FLYING, false)) {
			return Kind.BOOTS;
		}
		return Kind.NONE;
	}

	/** True while the superhero landing is playing -- {@link FlightPoseHelper} snaps the body lean upright for it. */
	public static boolean settleLean(Player player) {
		Anim a = ANIMS.get(player.getUUID());
		if (a == null || a.flying) {
			return false;
		}
		float t = (player.level().getGameTime() - a.landStart) * a.landRate;
		return t >= 0f && t < IronManFlightLook.LANDING_END;
	}

	// ---------------------------------------------------------------- v0.16.7 (user): the fall landing

	/** The server's intensity step (tenths) from which a fall lands with the full superhero landing. */
	public static final int FALL_HEAVY_STEP = 4;

	/** How deep the pose goes for a fall of intensity step {@code step}: a light touchdown 0.3..0.75, then the full 1. */
	public static float fallScale(int step) {
		return step >= FALL_HEAVY_STEP ? 1f : 0.3f + 0.45f * Mth.clamp(step / (float) FALL_HEAVY_STEP, 0f, 1f);
	}

	/**
	 * The server landed a long fall for player {@code entityId} ({@code IronManAbilityFx.IM_LAND_BASE} + step). Played on
	 * the next tick, unless that player is flying or just made a flight landing (no double landing).
	 */
	public static void onFallLanding(ClientLevel level, int entityId, int step) {
		if (level == null || !(level.getEntity(entityId) instanceof Player p)) {
			return;
		}
		Anim a = ANIMS.computeIfAbsent(p.getUUID(), id -> new Anim());
		if (a.flying || level.getGameTime() - a.landStart < 10) {
			return;
		}
		a.pendingFall = Mth.clamp(step, 0, 10);
	}

	// ---------------------------------------------------------------- the limb targets

	/**
	 * The flight limb rotations for {@code player} right now, written into {@code out} as
	 * {@code [rArm x,y,z, lArm x,y,z, rLeg x,y,z, lLeg x,y,z]} (radians, model space: +X rot swings a limb back, the
	 * right side's +Z swings it outward). Shared by the model pose and the thruster FX, so the jets come out of the
	 * rendered hands and boots.
	 */
	public static void targets(Anim a, float partial, float age, float[] out) {
		Kind kind = a.flying ? a.kind : a.shownKind;
		float wh = Mth.lerp(partial, a.wPrev[HOVER], a.w[HOVER]);
		float ws = Mth.lerp(partial, a.wPrev[SLOW], a.w[SLOW]);
		float wf = Mth.lerp(partial, a.wPrev[FAST], a.w[FAST]);
		float wb = Mth.lerp(partial, a.wPrev[BACK], a.w[BACK]);
		float sum = wh + ws + wf + wb;
		if (sum > 1.0e-4f) {
			wh /= sum;
			ws /= sum;
			wf /= sum;
			wb /= sum;
		} else {
			wh = 1f;
		}

		float armX;
		float armZ;
		float legRX;
		float legLX;
		float legZ;
		float armRY = 0f;
		if (kind == Kind.MARK_ONE) {
			// clunky prototype: upright, arms stiffly out for balance whatever it's doing
			armX = wh * -0.08f + ws * 0.22f + wf * 0.30f + wb * -0.55f;
			armZ = 0.55f - wf * 0.08f;
			legRX = ws * 0.06f + wf * 0.10f + wb * -0.12f;
			legLX = legRX;
			legZ = 0.045f;
		} else {
			armX = wh * -0.18f + ws * 0.55f + wf * 0.20f + wb * -1.30f;
			armZ = wh * 0.36f + ws * 0.20f + wf * 0.07f + wb * 0.30f;
			armRY = wb * -0.15f;
			legRX = wh * 0.04f + ws * 0.20f + wf * 0.04f + wb * -0.30f;
			legLX = wh * -0.02f + ws * 0.10f + wf * 0.04f + wb * -0.18f;
			legZ = wh * 0.07f + ws * 0.035f + wf * 0.015f + wb * 0.06f;
		}

		// micro-motion: stabilising corrections while hovering, a fine flutter at speed
		float rArmX = armX + Mth.sin(age * 0.12f) * 0.045f * wh + Mth.sin(age * 1.7f) * 0.010f * wf;
		float lArmX = armX + Mth.sin(age * 0.12f + 2.1f) * 0.045f * wh + Mth.sin(age * 1.7f + 1.0f) * 0.010f * wf;
		float rArmZ = armZ + Mth.sin(age * 0.16f + 1.3f) * 0.035f * wh;
		float lArmZ = armZ + Mth.sin(age * 0.16f + 0.4f) * 0.035f * wh;
		float rLegX = legRX + Mth.sin(age * 0.10f) * 0.04f * wh + Mth.sin(age * 1.9f) * 0.012f * wf;
		float lLegX = legLX + Mth.sin(age * 0.10f + 2.6f) * 0.04f * wh + Mth.sin(age * 1.9f + 2.0f) * 0.012f * wf;
		if (kind == Kind.MARK_ONE) {
			// a heavy side-to-side sway with a servo jitter on top
			float sway = Mth.sin(age * 0.07f) * 0.08f;
			float jitter = Mth.sin(age * 1.9f) * 0.02f + Mth.sin(age * 3.1f) * 0.012f;
			rArmZ += sway;
			lArmZ -= sway;
			rArmX += jitter;
			lArmX -= jitter;
		}

		// take-off: a brief crouch -- knees tucked, arms pulled back -- released into the flight pose
		float tFlight = a.flightStart == Long.MIN_VALUE / 4 ? 1.0e6f
				: (Minecraft.getInstance().level == null ? 1.0e6f
						: (Minecraft.getInstance().level.getGameTime() - a.flightStart) + partial);
		// v0.15.1, explicit user request: no take-off crouch (it read as a two-leg kick) -- straight into the flight pose
		float crouch = 0f * tFlight;

		out[0] = Mth.lerp(crouch, rArmX, 0.45f);
		out[1] = Mth.lerp(crouch, armRY, 0f);
		out[2] = Mth.lerp(crouch, rArmZ, 0.30f);
		out[3] = Mth.lerp(crouch, lArmX, 0.45f);
		out[4] = Mth.lerp(crouch, -armRY, 0f);
		out[5] = Mth.lerp(crouch, -lArmZ, -0.30f);
		out[6] = Mth.lerp(crouch, rLegX, -0.95f);
		out[7] = 0f;
		out[8] = Mth.lerp(crouch, legZ, 0.10f);
		out[9] = Mth.lerp(crouch, lLegX, -0.85f);
		out[10] = 0f;
		out[11] = Mth.lerp(crouch, -legZ, -0.10f);
		if (kind == Kind.BOOTS) {
			bootsTargets(a, partial, age, out);
		} else if (kind != Kind.NONE && a.id != null) {
			IronManMk3Flight.targets(a.id, a, partial, age, out); // v0.17.7: the shared (Mk III) flight limbs, every suit
		}
	}

	/**
	 * v0.15.9: the Repulsor Boots limb pose (no suit), from the eased body-frame velocity -- see
	 * {@link com.projecthero.mod.ironman.RepulsorFlightLook}. Same layout and conventions as {@link #targets}.
	 */
	static void bootsTargets(Anim a, float partial, float age, float[] out) {
		float fwd = Mth.lerp(partial, a.bFwdPrev, a.bFwd);
		float right = Mth.lerp(partial, a.bRightPrev, a.bRight);
		float up = Mth.lerp(partial, a.bUpPrev, a.bUp);
		float f = RepulsorFlightLook.response(Math.max(0f, fwd));
		float b = RepulsorFlightLook.response(Math.max(0f, -fwd));
		float side = RepulsorFlightLook.response(right);
		float sa = Math.abs(side);
		float h = RepulsorFlightLook.hoverWeight(fwd, right);
		float climb = Math.max(0f, up);
		float sink = Math.max(0f, -up);

		// arms: hovering angled down and a touch back, palms (hand ends) to the ground; moving forward swept back along
		// the leaning body; backward thrown forward to brake; strafing out for balance; climbing tucked straight down
		// (pushing), sinking flared out (braking)
		float armX = 0.16f + f * 0.50f - b * 0.55f - climb * 0.06f - sink * 0.14f;
		float armZ = 0.34f - f * 0.22f - b * 0.04f + sa * 0.06f - climb * 0.14f + sink * 0.22f;
		// strafing: the arm on the side being slid toward tucks in, the trailing one flares
		float rArmZ = armZ - side * 0.14f;
		float lArmZ = armZ + side * 0.14f;
		// legs together, slightly back; trailing further at speed, swung forward braking / sinking, trailing the slide
		float legX = 0.07f + f * 0.20f - b * 0.22f + climb * 0.06f - sink * 0.16f;
		float rLegZ = 0.03f - side * 0.10f;
		float lLegZ = 0.03f + side * 0.10f;

		// a slow stabilising drift hovering, a faint flutter at speed
		float mv = 1f - h;
		float rArmX = armX + Mth.sin(age * 0.11f) * 0.035f * h + Mth.sin(age * 1.3f) * 0.008f * mv;
		float lArmX = armX + Mth.sin(age * 0.11f + 1.9f) * 0.035f * h + Mth.sin(age * 1.3f + 1.1f) * 0.008f * mv;
		rArmZ += Mth.sin(age * 0.15f + 0.7f) * 0.025f * h;
		lArmZ += Mth.sin(age * 0.15f + 2.3f) * 0.025f * h;
		float rLegX = legX + Mth.sin(age * 0.11f) * 0.03f * h + Mth.sin(age * 1.5f) * 0.01f * mv;
		float lLegX = legX + Mth.sin(age * 0.11f + 0.6f) * 0.03f * h + Mth.sin(age * 1.5f + 2.0f) * 0.01f * mv;

		out[0] = rArmX;
		out[1] = 0f;
		out[2] = rArmZ;
		out[3] = lArmX;
		out[4] = 0f;
		out[5] = -lArmZ;
		out[6] = rLegX;
		out[7] = 0f;
		out[8] = rLegZ;
		out[9] = lLegX;
		out[10] = 0f;
		out[11] = -lLegZ;
	}

	private static final float[] SCRATCH = new float[12];

	/** From {@code HumanoidModelMixin}, after the generic flight pose and before the move poses. */
	public static void apply(Player player, HumanoidModel<?> m, float ageInTicks) {
		Anim a = ANIMS.get(player.getUUID());
		if (a == null) {
			return;
		}
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		float blend = Mth.lerp(partial, a.blendPrev, a.blend);
		if (blend > 0.001f && a.shownKind != Kind.NONE) {
			float[] t = SCRATCH;
			targets(a, partial, ageInTicks, t);
			boolean boots = (a.flying ? a.kind : a.shownKind) == Kind.BOOTS;
			if (!boots && firstPersonHand && IronManMk3Flight.owns(player)) {
				// v0.17.7: the Mk III's first-person hands are posed by IronManMk3Flight#firstPerson, not the body pose
			} else if (!boots) {
				set(m.rightArm, blend, t[0], t[1], t[2]);
				set(m.leftArm, blend, t[3], t[4], t[5]);
			} else if (!firstPersonHand) {
				// v0.15.9: the boots pose owns the arms too -- except an arm vanilla is aiming / blocking / using with
				// (bow, crossbow, shield, spyglass...), and fading out of the way across an attack swing; never the
				// first-person hand (renderHand runs setupAnim and only resets the arm's xRot)
				HumanoidArm swingArm = player.swingingArm == net.minecraft.world.InteractionHand.MAIN_HAND
						? player.getMainArm() : player.getMainArm().getOpposite();
				float swing = Mth.sin(Mth.clamp(m.attackTime, 0f, 1f) * Mth.PI);
				if (free(m.rightArmPose)) {
					float w = swingArm == HumanoidArm.RIGHT ? blend * (1f - swing) : blend;
					set(m.rightArm, w, t[0], t[1], t[2]);
				}
				if (free(m.leftArmPose)) {
					float w = swingArm == HumanoidArm.LEFT ? blend * (1f - swing) : blend;
					set(m.leftArm, w, t[3], t[4], t[5]);
				}
			}
			set(m.rightLeg, blend, t[6], t[7], t[8]);
			set(m.leftLeg, blend, t[9], t[10], t[11]);
		}
		// v0.16.7 (user): a fall landing scales the pose (a light touchdown is shallower and quicker)
		float tLand = ((player.level().getGameTime() - a.landStart) + partial) * a.landRate;
		float k = a.flying ? 0f : IronManFlightLook.landingWeight(tLand) * a.landScale;
		if (k > 0f) {
			applyLanding(m, k, tLand);
		}
	}

	/**
	 * v0.15.9: set by {@code PlayerRendererHandMixin} while vanilla draws the first-person hand, whose
	 * {@code setupAnim} must not pick up the boots' arm pose.
	 */
	public static boolean firstPersonHand;

	private static boolean free(HumanoidModel.ArmPose pose) {
		return pose == HumanoidModel.ArmPose.EMPTY || pose == HumanoidModel.ArmPose.ITEM;
	}

	private static void set(ModelPart p, float w, float x, float y, float z) {
		p.xRot = Mth.lerp(w, p.xRot, x);
		p.yRot = Mth.lerp(w, p.yRot, y);
		p.zRot = Mth.lerp(w, p.zRot, z);
	}

	/**
	 * The three-point superhero landing: right knee and right fist on the ground, left foot planted forward, left arm
	 * swept out behind, head bowed then lifting just before he rises. Moves bones as well as rotating them (hips drop,
	 * the torso pivots forward around them) -- same construction as {@code StrengthLandingPose}.
	 */
	private static void applyLanding(HumanoidModel<?> m, float k, float t) {
		float in = IronManFlightLook.LANDING_IN;
		float bounce = t > in && t < in + 3f ? Mth.sin((t - in) / 3f * Mth.PI) * 1.3f : 0f;
		float drop = 6.0f * k + bounce;
		float lean = 0.95f * k;
		float hipY = 12.0f + drop;
		float neckY = hipY - 12.0f * Mth.cos(lean);
		float neckZ = -12.0f * Mth.sin(lean);

		m.body.xRot = lean;
		m.body.yRot = Mth.lerp(k, m.body.yRot, 0.10f);
		m.body.y = neckY;
		m.body.z = neckZ;

		float look = t < 10f ? 0.55f : Mth.lerp(IronManFlightLook.smooth((t - 10f) / 3f), 0.55f, -0.3f);
		m.head.y = neckY;
		m.head.z = neckZ;
		m.head.xRot = Mth.lerp(k, m.head.xRot, look);
		m.head.yRot = Mth.lerp(k, m.head.yRot, 0.0f);
		m.head.zRot = 0.0f;
		m.hat.copyFrom(m.head);

		float shoulderY = neckY + 2.0f * Mth.cos(lean);
		float shoulderZ = neckZ + 2.0f * Mth.sin(lean);
		m.rightArm.y = Mth.lerp(k, m.rightArm.y, shoulderY);
		m.leftArm.y = Mth.lerp(k, m.leftArm.y, shoulderY);
		m.rightArm.z = Mth.lerp(k, m.rightArm.z, shoulderZ);
		m.leftArm.z = Mth.lerp(k, m.leftArm.z, shoulderZ);
		// right fist driven into the ground; left arm swept out and back for balance
		m.rightArm.xRot = Mth.lerp(k, m.rightArm.xRot, -0.12f);
		m.rightArm.yRot = Mth.lerp(k, m.rightArm.yRot, 0.0f);
		m.rightArm.zRot = Mth.lerp(k, m.rightArm.zRot, 0.08f);
		m.leftArm.xRot = Mth.lerp(k, m.leftArm.xRot, 0.35f);
		m.leftArm.yRot = Mth.lerp(k, m.leftArm.yRot, 0.0f);
		m.leftArm.zRot = Mth.lerp(k, m.leftArm.zRot, -0.85f);

		m.rightLeg.y = hipY;
		m.leftLeg.y = hipY;
		m.rightLeg.z = Mth.lerp(k, m.rightLeg.z, 0.8f);
		m.leftLeg.z = Mth.lerp(k, m.leftLeg.z, -0.8f);
		m.rightLeg.xRot = Mth.lerp(k, m.rightLeg.xRot, 1.047f);
		m.leftLeg.xRot = Mth.lerp(k, m.leftLeg.xRot, -0.85f);
		m.rightLeg.yRot = Mth.lerp(k, m.rightLeg.yRot, 0.0f);
		m.leftLeg.yRot = Mth.lerp(k, m.leftLeg.yRot, -0.1f);
		m.rightLeg.zRot = Mth.lerp(k, m.rightLeg.zRot, 0.06f);
		m.leftLeg.zRot = Mth.lerp(k, m.leftLeg.zRot, -0.1f);
	}
}
