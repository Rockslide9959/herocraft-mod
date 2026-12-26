package com.projecthero.mod.ghostrider.data;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * v0.16.5: the whole Ghost Rider power for one player in one attachment ({@code projecthero:ghost_rider_state}): persistent,
 * {@code copyOnDeath} and synced to every client (others see the flaming skull, the chain, the poses; the owner's HUD
 * needs Hellfire, Vengeance and the cooldowns). Only {@code GhostRider} and its move classes change it, always through
 * a {@link #copy()}.
 */
public final class GhostRiderState {
	public static final int ANIM_NONE = 0;
	public static final int ANIM_TRANSFORM = 1;
	public static final int ANIM_REVERT = 2;
	public static final int ANIM_SPIN = 5;
	public static final int ANIM_CYCLE_JUMP = 6;
	public static final int ANIM_MARK = 7;
	public static final int ANIM_RUSH = 9;
	// (10 was Hellfire Eruption, until v0.18.11)
	public static final int ANIM_SUMMON = 13;
	// v0.18.11 revamp: the Chain Combo's four lashes (1..4 = ANIM_LASH_1 + step), the shotgun, the breath, the hook and the cyclone
	public static final int ANIM_LASH_1 = 20;
	public static final int ANIM_LASH_2 = 21;
	public static final int ANIM_LASH_3 = 22;
	public static final int ANIM_LASH_4 = 23;
	public static final int ANIM_SHOTGUN = 24;
	public static final int ANIM_BREATH_END = 25;
	public static final int ANIM_HOOK = 26;
	public static final int ANIM_HOOK_SLAM = 27;
	public static final int ANIM_HOOK_THROW = 28;
	public static final int ANIM_HOOK_ZIP = 29;
	public static final int ANIM_CYCLONE_BURST = 30;
	public static final int ANIM_DEFLECT = 31;
	/** v0.18.11 Judgement Day: the chains called up. */
	public static final int ANIM_JUDGEMENT = 32;
	/** On the Hell Cycle: the chain out to the right, to the left; the drift. */
	public static final int ANIM_RIDE_LASH_RIGHT = 33;
	public static final int ANIM_RIDE_LASH_LEFT = 34;
	public static final int ANIM_DRIFT = 35;
	// part 4: Fire Walk, Possess Ride
	public static final int ANIM_FIRE_WALK = 36;
	public static final int ANIM_POSSESS = 37;

	/** {@link #hookMode}: nothing / on the chain / hauled overhead (G down again) / swung round. */
	public static final int HOOK_NONE = 0, HOOK_HELD = 1, HOOK_HAUL = 2, HOOK_SLAM = 3, HOOK_SWING = 4;

	public boolean hasPower;
	/** The Spirit of Vengeance is out (H). */
	public boolean transformed;
	/** Game time the last change started (the client plays the flames climbing / dying from it). */
	public long formChangeAt;
	/** False until the first transformation: the contract's blood price (5 hearts) is still owed until then. */
	public boolean bonded;
	/** 0..{@code GhostRiderConfig.HELLFIRE_MAX}. */
	public float hellfire;
	/** 0..{@code GhostRiderConfig.VENGEANCE_MAX}: filled by hitting the guilty, spent by the Penance Stare. */
	public float vengeance;
	public int animId;
	public long animStart;
	/** {@code abilityId} -> absolute game time it is ready again. */
	public final Map<String, Long> abilityReadyAt;
	/** Hellfire Breath (hold R) is burning (v0.18.11; until then the held Hellfire Blast). */
	public boolean blasting;
	/** The chain is out: the whip lash (to {@link #chainTarget}) or the spin, until this game time. */
	public long chainUntil;
	/** Where the whip's tip is: x, y, z (empty = spinning round him). */
	public List<Double> chainTarget;
	/** Chain Spin runs until this game time. */
	public long spinUntil;
	/** Chain Guard (hold C) is up until this game time (v0.18.11; until then the Soul Shield, under the same save key). */
	public long guardUntil;
	/** The entity the Penance Stare is locked on (-1 = none). */
	public int stareTarget;
	/** Hellfire Rush is charging forward. */
	public boolean rushing;
	/**
	 * v0.18.7 (user: "during the day let him use his powers and half transform and die"): the form is the Half Spirit (flaming
	 * skull and burning hands over the human body) -- mortal, 70% strength, 60% damage cut. With {@link #transformed} false it
	 * remembers which form he last left (the change back plays that form's flames going out).
	 */
	public boolean half;
	/** v0.18.7: the last change was between the Half Spirit and the full Spirit (the body folds on / off, the skull stays lit). */
	public boolean halfShift;
	/**
	 * v0.18.7: a killing blow at night: he is a pillar of hellfire (can't act, can't be hit) until this game time, then reforms at
	 * half health (0 = not). Old saves' {@code day_lock_until} (the v0.16.5 lock until dawn) is simply ignored on load.
	 */
	public long pillarUntil;
	/** v0.18.11 Chain Hook (G): the entity on the chain (-1 = none), what he is doing with it and since when. Never outlives the session. */
	public int hookTarget = -1;
	public int hookMode;
	public long hookAt;
	/** v0.18.11 Chain Guard: when it went up (a shot in the first moments is thrown back). */
	public long guardAt;
	/** v0.18.11: his fire burns blue until this game time (Vengeance was full; the bar runs down over it). 0 = not. */
	public long blueUntil;
	/** v0.18.11 Penance Stare: the victim is held up by the throat (not only stared at), and since when. */
	public boolean stareLift;
	public long stareAt;
	/** v0.18.11 Judgement Day: when it was called (0 = not running) and who the chains have. */
	public long judgeAt;
	public List<Integer> judgeTargets = List.of();
	/** v0.18.11, his one chain ({@code GhostRiderChainWear}): 0 worn, -1 a chain move has it, else in his hands until this game time. */
	public long chainHold;
	/** When he last took it, and how much of it was off his body already. (At {@link #formChangeAt}: how much there was of it as he began to change.) */
	public long chainAt;
	public float chainFrom;

	/** Back on his body at once: death, logout, another dimension, the pillar. */
	public void clearChain() {
		chainHold = 0L;
		chainAt = 0L;
		chainFrom = 0f;
	}

	/** Every move that is running stops: for turning back, the pillar, death, logging in. Keeps the cooldowns and meters. */
	public void clearMoves() {
		blasting = false;
		rushing = false;
		chainUntil = 0L;
		chainTarget = List.of();
		spinUntil = 0L;
		guardUntil = 0L;
		guardAt = 0L;
		stareTarget = -1;
		stareLift = false;
		stareAt = 0L;
		judgeAt = 0L;
		judgeTargets = List.of();
		hookTarget = -1;
		hookMode = HOOK_NONE;
		hookAt = 0L;
	}

	/** Is any move that {@link #clearMoves} ends running? */
	public boolean anyMove() {
		return blasting || rushing || chainUntil != 0L || spinUntil != 0L || guardUntil != 0L || stareTarget != -1 || hookTarget != -1
				|| judgeAt != 0L;
	}

	public GhostRiderState() {
		this(false, false, 0L, false, 0f, 0f, 0, 0L, new HashMap<>(), false, 0L, List.of(), 0L, 0L, -1, false);
	}

	public GhostRiderState(boolean hasPower, boolean transformed, long formChangeAt, boolean bonded, float hellfire, float vengeance,
			int animId, long animStart, Map<String, Long> abilityReadyAt, boolean blasting, long chainUntil, List<Double> chainTarget,
			long spinUntil, long guardUntil, int stareTarget, boolean rushing) {
		this.hasPower = hasPower;
		this.transformed = transformed;
		this.formChangeAt = formChangeAt;
		this.bonded = bonded;
		this.hellfire = hellfire;
		this.vengeance = vengeance;
		this.animId = animId;
		this.animStart = animStart;
		this.abilityReadyAt = new HashMap<>(abilityReadyAt);
		this.blasting = blasting;
		this.chainUntil = chainUntil;
		this.chainTarget = List.copyOf(chainTarget);
		this.spinUntil = spinUntil;
		this.guardUntil = guardUntil;
		this.stareTarget = stareTarget;
		this.rushing = rushing;
	}

	public GhostRiderState copy() {
		GhostRiderState n = new GhostRiderState(hasPower, transformed, formChangeAt, bonded, hellfire, vengeance, animId, animStart,
				abilityReadyAt, blasting, chainUntil, chainTarget, spinUntil, guardUntil, stareTarget, rushing);
		n.half = half;
		n.halfShift = halfShift;
		n.pillarUntil = pillarUntil;
		n.hookTarget = hookTarget;
		n.hookMode = hookMode;
		n.hookAt = hookAt;
		n.guardAt = guardAt;
		n.blueUntil = blueUntil;
		n.stareLift = stareLift;
		n.stareAt = stareAt;
		n.judgeAt = judgeAt;
		n.judgeTargets = judgeTargets;
		n.chainHold = chainHold;
		n.chainAt = chainAt;
		n.chainFrom = chainFrom;
		return n;
	}

	/** The first sixteen fields (a codec group holds at most sixteen); {@link #CODEC} adds the rest. */
	private static final MapCodec<GhostRiderState> BASE = RecordCodecBuilder.mapCodec(i -> i.group(
			Codec.BOOL.optionalFieldOf("has_power", false).forGetter(s -> s.hasPower),
			Codec.BOOL.optionalFieldOf("transformed", false).forGetter(s -> s.transformed),
			Codec.LONG.optionalFieldOf("form_change_at", 0L).forGetter(s -> s.formChangeAt),
			Codec.BOOL.optionalFieldOf("bonded", false).forGetter(s -> s.bonded),
			Codec.FLOAT.optionalFieldOf("hellfire", 0f).forGetter(s -> s.hellfire),
			Codec.FLOAT.optionalFieldOf("vengeance", 0f).forGetter(s -> s.vengeance),
			Codec.INT.optionalFieldOf("anim_id", 0).forGetter(s -> s.animId),
			Codec.LONG.optionalFieldOf("anim_start", 0L).forGetter(s -> s.animStart),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("ability_ready_at", Map.of())
					.forGetter(s -> new HashMap<>(s.abilityReadyAt)),
			Codec.BOOL.optionalFieldOf("blasting", false).forGetter(s -> s.blasting),
			Codec.LONG.optionalFieldOf("chain_until", 0L).forGetter(s -> s.chainUntil),
			Codec.DOUBLE.listOf().optionalFieldOf("chain_target", List.of()).forGetter(s -> s.chainTarget),
			Codec.LONG.optionalFieldOf("spin_until", 0L).forGetter(s -> s.spinUntil),
			Codec.LONG.optionalFieldOf("shield_until", 0L).forGetter(s -> s.guardUntil),
			Codec.INT.optionalFieldOf("stare_target", -1).forGetter(s -> s.stareTarget),
			Codec.BOOL.optionalFieldOf("rushing", false).forGetter(s -> s.rushing)
	).apply(i, GhostRiderState::new));

	public static final Codec<GhostRiderState> CODEC = RecordCodecBuilder.create(i -> i.group(
			BASE.forGetter(s -> s),
			Codec.BOOL.optionalFieldOf("half_spirit", false).forGetter(s -> s.half),
			Codec.BOOL.optionalFieldOf("half_shift", false).forGetter(s -> s.halfShift),
			Codec.LONG.optionalFieldOf("pillar_until", 0L).forGetter(s -> s.pillarUntil),
			Codec.INT.optionalFieldOf("hook_target", -1).forGetter(s -> s.hookTarget),
			Codec.INT.optionalFieldOf("hook_mode", 0).forGetter(s -> s.hookMode),
			Codec.LONG.optionalFieldOf("hook_at", 0L).forGetter(s -> s.hookAt),
			Codec.LONG.optionalFieldOf("guard_at", 0L).forGetter(s -> s.guardAt),
			Codec.LONG.optionalFieldOf("blue_until", 0L).forGetter(s -> s.blueUntil),
			Codec.BOOL.optionalFieldOf("stare_lift", false).forGetter(s -> s.stareLift),
			Codec.LONG.optionalFieldOf("stare_at", 0L).forGetter(s -> s.stareAt),
			Codec.LONG.optionalFieldOf("judge_at", 0L).forGetter(s -> s.judgeAt),
			Codec.INT.listOf().optionalFieldOf("judge_targets", List.of()).forGetter(s -> s.judgeTargets),
			Codec.LONG.optionalFieldOf("chain_hold", 0L).forGetter(s -> s.chainHold),
			Codec.LONG.optionalFieldOf("chain_at", 0L).forGetter(s -> s.chainAt),
			Codec.FLOAT.optionalFieldOf("chain_from", 0f).forGetter(s -> s.chainFrom)
	).apply(i, (s, half, shift, pillar, hook, hookMode, hookAt, guardAt, blue, stareLift, stareAt, judgeAt, judged, chainHold, chainAt, chainFrom) -> {
		s.half = half;
		s.halfShift = shift;
		s.pillarUntil = pillar;
		s.hookTarget = hook;
		s.hookMode = hookMode;
		s.hookAt = hookAt;
		s.guardAt = guardAt;
		s.blueUntil = blue;
		s.stareLift = stareLift;
		s.stareAt = stareAt;
		s.judgeAt = judgeAt;
		s.judgeTargets = List.copyOf(judged);
		s.chainHold = chainHold;
		s.chainAt = chainAt;
		s.chainFrom = chainFrom;
		return s;
	}));
}
