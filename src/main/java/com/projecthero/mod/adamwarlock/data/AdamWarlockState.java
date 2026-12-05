package com.projecthero.mod.adamwarlock.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * v0.18.2 Adam Warlock: the whole power for one player in one attachment ({@code projecthero:adam_warlock_state}): persistent,
 * {@code copyOnDeath}, synced to every client (the HUD, the suit, the cocoon, the beam, the awareness outlines read it). Only
 * {@code AdamWarlock} changes it. The two bars tick in place on the server and are re-sent every few ticks; everything else is saved
 * through a {@link #copy()} at once. Times are game times (0 = never / none).
 */
public final class AdamWarlockState {
	/** {@link #cocoonKind}: none, the Shift+V cocoon, the death save, the Birthing Pod. */
	public static final int COCOON_NONE = 0;
	public static final int COCOON_MANUAL = 1;
	public static final int COCOON_REBIRTH = 2;
	public static final int COCOON_BIRTH = 3;

	public boolean hasPower;
	/** 0..100 Cosmic Energy. */
	public float energy;
	/** 0..100 Soul Strain. */
	public float strain;
	public boolean flying;
	/** Shift+R held: the Soul Gem Beam is burning. */
	public boolean beam;
	/** Shift+Z: Soul Gem Judgement channelling since this time (0 = not). */
	public long judgeStart;
	/** The cocoon: when it closed and when it opens, and why ({@link #COCOON_NONE}...). */
	public long cocoonStart;
	public long cocoonUntil;
	public int cocoonKind;
	/** The death save is ready again at this time. */
	public long rebirthReadyAt;
	/** V: Cosmic Awareness outlines until this time. */
	public long awareUntil;
	/** Soul Overload: the Soul Gem moves are locked until this time. */
	public long soulLockUntil;
	/** Shift+X: the two portals {ax, ay, az, bx, by, bz, yaw} (empty = none), open until {@link #portalUntil}. */
	public List<Double> portal;
	public long portalUntil;
	/** The last time a Soul Gem move fed the strain (it falls only a while after). */
	public long lastSoulAt;
	/** Move id -> game time it is ready again. */
	public Map<String, Long> abilityReadyAt;

	public AdamWarlockState() {
		this(false, 0f, 0f, false, false, 0L, 0L, 0L, COCOON_NONE, 0L, 0L, 0L, List.of(), 0L, 0L, new HashMap<>());
	}

	public AdamWarlockState(boolean hasPower, float energy, float strain, boolean flying, boolean beam, long judgeStart, long cocoonStart,
			long cocoonUntil, int cocoonKind, long rebirthReadyAt, long awareUntil, long soulLockUntil, List<Double> portal, long portalUntil,
			long lastSoulAt, Map<String, Long> abilityReadyAt) {
		this.hasPower = hasPower;
		this.energy = energy;
		this.strain = strain;
		this.flying = flying;
		this.beam = beam;
		this.judgeStart = judgeStart;
		this.cocoonStart = cocoonStart;
		this.cocoonUntil = cocoonUntil;
		this.cocoonKind = cocoonKind;
		this.rebirthReadyAt = rebirthReadyAt;
		this.awareUntil = awareUntil;
		this.soulLockUntil = soulLockUntil;
		this.portal = new ArrayList<>(portal);
		this.portalUntil = portalUntil;
		this.lastSoulAt = lastSoulAt;
		this.abilityReadyAt = new HashMap<>(abilityReadyAt);
	}

	public AdamWarlockState copy() {
		return new AdamWarlockState(hasPower, energy, strain, flying, beam, judgeStart, cocoonStart, cocoonUntil, cocoonKind, rebirthReadyAt,
				awareUntil, soulLockUntil, portal, portalUntil, lastSoulAt, abilityReadyAt);
	}

	public static final Codec<AdamWarlockState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("has_power", false).forGetter(s -> s.hasPower),
			Codec.FLOAT.optionalFieldOf("energy", 0f).forGetter(s -> s.energy),
			Codec.FLOAT.optionalFieldOf("strain", 0f).forGetter(s -> s.strain),
			Codec.BOOL.optionalFieldOf("flying", false).forGetter(s -> s.flying),
			Codec.BOOL.optionalFieldOf("beam", false).forGetter(s -> s.beam),
			Codec.LONG.optionalFieldOf("judge_start", 0L).forGetter(s -> s.judgeStart),
			Codec.LONG.optionalFieldOf("cocoon_start", 0L).forGetter(s -> s.cocoonStart),
			Codec.LONG.optionalFieldOf("cocoon_until", 0L).forGetter(s -> s.cocoonUntil),
			Codec.INT.optionalFieldOf("cocoon_kind", COCOON_NONE).forGetter(s -> s.cocoonKind),
			Codec.LONG.optionalFieldOf("rebirth_ready_at", 0L).forGetter(s -> s.rebirthReadyAt),
			Codec.LONG.optionalFieldOf("aware_until", 0L).forGetter(s -> s.awareUntil),
			Codec.LONG.optionalFieldOf("soul_lock_until", 0L).forGetter(s -> s.soulLockUntil),
			Codec.DOUBLE.listOf().optionalFieldOf("portal", List.of()).forGetter(s -> new ArrayList<>(s.portal)),
			Codec.LONG.optionalFieldOf("portal_until", 0L).forGetter(s -> s.portalUntil),
			Codec.LONG.optionalFieldOf("last_soul_at", 0L).forGetter(s -> s.lastSoulAt),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("ability_ready_at", Map.of())
					.forGetter(s -> new HashMap<>(s.abilityReadyAt))
	).apply(i, AdamWarlockState::new));
}
