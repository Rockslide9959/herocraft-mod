package com.projecthero.mod.saiyan.kit;

/**
 * v0.18.2: every number of the move kit (cooldowns in ticks, ranges in blocks). A damage is a pair {Power 0%, Power 100%}:
 * the form's Power % places the hit between them ({@code Saiyan.powered}) and nothing goes above the second. Every second value
 * is twice the first; Super Saiyan 2's critical relies on that.
 * No move costs Ki: that is for the forms (the two Kaioken beams cost health, like Kaioken itself).
 *
 * <pre>
 *   v0.18.5 Goku-style kit (every form but the apes)
 *   key            move                   damage                                     cooldown
 *   left click     Combo                  8.3-16.7 x4, then 13.1-26.2                0.6 s after the 5th hit
 *                                         (v0.18.7: Super Saiyan Blue punches 15, as the Kryptonian)
 *   R              Saiyan Rush            20-40 in all                               4 s
 *   Shift+R        Dragon Throw           18-36 in all: 40% as he lets go, 60% on    10 s
 *                                         the crash; whoever it crashes into 9-18
 *   G tap          Ki Blast Volley        4-8 a blast, 6 blasts                      6 s
 *   G hold         Kamehameha             a pulse every 0.5 s of 3-6 (at full charge),18 s
 *                                         up to 3x held to 10 s. v0.18.7 (user): it charges 1.5 s at the
 *                                         least (let go sooner and it keeps charging), fires on its own at
 *                                         10 s, and fires 4 s (1.5 s held) to 7 s (10 s held): 8-14 pulses,
 *                                         a tap about 18-36 in all, a full 10 s charge about 126-252
 *   G hold, X      Instant Kamehameha     teleport beside the target (30 blocks), fire at once   (shares the Kamehameha's)
 *   Shift+G        Ki Explosion           15-30, 6 x 20 box                          8 s
 *   X tap          Instant Transmission   -                                          8 s
 *   X hold         ...its menu            -                                          30 s   ({@code saiyan.beacon.KiTransmission})
 *   Shift+X        Afterimage             -                                          6 s
 *   C              Kiai Burst             10-20, radius 5                            8 s
 *   Shift+C        Earth Breaker          16-32, radius 7                            12 s
 *   V hold         Charge Ki              -
 *   Shift+V        Solar Flare            blind + stun 3 s, radius 10                20 s
 *   Z              the form's ultimate    (Base: the Spirit Bomb, {@link SaiyanSpiritBomb}) -- {@link SaiyanKitSignature}
 *   Shift+Z        the form's strong move -- {@link SaiyanKitSignature}
 * </pre>
 * Removed in v0.18.5: Meteor Strike, Destructo Disc, Final Flash (Vegeta's), the Auto-Counter stance (Ultra Instinct counters on its own).
 */
public final class SaiyanKitConfig {
	private SaiyanKitConfig() {
	}

	// ---------------------------------------------------------------- v0.18.7: the per-hit caps (user: "keep it matching thor")
	/**
	 * No single Saiyan hit goes over {@link #MAX_HIT} 60 (Thor's {@code ThorKit.MAX_HIT}), whatever stacks on it: Power past 100%
	 * (Potara), the Kaioken steps, Super Saiyan 2's crit, God's armour pierce. Ultra Instinct -Sign-, Mastered Ultra Instinct and Ultra
	 * Ego hit up to {@link #MAX_HIT_ULTIMATE} 100 ("they can be stronger but not too much stronger"). The Spirit Bomb and Final Flash
	 * are their own (the user set them at 500-1000 / 150-300).
	 */
	public static final float MAX_HIT = 60f, MAX_HIT_ULTIMATE = 100f;

	// ---------------------------------------------------------------- left click: the combo
	/**
	 * v0.18.7 (user: "make ssb deal 15 damage per punch same as kryptonian"): the whole ladder scaled by 15 / 12.6 (was 7-14 and 11-22),
	 * so Super Saiyan Blue (Power 80%) punches exactly 15 and every form moves the same way: Base 8.3, Mastered Ultra Instinct 16.7.
	 */
	public static final float[] PUNCH = { 25f / 3f, 50f / 3f };
	public static final float[] FINISHER = { 275f / 21f, 550f / 21f };
	public static final int COMBO_HITS = 5;
	/** The fastest the combo steps: one hit every this many ticks. */
	public static final int COMBO_STEP_TICKS = 5;
	/** Idle this long and the combo starts over. */
	public static final int COMBO_RESET_TICKS = 30;
	public static final int COMBO_RECOVERY = 12;
	public static final double COMBO_RANGE = 3.6;
	public static final double COMBO_FINISH_KNOCKBACK = 1.6;
	public static final double COMBO_FINISH_LIFT = 0.35;

