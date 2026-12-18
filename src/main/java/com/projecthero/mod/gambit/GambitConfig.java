package com.projecthero.mod.gambit;

/** v0.18.2 Gambit: every number of the power. Damage in health points (2 = one heart), times in ticks, distances in blocks. */
public final class GambitConfig {
	private GambitConfig() {
	}

	private static final int S = 20;

	// ---- the body. v0.18.7 rework (user: "Gambits abilities when hes not using his kinetic charged objects powers should be the same as
	// super soldier"): Super Soldier's body, read from SuperSoldierConfig so the two stay the same -- speed, health, jump, safe fall,
	// knockback resistance, attack speed, 30% less damage, Resistance I, Regeneration I, Speed I, out-of-combat healing, no Poison or Nausea.
	/** "the moves when he isnt using his powers should he slightly higher than super soldier": a punch 5.75 (Super Soldier 5, +15%). */
	public static final double MELEE = 5.75;
	/** Super Soldier's 0.7 (30% less). Was 10% less, falls 75% less. */
	public static final float DAMAGE_TAKEN = com.projecthero.mod.supersoldier.SuperSoldierConfig.DAMAGE_TAKEN_FACTOR;

	// ---- dodging: only while he's on the move, and worse with someone on top of him
	public static final float DODGE_FAR = 0.45f;
	public static final float DODGE_CLOSE = 0.20f;
	public static final double DODGE_CLOSE_RANGE = 4.0;
	/** Moving at least this far a tick counts as on the move (walking is about 0.2). */
	public static final double MOVING_SPEED = 0.08;
	/** He still counts as moving this long after he stops. */
	public static final int MOVING_GRACE = 6;

	// ---- Kinetic Charge (0..100): only moving and dodging fill it
	public static final float CHARGE_MAX = 100f;
	public static final float CHARGE_START = 50f;
	public static final float CHARGE_PER_BLOCK = 1.3f;
	/** Faster than this a tick counts as this fast (no filling it from an elytra or a horse's worth of speed). */
	public static final double CHARGE_SPEED_CAP = 0.5;
	public static final float CHARGE_PER_DODGE = 12f;
	/** v0.18.7 (user: "it should be craftable and diamond level snd give him 30% increased charge Regeneration"): the full suit, x1.3 on all of it. */
	public static final float SUIT_CHARGE_MULT = 1.3f;
	public static final int DODGE_CHARGE_GAP = 8;
	public static final int SYNC_INTERVAL = 5;

	// ---- Lucky Draw: every tenth card
	public static final int ACE_EVERY = 10;
	public static final float ACE_MULT = 2f;

	// ---- R: Charged Cards
	public static final float CARD_DAMAGE = 8f; // v0.18.7: was 7 (Super Soldier's combo hit 7, +14%)
	public static final int CARD_COOLDOWN = 9;
	public static final int CARD_RELEASE = 3;
	public static final double CARD_SPEED = 1.7;
	public static final int CARD_LIFE = 28;
	/** Held this long, R throws the fan instead. */
	public static final int FAN_HOLD = 8;
	public static final int FAN_CARDS = 5;
	public static final float FAN_DAMAGE = 7f; // v0.18.7: was 6, so three of them (21) stay above the free moves
	public static final float FAN_SPREAD = 7f;
	/** One creature can't take more than this many cards of a fan. */
	public static final int FAN_MAX_PER_TARGET = 3;
	public static final float FAN_COST = 12f;
	public static final int FAN_COOLDOWN = 30;
	// v0.18.7 Shift+R tap: Piercing Card. Slower, through up to three creatures. Free (Super Soldier's Uppercut 10, +15%).
	public static final float PIERCE_DAMAGE = 11.5f;
	public static final int PIERCE_TARGETS = 3;
	public static final int PIERCE_RELEASE = 6;
	public static final double PIERCE_SPEED = 1.1;
	public static final int PIERCE_LIFE = 36;
	public static final int PIERCE_COOLDOWN = 30;
	// v0.18.7 Shift+R hold: Card Volley. Three cards one after another at what he aims at, light homing.
	public static final int VOLLEY_CARDS = 3;
	public static final int VOLLEY_GAP = 3;
	public static final float VOLLEY_DAMAGE = 8f;
	public static final double VOLLEY_RANGE = 24.0;
	public static final float VOLLEY_COST = 12f;
	public static final int VOLLEY_COOLDOWN = 30;

