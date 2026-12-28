package com.projecthero.mod.titanshifter;

import com.projecthero.mod.config.VersionedConfig;

/**
 * Balance config for the Titan Shifter Hero-Tier power (v0.12.31), at
 * {@code config/projecthero_titan_shifter.json}. Same hand-rolled GSON approach as
 * {@link com.projecthero.mod.titan.TitanConfig}. Every value here is a default for the
 * {@link TitanType#GENERIC_TITAN} form; later Titan types read their own stats from {@link TitanType}.
 *
 * <p>Ticks: 20 per second. Two things are baked in at registration and need a full game restart to change:
 * the Titan's hit-box ({@link Stats#heightBlocks}/{@link Stats#widthBlocks}) and nothing else -- every other
 * value is re-read live.
 */
public final class TitanShifterConfig {
	private static TitanShifterConfig instance = new TitanShifterConfig();

	/**
	 * Config schema, bumped whenever a default changes in a way a stale file must not override (see {@link #load}).
	 * Deliberately a nullable {@link Integer} with no initialiser: GSON builds the object through the no-arg
	 * constructor, so an {@code int} defaulting to 2 would read as "2" for a v0.12.31 file that has no such key.
	 */
	public Integer configVersion;

	// v0.18.2 (user: "I want those gone aswell"): the 30-damage MAX_HIT cap is gone (it was static, never a config key).

	public Stats stats = new Stats();
	public Damage damage = new Damage();
	public Abilities abilities = new Abilities();
	public Transformation transformation = new Transformation();
	public Resistances resistances = new Resistances();
	public Effects effects = new Effects();
	public World world = new World();
	public Energy energy = new Energy();
	public Emergency emergency = new Emergency();
	/** v0.17.5 (user): Titan charges -- how many shifts each Titan has stored, and how fast they come back. */
	public Charges charges = new Charges();
	/** v0.16.7 (user, Titan revamp): the nape weak point, defeat / cut-out penalty. */
	public Nape nape = new Nape();
	/** v0.16.7 (user, Titan revamp): severed limbs. */
	public Limbs limbs = new Limbs();
	/** v0.16.7 (user, Titan revamp): Partial Shifting -- the human-form kit. */
	public Human human = new Human();
	/**
	 * v0.16.7 (user, Titan fixes): the revamp's move numbers, one section per Titan type (plus the moves every Titan
	 * shares). The impact ticks are not here: each is the contact frame of its GeckoLib clip and moving it would make the
	 * hit land out of step with the animation.
	 */
	public SharedMoves sharedMoves = new SharedMoves();
	public AttackTitan attackTitan = new AttackTitan();
	public ArmoredTitan armoredTitan = new ArmoredTitan();
	public FemaleTitan femaleTitan = new FemaleTitan();
	public BeastTitan beastTitan = new BeastTitan();

	public static final class Stats {
		/** The Attack Titan's hit-box height in blocks. v0.16.7 (user): 15 (was 11 since v0.12.32). */
		public double heightBlocks = 15.0;
		/** A player's 0.6 x 1.8 hit-box scaled to 15 blocks keeps its proportions: 0.6 * 15 / 1.8 = 5.0. */
		public double widthBlocks = 5.0;
		/** v0.18.11 (user: old strengths back): 500 / 25 / 8 again (the v0.17.7 tiers had 400 / 16 / 6). */
		public double maxHealth = 500.0;
		public double armor = 25.0;
		public double armorToughness = 8.0;
		public double knockbackResistance = 1.0;
		/** The MOVEMENT_SPEED attribute (spec: ~0.45). */
		public double movementSpeed = 0.45;
		/** Ridden speed = attribute x this. 0.55 keeps a heavy, ~8 blocks/s stride rather than a 14 blocks/s sprint. */
		public double riddenSpeedFactor = 0.55;
		public double stepHeight = 2.5;
		/** Plain jump (Space) launch velocity; a player's is 0.42. */
		public double jumpVelocity = 0.75;
		/** v0.12.34: hold Sprint while walking forward this long and the Titan breaks into a run. */
		public int runChargeTicks = 60;
		/** Ridden speed multiplier while running. */
		public double runSpeedMultiplier = 1.8;
	}