	// ---------------------------------------------------------------- R: Saiyan Rush
	public static final float[] RUSH_TOTAL = { 20f, 40f };
	/** The last hit's share of the total. */
	public static final float RUSH_FINISH_SHARE = 0.4f;
	public static final int RUSH_COOLDOWN = 80;
	public static final double RUSH_SPEED = 1.5;
	/** 6 blocks. */
	public static final int RUSH_TICKS = 4;
	public static final int RUSH_HITS = 4, RUSH_KAIOKEN_HITS = 6, RUSH_ULTRA_HITS = 8;
	public static final float RUSH_KAIOKEN_COOLDOWN = 0.7f;
	public static final double RUSH_KNOCKBACK = 1.7;
	public static final double RUSH_LIFT = 0.4;
	public static final double DRAGON_REACH = 12.0;
	public static final double DRAGON_WIDTH = 1.4;

	// ---------------------------------------------------------------- Shift+R: Dragon Throw (v0.18.5; Meteor Strike is gone)
	/** About the old Meteor Strike. */
	public static final float[] THROW_TOTAL = { 18f, 36f };
	/** The share of the total dealt as he lets go; the rest lands with the crash. */
	public static final float THROW_RELEASE_SHARE = 0.4f;
	/** Whoever the thrown one crashes into takes this share of the total. */
	public static final float THROW_SPLASH_SHARE = 0.5f;
	public static final int THROW_COOLDOWN = 200;
	public static final double THROW_RANGE = 5.0;
	/** Pulled in front for {@link #THROW_GRAB} ticks, whirled round for {@link #THROW_SPIN} (two turns), then let go. */
	public static final int THROW_GRAB = 3, THROW_SPIN = 12;
	public static final double THROW_RADIUS = 1.9, THROW_SPEED = 2.2, THROW_LIFT = 0.35;
	/** The flight is watched this long for a crash. */
	public static final int THROW_FLIGHT = 30;

	// ---------------------------------------------------------------- G: Ki Blast Volley
	public static final float[] BLAST = { 4f, 8f };
	public static final int BLAST_SHOTS = 6;
	public static final int BLAST_EVERY = 6;
	public static final int BLAST_COOLDOWN = 120;
	public static final double BLAST_SPEED = 1.4;
	/** Super Saiyan's spheres. */
	public static final double BLAST_SSJ_SPEED = 1.25;
	public static final double BLAST_RANGE = 48.0;
	public static final float BLAST_SIZE = 0.28f;
	/** How far a sphere can turn each tick toward what it is after, in degrees. */
	public static final double BLAST_TURN = 14.0;

	// ---------------------------------------------------------------- hold G: Kamehameha (v0.18.3: was Shift+G)
	/** G held this long (ticks) is the Kamehameha; let go sooner it is the Ki Blast Volley. Those ticks count toward the charge. */
	public static final int KAME_HOLD_TICKS = 5;
	public static final float[] BEAM = { 30f, 60f };
	/** The share of that at no charge. */
	public static final float BEAM_MIN_SHARE = 0.35f;
	/** v0.18.3: 2.5 s to full (was 3 s). */
	public static final int BEAM_FULL_CHARGE = 50;
	/**
	 * v0.18.7 (user: "make all the beam attacks function similarly"): every Saiyan beam (the Kamehameha and every form beam) charges at
	 * least this long from the key going down (1.5 s). Let go sooner and it keeps charging until then, then fires.
	 */
	public static final int BEAM_MIN_CAST = 30;
	/** v0.18.3: a beam may be held this long from the key going down (10 s), then it fires on its own. v0.18.7: every beam. */
	public static final int BEAM_MAX_TOTAL = 200;
	/** ...and from full charge to then its damage climbs smoothly to this many times. No Ki for holding. */
	public static final float BEAM_OVER_MULT = 3f;
	/** ...and it grows this much wider by then. */
	public static final double BEAM_OVER_WIDTH = 0.3;
	/**
	 * Movement speed while charging and firing any Saiyan beam, as a share of the usual (in the air without flight the Saiyan hovers).
	 * v0.18.7 (user: "only make them 30% slower while charging and firing instead of basically stuck in place"): 0.7 for walking and
	 * flight, charge and fire alike (was 0.3 walking while charging and next to nothing while firing).
	 */
	public static final double BEAM_MOVE = 0.7;
	/**
	 * v0.18.7 (user): every beam fires {@link #BEAM_FIRE_MIN} ticks (4 s) when it was held {@link #BEAM_MIN_CAST} or less, up to
	 * {@link #BEAM_FIRE_MAX} (7 s) held to {@link #BEAM_MAX_TOTAL}, in a straight line between (v0.18.5 was 6-10 s by the charge; the form
	 * beams had their own fixed 2-6 s).
	 */
	public static final int BEAM_FIRE_MIN = 80, BEAM_FIRE_MAX = 140;
	/** v0.18.7: a form beam's damage is its total over a tap's 8 pulses; held to 10 s each pulse climbs smoothly to this many times. */
	public static final float FORM_BEAM_OVER_MULT = 2f;
	/** 10 ticks apart, so a player takes all of them too. */
	public static final int BEAM_PULSE_EVERY = 10;
	/** v0.18.5: each Kamehameha pulse is this share of {@link #BEAM} (at its charge and overcharge): 12 pulses at 6 s = 1.2x, 20 at 10 s = 2x. */
	public static final float BEAM_PULSE_SHARE = 0.1f;
	/** v0.18.5 Instant Kamehameha (X while charging): beside the target within this, else this far along the look (walls stop it). */
	public static final double INSTANT_KAME_RANGE = 30.0;
	public static final double BEAM_RANGE = 20.0, BEAM_RANGE_CHARGE = 25.0;
	public static final double BEAM_WIDTH = 0.5, BEAM_WIDTH_CHARGE = 0.6;
	/** Super Saiyan Blue's Kamehameha is wider. */
	public static final double BEAM_SSB_WIDTH = 1.25;
	public static final float BEAM_BREAKS = 0.5f;
	public static final int BEAM_BREAKS_A_TICK = 24;
	public static final int BEAM_COOLDOWN = 360;