	// ---- G: Bo Staff
	public static final float[] STAFF_DAMAGE = { 8f, 8f, 14f }; // v0.18.7: was 7, 7, 12 (Super Soldier's combo hit 7 and Flying Kick 12, +14-17%)
	public static final int[] STAFF_HIT = { 4, 4, 7 };
	public static final int[] STAFF_COOLDOWN = { 9, 9, 24 };
	public static final int COMBO_WINDOW = 30;
	public static final double STAFF_REACH = 4.2;
	public static final double STAFF_ARC_COS = 0.35;
	public static final double BLAST_RADIUS = 3.0;
	public static final float BLAST_SPLASH = 7f; // v0.18.7: was 6
	public static final double BLAST_KNOCKBACK = 1.1;
	/** The staff stays in his hand this long after a staff move. */
	public static final int STAFF_LINGER = 3 * S;
	// v0.18.7 Shift+G: Staff Sweep. A full spin, everything around him. Free (Super Soldier's Roundhouse 11, +14%).
	public static final float SWEEP_DAMAGE = 12.5f;
	public static final int SWEEP_HIT = 6;
	public static final double SWEEP_RADIUS = 4.0;
	public static final double SWEEP_KNOCKBACK = 1.0;
	public static final int SWEEP_COOLDOWN = 5 * S;

	// ---- Z: 52 Pickup
	public static final int PICKUP_CARDS = 52;
	public static final int PICKUP_PER_TICK = 4;
	public static final int PICKUP_RELEASE = 8;
	public static final float PICKUP_DAMAGE = 2f;
	public static final float PICKUP_MAX_PER_TARGET = 36f;
	public static final double PICKUP_RANGE = 22.0;
	public static final double PICKUP_SPEED = 0.95;
	public static final int PICKUP_LIFE = 44;
	public static final float PICKUP_COST = 45f;
	public static final int PICKUP_COOLDOWN = 14 * S;
	// v0.18.7 Shift+Z: House of Cards. A ring of cards bursts out all round him.
	public static final int RING_CARDS = 24;
	public static final int RING_RELEASE = 8;
	public static final float RING_DAMAGE = 4f;
	public static final float RING_MAX_PER_TARGET = 12f;
	public static final double RING_SPEED = 0.9;
	public static final int RING_LIFE = 16;
	public static final float RING_COST = 30f;
	public static final int RING_COOLDOWN = 10 * S;

	// ---- X: Cajun Vault
	public static final double VAULT_SPEED = 1.15;
	public static final double VAULT_LIFT = 0.72;
	public static final int VAULT_PLANT = 3;
	/** Nothing hits him for this long from the plant. */
	public static final int VAULT_SAFE = 14;
	public static final int VAULT_NO_FALL = 3 * S;
	public static final int MINE_CARDS = 4;
	public static final int MINE_ARM = 8;
	public static final int MINE_LIFE = 34;
	public static final float MINE_DAMAGE = 7f; // v0.18.7: was 6
	public static final double MINE_RADIUS = 2.3;
	public static final double MINE_TRIGGER = 1.4;
	public static final float VAULT_COST = 10f;
	public static final int VAULT_COOLDOWN = 5 * S;

	// ---- V: Charge Object
	public static final int ITEM_RELEASE = 10;
	public static final float ITEM_DAMAGE = 16f; // v0.18.7: was 14 (the staff's finisher is 14 now)
	public static final double ITEM_RADIUS = 3.0;
	public static final double ITEM_SPEED = 1.35;
	public static final int ITEM_LIFE = 60;
	public static final float ITEM_COST = 10f;
	public static final int ITEM_COOLDOWN = 3 * S;
	public static final double BLOCK_RANGE = 16.0;
	public static final int BLOCK_FUSE = 30;
	public static final float BLOCK_DAMAGE = 20f; // v0.18.7: was 18
	public static final double BLOCK_RADIUS = 3.5;
	/** Blocks this hard (obsidian) or harder never take a charge. */
	public static final float BLOCK_MAX_HARDNESS = 30f;
	public static final float BLOCK_COST = 15f;
	public static final int BLOCK_COOLDOWN = 5 * S;
	/** The edge of any of his blasts does this share. */
	public static final float BLAST_EDGE = 0.5f;

	// ---- C: Royal Flush. Ten, Jack, Queen, King, Ace: 40 in all
	public static final float[] ROYAL_DAMAGE = { 6f, 7f, 8f, 9f, 10f };
	public static final int[] ROYAL_THROW = { 24, 30, 36, 42, 50 };
	public static final int ROYAL_TICKS = 60;
	public static final double ROYAL_RANGE = 40.0;
	public static final double ROYAL_SPEED = 1.8;
	public static final double ROYAL_SPLASH_RADIUS = 2.2;
	public static final float ROYAL_SPLASH = 0.5f;
	public static final float ROYAL_COST = 60f;
	public static final int ROYAL_COOLDOWN = 45 * S;
	// v0.18.7 Shift+C: Ace of Spades. One big card charged over his head, then thrown; half to those near the hit.
	public static final float ACE_DAMAGE = 30f;
	public static final int ACE_THROW = 14;
	public static final double ACE_SPEED = 1.6;
	public static final float ACE_COST = 35f;
	public static final int ACE_COOLDOWN = 20 * S;

	// ---- with Rogue
	public static final double DUO_RANGE = 16.0;
	public static final float DUO_MULT = 1.10f;
}