	public static final class Damage {
		// v0.17.7 City tier: the R combo is melee (11-14), the rest abilities (11-15); was 20 / 35 / 30 / 25 / 50 / 20
		// v0.18.7 (user: "buff titans damage to be on the lower spectrum of A tier like cyborgs powers"): matched by role to
		// Cyborg's kit -- melee 16-18, abilities 15-18, signatures 30 (his Nova; Rage / Crystal Fists x1.5 = 45, his Full Arsenal
		// Nova). Was 13 / 14 / 14 / 13 / 15 / 12.
		// v0.18.11 (user: old strengths back): every one of these back to its number before the v0.17.7 tiers.
		public double punch = 20.0;
		public double heavyPunch = 35.0;
		public double kick = 30.0;
		public double stomp = 25.0;
		/** Heavy Smash (Ability 2). */
		public double heavySmash = 50.0;
		public double leapLanding = 20.0;
		/** Multipliers on every Titan hit by target type. */
		public double playerFactor = 0.6;
		public double mobFactor = 1.0;
		/** A boss (max health above {@link #bossHealthThreshold}) loses at most this fraction of its max health per hit. */
		public double bossMaxFractionPerHit = 0.06;
		public double bossHealthThreshold = 300.0;
		public double punchKnockback = 1.6;
		public double smashKnockback = 3.2;
	}

	public static final class Abilities {
		public int punchCooldown = 16;        // 0.8 s
		public int smashCooldown = 160;       // 8 s
		public int smashChargeTicks = 20;
		public double smashSlowFactor = 0.25;
		public double smashRadius = 3.5;
		public int stompCooldown = 120;       // 6 s
		public double stompRadius = 6.0;
		public int leapCooldown = 100;        // 5 s
		public double leapVertical = 1.26;    // ~3x a normal jump
		public double leapHorizontal = 3.0;   // ~20 blocks of flight (measured)
		/** v0.12.35: a leap started while sprinting (or already running) launches this hard instead -- roughly twice as far. */
		public double leapSprintHorizontal = 6.5;
		public double leapSprintVertical = 1.5;
		public double leapLandingRadius = 5.0;
		public int roarCooldown = 300;        // 15 s
		/** v0.12.43: the roar outlines everything within this many blocks in BLUE, for the shifter's own client only, for roarHighlightTicks. */
		public double roarHighlightRadius = 50.0;
		public int roarHighlightTicks = 200;  // 10 s
		/** v0.12.35: 12 -> 32; the roar now reaches everything in a cylinder this wide, from below the Titan's feet to above its head. */
		public double roarRadius = 32.0;
		public int roarWeaknessTicks = 240;   // Weakness II, 12 s
		public int roarSlownessTicks = 240;   // Slowness III, 12 s
		public int roarNauseaTicks = 60;      // 3 s
		public int roarBlindnessTicks = 40;   // 2 s
		public int roarFatigueTicks = 60;     // Mining Fatigue, 3 s
		/** Bosses only get this fraction of the roar's effect duration and are not knocked back. */
		public double roarBossResistance = 0.25;
		public double regenPerSecond = 10.0;
		public int regenTicks = 200;          // 10 s
		public int regenCooldown = 900;       // 45 s
		public double hardenDamageReduction = 0.6;
		public int hardenTicks = 160;         // 8 s
		public int hardenCooldown = 600;      // 30 s
		/** v0.12.34: N in Titan form grabs the mob you look at, N again bites it, Shift+N sets it down gently. */
		public double grabReach = 24.0;
		public double biteDamage = 26.0; // v0.18.11 (user: old strengths back): the v0.17.7 tiers had it at 18.0
		public int biteCooldown = 200;        // 10 s
		/** v0.12.36: eating the grabbed mob feeds the shifter and heals the Titan biteRegenPerSecond HP/s for biteRegenTicks. */
		public double biteRegenPerSecond = 5.0;
		public int biteRegenTicks = 100;
		public int biteFood = 8;
		public double lowerSpeed = 0.25;      // blocks per tick while setting a grabbed mob down
		/** How many squad-mates can ride the Titan's shoulders (right-click the Titan). */
		public int maxShoulderRiders = 2;
	}

