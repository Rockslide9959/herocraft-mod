package com.projecthero.mod.client.flight;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.flight.DirectionalFlightModel;
import com.projecthero.mod.flight.DirectionalFlightModel.Tune;
import com.projecthero.mod.flight.FlightBoost;
import com.projecthero.mod.flight.FlightSpeeds;
import com.projecthero.mod.flight.PhysicsFlightModel;
import com.projecthero.mod.hero.data.ExperimentalState;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.kryptonian.Kryptonian;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.14.16: directional flight for <b>every</b> flight in the mod, local player only (explicit user request -- "make all
 * flights in the mod the new directional flight system", "fly backwards with S ... the same as green lantern flight").
 * The Green Lantern Ring Flight controller (v0.13.21) and the Kryptonian one (v0.14.8) folded into one, parameterised per
 * flight through {@link DirectionalFlightModel.Tune}. While any mod flight is engaged it replaces vanilla's
 * creative-flight travel step:
 * <ul>
 *   <li><b>W / S</b> fly forward / backward along the full 3D look vector (look up or down to climb or dive);</li>
 *   <li><b>A / D</b> slide sideways, <b>Space / Sneak</b> rise and sink straight up and down;</li>
 *   <li><b>no input</b> eases to a dead hover -- no gravity, no drift.</li>
 * </ul>
 * The velocity eases toward the wanted one from this class's own record of last tick's velocity (not
 * {@code getDeltaMovement()}, which vanilla's own creative Space/Sneak nudge has already been added to), so steering is
 * smooth. A big outside push (a knockback, a dash, the server launching the player) is adopted and carried for a moment
 * instead of fought.
 *
 * <p>The client moves itself and the server accepts the result, like every other client-simulated movement in this mod;
 * every flight's activation gesture, energy / stamina upkeep, landing rules and effects stay server-side and unchanged.
 *
 * <p>Not flights, so left alone: Earth Swim and Phase (vanilla's flight flags only to move through solid ground),
 * Light's held Sparkle dash (a scripted server drive), and every glide.
 */
public final class DirectionalFlight {
	private static Vec3 velocity;
	private static int pushTicks;
	/** Identity of the LocalPlayer the record above belongs to -- a new world / relog is a fresh player. */
	private static int playerIdentity;

	/** The server sent this player a velocity since the last travel step (see {@code DirectionalFlightMotionMixin}). */
	private static volatile boolean serverPushed;

	private DirectionalFlight() {
	}

	private static void reset() {
		velocity = null;
		pushTicks = 0;
	}

	/** True while a mod flight is driving the local player (its velocity record is live). */
	public static boolean engaged() {
		return velocity != null;
	}

	/** Called when a {@code ClientboundSetEntityMotionPacket} for the local player has been applied. */
	public static void onServerMotion() {
		serverPushed = true;
	}

	/** @return true if a flight moved the player this tick (vanilla's travel step must then be skipped). */
	public static boolean travel(LocalPlayer player) {
		boolean serverPush = serverPushed;
		serverPushed = false;
		int identity = System.identityHashCode(player);
		if (identity != playerIdentity) {
			playerIdentity = identity;
			reset();
		}
		Tune tune = player.getAbilities().flying && !player.isPassenger() && !player.isSpectator() && !player.isFallFlying()
				? tune(player) : null;
		if (tune == null) {
			reset();
			return false;
		}
		// (v0.17.7 round 3: the Mk III Hover Lock freeze went with the move -- the Hover Strike is a server-driven launch)
		// v0.16.5 Flight's Slipstream: a squadmate flying in its wake goes 50% faster, whatever flight they fly
		tune = com.projecthero.mod.client.mutation.FlightClient.drafting(player, tune);

		boolean sneak = player.input.shiftKeyDown;
		boolean jump = player.input.jumping;
		Vec3 current = player.getDeltaMovement();
		// vanilla's LocalPlayer.aiStep has already nudged the vertical velocity by +-flyingSpeed x 3 for Space / Sneak
		double vanillaNudge = ((jump ? 1 : 0) - (sneak ? 1 : 0)) * player.getAbilities().getFlyingSpeed() * 3.0;
		boolean pushedNow = false;
		if (velocity == null) {
			velocity = current;
			if (current.y < 0.28 && player.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false)
					&& !player.level().noCollision(player, player.getBoundingBox().expandTowards(0, -0.7, 0))) {
				velocity = new Vec3(current.x, 0.28, current.z); // v0.18.11: the jump is as good as over: the jets lift off, or touching the ground would end it
			}
		} else if (serverPush || tune.adoptPushes() && DirectionalFlightModel.outsidePush(velocity, current, vanillaNudge)) {
			// the server set this player's velocity this tick (a dash, a dive, a launch, a knockback) -- or something
			// else shoved it hard: go with it this tick exactly as vanilla would, then carry it for a moment
			velocity = DirectionalFlightModel.adoptedPush(current);
			pushTicks = tune.pushCarryTicks();
			pushedNow = true;
		}

		// v0.17.2 round 3: a held-key thrust (Shift+X) has Sneak down the whole time, and it must not sink him
		boolean thrust = tune.sneakBoosts() && tune.forcedForward() > 0.0;
		boolean boosting = tune.sneakBoosts() && sneak && (player.isSprinting() || thrust);
		float forward = player.input.forwardImpulse;
		float strafe = player.input.leftImpulse;
		// v0.17.2 round 4: the same for Big Chill's held Shift+R: he hangs in the air breathing, he does not sink
		int vertical = DirectionalFlightModel.verticalInput(jump, sneak,
				boosting || com.projecthero.mod.omnitrix.alien.bigchill.BigChillKit.breathing(player));

		Vec3 wanted = DirectionalFlightModel.wantedVelocity(player.getLookAngle(), player.getYRot(), forward, strafe,
				vertical, tune);
		boolean steering = DirectionalFlightModel.steering(forward, strafe, vertical, tune);
		boolean carrying = pushTicks > 0;
		if (carrying && !pushedNow) {
			pushTicks--;
		}
		// v0.16.2: Physics Flight (the , menu) -- momentum, throttle, dive / climb and banked turns instead of the eased
		// directional step; A / D belong to PhysicsFlight's yaw / roll there, so no strafe
		Vec3 next = pushedNow ? velocity
				: FlightSettings.physics()
						? PhysicsFlightModel.step(velocity, player.getLookAngle(), forward, vertical, tune, carrying)
						: DirectionalFlightModel.step(velocity, wanted, steering, tune, carrying);
		if (thrust && player.onGround() && next.y < 0.12) {
			next = new Vec3(next.x, 0.12, next.z); // off the ground: landing would end the flying bit under a key still held
		}

		next = edgeLimit(player, next);

		player.setDeltaMovement(next);
		player.move(MoverType.SELF, next);
		applyHoverFloor(player);
		// Entity.move zeroes whichever components collided, so this is the velocity that actually happened.
		velocity = player.getDeltaMovement();
		player.resetFallDistance();
		return true;
	}

	/** v0.18.2: a fast flier eases down at the edge of the loaded chunks ({@link DirectionalFlightModel#edgeLimit}). */
	public static Vec3 edgeLimit(LocalPlayer player, Vec3 v) {
		return v.length() <= DirectionalFlightModel.EDGE_FROM ? v : DirectionalFlightModel.edgeLimit(v, clearAhead(player, v.normalize()));
	}

	/** The engaged flight's numbers this tick, or null if no mod flight is engaged (vanilla / creative flight). */
	private static Tune tune(LocalPlayer player) {
		if (com.projecthero.mod.hero.power.p18.DensityManipulationHandlers.phasing(player) && !com.projecthero.mod.flight.PhaseFlight.active(player)
				|| com.projecthero.mod.hero.power.p05.GeokinesisHandlers.earthSwimming(player)
				|| resource(player, "power_15_invisibility_light_manipulation/sparkling") > 0.5f) {
			return null;
		}
		boolean sprint = player.isSprinting();
		float flyingSpeed = player.getAbilities().getFlyingSpeed();

		boolean boost = FlightBoost.on(player);

		// v0.18.2 (user): cruise / sprint / boost for every flight come from FlightSpeeds (and FlightSpeeds#of follows this order)
		if (player.getAttachedOrElse(ModAttachments.GREEN_LANTERN_FLYING, false)) {
			return DirectionalFlightModel.greenLantern(FlightSpeeds.GREEN_LANTERN.bps(sprint, boost), boost);
		}
		if (com.projecthero.mod.beastboy.BeastBoy.isFlying(player)) {
			FlightSpeeds wings = FlightSpeeds.beastBoy(com.projecthero.mod.beastboy.BeastBoy.form(player));
			return DirectionalFlightModel.kryptonian(wings == null ? 0.0 : wings.bps(sprint, boost));
		}
		if (Kryptonian.isFlying(player)) {
			return DirectionalFlightModel.kryptonian(FlightSpeeds.KRYPTONIAN.bps(sprint, boost));
		}
		if (com.projecthero.mod.viltrumitepower.ViltrumitePower.isFlying(player)) { // v0.18.11: faster with Momentum
			double k = sprint ? 1 + (com.projecthero.mod.viltrumitepower.VpTable.MOMENTUM_SPEED - 1) * com.projecthero.mod.viltrumitepower.ViltrumitePower.momentum(player) / 100 : 1;
			return DirectionalFlightModel.kryptonian(FlightSpeeds.VILTRUMITE.bps(sprint, boost) * k);
		}
		if (com.projecthero.mod.doomarmour.DoomArmour.flying(player)) {
			return DirectionalFlightModel.kryptonian(FlightSpeeds.DOOM_ARMOUR.bps(sprint, boost)); // v0.18.11
		}
		if (com.projecthero.mod.doctorfate.DoctorFate.isFlying(player)) {
			return DirectionalFlightModel.kryptonian(FlightSpeeds.DOCTOR_FATE.bps(sprint, boost));
		}
		if (com.projecthero.mod.vision.Vision.isFlying(player)) {
			return DirectionalFlightModel.kryptonian(FlightSpeeds.VISION.bps(sprint, boost));
		}
		if (com.projecthero.mod.rogue.Rogue.isFlying(player)) {
			return com.projecthero.mod.rogue.RogueMoves.carriesHerself(player) ? null : DirectionalFlightModel.kryptonian(FlightSpeeds.ROGUE.bps(sprint, boost));
		}
		if (com.projecthero.mod.adamwarlock.AdamWarlock.isFlying(player)) {
			return DirectionalFlightModel.kryptonian(FlightSpeeds.ADAM_WARLOCK.bps(sprint, boost));
		}
		if (com.projecthero.mod.asta.Asta.isFlying(player)) { // v0.18.7
			return DirectionalFlightModel.kryptonian(FlightSpeeds.asta(player).bps(sprint, boost));
		}
		if (com.projecthero.mod.saiyan.Saiyan.isFlying(player)) {
			double beam = com.projecthero.mod.saiyan.kit.SaiyanKit.beamSlowed(player) ? com.projecthero.mod.saiyan.kit.SaiyanKitConfig.BEAM_MOVE : 1.0; // v0.18.7: 70% in a beam
			return DirectionalFlightModel.kryptonian(FlightSpeeds.saiyan(com.projecthero.mod.saiyan.Saiyan.form(player)).bps(sprint, boost) * beam);
		}
		if (com.projecthero.mod.starfire.Starfire.isFlying(player)) {
			// Joy up to x1.4, Fury down to x0.7
			return DirectionalFlightModel.kryptonian(FlightSpeeds.STARFIRE.bps(sprint, boost) * com.projecthero.mod.starfire.Starfire.flightSpeedMult(player));
		}
		// v0.17.3: Raven -- meditating floats her perfectly still
		if (com.projecthero.mod.raven.Raven.meditating(player)) {
			return com.projecthero.mod.client.raven.RavenClient.still();
		}
		if (com.projecthero.mod.raven.Raven.isFlying(player)) {
			return DirectionalFlightModel.kryptonian(FlightSpeeds.RAVEN.bps(sprint, boost));
		}
		if (com.projecthero.mod.sentry.Sentry.selfFlying(player)) { // (the takeover drives the body itself)
			return DirectionalFlightModel.kryptonian(FlightSpeeds.SENTRY.bps(sprint, boost));
		}
		if (com.projecthero.mod.shazam.Shazam.isFlying(player)) {
			// v0.17.7: X while flying -- Mercury Burst, x1.6 for 2 s
			return DirectionalFlightModel.kryptonian(FlightSpeeds.SHAZAM.bps(sprint, boost,
					com.projecthero.mod.shazam.ShazamMoves.boosting(player) ? com.projecthero.mod.shazam.ShazamConfig.BURST_SPEED : 1.0));
		}
		if (com.projecthero.mod.undead.UndeadFlight.isFlying(player)) {
			return DirectionalFlightModel.kryptonian((com.projecthero.mod.undead.UndeadFlight.justHead(player) ? FlightSpeeds.UNDEAD_HEAD : FlightSpeeds.UNDEAD)
					.bps(sprint, boost));
		}
		if (com.projecthero.mod.nova.Nova.isFlying(player)) {
			return DirectionalFlightModel.nova(FlightSpeeds.NOVA.bps(sprint, boost));
		}
		if (com.projecthero.mod.falcon.Falcon.flying(player)) {
			return com.projecthero.mod.falcon.FalconFlight.tune(FlightSpeeds.FALCON.bps(sprint, boost));
		}
		// v0.17.1: the Silver Surfer's board; Shift+X Light-Speed is a forced 150 b/s for 3 s
		if (com.projecthero.mod.silversurfer.SilverSurfer.surfing(player)) {
			return com.projecthero.mod.silversurfer.SilverSurferFlight.tune(FlightSpeeds.SILVER_SURFER.bps(sprint, boost),
					com.projecthero.mod.silversurfer.SilverSurfer.lightSpeed(player));
		}
		if (com.projecthero.mod.cyborg.Cyborg.flying(player)) {
			return DirectionalFlightModel.at(flyingSpeed, FlightSpeeds.CYBORG.bps(sprint, boost));
		}
		if (com.projecthero.mod.bluebeetle.BlueBeetle.flying(player)) {
			return DirectionalFlightModel.at(flyingSpeed, FlightSpeeds.BLUE_BEETLE.bps(sprint, boost));
		}
		// v0.17.2 round 3: Buzzshock's and Feedback's held Shift+X (creative too: the keys are the flight there as well)
		if (com.projecthero.mod.omnitrix.alien.buzzshock.BuzzshockKit.holdFlying(player)) {
			return DirectionalFlightModel.heldThrust(flyingSpeed, sprint, DirectionalFlightModel.BUZZSHOCK_THRUST_BPS,
					DirectionalFlightModel.BUZZSHOCK_SPRINT_BPS);
		}
		if (com.projecthero.mod.omnitrix.alien.feedback.FeedbackKit.holdFlying(player)) {
			return DirectionalFlightModel.heldThrust(flyingSpeed, sprint, DirectionalFlightModel.FEEDBACK_THRUST_BPS,
					DirectionalFlightModel.FEEDBACK_SPRINT_BPS);
		}
		// v0.17.2 round 4: Jetray's held Shift+X -- the charge's slow drift (Sneak must not sink him), then 200 b/s
		if (com.projecthero.mod.omnitrix.alien.jetray.JetrayKit.supersonic(player)) {
			return DirectionalFlightModel.jetraySupersonic(clearAhead(player, player.getLookAngle()));
		}
		if (com.projecthero.mod.omnitrix.alien.jetray.JetrayKit.supersonicCharging(player)) {
			return DirectionalFlightModel.heldThrust(flyingSpeed, false, DirectionalFlightModel.JETRAY_CHARGE_BPS, DirectionalFlightModel.JETRAY_CHARGE_BPS);
		}
		if (!player.getAbilities().instabuild) {
			FlightSpeeds winged = FlightSpeeds.winged(player); // Hawk Moth, Ryuko's dragon, Queen Bee's copter, the flying aliens
			if (winged != null) {
				double bps = switch (winged) {
					// Wet Wings: 30% slower in the rain
					case STINKFLY -> winged.bps(sprint, boost) * com.projecthero.mod.omnitrix.alien.stinkfly.StinkflyKit.flightFactor(player);
					case JETRAY -> winged.bps(sprint, boost,
							com.projecthero.mod.omnitrix.alien.jetray.JetrayKit.streamlined(player) ? DirectionalFlightModel.JETRAY_STREAMLINE_MULT : 1.0);
					default -> winged.bps(sprint, boost);
				};
				return DirectionalFlightModel.at(flyingSpeed, bps);
			}
		}
		// Iron Man suit flight (double-tap jump, Mark 1 timed flight, supersonic burst)
		if (player.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false)) {
			String lent = com.projecthero.mod.ironman.entity.LentFlight.suitId(player);
			if (lent != null && IronManSuits.byId(lent) != null) { // v0.18.11: a squad mate's suit cruises, nothing faster
				IronManSuit s = IronManSuits.byId(lent);
				return DirectionalFlightModel.ironManSuit(s.flightSpeed(), s.flightAcceleration(), s.maxFlightSpeedMps(),
						com.projecthero.mod.ironman.entity.LentFlight.cruise(s), false, false, 1.0);
			}
			IronManSuit suit = player.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof IronManArmorItem piece
					? IronManSuits.byId(piece.suitId()) : com.projecthero.mod.ironman.suit.SuitParts.jetSuit(player);
			TonyStarkState ts = player.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
			boolean supersonic = ts != null && ts.supersonicUntil > player.level().getGameTime();
			// v0.14.26: boots alone can lift you but not sprint-fly -- sprint flight needs the chestplate too
			if (!(player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof IronManArmorItem)) {
				sprint = false;
			}
			if (suit == null) {
				return DirectionalFlightModel.ironMan(1.0f, 0.08f, 0.0, sprint, supersonic);
			}
			// v0.17.7 round 2 (user) Mk IV Hydro: flying underwater is its swimming -- 15 b/s cruise, 35 sprinting, 55 with the Hydro
			// Boost (double-tap sprint while sprint-flying underwater; client.ironman.IronManMk4HydroClient)
			if (com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.SUIT.equals(suit.id()) && player.isInWater()) {
				boolean waterSprint = sprint && suit.sprintFlight();
				return com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.waterFlightTune(suit, waterSprint,
						waterSprint && com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.waterBoosting(player)).slowed(com.projecthero.mod.ironman.PartDamage.legs(player));
			}
			// the short bursts (the old supersonic boost x2, the Mk III Jet Boost x1.8) never stack on the flight boost
			long now = player.level().getGameTime();
			boolean suitSprint = sprint && suit.sprintFlight();
			double burst = com.projecthero.mod.ironman.ability.IronManFlares.boosting(ts, suit.id(), now) ? com.projecthero.mod.ironman.ability.IronManFlares.BOOST_SPEED_MULTIPLIER
					: com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.flightBoostMultiplier(ts, suit.id(), now);
			double cruise = suit.flightCruiseFor(suitSprint);
			FlightSpeeds speeds = FlightSpeeds.ironMan(suit.id());
			double k = speeds == null || cruise <= 0.0 ? burst : speeds.bps(suitSprint, boost, burst) / cruise;
			// a broken Hulkbuster leg's boot jet: x0.7, x0.45 with both; the Mk VIII above y 200: x1.2
			k *= com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates.flightFactor(player); // v0.18.11: 1 unless a Hulkbuster V2 has lost a leg
			k *= com.projecthero.mod.ironman.HulkbusterParts.flightFactor(player) * com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.altitudeMultiplier(player);
			k *= com.projecthero.mod.ironman.PartDamage.legs(player); // v0.18.12 (user): damaged legs fly slower, up to 30%
			k *= com.projecthero.mod.ironman.extremis.Extremis.flight(player, suit.id()); // v0.18.11: the Mk XVI with the virus
			k *= com.projecthero.mod.omnitrix.alien.upgrade.UpgradeSuits.flight(player); // v0.18.11: 1 unless Ben 10's Upgrade is in the suit
			if (com.projecthero.mod.ironman.ability.era1.EraFourBleedingEdge.boosting(ts, suit.id())) {
				k *= 2.0; // v0.18.11: the Booster Pack
			} else if (com.projecthero.mod.ironman.ability.era1.EraFourModelPrime.form(ts, suit.id()) == com.projecthero.mod.ironman.ability.era1.EraFourModelPrime.SPACE) {
				k *= com.projecthero.mod.ironman.ability.era1.EraFourModelPrime.SPACE_FLIGHT;
			}
			// v0.18.11 (user): mid-call on the boots alone: about half as fast, quicker with each gauntlet
			float loose = com.projecthero.mod.ironman.suit.MicroRepeaterCall.unsteady(player);
			DirectionalFlightModel.Tune whole = DirectionalFlightModel.ironManSuit(suit.flightSpeed(), suit.flightAcceleration(),
					suit.maxFlightSpeedMps(), cruise, suitSprint, supersonic, k);
			return loose <= 0f ? whole : whole.slowed(1.0 - 0.45 * loose);
		}
		if (player.getAttachedOrElse(ModAttachments.REPULSOR_BOOTS_FLYING, false)) {
			return DirectionalFlightModel.repulsorBoots(false); // v0.14.26: boots only -- no sprint flight
		}
		// v0.17.7 Thor x Super Soldier: flying with a lent Mjolnir / Stormbreaker; X in flight is a x1.5 burst for 2.5 s
		if (com.projecthero.mod.worthy.WorthyFlight.isFlying(player)) {
			return DirectionalFlightModel.at(flyingSpeed, FlightSpeeds.WORTHY.bps(sprint, boost, com.projecthero.mod.worthy.WorthyFlight.burst(player)));
		}
		// Thor's flight
		if (player.getAttachedOrElse(ModAttachments.FLYING, false)) {
			return DirectionalFlightModel.at(flyingSpeed, FlightSpeeds.THOR.bps(sprint, boost));
		}
		// Max Steel Turbo Flight
		if (player.getAttachedOrElse(ModAttachments.MAX_STEEL_FLYING, false)) {
			return DirectionalFlightModel.at(flyingSpeed, FlightSpeeds.MAX_STEEL.bps(sprint, boost));
		}
		// the experimental hero flights: the Flight power, Wind / Telekinetic / Magnetic flight, rock / fire / ice / water flight
		ExperimentalState st = player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		if (player.getAttachedOrElse(ModAttachments.HERO_FLYING, false)) {
			if (st != null && st.ownedPowers.contains("power_03_flight")) {
				return com.projecthero.mod.client.mutation.FlightClient.tune(player, sprint, boost);
			}
			return DirectionalFlightModel.at(flyingSpeed, FlightSpeeds.MUTATION.bps(sprint, boost));
		}
		// Magnetic hover over metal
		if (resource(player, "power_26_magnetic_manipulation/hover_src") > 0.5f) {
			return DirectionalFlightModel.vanilla(flyingSpeed, sprint);
		}
		return null;
	}

	/**
	 * v0.17.2 round 4: blocks of loaded chunks along {@code look}, up to {@link DirectionalFlightModel#SUPERSONIC_LOOK} (a chunk this client has,
	 * the server has too). Sampled every 4 blocks. In a fresh world this is what really sets his speed: he flies as fast as chunks
	 * generate and arrive (about 30 b/s at render distance 8 in the test run), and 200 over ground already generated or over the build limit.
	 */
	private static double clearAhead(LocalPlayer player, Vec3 look) {
		if (player.getY() > player.level().getMaxBuildHeight() + 2.0 && look.y >= -0.05) {
			return DirectionalFlightModel.SUPERSONIC_LOOK; // over the build limit nothing unloaded can be in his way
		}
		for (double d = 0.0; d < DirectionalFlightModel.SUPERSONIC_LOOK; d += 4.0) {
			int cx = net.minecraft.core.SectionPos.blockToSectionCoord(player.getX() + look.x * d);
			int cz = net.minecraft.core.SectionPos.blockToSectionCoord(player.getZ() + look.z * d);
			// (hasChunk alone answers true on the client: a chunk not there yet is the empty placeholder)
			if (!player.level().hasChunk(cx, cz) || player.level().getChunk(cx, cz) instanceof net.minecraft.world.level.chunk.EmptyLevelChunk) {
				return d;
			}
		}
		return DirectionalFlightModel.SUPERSONIC_LOOK;
	}

	/**
	 * v0.14.27: during a Mark 1 flight burst the wearer can't sink lower than the suit's hover floor (0.5 blocks) above
	 * the ground -- lift them back up and stop any further sinking.
	 */
	private static void applyHoverFloor(LocalPlayer player) {
		if (!player.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false)) {
			return;
		}
		TonyStarkState ts = player.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		if (ts == null || ts.timedFlightUntil <= player.level().getGameTime()) {
			return;
		}
		IronManSuit suit = player.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof IronManArmorItem piece
				? IronManSuits.byId(piece.suitId()) : com.projecthero.mod.ironman.suit.SuitParts.jetSuit(player);
		if (suit == null || suit.hoverFloor() <= 0.0) {
			return;
		}
		double floorY = DirectionalFlightModel.hoverFloorY(player.level(), player.position(), suit.hoverFloor());
		if (player.getY() < floorY) {
			player.setPos(player.getX(), floorY, player.getZ());
			Vec3 v = player.getDeltaMovement();
			if (v.y < 0) {
				player.setDeltaMovement(v.x, 0, v.z);
			}
		}
	}

	private static float resource(LocalPlayer player, String key) {
		ExperimentalState st = player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null ? 0.0f : st.resources.getOrDefault(key, 0.0f);
	}
}
