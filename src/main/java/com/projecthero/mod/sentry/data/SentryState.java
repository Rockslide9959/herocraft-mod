package com.projecthero.mod.sentry.data;

import java.util.HashMap;
import java.util.Map;

import com.mojang.serialization.Codec;

import net.minecraft.nbt.CompoundTag;

/**
 * v0.17.5 Sentry &amp; the Void: the whole power for one player in one attachment ({@code projecthero:sentry_state}): persistent,
 * {@code copyOnDeath} and synced to every client (the suit layer, the HUD, the takeover view and the Void's dark sky read it). Only
 * {@code Sentry} / {@code VoidTakeover} change it, through a {@link #copy()} saved at once; the two meters tick in place and are re-sent
 * every few ticks. All times are game times (0 = never / none). Saved as a plain compound so fields can be added freely.
 */
public final class SentryState {
	public boolean hasPower;
	/** The Sun meter (fuels the Sentry moves), 0..100. */
	public float sun;
	/** The Void meter (the danger), 0..100. */
	public float voidLevel;
	/** v0.18.11: the suit of light (H) is on; {@code suitAuto}: only because he merged with the Void; when it last started forming / going (0 never). */
	public boolean suitOn;
	public boolean suitAuto;
	public long suitChangedAt;
	/** Void Form (Shift+V, or forced by the takeover). */
	public boolean voidForm;
	public boolean flying;
	/** Holding V (Calm). Round 3: Calm is gone -- kept only so old saves load (always false now). */
	public boolean calming;
	/** Move id -> game time it is ready again. */
	public Map<String, Long> abilityReadyAt = new HashMap<>();
	/** Shift+V (Let it out) is locked until this time (5 minutes after the Void is thrown out). */
	public long letOutLockedUntil;
	/** v0.17.5 rework: the Let It Out trial (the "Hold the Light" minigame) started at (0 = none running). */
	public long letOutTrialStart;
	/** When Void Form last went on or off (the suit fades between the Sentry and the Void suit from here). */
	public long formChangedAt;

	// ---------------------------------------------------------------- running moves (for the look)
	/** Solar Gaze (moveset 2; was the Sunbeam) held since (0 = off). Save key kept. */
	public long beamStart;
	/** A Million Suns charging since (0 = off). */
	public long sunsStart;
	/** Molecular Shield (moveset 2; was the Sentinel Shield) up until. */
	public long shieldUntil;
	/** Shadow Eclipse (moveset 2; was Nightfall) up until. Save key kept. */
	public long nightfallUntil;
	/** Disassemble (moveset 2; was the Molecular Grip): the held creature's entity id (-1 none) and since when. */
	public int gripTarget = -1;
	public long gripStart;
	/** Moveset 2: a short body pose a move plays (one of the POSE_ ids, 0 none), since when and for how long (every viewer's model reads it). */
	public int pose;
	public long poseAt;
	public int poseTicks;
	/** The golden kneel after the Void is thrown out, until. */
	public long kneelUntil;
	/** Round 3: Golden Sense (Shift+V) runs until. */
	public long senseUntil;
	/** Round 3, the Void: Umbral Shroud (V) and Shadow Meld (Shift+V) run until. */
	public long shroudUntil;
	public long meldUntil;

	/** Moveset 3 (v0.18.11): the body clip playing (a {@code SentryAnim}, 0 none) and since when. */
	public int anim;
	public long animAt;
	/** Sun Breaker charging since (0 = off). */
	public long chargeStart;
	/** The creature in his hands: Sky Drag, Golden Cyclone (-1 none). */
	public int heldId = -1;
	/** R is Chase until. */
	public long chaseUntil;

	/** v0.18.11: a killing blow burst him into light: he rebuilds until (0 = never). */
	public long reformUntil;

	// ---------------------------------------------------------------- the takeover
	/** The Void has the body since (0 = no takeover). */
	public long takeoverStart;
	/** Shame Rooms cleared so far, 0..3. */
	public int room;
	/** The current room started at (server time, for the plausibility check). */
	public long roomStartedAt;
	/** The mind screen is shut until (the first 30 s, and +20 s after a failed room). */
	public long mindLockedUntil;
	/** The Void's control of the body, 100 .. 0 (v0.18.11): each room cleared takes a third, helpers drain it; at 0 he is free ({@code VoidTakeover.control}). */
	public float grip = 100f;
	/** v0.18.11: staggered by a big hit until (it can't be again before {@code staggerReadyAt}). */
	public long staggerUntil;
	public long staggerReadyAt;
	/** The last tick he was here in the takeover: the time away is taken out of it when he comes back. */
	public long takeoverSeen;
	/** The entity the Void is after right now (-1 none), so the owner's client faces it. */
	public int takeoverTarget = -1;