	public static final class Transformation {
		/** v0.16.7: the client's skeleton -> muscle -> skin build is stretched to whatever this is. */
		public int transformTicks = 60;
		/** v0.16.7: the REVERTING phase -- the Titan steams for ~3 s while the shifter climbs out of the nape. */
		public int revertTicks = 60;
		public int defeatTicks = 60;
		public int recoveryTicks = 100;
		/** v0.12.36: the abandoned Titan body dissolves over this long (1 minute) and steams every corpseSteamTicks (3 s). */
		public int corpseTicks = 1200;
		public int corpseSteamTicks = 60;
		/** Cooldown after a normal reversion, a defeat or a forced end. v0.12.32: none -- the Titan Energy bar is the gate. */
		public int cooldownTicks = 0;
		/** Weak blocks (leaves, plants, glass...) inside the Titan's footprint are burst apart when it forms. */
		public boolean clearWeakBlocksOnTransform = true;
		/** The Titan Serum only unlocks the power; it never transforms the player by itself. */
		public boolean serumTransformsImmediately = false;
	}

	public static final class Resistances {
		public double fireDamageFactor = 0.2;
		public double explosionDamageFactor = 0.5;
		public double fallDamageFactor = 0.1;
		/** Hits below this many damage are cut to {@link #minorHitFactor} of their value. */
		public double minorHitThreshold = 4.0;
		public double minorHitFactor = 0.25;
		/** v0.12.34: hits from ordinary mobs ignore the Titan's armour and the minor-hit cut, then are scaled by this. */
		public double mobDamageFactor = 1.0;
	}

	public static final class Effects {
		public boolean footsteps = true;
		/** Unused since v0.16.7 (the footsteps follow the walk / run clips); kept so old config files still load. */
		public double strideBlocks = 5.5;
		public boolean cameraShake = true;
		public double shakeRadius = 40.0;
		public double steamHealthFraction = 0.35;
	}

	public static final class World {
		/** The Titan tramples leaves/plants/glass in front of it as it walks. */
		public boolean trampleWeakBlocks = true;
		/** Punches, stomps and landings break weak blocks in their area. Off by default: no terrain damage. */
		public boolean abilityBlockDestruction = false;
		public double weakBlockMaxHardness = 0.6;
		public int maxBlocksPerAction = 60;
	}

	/** The Titan Energy bar (v0.12.32): fills while human, empties on reverting. */
	public static final class Energy {
		public double max = 100.0;
		/** Energy gained per second while NOT a Titan (1% of a 100 bar). */
		public double regenPerSecond = 1.0;
		/** A transformation needs at least this fraction of the bar. */
		public double transformMinFraction = 1.0;
		/** v0.12.35: the shifter's passive Regeneration while in base (human) form -- Regeneration II (amplifier 1). Not active inside the Titan. */
		public int baseFormRegenAmplifier = 1;
		/** v0.12.35: while that Regeneration is actually healing (hurt, energy left) it drains this much Titan Energy a second and the bar does not refill. */
		public double baseFormRegenDrainPerSecond = 1.5;
		/**
		 * v0.16.7 (user): the human-form healing no longer touches Steam -- it spends its own small pool (0..humanPoolMax,
		 * shown on the HUD) at humanPoolDrainPerSecond while healing, and the pool refills humanPoolRefillPerSecond otherwise.
		 */
		public double humanPoolMax = 100.0;
		public double humanPoolDrainPerSecond = 5.0;
		public double humanPoolRefillPerSecond = 1.0;
		/** v0.16.7 (user): out of combat (no hit taken or dealt for outOfCombatTicks) the Titan heals this many HP a second, burning Steam. */
		public double titanRegenPerSecond = 2.0;
		/** Steam burned per HP the passive Titan regeneration heals (500 HP back = 50% of the bar). */
		public double titanRegenSteamPerHp = 0.1;
		public int outOfCombatTicks = 100;
		/** v0.16.7 (user): leaving the Titan refunds Steam = the Steam it had x the Titan's remaining HP fraction. */
		public boolean refundByHealth = true;
	}

