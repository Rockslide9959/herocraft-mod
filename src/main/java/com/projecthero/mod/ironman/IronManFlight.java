package com.projecthero.mod.ironman;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.minecraft.server.level.ServerPlayer;

/**
 * Iron Man repulsor flight. Same input as Thor's flight -- a double-tap of the vanilla jump key --
 * but only while wearing a valid, powered Iron Man suit with boots, and it drains suit energy rather
 * than Storm Energy. Ends on landing or at zero energy. Server-authoritative; the client only
 * requests the toggle.
 */
public final class IronManFlight {
	private IronManFlight() {
	}

	public static boolean isFlying(ServerPlayer player) {
		return player.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false);
	}

	/** Called on the double-tap-jump request. Validates suit + power + energy before taking off. */
	public static void toggle(ServerPlayer player) {
		if (com.projecthero.mod.ironman.entity.PetFlight.toggle(player)) {
			return; // v0.18.11: in the saddle of a mount in a suit
		}
		if (com.projecthero.mod.ironman.entity.LentFlight.toggle(player)) {
			return; // v0.18.11: in a squad mate's suit
		}
		if (isFlying(player)) {
			// landing early cancels a Mark 1 timed burst too -- and puts it on its 13 s cooldown
			if (com.projecthero.mod.ironman.suit.MicroRepeaterCall.justCaught(player)) {
				player.onUpdateAbilities(); // v0.18.11: they meant to start it, and the call was a moment quicker
				return;
			}
			com.projecthero.mod.ironman.ability.IronManAbilities.endTimedFlight(player, IronManArmor.wornSuitId(player));
			setFlying(player, false);
			return;
		}
		if (!IronManArmor.canOperate(player)) {
			return;
		}
		if (com.projecthero.mod.ultron.contagion.SuitHijack.blocksFlight(player)) {
			return; // v0.16.1: the suit is locked by Ultron
		}
		// v0.14.27: no take-off until the suit-up has built every piece on
		// v0.17.7: a Micro-Repeaters call can take off once its boots and gauntlets are on
		if (!com.projecthero.mod.ironman.suit.MicroRepeaterCall.flightOnline(player)
				&& com.projecthero.mod.ironman.suit.IronManSuitUpManager.blockedWhileAssembling(player, true)) {
			return;
		}
		String suitId = com.projecthero.mod.ironman.suit.SuitParts.jets(player); // v0.18.11: a boot and a gauntlet of a suit on its way are enough
		if (suitId == null) {
			return;
		}
		IronManSuit suit = IronManSuits.byId(suitId);
		if (suit != null && !suit.manualFlight()) {
			// Mark 1 ("changes 13"): no double-tap-jump repulsor flight -- it flies only via its own
			// timed-flight ability, which calls setFlying() directly and bypasses this path.
			return; // v0.16.7 (user): silently -- no "can't fly" text above the hotbar (Mk I / Mk II)
		}
		if (suit != null && suit.altitudeCeiling() > 0.0 && player.getY() >= suit.altitudeCeiling()) {
			return; // Mark 2's altitude ceiling -- systems frozen, no taking off from up here either
		}
		if (com.projecthero.mod.ironman.nanite.Nanites.empty(player, suitId)) {
			com.projecthero.mod.ironman.nanite.Nanites.say(player, "empty"); // v0.18.11 Era IV: no boots left to fly on
			return;
		}
		if (IronManEnergy.brownedOut(player, suitId)) {
			// v0.16.7 (user) Era I: a browned-out reactor cannot lift the suit
			player.displayClientMessage(net.minecraft.network.chat.Component
					.translatable("message.projecthero.ironman.era1.brownout"), true);
			return;
		}
		if (!IronManEnergy.has(player, suitId, 1.0f)) {
			player.displayClientMessage(net.minecraft.network.chat.Component
					.translatable("message.projecthero.ironman.no_energy"), true);
			return;
		}
		setFlying(player, true);
	}

	/** v0.18.11: those a called suit caught in Creative: they fly its flight on Creative's own, until they land or stop. */
	private static final java.util.Set<java.util.UUID> CREATIVE = new java.util.HashSet<>();

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		CREATIVE.clear();
	}

	/** v0.18.11 (user): the boots and gauntlets of a suit on its way have reached somebody in mid-air: they fly, in Creative too. */
	public static void caught(ServerPlayer player) {
		setFlying(player, true);
		if (isFlying(player) && player.getAbilities().instabuild) {
			CREATIVE.add(player.getUUID());
			player.getAbilities().flying = true;
			player.onUpdateAbilities();
			player.resetFallDistance();
		}
	}

	public static void setFlying(ServerPlayer player, boolean flying) {
		flying &= !com.projecthero.mod.dampener.PowersOff.grounded(player); // v0.18.11: no jets near a Power Dampener
		boolean was = isFlying(player);
		player.setAttached(ModAttachments.IRON_MAN_FLYING, flying);
		if (flying) {
			if (!was) {
				com.projecthero.mod.flight.FlightLanding.started(player, com.projecthero.mod.flight.FlightLanding.IRON_MAN);
				IronManGround.started(player);
				com.projecthero.mod.ironman.suit.MicroRepeaterCall.flew(player);
			}
			IronManLandingSlam.reset(player); // v0.14.27: fresh motion history for the landing slam
			IronManFaceplate.autoClose(player); // v0.15.3: taking off seals the visor
		} else {
			com.projecthero.mod.flight.FlightLanding.ended(player, com.projecthero.mod.flight.FlightLanding.IRON_MAN);
			IronManGround.ended(player);
		}
		if (!flying) {
			CREATIVE.remove(player.getUUID());
		}
		if (player.getAbilities().instabuild) {
			return;
		}
		player.getAbilities().mayfly = flying;
		player.getAbilities().flying = flying;
		player.onUpdateAbilities();
		player.resetFallDistance();
		// v0.14.21: no server sound here any more -- every client plays the take-off burst / landing / power-down itself
		// (client.IronManFlightFxClient) off the synced IRON_MAN_FLYING flag, so it would only double up.
	}

	/**
	 * Touched down: the landing slam / landing pose for a hard touchdown, the Mark 1 burst ends, the flight flag drops (every
	 * client cuts the thrusters and plays the landing off that flag). Shared by {@link #tick} and the
	 * {@code flight.FlightTouchdown} backstop.
	 */
	public static void land(ServerPlayer player) {
		if (!isFlying(player)) {
			return;
		}
		if (com.projecthero.mod.ironman.entity.LentFlight.suitId(player) != null) {
			setFlying(player, false); // v0.18.11: a lent suit only lands, no slam
			return;
		}
		IronManLandingSlam.onLanded(player); // v0.14.27: flew into the ground hard -> slam the area
		String suitId = IronManArmor.wornSuitId(player);
		if (suitId != null) {
			com.projecthero.mod.ironman.ability.IronManAbilities.endTimedFlight(player, suitId);
		}
		setFlying(player, false);
	}

	/** Per-tick while flying: drain energy and end conditions (the thruster FX are client-side since v0.14.21). */
	public static void tick(ServerPlayer player) {
		if (!isFlying(player) || com.projecthero.mod.ironman.entity.LentFlight.suitId(player) != null) { // v0.18.11: a lent suit flies itself (LentFlight)
			return;
		}
		if (player.getAbilities().instabuild) {
			if (!CREATIVE.contains(player.getUUID()) || !player.getAbilities().flying || com.projecthero.mod.ironman.suit.SuitParts.jets(player) == null) {
				setFlying(player, false);
			}
			return;
		}
		if (CREATIVE.remove(player.getUUID())) {
			setFlying(player, true); // out of Creative in mid-air: the suit goes on carrying them
		}
		String suitId = com.projecthero.mod.ironman.suit.SuitParts.jets(player);
		IronManSuit suit = suitId == null ? null : IronManSuits.byId(suitId);
		if (suit == null || !IronManArmor.canOperate(player)
				|| com.projecthero.mod.ironman.nanite.Nanites.empty(player, suitId)) {
			setFlying(player, false);
			return;
		}
		// Mark 1's "20 seconds of flight" (X) is paid for up front (an activation cost) and guaranteed to
		// stay airborne for its whole duration regardless of energy (v0.15.19: except that touching down
		// past the take-off grace lands it like any other flight -- see below), and it force-lands the
		// instant the timer runs out. v0.11.12, explicit user request: it now ALSO
		// drains TIMED_FLIGHT_DRAIN_PER_SECOND on top of that activation cost -- unlike the guarantee
		// above, running dry mid-burst does force an early landing (see below).
		// "changes 17": a supersonic burst ends after 20 s (or an early re-press) -> start its cooldown.
		long supersonicUntil = TonyStark.state(player).supersonicUntil;
		if (supersonicUntil != 0L && player.level().getGameTime() >= supersonicUntil) {
			com.projecthero.mod.ironman.ability.IronManAbilities.endSupersonic(player, suitId);
		}
		double supersonicCap = com.projecthero.mod.ironman.ability.IronManAbilities.supersonicSpeedCap(player);
		boolean supersonic = supersonicCap > 0.0;

		long timedFlightUntil = TonyStark.state(player).timedFlightUntil;
		boolean timedBurst = timedFlightUntil > 0L;
		// v0.15.19, explicit user request ("when players touch the floor they stop flying"): touching down ends the flight
		// on every mark, the Mark 1's timed burst too, exactly as the double-tap toggle would. v0.18.11 (user: "if the user
		// touches the ground at all the iron man flight should stop"): any contact once they have lifted off (IronManGround).
		if (IronManGround.touched(player)) {
			land(player);
			return;
		}
		if (timedBurst) {
			if (player.level().getGameTime() >= timedFlightUntil) {
				com.projecthero.mod.ironman.ability.IronManAbilities.endTimedFlight(player, suitId);
				setFlying(player, false);
				return;
			}
			if (!IronManEnergy.spend(player, suitId,
					suit.flatFlightDrainPerSecond() / 20f)) { // v0.15.3: the flat 3/s every flight pays
				com.projecthero.mod.ironman.ability.IronManAbilities.endTimedFlight(player, suitId);
				setFlying(player, false);
				player.displayClientMessage(net.minecraft.network.chat.Component
						.translatable("message.projecthero.ironman.no_energy"), true);
				return;
			}
		} else {
			// "changes 18": tiered flight energy cost -- hover 10/s, walk-flight 20/s, sprint-flight 30/s,
			// supersonic 45/s -- each scaled by this mark's flightDrainMultiplier.
			if (!IronManEnergy.spend(player, suitId, flightCostPerTick(player, suit, supersonic))) {
				if (supersonic) {
					com.projecthero.mod.ironman.ability.IronManAbilities.endSupersonic(player, suitId);
				}
				setFlying(player, false);
				player.displayClientMessage(net.minecraft.network.chat.Component
						.translatable("message.projecthero.ironman.no_energy"), true);
				return;
			}
		}
		player.getAbilities().flying = true;
		IronManLandingSlam.recordFlightTick(player);
		// v0.14.16: the movement itself -- the mark's speed / pick-up, the "changes 16" speed ceiling and the supersonic
		// drive along the look -- is the client's directional flight now (client.flight.DirectionalFlight, numbers in
		// flight.DirectionalFlightModel#ironMan), W / S forward / back along the look like every other flight. The old
		// server-side forward assist and clamp pushed motion packets every tick, which would only fight it.
		// v0.14.21 flight revamp: no server particles. The old feet-centre FLAME / END_ROD spam (and the supersonic CLOUD
		// puff) is replaced by client-side thruster jets at the real palm / boot positions, the vapour cone and the
		// shockwave, drawn by every client for every flier it can see (client.IronManFlightFxClient, numbers in
		// IronManFlightLook) -- they track the rendered limbs, which server particles never could.
	}

	// "changes 18": tiered per-second flight energy costs (converted to per-tick), before the per-mark
	// flightDrainMultiplier. Hovering = holding position with no movement input; walk-flight = moving;
	// sprint-flight = sprinting; supersonic = the Mark 7 burst.
	private static final float HOVER_COST_PER_TICK = 10.0f / 20f;
	private static final float WALK_FLIGHT_COST_PER_TICK = 20.0f / 20f;
	private static final float SPRINT_FLIGHT_COST_PER_TICK = 30.0f / 20f;
	private static final float SUPERSONIC_COST_PER_TICK = 45.0f / 20f;

	private static float flightCostPerTick(ServerPlayer player, IronManSuit suit, boolean supersonic) {
		if (suit.flatFlightDrainPerSecond() > 0f) {
			return suit.flatFlightDrainPerSecond() / 20f; // v0.15.3: every mark 3/s (IronManSuit.DEFAULT_FLIGHT_DRAIN_PER_SECOND)
		}
		float base;
		if (supersonic) {
			base = SUPERSONIC_COST_PER_TICK;
		} else if (player.isSprinting() && player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getItem()
				instanceof com.projecthero.mod.ironman.item.IronManArmorItem) { // v0.14.26: boots alone never sprint-fly
			base = SPRINT_FLIGHT_COST_PER_TICK;
		} else if (player.zza != 0f || player.xxa != 0f) {
			base = WALK_FLIGHT_COST_PER_TICK;
		} else {
			base = HOVER_COST_PER_TICK;
		}
		return base * suit.flightDrainMultiplier();
	}

	public static void clearStale(ServerPlayer player) {
		if (isFlying(player) || player.getAbilities().instabuild || !player.getAbilities().mayfly) {
			return;
		}
		// a leftover mayfly with our flag off (relog mid-flight) -- resync, but only if no other
		// flight system (Thor / experimental) is currently the owner of that ability bit.
		if (!player.getAttachedOrElse(ModAttachments.FLYING, false)
				&& !player.getAttachedOrElse(ModAttachments.HERO_FLYING, false)) {
			player.getAbilities().mayfly = false;
			player.getAbilities().flying = false;
			player.onUpdateAbilities();
		}
	}
}