	public static final int POSE_NONE = 0;
	/** Sentry: Skyward Hurl (both arms thrown up), Sunfall leap / dive, Golden Guardian (arms spread, face up), Molecular Shield (arms crossed, then open), the Haymaker wind-up. */
	public static final int POSE_HURL = 1, POSE_LEAP = 2, POSE_DIVE = 3, POSE_GUARDIAN = 4, POSE_SHIELD = 5, POSE_HAYMAKER = 6;
	/** Round 3: Solar Flare (fists to the chest, then flung out), Golden Sense (two fingers to the temple, head up), the Flight Boost (fists driven forward). */
	public static final int POSE_FLARE = 7, POSE_SENSE = 8, POSE_BOOST = 9;
	/** Void: Erase (hand out, fingers spread), Shadow Pool (pointing down), Swallow (fist closing), Nightmare (arms wide, head back), Eclipse (arms raised), Blot Out (pulling in), Shadow Clones (palms out low), Impale (a thrust). */
	public static final int POSE_ERASE = 10, POSE_POOL = 11, POSE_SPHERE = 12, POSE_NIGHTMARE = 13, POSE_ECLIPSE = 14, POSE_BLOT = 15, POSE_CLONES = 16, POSE_IMPALE = 17;
	/** Round 3, the Void: Umbral Shroud (arms wrapped round himself), Shadow Meld (a crouch, sinking). */
	public static final int POSE_SHROUD = 18, POSE_MELD = 19;

	public SentryState() {
	}

	/** Any of moveset 3's running fields is set. */
	public boolean strikesRunning() {
		return anim != 0 || chargeStart != 0L || heldId >= 0 || chaseUntil != 0L;
	}

	public void clearStrikes() {
		anim = 0;
		chargeStart = 0L;
		heldId = -1;
		chaseUntil = 0L;
	}

	public boolean inTakeover() {
		return takeoverStart > 0L;
	}

	public SentryState copy() {
		SentryState n = new SentryState();
		n.hasPower = hasPower;
		n.sun = sun;
		n.voidLevel = voidLevel;
		n.voidForm = voidForm;
		n.suitOn = suitOn;
		n.suitAuto = suitAuto;
		n.suitChangedAt = suitChangedAt;
		n.flying = flying;
		n.calming = calming;
		n.abilityReadyAt = new HashMap<>(abilityReadyAt);
		n.letOutLockedUntil = letOutLockedUntil;
		n.letOutTrialStart = letOutTrialStart;
		n.formChangedAt = formChangedAt;
		n.beamStart = beamStart;
		n.sunsStart = sunsStart;
		n.shieldUntil = shieldUntil;
		n.nightfallUntil = nightfallUntil;
		n.gripTarget = gripTarget;
		n.gripStart = gripStart;
		n.pose = pose;
		n.poseAt = poseAt;
		n.poseTicks = poseTicks;
		n.kneelUntil = kneelUntil;
		n.senseUntil = senseUntil;
		n.shroudUntil = shroudUntil;
		n.meldUntil = meldUntil;
		n.takeoverStart = takeoverStart;
		n.room = room;
		n.roomStartedAt = roomStartedAt;
		n.mindLockedUntil = mindLockedUntil;
		n.grip = grip;
		n.takeoverTarget = takeoverTarget;
		n.staggerUntil = staggerUntil;
		n.staggerReadyAt = staggerReadyAt;
		n.takeoverSeen = takeoverSeen;
		n.reformUntil = reformUntil;
		n.anim = anim;
		n.animAt = animAt;
		n.chargeStart = chargeStart;
		n.heldId = heldId;
		n.chaseUntil = chaseUntil;
		return n;
	}