	/** v0.12.39: the Emergency Titan -- hold H for a few seconds with at least minFraction of the bar to become a pale, weaker Titan. */
	/**
	 * v0.17.5 (user): every shift spends one charge; with none left there is only the Emergency Titan. Charges come back one at a
	 * time: {@link #regenTicks} for the first missing one, then the next starts. The tougher the Titan, the fewer it stores.
	 */
	public static final class Charges {
		public int attackTitan = 3;
		public int armoredTitan = 2;
		public int femaleTitan = 4;
		public int beastTitan = 2;
		/** One charge back every 60 s, one at a time. */
		public int regenTicks = 1200;
		/** False: the timer only runs in human form (and while recovering) -- it pauses, never resets, inside the Titan. */
		public boolean regenInTitan = false;
	}

	public static final class Emergency {
		/** Least Titan Energy (fraction of the bar) that allows an emergency shift. */
		public double minFraction = 0.30;
		/** Hold H this long (5 s) while electricity crackles round the shifter. */
		public int holdTicks = 100;
		/** The form lasts at most this long (2 minutes, counted from the moment the shift starts). */
		public int durationTicks = 2400;
		/** v0.16.7 (user): the Emergency Titan is this fraction of the selected Titan type's height (was a flat 7 blocks). */
		public double heightFraction = 0.6;
		/** 40% weaker in everything: health, armour, toughness, speed and every hit it lands. */
		public double strengthFactor = 0.6;
		/** After the form ends Titan Energy refills this many times slower until the bar is full again. */
		public double regenSlowdown = 3.0;
		/** After the form ends the base-form passive regeneration stays off until the bar is back to this fraction. */
		public double passiveRegenMinFraction = 0.5;
		/** v0.16.7 (user, Titan fixes): the rushed, unstable emergency build takes this long (the normal one: transformation.transformTicks). */
		public int transformTicks = 40;
	}

	/** v0.16.7 (user): hits on the back of the neck. */
	public static final class Nape {
		/** A hit landing on the nape (from behind, at or above the shoulders) deals this many times its damage. */
		public double multiplier = 3.0;
		/** The hit counts as being at or above the shoulders from this fraction of the Titan's height. */
		public double shoulderFraction = 0.72;
		/** A nape hit taking at least this fraction of max HP is "heavy" and cuts the shifter out. */
		public double heavyHitFraction = 0.10;
		/** Any nape hit that leaves the Titan under this fraction of max HP cuts the shifter out. */
		public double cutOutHealthFraction = 0.20;
		/** Defeat or a cut-out drops the shifter to this much health (4 hearts)... */
		public double penaltyHealth = 8.0;
		/** ...and locks shifting for this long (60 s). */
		public int lockoutTicks = 1200;
		/** The HUD warns when a hostile is behind the Titan within this many blocks. */
		public double warningRange = 24.0;
	}

	/** v0.16.7 (user): severed limbs. */
	public static final class Limbs {
		/** One hit on an arm / leg taking at least this fraction of max HP severs it. */
		public double severHitFraction = 0.12;
		/** An explosion taking at least this fraction of max HP severs the limb nearest the blast. */
		public double severExplosionFraction = 0.06;
		/** A severed limb regrows after this long while the Titan has Steam left (steam pours from the stump). */
		public int regrowTicks = 160;
		/** Steam spent regrowing one limb. */
		public double regrowSteamCost = 5.0;
		/** Speed with one leg missing (the Titan kneels and drags itself); both legs missing = no walking. */
		public double oneLegSpeedFactor = 0.35;
		/** v0.16.7 (user, Titan fixes): a severed limb is flung off as a chunk that steams and dissolves over this long (18 s)... */
		public int chunkTicks = 360;
		/** ...and at most this many lie about at once (the oldest goes first). */
		public int maxChunks = 8;
	}

