package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.16.7 Era I (user): everything the Mk III Classic and Mk IV Hydro moves leave RUNNING -- v0.17.7 (user) Mk III: the
 * Repulsor Blast Barrage, the Dive Strike, the oil reserve and Oil Slick puddles, the Hover Strike, the Unibeam (round 3), the Power Tap, the
 * Turbo Ram, the C hold and fall safety; Mk IV (v0.17.7 user moveset): the Pressure Cannon charge, the Harpoon reel, the Abyssal
 * Crush charge, the Hydro Jets dash, the Depth Dive, the Tractor Beam hold (+ the dropped players' fall grace) and the C hold.
 *
 * <p>Static server state keyed by player UUID / entity id (no worlds or entities are held): cleared by {@link #clearSessionState}
 * ({@code ServerStateReset}), per player on disconnect, and ticked once per server tick ({@link #serverTick}).
 */
public final class EraOneMk34State {
	private EraOneMk34State() {
	}

	/**
	 * v0.17.7 (user) Mk III Oil Slick -- round 3: one sprayed puddle of oil on the ground (a round patch; drawn by the client as a
	 * decal from {@code IronManOilPayload}, no blocks are ever placed), {@code radius} grows as more is sprayed onto it,
	 * {@code until} the tick it dries up (pushed back by every squirt); {@code ignitedAt} > 0 once it burns.
	 */
	static final class Slick {
		final int id;
		final UUID owner;
		final ResourceKey<Level> dim;
		final Vec3 centre;
		double radius;
		long until;
		long ignitedAt;

		Slick(UUID owner, ResourceKey<Level> dim, Vec3 centre, double radius, long until) {
			this.id = nextSlickId++;
			this.owner = owner;
			this.dim = dim;
			this.centre = centre;
			this.radius = radius;
			this.until = until;
		}

		boolean burning() {
			return ignitedAt > 0L;
		}
	}

	/** Per-player runtime. */
	static final class P {
		// ---- Mk III (v0.17.7 user moveset)
		/** Repulsor Barrage: started when, shots fired, still held. */
		long barrageStart;
		int barrageShots;
		boolean barrageHeld;
		/** Dive Strike: running, from the air (else the ground hop), started when, where it aims. */
		boolean diving;
		boolean diveFromAir;
		long diveStart;
		Vec3 diveTarget;
		/** No fall damage until this tick (Jet Boost, Dive Strike, Hover Strike, the flying punch, Turbo Ram). */
		long fallSafeUntil;
		long fallSafeStart;
		/** Hover Strike (round 3): 0 none / 1 hovering / 2 diving, started when, the lock, the dash path and what it hit. */
		int strikePhase;
		long strikeStart;
		int strikeTarget = -1;
		Vec3 strikePoint;
		Vec3 strikeFrom;
		Vec3 strikeDir;
		double strikeLen;
		int strikeTick;
		final java.util.Set<Integer> strikeHit = new java.util.HashSet<>();
		/** Unibeam (round 3): started when (0 = off; slides forward while a beam clash holds it), the last tick stepped. */
		long unibeamStart;
		long unibeamLast;
		/** Oil Slick (round 3): the reserve (read from the synced copy on first use), Z held, spraying since. */
		float oil;
		boolean oilLoaded;
		boolean oilHeld;
		long oilSprayStart;
		/** Round 4: where (and when) the last squirt landed -- the next one oils the whole path from here (a connected strip). */
		Vec3 oilLastLand;
		long oilLastLandAt;
		/** Power Tap: channel start (0 = none), where you stood, next to redstone at the start. */
		long tapStart;
		Vec3 tapPos;
		boolean tapNearRedstone;
		/** Turbo Ram: the path being covered (by its own clock) and what it already hit. */
		boolean ramming;
		Vec3 ramFrom;
		Vec3 ramDir;
		double ramLen;
		int ramTick;
		final java.util.Set<Integer> ramHit = new java.util.HashSet<>();
		/** The C key (tap = Turbo Ram, hold 1 s = Reactor Overload): pressed when, still down, the hold already fired. */
		long cDownAt;
		boolean cHeld;
		boolean cOverloadDone;
		/** The rain / lightning top-up: the next rain step, the bolts already counted. */
		long rainNext;
		final java.util.Set<Integer> boltsSeen = new java.util.HashSet<>();
		// ---- Mk IV Hydro (v0.17.7 user moveset; the fall safety above is shared)
		/** Pressure Cannon: charging since (0 = not). */
		long cannonStart;
		/**
		 * Harpoon (round 2: a real shot): 0 none / 1 reeling a mob / 2 reeled to a heavy mob / 3 reeled to a block / 4 flying / 5 stuck
		 * in a creature / 6 stuck in a block; the target id, the hook point, when the phase began, the flying head, its line and how
		 * far it has gone.
		 */
		int harpoonPhase;
		int harpoonTarget = -1;
		Vec3 harpoonPoint;
		long harpoonStart;
		Vec3 harpoonHead;
		Vec3 harpoonDir;
		double harpoonFlown;
		/** Round 2 Eel Field: when each creature (entity id) in it is next shocked; shocks landed (gametests). */
		final Map<Integer, Long> eelNext = new HashMap<>();
		int eelShocks;
		/** Gametests only: the field switched off (so close-range move tests count only the move's own damage). */
		boolean eelOff;
		/** Round 2 Whirlpool: its centre (null = none), when it opened, whether it opened in water. */
		Vec3 whirlCentre;
		long whirlStart;
		boolean whirlWet;
		/** Abyssal Crush: charging since (0 = not), underwater / in rain at the press. */
		long crushStart;
		boolean crushSoaked;
		/** Hydro Jets underwater dash: running, its line and how far along. */
		boolean jetting;
		Vec3 jetsDir;
		double jetsLen;
		int jetsTick;
		/** Depth Dive: running, the line, started when, breached the surface, started in water. */
		boolean diveActive;
		Vec3 diveDir;
		long depthDiveStart;
		boolean diveBreached;
		boolean diveWasWet;
		/** Tractor Beam (toggle): the held entity's id (-1 = off), the eased / scrolled hold distance, ticks without line of sight. */
		int tractorTarget = -1;
		float tractorDist;
		float tractorWant;
		int tractorLosLost;
		/** v0.17.7 (user): the suit and move id that latched it (the Mk IV's Shift+V or the Mk III's V share the beam). */
		String tractorSuit;
		String tractorMove;
		/** The Mk IV's C (tap Sonar Ping, hold Reactor Overload) -- its own fields (the Mk III's are cleared while it is not worn). */
		long m4cDownAt;
		boolean m4cHeld;
		boolean m4cDone;
		int lastPing;
		int lastOres;
	}

	private static final Map<UUID, P> STATE = new HashMap<>();
	/** v0.17.7 (user) Mk IV Tractor Beam: players held by / just dropped from a beam (player UUID -> game time the grace ends). */
	static final Map<UUID, Long> TRACTOR_FALL_GRACE = new HashMap<>();
	/** v0.17.7 (user) Mk III: the Oil Slick puddles (cleared with the session, per owner on logout). */
	static final List<Slick> SLICKS = new ArrayList<>();
	/** Round 3: when each mob standing in burning oil next takes its 8 (entity id -> tick), so overlapping puddles burn once. */
	static final Map<Integer, Long> OIL_BURN_NEXT = new HashMap<>();
	/** Round 3: players last sent a non-empty puddle list (they get one empty list when the oil near them is gone). */
	static final java.util.Set<UUID> OIL_SEEN = new java.util.HashSet<>();
	/** Round 3: a puddle was laid / grew / lit / dried up since the last sync. */
	static boolean oilDirty;
	static int nextSlickId = 1;

	private static boolean initialized;

	/** Registers the server tick and the logout cleanup (from the moves' {@code init}). */
	static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		ServerTickEvents.END_SERVER_TICK.register(EraOneMk34State::serverTick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.getPlayer().getUUID(), server));
	}

	public static void clearSessionState() {
		STATE.clear();
		TRACTOR_FALL_GRACE.clear();
		SLICKS.clear();
		OIL_BURN_NEXT.clear();
		OIL_SEEN.clear();
		oilDirty = false;
	}

	static P of(ServerPlayer p) {
		return STATE.computeIfAbsent(p.getUUID(), k -> new P());
	}

	/** v0.17.7: whoever's tractor beam holds {@code held} (same level), or null. */
	static ServerPlayer tractorHolder(ServerPlayer held) {
		MinecraftServer server = held.getServer();
		if (server == null || STATE.isEmpty()) {
			return null;
		}
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			P s = p == held ? null : STATE.get(p.getUUID());
			if (s != null && s.tractorTarget == held.getId() && p.level() == held.level()) {
				return p;
			}
		}
		return null;
	}

	static P peek(ServerPlayer p) {
		return STATE.get(p.getUUID());
	}

	/** v0.17.7 (user) Mk VIII: the move id that latched {@code p}'s tractor beam (the Gravity Tether draws its zero-g look), or null. */
	static String tractorMoveOf(ServerPlayer p) {
		P s = STATE.get(p.getUUID());
		return s == null || s.tractorTarget < 0 ? null : s.tractorMove;
	}

	/** Logout: the player's running moves and oil go with them. */
	static void forget(UUID id, MinecraftServer server) {
		STATE.remove(id);
		TRACTOR_FALL_GRACE.remove(id);
		if (SLICKS.removeIf(sl -> sl.owner.equals(id))) {
			oilDirty = true;
		}
		OIL_SEEN.remove(id);
	}

	private static void serverTick(MinecraftServer server) {
		// v0.17.7 (user): every Mk III wearer has state (the rain / lightning top-up runs without a move being used)
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			String wornId = com.projecthero.mod.ironman.IronManArmor.wornSuitId(p);
			// v0.17.7 round 2 (user): every Mk IV wearer too (its Eel Field runs without a move being used)
			if ((EraOneMk3Moves.SUIT.equals(wornId) || EraOneMk4Moves.SUIT.equals(wornId)) && !STATE.containsKey(p.getUUID())) {
				of(p);
			}
		}
		if (!STATE.isEmpty()) {
			for (Map.Entry<UUID, P> e : new ArrayList<>(STATE.entrySet())) {
				ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
				if (p == null) {
					forget(e.getKey(), server);
					continue;
				}
				tickPlayer(p, e.getValue());
			}
		}
		if (!TRACTOR_FALL_GRACE.isEmpty() && server.overworld() != null) {
			long now = server.overworld().getGameTime();
			TRACTOR_FALL_GRACE.values().removeIf(until -> until < now - 1);
		}
		if (!SLICKS.isEmpty()) {
			EraOneMk3Moves.tickSlicks(server);
		}
		if (!SLICKS.isEmpty() || !OIL_SEEN.isEmpty() || oilDirty) {
			EraOneMk3Moves.syncOil(server);
		}
	}

	private static void tickPlayer(ServerPlayer p, P s) {
		String worn = com.projecthero.mod.ironman.IronManArmor.wornSuitId(p);
		boolean up = p.isAlive() && worn != null && com.projecthero.mod.ironman.IronManArmor.hasChestplate(p, worn)
				&& !com.projecthero.mod.ironman.IronManIntegrity.disabled(p, worn);
		EraOneMk3Moves.tick(p, s, up && EraOneMk3Moves.SUIT.equals(worn));
		EraOneMk4Moves.tick(p, s, up && EraOneMk4Moves.SUIT.equals(worn));
	}

	/** Gametests: run one server tick of this state right now. */
	public static void tickForTests(MinecraftServer server) {
		serverTick(server);
	}
}
