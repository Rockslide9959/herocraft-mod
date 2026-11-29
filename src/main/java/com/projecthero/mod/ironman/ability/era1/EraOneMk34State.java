package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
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
 * Turbo Ram, the C hold and fall safety; Mk IV: Ballast, the Bubble Shield, the
 * Headlamps (and the light blocks they place), thrown Depth Charges and laid Mines.
 *
 * <p>Static server state keyed by player UUID: cleared by {@link #clearSessionState} ({@code ServerStateReset}), per player
 * on disconnect, and ticked once per server tick ({@link #serverTick}). Every light block the Headlamps place is taken
 * down again on toggle-off, suit-off, death, logout, dimension change and {@code SERVER_STOPPING}, so none is ever saved.
 */
public final class EraOneMk34State {
	private EraOneMk34State() {
	}

	/** One placed headlamp light block (only ever put into air / a water source; only removed while still ours). */
	record Light(ResourceKey<Level> dim, BlockPos pos, boolean waterlogged) {
	}

	/** A thrown Depth Charge (a simulated point: arcs in air, sinks in water, goes off on contact / landing / fuse). */
	static final class Charge {
		final UUID owner;
		final ResourceKey<Level> dim;
		Vec3 pos;
		Vec3 vel;
		final long born;
		final float damage;

		Charge(UUID owner, ResourceKey<Level> dim, Vec3 pos, Vec3 vel, long born, float damage) {
			this.owner = owner;
			this.dim = dim;
			this.pos = pos;
			this.vel = vel;
			this.born = born;
			this.damage = damage;
		}
	}

	/** A laid proximity Mine. */
	static final class Mine {
		final UUID owner;
		final ResourceKey<Level> dim;
		final Vec3 pos;
		final long until;
		final float damage;

		Mine(UUID owner, ResourceKey<Level> dim, Vec3 pos, long until, float damage) {
			this.owner = owner;
			this.dim = dim;
			this.pos = pos;
			this.until = until;
			this.damage = damage;
		}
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
		// ---- Mk IV
		long ballastSinkUntil;
		boolean ballastStompPending;
		long ballastStompUntil;
		long bubbleUntil;
		boolean headlamps;
		final List<Light> lights = new ArrayList<>();
		int lastPing;
	}

	private static final Map<UUID, P> STATE = new HashMap<>();
	static final List<Charge> CHARGES = new ArrayList<>();
	static final List<Mine> MINES = new ArrayList<>();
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

	/** Registers the server tick, the logout cleanup and the light take-down on stop (from the moves' {@code init}). */
	static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		ServerTickEvents.END_SERVER_TICK.register(EraOneMk34State::serverTick);
		ServerLifecycleEvents.SERVER_STOPPING.register(EraOneMk34State::removeAllLights);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.getPlayer().getUUID(), server));
	}

	public static void clearSessionState() {
		STATE.clear();
		CHARGES.clear();
		MINES.clear();
		SLICKS.clear();
		OIL_BURN_NEXT.clear();
		OIL_SEEN.clear();
		oilDirty = false;
	}

	static P of(ServerPlayer p) {
		return STATE.computeIfAbsent(p.getUUID(), k -> new P());
	}

	static P peek(ServerPlayer p) {
		return STATE.get(p.getUUID());
	}

	/** Logout: every light block comes down, the mines / charges go with their owner. */
	static void forget(UUID id, MinecraftServer server) {
		P s = STATE.remove(id);
		if (s != null && server != null) {
			EraOneMk4Moves.removeLights(server, s);
		}
		CHARGES.removeIf(c -> c.owner.equals(id));
		MINES.removeIf(m -> m.owner.equals(id));
		if (SLICKS.removeIf(sl -> sl.owner.equals(id))) {
			oilDirty = true;
		}
		OIL_SEEN.remove(id);
	}

	private static void removeAllLights(MinecraftServer server) {
		for (P s : STATE.values()) {
			EraOneMk4Moves.removeLights(server, s);
		}
	}

	private static void serverTick(MinecraftServer server) {
		// v0.17.7 (user): every Mk III wearer has state (the rain / lightning top-up runs without a move being used)
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (EraOneMk3Moves.SUIT.equals(com.projecthero.mod.ironman.IronManArmor.wornSuitId(p)) && !STATE.containsKey(p.getUUID())) {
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
		if (!CHARGES.isEmpty() || !MINES.isEmpty()) {
			EraOneMk4Moves.tickWorld(server);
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