	/** v0.16.7 (user): Partial Shifting -- R Titan Arm, Shift+R Crystal Blade, G Steam Burst, Shift+G Bite Shift, X Crystal Wall, Shift+X Crystal Cocoon. */
	public static final class Human {
		public double titanArmDamage = 16.0; // v0.17.7 City tier: was 16 -- v0.18.7 low A tier: 13
		public double titanArmReach = 6.0;
		public int titanArmCooldown = 60;
		public double titanArmSteam = 4.0;
		public double bladeDamage = 14.0; // v0.18.7 low A tier: 12
		public double bladeReach = 3.5;
		public int bladeCooldown = 30;
		public double bladeSteam = 2.0;
		public double steamBurstDamage = 14.0; // v0.17.7 City tier: was 4 -- v0.18.7 low A tier: 11
		public double steamBurstRadius = 5.0;
		public int steamBurstCooldown = 120;
		public double steamBurstSteam = 3.0;
		/** Bite Shift (needs the full bar): the transformation takes this long instead of the usual 3 s. */
		public int biteShiftTicks = 12;
		public int wallCooldown = 400;
		public double wallSteam = 8.0;
		public int cocoonTicks = 100;
		public int cocoonCooldown = 900;
		public double cocoonSteam = 15.0;
		/** v0.16.7 (user, Titan fixes): the Crystal Wall stands this long (it is entities, never placed blocks). */
		public int wallTicks = 500;
	}

	/** v0.16.7 (user, Titan fixes): Shift+R Kick (damage: {@link Damage#kick}) and Shift+V Nape Guard, on every Titan. */
	public static final class SharedMoves {
		public int kickCooldown = 40;
		public int napeGuardCooldown = 400;
		/** The hand stays over the nape this long (4 s). */
		public int napeGuardTicks = 80;
	}

	/** v0.16.7 (user, Titan fixes): the Attack Titan's moves. */
	public static final class AttackTitan {
		public int uppercutCooldown = 120;
		public double uppercutDamage = 38.0; // v0.18.11 (user: old strengths back): the v0.17.7 tiers had it at 18.0
		/** Reach past the front of the body, and the radius round the fist. */
		public double uppercutReach = 8.0;
		public double uppercutRadius = 5.0;
		public double uppercutKnockback = 0.8;
		public double uppercutLift = 1.4;
		public int rageCooldown = 600;
		/** Rage stays full this long (10 s). */
		public int rageTicks = 200;
		/** At full Rage every hit deals this much more (0.5 = +50%) and the R combo recharges this much faster (0.4 = 40%). */
		public double rageDamageBonus = 0.5;
		public double rageComboSpeedup = 0.4;
		public int dropkickCooldown = 180;
		public double dropkickDamage = 32.0; // v0.18.11 (user: old strengths back): the v0.17.7 tiers had it at 18.0
		/** Launch speed (blocks a tick) and lift, and how many ticks of the flight hit things. */
		public double dropkickSpeed = 2.0;
		public double dropkickLift = 0.45;
		public int dropkickHitTicks = 13;
		public double dropkickKnockback = 2.6;
	}

