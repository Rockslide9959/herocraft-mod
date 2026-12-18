package com.projecthero.mod.gambit.data;

import java.util.HashMap;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * v0.18.2 Gambit: the power on one player ({@code projecthero:gambit_state}): persistent, kept on death, synced to everyone (the HUD, the
 * poses, the staff and the cards in his hands read it). Only {@code Gambit} changes it. Times are game times (0 = never).
 */
public final class GambitState {
	/** {@link #move}. */
	public static final int NONE = 0, THROW = 1, FAN = 2, STAFF_1 = 3, STAFF_2 = 4, STAFF_3 = 5, PICKUP = 6, VAULT = 7, CHARGE_ITEM = 8,
			CHARGE_BLOCK = 9, ROYAL = 10, DODGE = 11, AWAKEN = 12,
			// v0.18.7 the Shift moves (Shift+X plays VAULT backwards, Shift+V is CHARGE_BLOCK)
			PIERCE = 13, VOLLEY = 14, SWEEP = 15, RING = 16, ACE = 17;

	public boolean hasPower;
	/** 0..100 Kinetic Charge. */
	public float charge;
	/** Cards thrown towards the next Ace (0..9). */
	public int cards;
	/** The move being played, when it started, and one number about it (the vault's direction, the dodge's side). */
	public int move;
	public long moveStart;
	public int moveArg;
	/** R held since this time. */
	public long holdStart;
	/** The bo staff is in his hand until this time. */
	public long staffUntil;
	/** Move id -> game time it is ready again. */
	public Map<String, Long> abilityReadyAt;

	public GambitState() {
		this(false, 0f, 0, NONE, 0L, 0, 0L, 0L, Map.of());
	}

	public GambitState(boolean hasPower, float charge, int cards, int move, long moveStart, int moveArg, long holdStart, long staffUntil,
			Map<String, Long> abilityReadyAt) {
		this.hasPower = hasPower;
		this.charge = charge;
		this.cards = cards;
		this.move = move;
		this.moveStart = moveStart;
		this.moveArg = moveArg;
		this.holdStart = holdStart;
		this.staffUntil = staffUntil;
		this.abilityReadyAt = new HashMap<>(abilityReadyAt);
	}

	public GambitState copy() {
		return new GambitState(hasPower, charge, cards, move, moveStart, moveArg, holdStart, staffUntil, abilityReadyAt);
	}

	public static final Codec<GambitState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("has_power", false).forGetter(s -> s.hasPower),
			Codec.FLOAT.optionalFieldOf("charge", 0f).forGetter(s -> s.charge),
			Codec.INT.optionalFieldOf("cards", 0).forGetter(s -> s.cards),
			Codec.INT.optionalFieldOf("move", NONE).forGetter(s -> s.move),
			Codec.LONG.optionalFieldOf("move_start", 0L).forGetter(s -> s.moveStart),
			Codec.INT.optionalFieldOf("move_arg", 0).forGetter(s -> s.moveArg),
			Codec.LONG.optionalFieldOf("hold_start", 0L).forGetter(s -> s.holdStart),
			Codec.LONG.optionalFieldOf("staff_until", 0L).forGetter(s -> s.staffUntil),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("ability_ready_at", Map.of()).forGetter(s -> new HashMap<>(s.abilityReadyAt))
	).apply(i, GambitState::new));
}
