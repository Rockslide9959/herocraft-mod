package com.projecthero.mod.kryptonian.data;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.world.phys.Vec3;

/**
 * The whole Kryptonian power for one player in one attachment ({@code projecthero:kryptonian_state}): persistent,
 * {@code copyOnDeath} and synced to every client (others see the flight pose and the heat-vision beams; the owner's
 * HUD needs the Solar Energy, the cooldowns and the timers). The server is authoritative; only {@code Kryptonian}
 * mutates it.
 *
 * <p>v0.14.16: X-Ray Vision is a toggle ({@link #xray}; the old {@code xray_until} timer is simply ignored on load),
 * Solar Energy remembers when it was last drained ({@link #lastDrain}; v0.14.17: informational only -- the bar refills all the time), and the held
 * Freeze Breath has its own flag ({@link #breathing}) so every viewer sees the pose for as long as it blows.
 */
public final class KryptonianState {
	public static final int ANIM_NONE = 0;
	public static final int ANIM_PUNCH = 1;
	public static final int ANIM_BREATH = 2;
	public static final int ANIM_CLAP = 3;
	public static final int ANIM_SLAM = 4;
	public static final int ANIM_FLARE = 5;
	public static final int ANIM_DASH = 6;
	public static final int ANIM_THROW = 7;
	/** v0.14.16: C -- the Super-Speed Barrage. */
	public static final int ANIM_BARRAGE = 8;
	/** v0.14.16: Shift+C -- Meteor Strike (the rise, then the dive). */
	public static final int ANIM_METEOR = 9;
	/** v0.18.11: R -- the punch combo's four blows, and the held punch let go. */
	public static final int ANIM_JAB = 10;
	public static final int ANIM_CROSS = 11;
	public static final int ANIM_HOOK = 12;
	public static final int ANIM_UPPERCUT = 13;
	public static final int ANIM_CHARGED = 14;
	/** v0.18.11: in flight -- R's flying punch, C's fast passes. */
	public static final int ANIM_FLY_PUNCH = 15;
	public static final int ANIM_PASSES = 16;
	/** v0.18.11: while holding someone -- R's blows, X's climb and its dive. */
	public static final int ANIM_PUMMEL = 17;
	public static final int ANIM_CARRY_UP = 18;
	public static final int ANIM_CARRY_DOWN = 19;
	/** v0.18.11, the second half: the gust (Z), the heat sweep (R in Heat Vision), ripping up and throwing ground. */
	public static final int ANIM_GUST = 20;
	public static final int ANIM_SWEEP = 21;
	public static final int ANIM_RIP = 22;
	public static final int ANIM_HEAVE = 23;
	/** v0.18.11: Shift+X -- the Sonic Uppercut, until its last blow ({@link #ANIM_UPPERCUT}). (24 was the Moonshot.) */
	public static final int ANIM_SONIC_UPPERCUT = 25;

	/** v0.18.11: what a held key is winding up ({@link #chargeKind}). */
	public static final int CHARGE_NONE = 0;
	public static final int CHARGE_PUNCH = 1;

	public boolean hasPower;
	/** 0..{@code KryptonianConfig.SOLAR_MAX}. */
	public float solar;
	/** Flying under his own power (double-tap jump). */
	public boolean flying;
	/** Near kryptonite: no passives, no flight, no moves, and it hurts. */
	public boolean weakened;
	/** After the Solar Flare: no flight, no moves, no passives until this game time. */
	public long depoweredUntil;
	/** v0.14.16: X-Ray Vision is switched on (a toggle; only the owner's own client draws the outlines). */
	public boolean xray;
	/** Heat Vision is firing right now. */
	public boolean heatVision;
	public int animId;
	public long animStart;
	/** Game time the Solar Flare started charging, 0 when not charging. */
	public long flareChargeStart;
	/** v0.14.16: game time Solar Energy was last drained by anything (moves, flight, regeneration, kryptonite). */
	public long lastDrain;
	/** v0.14.16: the held Freeze Breath is blowing right now. */
	public boolean breathing;
	/** v0.18.11: entity id of what he is carrying, -1 = nothing (every client pins it to his hands). Session only. */
	public int heldId = -1;
	/** v0.18.11: what he holds is a chunk of ground, not a creature. Session only. */
	public boolean heldChunk;
	/** v0.18.11: game time the thing he is beating up slips free, 0 = he has not started. Session only. */
	public long grabEnds;
	/** v0.18.11: the key being held to wind something up, and since when. Session only. */
	public int chargeKind;
	public long chargeStart;
	/** v0.18.11: who rides along in front of his Sonic Uppercut. Session only. */
	public Scoop scoop = Scoop.NONE;
	/** {@code abilityId} -> absolute game time it is ready again. */
	public final Map<String, Long> abilityReadyAt;
	/** Moves that are gone: their cooldowns are dropped when a save is loaded. */
	private static final Set<String> RETIRED = Set.of("sky_launch", "moonshot", "super_speed");