	/** v0.16.7 (user, Titan fixes): the Armoured Titan's moves. */
	public static final class ArmoredTitan {
		public int elbowCooldown = 60;
		public double elbowDamage = 30.0; // v0.18.11 (user: old strengths back): the v0.17.7 tiers had it at 17.0
		public double elbowReach = 3.0;
		public double elbowKnockback = 2.4;
		public int groundPoundCooldown = 240;
		public double groundPoundDamage = 55.0; // v0.18.11 (user: old strengths back): the v0.17.7 tiers had it at 18.0
		public double groundPoundRadius = 7.0;
		public double groundPoundKnockback = 2.8;
		public int shoulderChargeCooldown = 240;
		public double shoulderChargeDamage = 40.0; // v0.18.11 (user: old strengths back): the v0.17.7 tiers had it at 30.0
		/** The charge lasts this long (1.5 s) at this speed (blocks a tick). */
		public int shoulderChargeTicks = 30;
		public double shoulderChargeSpeed = 0.9;
		public double shoulderChargeKnockback = 3.2;
		/** At most this many blocks ploughed through by one charge (only with terrain damage and mobGriefing on). */
		public int shoulderChargeBlockCap = 160;
		public int braceCooldown = 300;
		/** Rooted behind the plates this long (3 s), taking this fraction of all damage. */
		public int braceTicks = 60;
		public double braceDamageFactor = 0.25;
		/** Hostiles within this many blocks turn on the bracing Titan. */
		public double braceTauntRadius = 24.0;
	}

	/** v0.16.7 (user, Titan fixes): the Female Titan's moves. */
	public static final class FemaleTitan {
		public int roundhouseCooldown = 50;
		public double roundhouseDamage = 34.0; // v0.18.11 (user: old strengths back): the v0.17.7 tiers had it at 17.0
		public double roundhouseRadius = 4.0;
		public double roundhouseKnockback = 2.4;
		public int axeKickCooldown = 140;
		public double axeKickDamage = 42.0; // v0.18.11 (user: old strengths back): the v0.17.7 tiers had it at 18.0
		public double axeKickRadius = 3.0;
		public int sweepKickCooldown = 160;
		public double sweepKickDamage = 24.0; // v0.18.11 (user: old strengths back): the v0.17.7 tiers had it at 15.0
		public double sweepKickRadius = 6.0;
		/** Slowness III on what the sweep hits, this long. */
		public int sweepKickSlowTicks = 60;
		public int crystalFistsCooldown = 600;
		/** Crystal fists and shins last this long (12 s); every hit deals this much more (0.5 = +50%). */
		public int crystalFistsTicks = 240;
		public double crystalDamageBonus = 0.5;
		public int screamCooldown = 500;
		/** Every hostile within this many blocks turns on the Titan; those between 4 blocks and screamPullRange are dragged in. */
		public double screamRadius = 48.0;
		public double screamPullRange = 24.0;
	}

	/** v0.16.7 (user, Titan fixes): the Beast Titan's moves and its flying rocks. */
	public static final class BeastTitan {
		public int fastballCooldown = 160;
		/** Pitcher's Fastball: damage a stone, stones in the spray, at most this many of one pitch on one target. */
		public double fastballDamage = 12.0; // v0.17.7 City tier: was 9 (at most 3 stones on one target) -- v0.18.7 low A tier: 11
		public int fastballStones = 14;
		public int fastballPerTarget = 3;
		/** Stone speed (blocks a tick) and life (ticks) -- about 80 blocks. */
		public double fastballSpeed = 3.1;
		public int fastballLife = 28;
		public int rockScatterCooldown = 160;
		public double rockScatterDamage = 18.0; // v0.18.11 (user: old strengths back): the v0.17.7 tiers had it at 15.0
		/** Rock Scatter: chunks flung, reach of the cone (blocks), cos of its half-angle. */
		public int scatterChunks = 18;
		public double scatterRange = 12.0;
		public double scatterCone = 0.7;
		public int boulderThrowCooldown = 200;
		/** Full damage within boulderThrowRadius of the impact, half (shrapnel) out to twice that. */
		public double boulderThrowDamage = 45.0; // v0.18.11 (user: old strengths back): the v0.17.7 tiers had it at 30.0
		public double boulderThrowRadius = 4.0;
		public int boulderVolleyCooldown = 280;
		public double boulderVolleyDamage = 20.0; // v0.18.11 (user: old strengths back): the v0.17.7 tiers had it at 15.0
		public double boulderVolleyRadius = 2.5;
		/** The most rocks in flight at once (every Beast together); a damaging rock always flies. */
		public int maxRocksInFlight = 180;
	}