	// ---------------------------------------------------------------- Shift+G: Ki Explosion (v0.18.3)
	/** Everyone in the box takes this at the form's Power %. */
	public static final float[] EXPLOSION = { 15f, 30f };
	/** The box in front of the Saiyan along the look's yaw: this wide, this long, this tall (centred on the eyes). */
	public static final double EXPLOSION_WIDTH = 6.0, EXPLOSION_LENGTH = 20.0, EXPLOSION_HEIGHT = 4.0;
	public static final double EXPLOSION_KNOCKBACK = 1.2, EXPLOSION_LIFT = 0.3;
	public static final int EXPLOSION_COOLDOWN = 160;
	/** The thrust pose holds the Saiyan this long. */
	public static final int EXPLOSION_BUSY = 10;

	// ---------------------------------------------------------------- X: Instant Transmission
	public static final int BLINK_COOLDOWN = 160;
	public static final double BLINK_RANGE = 100.0;
	public static final int BLINK_WINDUP = 3;

	/** X held this long opens the menu. */
	public static final int TRANSMIT_HOLD = 8;
	public static final int TRANSMIT_CHANNEL = 40;
	public static final int TRANSMIT_COOLDOWN = 600;
	/** This far from where the channel began is moving. */
	public static final double TRANSMIT_STILL = 0.6;
	/** v0.18.3: less than this in one tick is being jostled by mobs around them, not moving (walking is 0.2+, a jump 0.4). */
	public static final double TRANSMIT_JOSTLE = 0.1;
	/** v0.18.3 (user): squadmates this close when Instant Transmission fires go with them (the menu jump and the X tap). */
	public static final double TRANSMIT_CARRY = 2.0;

	// ---------------------------------------------------------------- Shift+X: Afterimage
	public static final int AFTERIMAGE_COOLDOWN = 120;
	public static final double AFTERIMAGE_STEP = 5.0;
	public static final int AFTERIMAGE_TICKS = 60;

	// ---------------------------------------------------------------- C: Kiai Burst
	public static final float[] KIAI = { 10f, 20f };
	public static final int KIAI_COOLDOWN = 160;
	public static final double KIAI_RADIUS = 5.0;
	public static final int KIAI_WINDUP = 2;
	public static final double KIAI_KNOCKBACK = 1.6;
	public static final double KIAI_LIFT = 0.35;
	/** Mastered Ultra Instinct's wider Kiai Burst that launches them. */
	public static final double KIAI_ULTRA_RADIUS = 8.0;
	public static final double KIAI_ULTRA_LIFT = 0.95;

	// ---------------------------------------------------------------- Shift+C: Earth Breaker
	public static final float[] BREAKER = { 16f, 32f };
	public static final int BREAKER_COOLDOWN = 240;
	public static final double BREAKER_RADIUS = 7.0;
	public static final int BREAKER_RISE = 8;
	public static final double BREAKER_LIFT = 0.7;
	public static final int BREAKER_MAX = 80;

	// ---------------------------------------------------------------- Shift+V: Solar Flare (v0.18.5: was Base's Shift+Z)
	public static final int FLARE_COOLDOWN = 400;
	public static final double FLARE_RANGE = 10.0;
	public static final int FLARE_TICKS = 60;

	// ---------------------------------------------------------------- shared
	/** Knockback at Power 100% is this much more than at 0%. */
	public static final double KNOCKBACK_POWER = 0.6;
	/** Weakness (Exhausted) takes this share off melee. */
	public static final float WEAKNESS_MELEE = 0.4f;
	/** No fall damage until landing, or this long after a move that leaves the ground. */
	public static final int FALL_SAFE_TICKS = 60;
	/** After Instant Transmission, which can end 100 blocks up: until the first landing, or this long. */
	public static final int FALL_SAFE_LONG = 1200;
	/** How long an instant move's pose holds the other keys. */
	public static final int SHORT_BUSY = 8;
}