	/** The creatures an uppercut carries, and its direction: every client works out their places from it. */
	public record Scoop(List<Integer> ids, Vec3 dir) {
		public static final Scoop NONE = new Scoop(List.of(), Vec3.ZERO);
		static final Codec<Scoop> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.listOf().optionalFieldOf("ids", List.of()).forGetter(Scoop::ids),
				Vec3.CODEC.optionalFieldOf("dir", Vec3.ZERO).forGetter(Scoop::dir)
		).apply(i, Scoop::new));
	}

	public KryptonianState() {
		this(false, 0f, false, false, 0L, false, false, 0, 0L, 0L, new HashMap<>(), 0L, false);
	}

	public KryptonianState(boolean hasPower, float solar, boolean flying, boolean weakened, long depoweredUntil, boolean xray,
			boolean heatVision, int animId, long animStart, long flareChargeStart, Map<String, Long> abilityReadyAt,
			long lastDrain, boolean breathing) {
		this.hasPower = hasPower;
		this.solar = solar;
		this.flying = flying;
		this.weakened = weakened;
		this.depoweredUntil = depoweredUntil;
		this.xray = xray;
		this.heatVision = heatVision;
		this.animId = animId;
		this.animStart = animStart;
		this.flareChargeStart = flareChargeStart;
		this.abilityReadyAt = new HashMap<>(abilityReadyAt);
		this.lastDrain = lastDrain;
		this.breathing = breathing;
	}

	public KryptonianState copy() {
		return new KryptonianState(hasPower, solar, flying, weakened, depoweredUntil, xray, heatVision, animId, animStart,
				flareChargeStart, abilityReadyAt, lastDrain, breathing).with(session());
	}

	/** v0.18.11: the short-lived part (what he holds, winds up or runs right now); one field, so the codec stays within 16. */
	private record Session(int heldId, long grabEnds, int chargeKind, long chargeStart, Scoop scoop, boolean heldChunk) {
		static final Session NONE = new Session(-1, 0L, 0, 0L, Scoop.NONE, false);
		static final Codec<Session> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.optionalFieldOf("held", -1).forGetter(Session::heldId),
				Codec.LONG.optionalFieldOf("grab_ends", 0L).forGetter(Session::grabEnds),
				Codec.INT.optionalFieldOf("charge", 0).forGetter(Session::chargeKind),
				Codec.LONG.optionalFieldOf("charge_start", 0L).forGetter(Session::chargeStart),
				Scoop.CODEC.optionalFieldOf("scoop", Scoop.NONE).forGetter(Session::scoop),
				Codec.BOOL.optionalFieldOf("held_chunk", false).forGetter(Session::heldChunk)
		).apply(i, Session::new));
	}

	private static Map<String, Long> current(Map<String, Long> saved) {
		Map<String, Long> m = new HashMap<>(saved);
		m.keySet().removeAll(RETIRED);
		return m;
	}

	private Session session() {
		return new Session(heldId, grabEnds, chargeKind, chargeStart, scoop, heldChunk);
	}

	private KryptonianState with(Session s) {
		heldId = s.heldId();
		grabEnds = s.grabEnds();
		chargeKind = s.chargeKind();
		chargeStart = s.chargeStart();
		scoop = s.scoop();
		heldChunk = s.heldChunk();
		return this;
	}

	/** v0.18.11: join / respawn / world change -- nothing of the last moment carries over. */
	public void clearSession() {
		with(Session.NONE);
	}

	public static final Codec<KryptonianState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("has_power", false).forGetter(s -> s.hasPower),
			Codec.FLOAT.optionalFieldOf("solar", 0f).forGetter(s -> s.solar),
			Codec.BOOL.optionalFieldOf("flying", false).forGetter(s -> s.flying),
			Codec.BOOL.optionalFieldOf("weakened", false).forGetter(s -> s.weakened),
			Codec.LONG.optionalFieldOf("depowered_until", 0L).forGetter(s -> s.depoweredUntil),
			Codec.BOOL.optionalFieldOf("xray", false).forGetter(s -> s.xray),
			Codec.BOOL.optionalFieldOf("heat_vision", false).forGetter(s -> s.heatVision),
			Codec.INT.optionalFieldOf("anim_id", 0).forGetter(s -> s.animId),
			Codec.LONG.optionalFieldOf("anim_start", 0L).forGetter(s -> s.animStart),
			Codec.LONG.optionalFieldOf("flare_charge_start", 0L).forGetter(s -> s.flareChargeStart),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("ability_ready_at", Map.of())
					.xmap(KryptonianState::current, m -> m).forGetter(s -> new HashMap<>(s.abilityReadyAt)),
			Codec.LONG.optionalFieldOf("last_drain", 0L).forGetter(s -> s.lastDrain),
			Codec.BOOL.optionalFieldOf("breathing", false).forGetter(s -> s.breathing),
			Session.CODEC.optionalFieldOf("session", Session.NONE).forGetter(KryptonianState::session)
	).apply(i, (hasPower, solar, flying, weakened, depoweredUntil, xray, heatVision, animId, animStart, flareChargeStart, readyAt, lastDrain,
			breathing, session) -> new KryptonianState(hasPower, solar, flying, weakened, depoweredUntil, xray, heatVision, animId, animStart,
					flareChargeStart, readyAt, lastDrain, breathing).with(session)));
}