	public static TitanShifterConfig get() {
		return instance;
	}

	public static Stats stats() {
		return instance.stats;
	}

	public static Damage damage() {
		return instance.damage;
	}

	public static Abilities abilities() {
		return instance.abilities;
	}

	public static Transformation transformation() {
		return instance.transformation;
	}

	public static Resistances resistances() {
		return instance.resistances;
	}

	public static Effects effects() {
		return instance.effects;
	}

	public static World world() {
		return instance.world;
	}

	public static Energy energy() {
		return instance.energy;
	}

	public static Emergency emergency() {
		return instance.emergency;
	}

	public static Charges charges() {
		return instance.charges;
	}

	public static Nape nape() {
		return instance.nape;
	}

	public static Limbs limbs() {
		return instance.limbs;
	}

	public static Human human() {
		return instance.human;
	}

	public static SharedMoves sharedMoves() {
		return instance.sharedMoves;
	}

	public static AttackTitan attackTitan() {
		return instance.attackTitan;
	}

	public static ArmoredTitan armoredTitan() {
		return instance.armoredTitan;
	}

	public static FemaleTitan femaleTitan() {
		return instance.femaleTitan;
	}

	public static BeastTitan beastTitan() {
		return instance.beastTitan;
	}

	private TitanShifterConfig() {
	}

	/**
	 * v0.14.21: loaded through the shared {@link VersionedConfig} (see {@code docs/CONFIGS.md}). The steps are the
	 * migrations this file already had, unchanged (a file with no version runs all of them, as before).
	 */
	public static final VersionedConfig<TitanShifterConfig> SPEC = VersionedConfig
			.builder(TitanShifterConfig.class, "projecthero_titan_shifter.json", TitanShifterConfig::new)
			.balance("stats", "damage", "abilities", "resistances", "energy", "emergency", "charges", "nape", "limbs", "human",
					"sharedMoves", "attackTitan", "armoredTitan", "femaleTitan", "beastTitan",
					"sharedMoves", "attackTitan", "armoredTitan", "femaleTitan", "beastTitan",
					"transformation.transformTicks", "transformation.revertTicks", "transformation.defeatTicks",
					"transformation.recoveryTicks", "transformation.cooldownTicks")
			.introduce(1, "v0.12.31 first file")
			// v0.12.32 changed the body (regular player, 3.67 wide) and dropped the 60 s cooldown for the energy bar
			.reset(2, "v0.12.32 player-shaped body and the Titan Energy bar", "stats.widthBlocks", "transformation.cooldownTicks")
			// v0.12.34: the transformation now needs the full bar (the HUD only says Ready at 100%)
			.reset(3, "v0.12.34 a transformation needs the full bar", "energy.transformMinFraction")
			// v0.12.35: Regeneration II with an energy drain, a much wider roar
			.reset(4, "v0.12.35 Regeneration II and the 32-block roar", "energy.baseFormRegenAmplifier", "abilities.roarRadius")
			// v0.16.7 (user): the Titan revamp -- the Attack Titan is 15 blocks (5 wide); the new sections fill in on their own
			.reset(5, "v0.16.7 Titan revamp: the 15-block Attack Titan", "stats.heightBlocks", "stats.widthBlocks",
					"transformation.revertTicks")
			// v0.16.7 (user, Titan fixes): the new moves' numbers left the code for a section per Titan type; a file written
			// before that gets today's values for all of them (and the Emergency Titan's own faster build, the limb chunks,
			// the Crystal Wall's length)
			.reset(6, "v0.16.7 Titan move numbers in the config", "sharedMoves", "attackTitan", "armoredTitan", "femaleTitan",
					"beastTitan", "emergency.transformTicks", "limbs.chunkTicks", "limbs.maxChunks", "human.wallTicks")
			// v0.17.7 City tier: every damage number into the City ranges, and the Attack Titan's health / armour trimmed
			.reset(7, "v0.17.7 City tier damage and Titan toughness", "stats.maxHealth", "stats.armor", "stats.armorToughness",
					"damage.punch", "damage.heavyPunch", "damage.kick", "damage.stomp", "damage.heavySmash", "damage.leapLanding",
					"abilities.biteDamage", "human.titanArmDamage", "human.steamBurstDamage", "attackTitan.uppercutDamage",
					"attackTitan.dropkickDamage", "armoredTitan.elbowDamage", "armoredTitan.groundPoundDamage",
					"armoredTitan.shoulderChargeDamage", "femaleTitan.roundhouseDamage", "femaleTitan.axeKickDamage",
					"femaleTitan.sweepKickDamage", "beastTitan.fastballDamage", "beastTitan.rockScatterDamage",
					"beastTitan.boulderThrowDamage", "beastTitan.boulderVolleyDamage")
			// v0.18.7 (user: "buff titans damage to be on the lower spectrum of A tier like cyborgs powers"): every move damage key
			// to Cyborg's numbers (health, armour, cooldowns and shifting untouched)
			.reset(8, "v0.18.7 Titan damage at the low end of A tier", "damage.punch", "damage.heavyPunch", "damage.kick", "damage.stomp",
					"damage.heavySmash", "damage.leapLanding", "abilities.biteDamage", "human.titanArmDamage", "human.bladeDamage",
					"human.steamBurstDamage", "attackTitan.uppercutDamage", "attackTitan.dropkickDamage", "armoredTitan.elbowDamage",
					"armoredTitan.groundPoundDamage", "armoredTitan.shoulderChargeDamage", "femaleTitan.roundhouseDamage",
					"femaleTitan.axeKickDamage", "femaleTitan.sweepKickDamage", "beastTitan.fastballDamage", "beastTitan.rockScatterDamage",
					"beastTitan.boulderThrowDamage", "beastTitan.boulderVolleyDamage")
			// v0.18.11 (user: "the powers that were nerfed into power tiers should go back to their old strengths please"): every
			// number still at its v8 value goes back to the one before the tiers; a number someone set themselves stays
			.custom(9, "v0.18.11 Titan health, armour and damage from before the tiers", (file, defaults) -> VersionedConfig
					.resetIfStill(file, defaults, tierNumbers()))
			.build();

