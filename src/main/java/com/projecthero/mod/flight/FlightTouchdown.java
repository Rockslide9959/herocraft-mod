package com.projecthero.mod.flight;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;

import com.projecthero.mod.attachment.ModAttachments;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.17.7 (user: "when player flies into the ground they should stop flying"): the backstop for the shared landing rule.
 * Every hero flight already ends itself on touchdown through {@link FlightLanding} in its own tick, with its own landing
 * pose, sounds and cleanup. This catches any flier that is still flying after it has been standing on the ground for
 * {@link #STUCK_TICKS} ticks in a row, whatever kept it up (a missed check, a flag the client and the server disagree on,
 * a flight added later without the rule). It then ends that flight through the system's own landing / toggle-off path.
 *
 * <p>The same test as everywhere else: on the ground (the client's own claim on the server), not rising
 * ({@link FlightLanding#descending}), past the {@link FlightLanding#LIFTOFF_GRACE_TICKS} take-off grace counted from the
 * first tick this class saw the flight. So hovering just above the ground, skimming over it without touching, taking off
 * from it and rising off it never end a flight. Creative / spectator flight, riding, swimming and elytra gliding are never
 * touched. Flights with deliberate exceptions keep them: Raven's meditation float, the Silver Surfer at Light-Speed, Doctor
 * Fate possessed, the held-key thrusts (Buzzshock / Feedback / Jetray) and Sentry (whose dash skims the ground) are not
 * registered, or are excluded by their predicate.
 *
 * <p>Static scratch state keyed by player UUID only (no worlds or entities); cleared on disconnect and by
 * {@code diagnostics.ServerStateReset}.
 */
public final class FlightTouchdown {
	/** Ticks a flier must stand on the ground, still flying, before the backstop lands it (the systems' own checks go first). */
	public static final int STUCK_TICKS = 3;

	private record Flight(String id, Predicate<ServerPlayer> flying, Consumer<ServerPlayer> land) {
	}

	private static final List<Flight> FLIGHTS = new ArrayList<>();
	/** Per player, per flight: the game time the flight was first seen. */
	private static final Map<UUID, Map<String, Long>> SEEN = new ConcurrentHashMap<>();
	/** Per player: consecutive ticks on the ground while some registered flight is still on. */
	private static final Map<UUID, Integer> GROUNDED = new ConcurrentHashMap<>();

	private FlightTouchdown() {
	}

	/** Registers a flight: while {@code flying} holds and the player has touched down, {@code land} ends it. */
	public static void register(String id, Predicate<ServerPlayer> flying, Consumer<ServerPlayer> land) {
		FLIGHTS.add(new Flight(id, flying, land));
	}

	public static void initialize() {
		registerAll();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				tick(p);
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.getPlayer().getUUID()));
	}

	private static void registerAll() {
		register("iron_man", com.projecthero.mod.ironman.IronManFlight::isFlying, com.projecthero.mod.ironman.IronManFlight::land);
		register("repulsor_boots", com.projecthero.mod.ironman.RepulsorBoots::isFlying,
				p -> com.projecthero.mod.ironman.RepulsorBoots.setFlying(p, false));
		register("kryptonian", com.projecthero.mod.kryptonian.Kryptonian::isFlying,
				p -> com.projecthero.mod.kryptonian.KryptonianFlight.stop(p, false));
		register("viltrumite", com.projecthero.mod.viltrumitepower.ViltrumitePower::isFlying, com.projecthero.mod.viltrumitepower.VpFlight::stop); // v0.18.11
		register("thor", com.projecthero.mod.power.ThorPowers::isFlying, com.projecthero.mod.power.ThorPowers::landFlight);
		register("worthy", com.projecthero.mod.worthy.WorthyFlight::isFlying, com.projecthero.mod.worthy.WorthyFlight::stop);
		register("green_lantern", p -> p.getAttachedOrElse(ModAttachments.GREEN_LANTERN_FLYING, false),
				p -> com.projecthero.mod.greenlantern.GreenLanternFlight.forceStop(p, false));
		register("max_steel", p -> p.getAttachedOrElse(ModAttachments.MAX_STEEL_FLYING, false),
				p -> com.projecthero.mod.maxsteel.MaxSteelModes.exitToBase(p, true));
		register("nova", com.projecthero.mod.nova.Nova::isFlying, p -> com.projecthero.mod.nova.NovaFlight.stop(p, false));
		register("shazam", com.projecthero.mod.shazam.Shazam::isFlying, com.projecthero.mod.shazam.ShazamFlight::stop);
		register("saiyan", com.projecthero.mod.saiyan.Saiyan::isFlying, com.projecthero.mod.saiyan.SaiyanFlight::stop);
		register("starfire", com.projecthero.mod.starfire.Starfire::isFlying, com.projecthero.mod.starfire.StarfireFlight::stop);
		register("vision", com.projecthero.mod.vision.Vision::isFlying, com.projecthero.mod.vision.VisionFlight::stop);
		register("rogue", com.projecthero.mod.rogue.Rogue::isFlying, com.projecthero.mod.rogue.RogueFlight::stop); // v0.18.2: Rogue
		register("adam_warlock", com.projecthero.mod.adamwarlock.AdamWarlock::isFlying, com.projecthero.mod.adamwarlock.AdamWarlockFlight::stop); // v0.18.2
		register("raven", p -> com.projecthero.mod.raven.Raven.isFlying(p) && !com.projecthero.mod.raven.Raven.meditating(p),
				com.projecthero.mod.raven.RavenFlight::stop);
		register("undead", com.projecthero.mod.undead.UndeadFlight::isFlying, com.projecthero.mod.undead.UndeadFlight::stop);
		register("falcon", com.projecthero.mod.falcon.Falcon::flying, com.projecthero.mod.falcon.FalconFlight::stop);
		register("silver_surfer", p -> com.projecthero.mod.silversurfer.SilverSurfer.surfing(p)
				&& !com.projecthero.mod.silversurfer.SilverSurfer.lightSpeed(p),
				p -> com.projecthero.mod.silversurfer.SilverSurferFlight.stop(p, true));
		register("doctor_doom", com.projecthero.mod.doomarmour.DoomArmour::flying, com.projecthero.mod.doomarmour.DoomArmourFlight::stop); // v0.18.11
		register("doctor_fate", p -> com.projecthero.mod.doctorfate.DoctorFate.isFlying(p)
				&& !com.projecthero.mod.doctorfate.DoctorFate.possessed(p), com.projecthero.mod.doctorfate.DoctorFateFlight::stop);
		register("cyborg", com.projecthero.mod.cyborg.Cyborg::flying, com.projecthero.mod.cyborg.CyborgAbilities::stopHover);
		register("blue_beetle", p -> com.projecthero.mod.bluebeetle.BlueBeetle.flying(p)
				&& !com.projecthero.mod.bluebeetle.KhajiDaTakeover.active(p), com.projecthero.mod.bluebeetle.BlueBeetle::landWings);
		register("hero", com.projecthero.mod.hero.power.HeroFlight::isFlying,
				p -> com.projecthero.mod.hero.power.HeroFlight.setFlying(p, false));
	}

	/** One server tick for {@code p}. Public for the gametests. */
	public static void tick(ServerPlayer p) {
		UUID id = p.getUUID();
		long now = p.level().getGameTime();
		Map<String, Long> seen = SEEN.computeIfAbsent(id, k -> new HashMap<>());
		Flight stuck = null;
		for (Flight f : FLIGHTS) {
			boolean on;
			try {
				on = f.flying().test(p);
			} catch (RuntimeException e) {
				on = false; // a power's state not there yet: not its flight
			}
			if (!on) {
				seen.remove(f.id());
				continue;
			}
			long since = seen.computeIfAbsent(f.id(), k -> now);
			if (stuck == null && FlightLanding.landed(p, since)) {
				stuck = f;
			}
		}
		if (stuck == null || excluded(p)) {
			GROUNDED.remove(id);
			return;
		}
		int ticks = GROUNDED.merge(id, 1, Integer::sum);
		if (ticks < STUCK_TICKS) {
			return;
		}
		GROUNDED.remove(id);
		seen.remove(stuck.id());
		stuck.land().accept(p);
		if (stuck.flying().test(p)) {
			return; // its own path refused (it keeps its own rules); nothing more to force
		}
		// any vanilla flight bit the system left behind on a survival player standing on the ground goes too
		if (p.getAbilities().flying && !p.getAbilities().instabuild && !p.isSpectator()) {
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
		}
	}

	/** Never: creative / spectator flight, riding, in water or lava, gliding, asleep or dead. */
	static boolean excluded(ServerPlayer p) {
		return p.getAbilities().instabuild || p.isSpectator() || p.isPassenger() || p.isInWater() || p.isInLava()
				|| p.isFallFlying() || p.isSleeping() || !p.isAlive();
	}

	private static void forget(UUID id) {
		SEEN.remove(id);
		GROUNDED.remove(id);
		com.projecthero.mod.ironman.IronManGround.forget(id);
	}

	/** Server stopped. */
	public static void clearSessionState() {
		SEEN.clear();
		GROUNDED.clear();
	}
}
