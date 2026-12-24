package com.projecthero.mod.antman.data;

import java.util.HashMap;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * v0.18.11: the whole Ant-Man power for one player ({@code projecthero:antman_state}): persistent, kept through death and synced to
 * every client (others see the size, the helmet and the afterimages; the owner's HUD needs the tanks and the cooldowns). Only
 * {@code AntMan} and its move classes change it, always through a {@link #copy()}.
 */
public final class AntManState {
	public static final int SUIT_NONE = 0;
	public static final int SUIT_HANK = 1;
	public static final int SUIT_SCOTT = 2;

	public static final int SIZE_NORMAL = 0;
	public static final int SIZE_TINY = 1;
	public static final int SIZE_GIANT = 2;

	/** The suit is on and the kit live. */
	public boolean hasPower;
	/** The unique-powers rule refused it while the suit was on: off until the suit comes off and goes back on. */
	public boolean blocked;
	/** Which suit the kit is running (SUIT_*). */
	public int suit;
	/** SIZE_*: the size he is heading to (or at). */
	public int size;
	/** The scale he started the last size change from, and when (game time). */
	public float fromScale;
	public long sizeStart;
	/** Helmet on (N folds it into the collar). */
	public boolean helmetOn;
	public long helmetStart;
	public float red;
	public float blue;
	/** A dash / blink is leaving afterimages until this game time. */
	public long trailUntil;
	/** He has had the first-suit-up hint (the Guidebook chapter). */
	public boolean introduced;
	/** v0.18.11 round 10: a body animation every viewer draws (ANIM_*), started at {@link #animStart} (game time). */
	public int anim;
	public long animStart;
	public static final int ANIM_NONE = 0;
	/** The film's suit-up: a hand to the chest, then the suit grows out over him from the chest. */
	public static final int ANIM_SUIT_ON = 1;
	/** H: the same backwards, then the four pieces become the miniature. */
	public static final int ANIM_SUIT_OFF = 2;
	/** Giant Fist: one arm grows huge for a punch. */
	public static final int ANIM_FIST = 3;
	public final Map<String, Long> abilityReadyAt;

	public AntManState() {
		this(false, false, SUIT_NONE, SIZE_NORMAL, 1f, 0L, true, 0L, 100f, 100f, 0L, false, ANIM_NONE, 0L, new HashMap<>());
	}

	public AntManState(boolean hasPower, boolean blocked, int suit, int size, float fromScale, long sizeStart, boolean helmetOn, long helmetStart,
			float red, float blue, long trailUntil, boolean introduced, int anim, long animStart, Map<String, Long> abilityReadyAt) {
		this.hasPower = hasPower;
		this.blocked = blocked;
		this.suit = suit;
		this.size = size;
		this.fromScale = fromScale;
		this.sizeStart = sizeStart;
		this.helmetOn = helmetOn;
		this.helmetStart = helmetStart;
		this.red = red;
		this.blue = blue;
		this.trailUntil = trailUntil;
		this.introduced = introduced;
		this.anim = anim;
		this.animStart = animStart;
		this.abilityReadyAt = new HashMap<>(abilityReadyAt);
	}

	public AntManState copy() {
		return new AntManState(hasPower, blocked, suit, size, fromScale, sizeStart, helmetOn, helmetStart, red, blue, trailUntil, introduced, anim, animStart, abilityReadyAt);
	}

	public static final Codec<AntManState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("has_power", false).forGetter(s -> s.hasPower),
			Codec.BOOL.optionalFieldOf("blocked", false).forGetter(s -> s.blocked),
			Codec.INT.optionalFieldOf("suit", 0).forGetter(s -> s.suit),
			Codec.INT.optionalFieldOf("size", 0).forGetter(s -> s.size),
			Codec.FLOAT.optionalFieldOf("from_scale", 1f).forGetter(s -> s.fromScale),
			Codec.LONG.optionalFieldOf("size_start", 0L).forGetter(s -> s.sizeStart),
			Codec.BOOL.optionalFieldOf("helmet_on", true).forGetter(s -> s.helmetOn),
			Codec.LONG.optionalFieldOf("helmet_start", 0L).forGetter(s -> s.helmetStart),
			Codec.FLOAT.optionalFieldOf("red", 100f).forGetter(s -> s.red),
			Codec.FLOAT.optionalFieldOf("blue", 100f).forGetter(s -> s.blue),
			Codec.LONG.optionalFieldOf("trail_until", 0L).forGetter(s -> s.trailUntil),
			Codec.BOOL.optionalFieldOf("introduced", false).forGetter(s -> s.introduced),
			Codec.INT.optionalFieldOf("anim", 0).forGetter(s -> s.anim),
			Codec.LONG.optionalFieldOf("anim_start", 0L).forGetter(s -> s.animStart),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("ability_ready_at", Map.of()).forGetter(s -> new HashMap<>(s.abilityReadyAt))
	).apply(i, AntManState::new));
}