	/** What v8 wrote for each number v0.18.11 puts back (step 9 only touches a key still at this value). */
	private static java.util.Map<String, Double> tierNumbers() {
		return java.util.Map.ofEntries(
				java.util.Map.entry("stats.maxHealth", 400.0), java.util.Map.entry("stats.armor", 16.0),
				java.util.Map.entry("stats.armorToughness", 6.0), java.util.Map.entry("damage.punch", 16.0),
				java.util.Map.entry("damage.heavyPunch", 18.0), java.util.Map.entry("damage.kick", 17.0),
				java.util.Map.entry("damage.stomp", 16.0), java.util.Map.entry("damage.heavySmash", 18.0),
				java.util.Map.entry("damage.leapLanding", 15.0), java.util.Map.entry("abilities.biteDamage", 18.0),
				java.util.Map.entry("attackTitan.uppercutDamage", 18.0), java.util.Map.entry("attackTitan.dropkickDamage", 18.0),
				java.util.Map.entry("armoredTitan.elbowDamage", 17.0), java.util.Map.entry("armoredTitan.groundPoundDamage", 18.0),
				java.util.Map.entry("armoredTitan.shoulderChargeDamage", 30.0), java.util.Map.entry("femaleTitan.roundhouseDamage", 17.0),
				java.util.Map.entry("femaleTitan.axeKickDamage", 18.0), java.util.Map.entry("femaleTitan.sweepKickDamage", 15.0),
				java.util.Map.entry("beastTitan.rockScatterDamage", 15.0), java.util.Map.entry("beastTitan.boulderThrowDamage", 30.0),
				java.util.Map.entry("beastTitan.boulderVolleyDamage", 15.0));
	}

	public static void load() {
		// migrates, fills in new keys / sections, repairs a corrupt file and always rewrites it
		instance = SPEC.load();
	}
}