	public CompoundTag save() {
		CompoundTag t = new CompoundTag();
		t.putBoolean("has_power", hasPower);
		t.putFloat("sun", sun);
		t.putFloat("void", voidLevel);
		t.putBoolean("void_form", voidForm);
		t.putBoolean("suit_on", suitOn);
		t.putBoolean("suit_auto", suitAuto);
		t.putLong("suit_changed", suitChangedAt);
		t.putBoolean("flying", flying);
		t.putBoolean("calming", calming);
		CompoundTag cds = new CompoundTag();
		abilityReadyAt.forEach(cds::putLong);
		t.put("ready_at", cds);
		t.putLong("let_out_locked", letOutLockedUntil);
		t.putLong("let_out_trial", letOutTrialStart);
		t.putLong("form_changed", formChangedAt);
		t.putLong("beam_start", beamStart);
		t.putLong("suns_start", sunsStart);
		t.putLong("shield_until", shieldUntil);
		t.putLong("nightfall_until", nightfallUntil);
		t.putInt("grip_target", gripTarget);
		t.putLong("grip_start", gripStart);
		t.putInt("pose", pose);
		t.putLong("pose_at", poseAt);
		t.putInt("pose_ticks", poseTicks);
		t.putLong("kneel_until", kneelUntil);
		t.putLong("sense_until", senseUntil);
		t.putLong("shroud_until", shroudUntil);
		t.putLong("meld_until", meldUntil);
		t.putLong("takeover_start", takeoverStart);
		t.putInt("room", room);
		t.putLong("room_started", roomStartedAt);
		t.putLong("mind_locked", mindLockedUntil);
		t.putFloat("grip", grip);
		t.putInt("takeover_target", takeoverTarget);
		t.putLong("stagger_until", staggerUntil);
		t.putLong("stagger_ready", staggerReadyAt);
		t.putLong("takeover_seen", takeoverSeen);
		t.putLong("reform_until", reformUntil);
		t.putInt("anim", anim);
		t.putLong("anim_at", animAt);
		t.putLong("charge_start", chargeStart);
		t.putInt("held_id", heldId);
		t.putLong("chase_until", chaseUntil);
		return t;
	}

	public static SentryState load(CompoundTag t) {
		SentryState s = new SentryState();
		s.hasPower = t.getBoolean("has_power");
		s.sun = t.getFloat("sun");
		s.voidLevel = t.getFloat("void");
		s.voidForm = t.getBoolean("void_form");
		boolean merged = s.voidForm && t.getLong("takeover_start") == 0L;
		s.suitOn = t.contains("suit_on") ? t.getBoolean("suit_on") : merged; // (merged before v0.18.11: the Void suit was simply there)
		s.suitAuto = t.contains("suit_auto") ? t.getBoolean("suit_auto") : merged;
		s.suitChangedAt = t.getLong("suit_changed");
		s.flying = t.getBoolean("flying");
		s.calming = t.getBoolean("calming");
		CompoundTag cds = t.getCompound("ready_at");
		for (String k : cds.getAllKeys()) {
			s.abilityReadyAt.put(k, cds.getLong(k));
		}
		s.letOutLockedUntil = t.getLong("let_out_locked");
		s.letOutTrialStart = t.getLong("let_out_trial");
		s.formChangedAt = t.getLong("form_changed");
		s.beamStart = t.getLong("beam_start");
		s.sunsStart = t.getLong("suns_start");
		s.shieldUntil = t.getLong("shield_until");
		s.nightfallUntil = t.getLong("nightfall_until");
		s.gripTarget = t.contains("grip_target") ? t.getInt("grip_target") : -1;
		s.gripStart = t.getLong("grip_start");
		s.pose = t.getInt("pose");
		s.poseAt = t.getLong("pose_at");
		s.poseTicks = t.getInt("pose_ticks");
		s.kneelUntil = t.getLong("kneel_until");
		s.senseUntil = t.getLong("sense_until");
		s.shroudUntil = t.getLong("shroud_until");
		s.meldUntil = t.getLong("meld_until");
		s.calming = false; // round 3: Calm is gone
		s.takeoverStart = t.getLong("takeover_start");
		s.room = t.getInt("room");
		s.roomStartedAt = t.getLong("room_started");
		s.mindLockedUntil = t.getLong("mind_locked");
		s.grip = t.contains("grip") ? t.getFloat("grip") : 100f;
		s.takeoverTarget = t.contains("takeover_target") ? t.getInt("takeover_target") : -1;
		s.staggerUntil = t.getLong("stagger_until");
		s.staggerReadyAt = t.getLong("stagger_ready");
		s.takeoverSeen = t.getLong("takeover_seen");
		s.reformUntil = t.getLong("reform_until");
		s.anim = t.getInt("anim");
		s.animAt = t.getLong("anim_at");
		s.chargeStart = t.getLong("charge_start");
		s.heldId = t.contains("held_id") ? t.getInt("held_id") : -1;
		s.chaseUntil = t.getLong("chase_until");
		return s;
	}

	public static final Codec<SentryState> CODEC = CompoundTag.CODEC.xmap(SentryState::load, SentryState::save);
}
