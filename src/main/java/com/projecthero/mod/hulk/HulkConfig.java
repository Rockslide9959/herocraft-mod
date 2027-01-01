package com.projecthero.mod.hulk;

/**
 * Every Hulk tunable. The core rage / transform loop (Phase 1) is static finals like {@code AllMightConfig};
 * the abilities and the world rules (Phase 2) live in a JSON file, {@code config/projecthero_hulk.json}, re-read
 * at start-up and rewritten so new keys appear -- same hand-rolled GSON approach as {@code TitanShifterConfig}.
 * Ticks are 20 per second.
 */
public final class HulkConfig {
	private static HulkConfig instance = new HulkConfig();

	/** Schema version (nullable on purpose -- see {@code TitanShifterConfig#configVersion}). */
	public Integer configVersion;
	public Abilities abilities = new Abilities();
	public World world = new World();
	public Control control = new Control();
	/** v0.15.3: the Gladiator Hulk's weapon kit (used instead of {@link #abilities} while the full gladiator gear is on). */
	public Gladiator gladiator = new Gladiator();
	/** v0.16.4 (user): World Breaker -- the 100%-rage form, its Burnout and cooldown. */
	public WorldBreaker worldBreaker = new WorldBreaker();
	/** v0.18.11 (user): what happens when his health runs out ({@link HulkKnockdown}). */
	public Defeat defeat = new Defeat();
	/** v0.18.11 (user): suppression and the weapons that cause it ({@link AntiGamma}). */
	public AntiGammaRules antiGamma = new AntiGammaRules();

	/** v0.18.11 (user): "Add a revival/incapacitated state, 60 second cooldown on revival; can only be defeated through anti-gamma". */
	public static final class Defeat {
		/** How long he is down before he gets back up (5 s). */
		public int downTicks = 5 * 20;
		/** The share of his health he gets up with. */
		public float reviveHealth = 0.5f;
		/** The revival's cooldown, counted from the moment he gets up (60 s). */
		public int reviveCooldownTicks = 60 * 20;
		/**
		 * Knocked down again inside that cooldown, without anti-gamma (user, 2026-12-31: back to Banner): "wait" = he stays down until the cooldown lets him rise,
		 * "rise" = up again after {@link #downTicks} as always, "defeat" = that one beats him (back to Banner).
		 */
		public String secondKnockdown = "defeat";
	}

	/** v0.18.11 (user): anti-gamma doses. {@link #dosePerLevel} points are one suppression level, 4 levels at most. */
	public static final class AntiGammaRules {
		public float dosePerLevel = 100.0f;
		/** The levels hold this long after the last anti-gamma hit (10 s)... */
		public int lingerTicks = 10 * 20;
		/** ...then one goes every this many ticks (10 s). */
		public int fadeTicks = 10 * 20;
		// ---- dose per hit ----
		public float blasterDose = 20.0f;
		public float launcherDose = 60.0f;
		public float grenadeDose = 50.0f;
		public float pistolDose = 8.0f;
		public float rifleDose = 6.0f;
		/** Per pellet (six in a shell). */
		public float shotgunDose = 4.0f;
		public float sniperDose = 40.0f;
		public float hulkbusterDose = 15.0f;
		/** A Hulkbuster's hits use up at most one round per this many ticks. */
		public int hulkbusterGapTicks = 10;
		// ---- the weapons themselves ----
		public float blasterDamage = 6.0f;
		public double blasterRange = 48.0;
		public int blasterCooldownTicks = 10;
		public float grenadeDamage = 10.0f;
		public double grenadeRadius = 4.0;
		public int grenadeCooldownTicks = 20;
		public int launcherCooldownTicks = 30;
	}

	/**
	 * v0.15.3: damage, reach and cooldown of the twelve Gladiator Hulk moves (tap / Shift+key on R G Z X C V). A little
	 * harder per hit than the bare-handed kit -- he has an axe and a hammer.
	 */
	public static final class Gladiator {
		// ---- R Axe Cleave: a wide horizontal sweep in front, bleeds ----
		public float axeCleaveDamage = 25.5f;
		public double axeCleaveRange = 5.5;
		/** Full width of the arc in degrees. */
		public double axeCleaveArcDegrees = 160.0;
		public double axeCleaveKnockback = 2.4;
		/** Bleed: this much every second for {@link #bleedSeconds} seconds. */
		public float bleedDamage = 1.5f;
		public int bleedSeconds = 4;
		public int axeCleaveCooldownTicks = 100;

		// ---- Shift+R Hammer Uppercut: one target launched high ----
		public float uppercutDamage = 27.0f;
		public double uppercutRange = 5.0;
		public double uppercutLaunch = 1.6;
		public int uppercutCooldownTicks = 120;

		// ---- G Hammer Quake: overhead slam, a forward cone fissure ----
		public float quakeDamage = 27.0f;
		public double quakeRange = 14.0;
		public double quakeConeDegrees = 60.0;
		public double quakeKnockback = 1.6;
		public double quakeLift = 0.6;
		/** The fissure only cracks blocks at or below this hardness (dirt, sand, gravel, grass, snow...). */
		public float quakeCrackHardness = 0.8f;
		public int quakeCooldownTicks = 140;

		// ---- Shift+G Earthsplitter: a line of erupting earth ----
		public float earthsplitterDamage = 22.5f;
		public double earthsplitterLength = 18.0;
		public double earthsplitterWidth = 3.0;
		public double earthsplitterLift = 1.2;
		public int earthsplitterCooldownTicks = 180;

		// ---- Z Champion's Roar: a short buff, mobs flee ----
		public int roarBuffTicks = 160;
		/** Extra attack damage while the roar lasts. */
		public double roarAttackBonus = 4.5;
		/** Extra knockback resistance while the roar lasts (he already has 0.9). */
		public double roarKnockbackResistance = 0.1;
		public double roarRadius = 12.0;
		public float roarRage = 15.0f;
		public int roarCooldownTicks = 400;
		/** v0.15.7: mobs with at most this much max health are scared off by the roar (bosses never are). */
		public double roarFleeMaxHealth = 40.0;
		/** v0.15.7: how long a scared mob keeps running from him. */
		public int roarFleeTicks = 120;

		// ---- Shift+Z Weapon Clash: a ringing shockwave that stuns ----
		public float clashDamage = 13.5f;
		public double clashRadius = 7.0;
		public int clashStunTicks = 30;
		public int clashCooldownTicks = 240;

		// ---- X Arena Leap: a big ballistic leap, weapons-first landing ----
		public double arenaLeapBlocks = 28.0;
		public float arenaLeapDamage = 24.0f;
		public double arenaLeapRadius = 6.0;
		public double arenaLeapCraterRadius = 3.0;
		public int arenaLeapCooldownTicks = 160;

		// ---- Shift+X Meteor Dive: straight up, then a guided dive ----
		public double meteorRiseSpeed = 2.0;
		public double meteorDiveSpeed = 2.8;
		public double meteorDiveRange = 60.0;
		public float meteorDamage = 41.25f;
		public double meteorRadius = 3.5;
		public double meteorCraterRadius = 2.5;
		public int meteorCooldownTicks = 300;

		// ---- C Axe Throw: out and back ----
		public float axeThrowDamage = 19.5f;
		public double axeThrowRange = 24.0;
		public double axeThrowSpeed = 1.8;
		public int axeThrowCooldownTicks = 100;

		// ---- Shift+C Hammer Hurl: an arc, a shockwave, stuck until recalled ----
		public float hammerHurlDamage = 22.5f;
		public double hammerHurlRadius = 4.5;
		public double hammerHurlSpeed = 1.6;
		/** Hit by the hammer flying home after C recalls it. */
		public float hammerRecallDamage = 15.0f;
		/** A hammer left in the ground flies home on its own after this long. */
		public int hammerStuckTicks = 600;
		public int hammerHurlCooldownTicks = 160;

		// ---- V Gladiator Whirlwind: a spin with both weapons ----
		public int whirlwindTicks = 60;
		public int whirlwindPulseTicks = 5;
		public float whirlwindDamage = 6.0f;
		public double whirlwindRadius = 3.5;
		public double whirlwindPullRadius = 7.0;
		public float whirlwindSlamDamage = 19.5f;
		public double whirlwindSlamRadius = 5.0;
		/** Counted from the end of the spin. */
		public int whirlwindCooldownTicks = 240;

		// ---- Shift+V Arena Grapple: pin a target and pound it ----
		public double grappleRange = 5.0;
		public int grappleBlows = 5;
		public int grappleBlowTicks = 10;
		public float grappleBlowDamage = 6.75f;
		public double grappleThrowSpeed = 2.0;
		public float grappleThrowDamage = 10.5f;
		/** Counted from the release / throw. */
		public int grappleCooldownTicks = 200;
	}

	/** Damage, reach and cooldown of every Hulk ability (v0.13.14 kit: R G Z X C V). */
	public static final class Abilities {
		// ---- R Power Punch: a 3-block-wide, 6-block-long punch ----
		public float powerPunchDamage = 30.0f;
		public double powerPunchRange = 6.0;
		public double powerPunchWidth = 3.0;
		public double powerPunchKnockback = 2.6;
		public int powerPunchCooldownTicks = 100;

		// ---- G Ground Smash: both fists into the ground, a ring all round him and a crater ----
		public float groundSmashDamage = 22.5f;
		public double groundSmashRadius = 7.0;
		public double groundSmashKnockback = 1.5;
		public double groundSmashLift = 0.75;
		public double groundSmashCraterRadius = 3.0;
		public int groundSmashCooldownTicks = 100;

		// ---- Z Thunderclap: a cone shockwave in front of him ----
		public float thunderclapDamage = 22.0f;
		/** v0.13.17: 12 -> 25 blocks (a 12.0 in an older config file is moved up too -- see {@link #load}). */
		public double thunderclapRange = 25.0;
		/** Full width of the cone in degrees. */
		public double thunderclapConeDegrees = 70.0;
		public double thunderclapKnockback = 2.2;
		public int thunderclapCooldownTicks = 160;

		// ---- Shift+Z HULK SMASH: hold 5 s, then everything in front and around him ----
		public int hulkSmashChargeTicks = 100;
		public float hulkSmashDamage = 100.0f;
		public double hulkSmashForwardRange = 25.0;
		public double hulkSmashForwardWidth = 8.0;
		public double hulkSmashRadius = 30.0;
		public double hulkSmashCraterRadius = 6.0;
		public int hulkSmashCooldownTicks = 1200;

		// ---- X Super Leap (hold then release) ----
		public int leapMaxChargeTicks = 30;
		public double leapMinBlocks = 15.0;
		public double leapMaxBlocks = 70.0;
		public int leapCooldownTicks = 40;
		public float leapLandingDamage = 8.0f;
		public double leapLandingRadius = 4.5;

		// ---- C Charge: runs forward on his own for 8 s ----
		public int chargeTicks = 160;
		/** Blocks per tick (0.6 = 12 blocks a second). */
		public double chargeSpeed = 0.6;
		public float chargeDamage = 20.0f;
		public double chargeHitRadius = 2.4;
		/** Counted from when the run ends. */
		public int chargeCooldownTicks = 240;

		// ---- V Grab / Throw / Crush, Shift+V Earth Chunk ----
		public double grabRange = 6.0;
		public float crushDamage = 26.0f;
		public double throwSpeed = 2.0;
		public float throwImpactDamage = 16.0f;
		public float boulderDamage = 22.5f;
		public double boulderRadius = 4.0;
		public double boulderSpeed = 1.7;
		/** Counted from the throw / crush. */
		public int grabCooldownTicks = 160;

		// ---- Sprint Smash (always on while sprinting as the Hulk; world.sprintSmashEnabled is the server switch) ----
		/** Minimum horizontal speed (blocks / tick) before sprinting into a block breaks it. */
		public double sprintSmashMinSpeed = 0.2;

		// ================================================================ v0.16.4 (user): the rebuilt kit
		// (the v0.13.14 numbers above that the new kit no longer reads are kept so old files still load)

		// ---- R Super Punch: an 8-block cone in front, breaks blocks ----
		public float superPunchDamage = 21.0f;
		public double superPunchRange = 8.0;
		/** Full width of the cone in degrees. */
		public double superPunchConeDegrees = 70.0;
		public double superPunchKnockback = 3.0;
		/** Most blocks one punch smashes (nearest first). */
		public int superPunchMaxBlocks = 90;
		public int superPunchCooldownTicks = 120;

		// ---- Shift+R Ground Smash: the groundSmash* numbers above, plus its cracks ----
		public double groundSmashCrackRadius = 9.0;

		// ---- G Thunderclap: a sonic cone ----
		public float clapDamage = 9.0f;
		public double clapRange = 12.0;
		public double clapConeDegrees = 80.0;
		public double clapKnockback = 2.8;
		/** The stagger: Slowness IV (and no jumping to speak of) for this long. */
		public int clapStaggerTicks = 40;
		public int clapCooldownTicks = 160;
		/**
		 * v0.16.4 (user): G in the air -- the clap stops him dead and the recoil shoots him this fast (blocks / tick) the
		 * OPPOSITE way to his look (up and down too). Mid Super Leap the horizontal part is held until he lands.
		 */
		public double airClapPush = 2.2;
		/** v0.16.4: the air clap's cone range and damage are scaled by this (a bit smaller than on the ground). */
		public double airClapScale = 0.75;

		// ---- Shift+G Fault-line Stomp: a fissure races forward ----
		public double faultLength = 16.0;
		public double faultWidth = 3.0;
		public float faultDamage = 12.0f;
		/** Upward launch of everything standing on the fissure. */
		public double faultLaunch = 1.4;
		/** Ticks per block the fissure travels. */
		public double faultTicksPerBlock = 0.5;
		public int faultCooldownTicks = 200;

		// ---- Z Bulldozer Charge ----
		public double bulldozeBlocks = 12.0;
		/** Blocks per tick (0.9 = 18 blocks a second). */
		public double bulldozeSpeed = 0.9;
		public float bulldozeDamage = 12.0f;
		public double bulldozeHitRadius = 2.4;
		/** He only bulldozes through blocks this soft (dirt 0.5, wood 2, stone 1.5). */
		public float bulldozeMaxHardness = 2.0f;
		public int bulldozeCooldownTicks = 200;

		// ---- Shift+Z Launch Uppercut ----
		public float uppercutDamage = 16.5f;
		public double uppercutRange = 4.0;
		/** Upward speed (blocks / tick) the target leaves with. */
		public double uppercutLaunch = 2.4;
		public int uppercutCooldownTicks = 140;

		// ---- X Super Leap (hold up to 2 s; v0.16.4 user: was 0.5 s -- a longer charge so the big jumps can be aimed) ----
		public int superLeapChargeTicks = 40;
		public double superLeapTapBlocks = 25.0;
		public double superLeapHalfBlocks = 100.0;
		public double superLeapFullBlocks = 500.0;
		/** The launch angle follows his look, kept between these (degrees above level). */
		public double superLeapMinAngle = 30.0;
		public double superLeapMaxAngle = 50.0;
		/** Top horizontal speed (blocks / tick) -- a steeper arc instead, so the chunks ahead can keep up. */
		public double superLeapMaxSpeed = 4.0;
		/** Top climb speed (blocks / tick): the climb must stay under 80 ticks (the server's fly check). */
		public double superLeapMaxClimb = 5.6;
		public float superLeapLandDamageMin = 6.0f;
		public float superLeapLandDamageMax = 30.0f;
		public double superLeapLandRadiusMin = 4.0;
		public double superLeapLandRadiusMax = 12.0;

		// ---- C Gamma Burst ----
		public float gammaBurstRageCost = 25.0f;
		public float gammaBurstDamage = 22.5f;
		public double gammaBurstRadius = 10.0;
		public double gammaBurstKnockback = 2.6;
		public int gammaBurstCooldownTicks = 200;

		// ---- Shift+C Earth Wall ----
		public int earthWallWidth = 7;
		public int earthWallHeight = 4;
		/** Blocks in front of him the wall rises. */
		public double earthWallDistance = 3.0;
		/** It crumbles (and the ground is put back) after this long. */
		public int earthWallTicks = 200;
		public int earthWallCooldownTicks = 300;

		// ---- V Grab / far throw, Shift+V Debris Throw, Shift+V Loki Slam ----
		/** v0.16.4 (user): "at max charge he throws entities 200 blocks away" (was a flat 300 on the second V); then (user)
		 * "increase the max throw distance ... to 300 blocks". */
		public double throwFarBlocks = 300.0;
		/** v0.16.4 (user): a tap of V throws what he holds this far; holding V charges up to {@link #throwFarBlocks}. */
		public double throwTapBlocks = 20.0;
		/** v0.16.4 (user): ticks of holding V to reach full charge (1.75 s). */
		public int throwChargeTicks = 35;
		/** Top horizontal speed of the far throw (blocks / tick). */
		public double throwFarSpeed = 3.5;
		public float throwFarImpactDamage = 18.0f;
		/**
		 * v0.16.4 (user): "if he throws an entity 100 blocks or more it causes destruction where the entity lands, make the
		 * destruction more based on how far the player throws the entity past 100 blocks". A throw (mob or debris) meant to go at
		 * least {@link #longThrowMinBlocks} craters where it comes down; t = (planned - min) / {@link #longThrowRampBlocks},
		 * 0..1, grows everything below from its Min to its Max.
		 */
		public double longThrowMinBlocks = 100.0;
		public double longThrowRampBlocks = 200.0; // v0.16.4: full destruction at the new 300-block max (was 100 -> 200)
		public double longThrowCraterRadiusMin = 2.5;
		public double longThrowCraterRadiusMax = 7.0;
		public int longThrowCraterBlocksMin = 20;
		public int longThrowCraterBlocksMax = 120;
		/** The shockwave ring (knockback, falloff damage) round the landing. */
		public double longThrowShockRadiusMin = 4.0;
		public double longThrowShockRadiusMax = 10.0;
		/** The impact damage grows by up to this fraction at t = 1 (+50%). */
		public double longThrowDamageBonus = 0.5;
		public double lokiRange = 10.0;
		public float lokiSlamDamage = 9.0f;
		public int lokiCooldownTicks = 300;
	}

	/**
	 * v0.16.4 (user): the rampage. Every {@link #rampageEveryTicks} as the Hulk a warning appears -- a random string of
	 * {@link #warningMinArrows}-{@link #warningMaxArrows} arrows to type with the arrow keys within {@link #warningTicks} (a wrong
	 * arrow starts it over). Fail and he RAMPAGES until the player lands {@link #ringHitsNeeded} ring presses in a row (or
	 * {@link #rampageMaxTicks} pass, a safety net).
	 */
	public static final class Control {
		/** Server switch: false = the Hulk never rampages. */
		public boolean enabled = true;
		public int rampageEveryTicks = 60 * 20;
		public int warningTicks = 6 * 20; // v0.16.4 (user): 10 s -> 6 s
		public int warningMinArrows = 6;
		public int warningMaxArrows = 8;
		/** Space presses in a row (the ring on the circle) that end a rampage. */
		public int ringHitsNeeded = 5; // v0.16.4 (user): 3 -> 5
		/** The server ignores ring reports closer together than this (the client's ring takes over a second). */
		public int ringMinGapTicks = 12;
		/** A rampage nobody wrestles back still ends after this long. */
		public int rampageMaxTicks = 2 * 60 * 20;
		/** He stands and roars this long when a rampage starts, before the hunt. */
		public int rampageRoarTicks = 40;
		/** How far he hunts. */
		public double rampageRange = 100.0;
		/** Ticks between his rampage punches. */
		public int rampageSwingTicks = 10;
		/** v0.16.4 (user): the ticks between two of his moves in a rampage (random in [min, max]); punches fill the gaps. */
		public int rampageMoveMinTicks = 40;
		public int rampageMoveMaxTicks = 80;
		/** v0.16.4 (user): Hulk-form warnings lost in a row that make the Hulk take over completely. */
		public int takeoverAfterFails = 3;
		/** v0.16.4 (user): how long a full takeover lasts (5 minutes) -- a hard end, never extended. */
		public int takeoverTicks = 5 * 60 * 20;
		/** v0.16.4: the takeover's first phase: smashing everything near (60-90 s). */
		public int takeoverSmashTicks = 75 * 20;
		/** v0.16.4: the longest the takeover searches for a mountain before he digs in where he is. */
		public int takeoverSeekTicks = 60 * 20;
		/** v0.16.4: how far he looks for a mountain (loaded chunks only). */
		public int takeoverSearchRange = 300;
		/** v0.16.4: the cave: blocks deep into the slope (wide and tall enough for him: at least 3 x 4). */
		public int caveDepth = 6;
		/** v0.16.4: the last stretch of the takeover: he runs out and away before the player wakes up. */
		public int takeoverRunTicks = 100;
		/** v0.16.4 (user): ticks as Banner before the Hulk first fights to get out (10 minutes), then every repeat (2 minutes). */
		public int bannerFirstWarnTicks = 10 * 60 * 20;
		public int bannerRepeatWarnTicks = 2 * 60 * 20;
		/** v0.16.4 (user): the forced rampage after Banner loses that fight (3 minutes, a hard end). */
		public int forcedRampageTicks = 3 * 60 * 20;
		/**
		 * v0.16.4 (user): Banner's death change shuts the player inside his mind while the Hulk rampages -- a dark hall, a giant
		 * screen showing the Hulk 100 blocks away; right-clicking it takes him back. False = the death change uses the ring.
		 */
		public boolean mindScreen = true;
		/** The mind rampage's hard end (4 minutes) -- nobody is ever stuck in there. */
		public int mindRampageTicks = 4 * 60 * 20;
		/** The server refuses "I reached the screen" sooner than this after the rampage starts (the walk takes ~18 s sprinting). */
		public int mindMinTicks = 10 * 20;
	}

	/**
	 * v0.16.4 (user): WORLD BREAKER -- "if hulk gets to 100% rage then he can activate that form and all his moves get even
	 * stronger, more destructive ... grows to 10 blocks tall; his damage and destruction and aoe should be doubled; make this
	 * mode last 30 seconds; after this mode ends give it a drawback". H at 100 rage starts it; then Burnout and a cooldown.
	 */
	public static final class WorldBreaker {
		/** Server switch: false = World Breaker can't be activated. */
		public boolean enabled = true;
		/** How long it lasts (30 s). */
		public int durationTicks = 30 * 20;
		/** His height while it runs (blocks; the SCALE attribute is this over 1.8). */
		public double heightBlocks = 10.0;
		/** Every hit he deals is multiplied by this -- on top of his rage tier (x2.5 at 100). */
		public float damageMultiplier = 2.0f;
		/** Blocks broken per move, crater sizes, the Super Punch block cap, smash radii. */
		public double destructionMultiplier = 2.0;
		/** The area of every move: cones, rings, fissures, blasts. */
		public double aoeMultiplier = 2.0;
		/** The activation shockwave round him. */
		public double activationRadius = 14.0;
		public float activationDamage = 15.0f;
		/** Burnout when it ends: shrunk to 0 rage, slow, weak, rage frozen at 0, for this long (60 s). */
		public int burnoutTicks = 60 * 20;
		/** Effect amplifiers during Burnout (0 = level I): Slowness II, Weakness II, Mining Fatigue I. */
		public int burnoutSlownessAmplifier = 1;
		public int burnoutWeaknessAmplifier = 1;
		public int burnoutMiningFatigueAmplifier = 0;
		/** World Breaker can't be used again for this long after it ends (5 minutes, Burnout included). */
		public int cooldownTicks = 5 * 60 * 20;
		/** Most his scale bonus moves per tick while growing into (or shrinking out of) World Breaker. */
		public double sizeEasePerTick = 0.08;
	}

	/** What the Hulk is allowed to do to the world. */
	public static final class World {
		/** Master switch for every block the Hulk breaks (Thunderclap's fragile blocks, Sprint Smash). */
		public boolean blockBreaking = true;
		/** Server switch for Sprint Smash, so worlds don't get wrecked. */
		public boolean sprintSmashEnabled = true;
		/** Sprint Smash only breaks blocks at or below this hardness (dirt 0.5, wood 2, stone 1.5, ores 3, obsidian 50). */
		public float maxBreakableHardness = 3.0f;
		/** Broken blocks drop their items. */
		public boolean dropBrokenBlocks = true;
		/** If true, the mobGriefing gamerule also stops the Hulk breaking blocks. */
		public boolean respectMobGriefing = false;
		/** Camera shake from Ground Smash, Thunderclap and leap landings. */
		public boolean screenShake = true;
	}

	private HulkConfig() {
	}

	public static HulkConfig get() {
		return instance;
	}

	public static Abilities abilities() {
		return instance.abilities;
	}

	public static World world() {
		return instance.world;
	}

	public static Control control() {
		return instance.control;
	}

	public static Gladiator gladiator() {
		return instance.gladiator;
	}

	public static WorldBreaker worldBreaker() {
		return instance.worldBreaker;
	}

	public static Defeat defeat() {
		return instance.defeat;
	}

	public static AntiGammaRules antiGamma() {
		return instance.antiGamma;
	}

	/**
	 * v0.14.21: loaded through the shared {@link com.projecthero.mod.config.VersionedConfig} (see {@code docs/CONFIGS.md}).
	 * The steps are the migrations this file already had, unchanged.
	 */
	public static final com.projecthero.mod.config.VersionedConfig<HulkConfig> SPEC = com.projecthero.mod.config.VersionedConfig
			.builder(HulkConfig.class, "projecthero_hulk.json", HulkConfig::new)
			.balance("abilities", "control", "gladiator", "worldBreaker", "defeat", "antiGamma")
			.introduce(1, "v0.13.12 first file")
			// v0.13.14 rebuilt the kit (new keys, new damage and cooldowns): a 0.13.13 file must not keep the old numbers
			.reset(2, "v0.13.14 Hulk kit rebuilt", "abilities")
			// v0.13.17: Thunderclap reaches 25 blocks -- move the old default up, but keep a range a server chose itself
			.custom(3, "v0.13.17 Thunderclap 12 -> 25 blocks", (file, defaults) -> {
				com.google.gson.JsonElement range = com.projecthero.mod.config.VersionedConfig.at(file, "abilities.thunderclapRange");
				if (range != null && range.isJsonPrimitive() && range.getAsJsonPrimitive().isNumber() && range.getAsDouble() == 12.0) {
					com.projecthero.mod.config.VersionedConfig.resetKey(file, defaults, "abilities.thunderclapRange");
				}
			})
			// v0.15.3: the new "gladiator" section is filled in from the defaults; nothing a server set is touched
			.introduce(4, "v0.15.3 Gladiator Hulk moves section")
			// v0.16.4: the control section is the new minute-by-minute rampage (old keep-control keys and "calm" drop out)
			.reset(5, "v0.16.4 Hulk rules revamp: rampage warning + ring minigame", "control")
			// v0.16.4 (user): the ring needs 5 in a row (the new takeover / Banner-clock keys fill in from the defaults)
			.reset(6, "v0.16.4 ring 3 -> 5 hits, takeover + Banner clock", "control.ringHitsNeeded")
			// v0.16.4 (user): the Super Leap charges over 2 s (was 0.5 s)
			.reset(7, "v0.16.4 Super Leap charge 0.5 s -> 2 s", "abilities.superLeapChargeTicks")
			// v0.16.4 (user): hold V to charge the throw, 300 -> 200 blocks at full charge; the worldBreaker section fills in
			.reset(8, "v0.16.4 charged V throw (max 300 -> 200 blocks) + World Breaker section", "abilities.throwFarBlocks")
			// v0.16.4 (user nerf): punch 20 -> 15 at 0 rage (25 at 100) and every move's damage x0.75; the air clap and the
			// long-throw crater keys fill in from the defaults
			.reset(9, "v0.16.4 Hulk damage nerf x0.75 (punch 15 at 0 rage / 25 at 100)",
					"abilities.superPunchDamage", "abilities.groundSmashDamage", "abilities.clapDamage", "abilities.faultDamage",
					"abilities.bulldozeDamage", "abilities.uppercutDamage", "abilities.superLeapLandDamageMin",
					"abilities.superLeapLandDamageMax", "abilities.gammaBurstDamage", "abilities.boulderDamage",
					"abilities.throwFarImpactDamage", "abilities.lokiSlamDamage", "worldBreaker.activationDamage",
					"gladiator.axeCleaveDamage", "gladiator.bleedDamage", "gladiator.uppercutDamage", "gladiator.quakeDamage",
					"gladiator.earthsplitterDamage", "gladiator.roarAttackBonus", "gladiator.clashDamage", "gladiator.arenaLeapDamage",
					"gladiator.meteorDamage", "gladiator.axeThrowDamage", "gladiator.hammerHurlDamage", "gladiator.hammerRecallDamage",
					"gladiator.whirlwindDamage", "gladiator.whirlwindSlamDamage", "gladiator.grappleBlowDamage",
					"gladiator.grappleThrowDamage")
			// v0.16.4 (user): the air clap's recoil shoots him the opposite way to his aim, harder (1.4 -> 2.2 b/t)
			.reset(10, "v0.16.4 air Thunderclap recoil 1.4 -> 2.2", "abilities.airClapPush")
			// v0.16.4 (user): the full-charge throw reaches 300 blocks again; the long-throw crater ramps up to it
			.reset(11, "v0.16.4 V throw max 200 -> 300 blocks", "abilities.throwFarBlocks", "abilities.longThrowRampBlocks")
			// v0.16.4 (user): the rampage warning gives 6 s to type the arrows (was 10)
			.reset(12, "v0.16.4 rampage warning 10 s -> 6 s", "control.warningTicks")
			// v0.18.11 (user): knockdown + revival, anti-gamma (both sections fill in from the defaults; the rage table is not in this file)
			.introduce(13, "v0.18.11 defeat + antiGamma sections")
			.build();

	public static void load() {
		// migrates, fills in new keys / sections, repairs a corrupt file and always rewrites it
		instance = SPEC.load();
	}

	// ---------------- rage ----------------
	/** Full rage: the last tier, his full size and World Breaker. */
	public static final float RAGE_FULL = 100.0f;
	/** The most rage there is, and the highest his limit goes (v0.18.12, user; was 200). */
	public static final float RAGE_MAX = RAGE_FULL;
	/** v0.18.12 (user): "when he transforms his rage limit is 10"... */
	public static final float RAGE_LIMIT_START = 10.0f;
	/** ..."every 100 damage that the hulk takes his rage limit goes up by 10". */
	public static final float RAGE_LIMIT_STEP = 10.0f;
	public static final float RAGE_LIMIT_DAMAGE = 100.0f;
	/**
	 * THE SWITCH for what "damage he takes" means for the limit: true = the full hit, before he shrugs any of it off; false = only
	 * the health he really lost. Used by {@link #limitDamage} alone.
	 */
	public static final boolean LIMIT_COUNTS_FULL_HIT = true;
	/** v0.15.18: Banner starts to pour off green gamma (and the HUD bar throbs) from here -- the warning that 100 is near. */
	public static final float BANNER_GLOW_RAGE = 75.0f;
	/** v0.15.18: hold H this long and Banner strains the Hulk out anyway (willing). */
	public static final int STRAIN_HOLD_TICKS = 50;
	/**
	 * v0.15.18 (playtest): forcing the change needs a full hunger bar, empties it (food and saturation) and the Hulk comes
	 * out on only this much health (no 20 HP burst).
	 */
	public static final float STRAIN_START_HEALTH = 20.0f;
	/**
	 * v0.18.12 (user): the rage table. Tier n starts at {@code TIER_FROM[n]} rage; the three rows are the share of a hit he shrugs
	 * off, the health he regenerates a second and what his hits are multiplied by.
	 */
	public static final int TIER_CALM = 0;
	public static final int TIER_ANNOYED = 1;
	public static final int TIER_ANGRY = 2;
	public static final int TIER_ENRAGED = 3;
	public static final int TIER_FULL = 4;
	private static final float[] TIER_FROM = { 0.0f, 25.0f, 50.0f, 75.0f, RAGE_FULL };
	private static final float[] TIER_SHRUG = { 0.50f, 0.575f, 0.65f, 0.725f, 0.80f };
	private static final float[] TIER_REGEN = { 5.0f, 7.5f, 10.0f, 12.5f, 15.0f };
	private static final float[] TIER_DAMAGE = { 1.0f, 1.25f, 1.5f, 2.0f, 2.5f };
	/** Added to the base-speed multiplier from {@link #TIER_ANGRY} and from {@link #TIER_ENRAGED}. */
	public static final double ANGRY_SPEED_BONUS = 0.20;
	public static final double ENRAGED_SPEED_BONUS = 0.40;
	/** v0.15.18: changing back is only exhausting after this long as the Hulk in one go. */
	public static final int LONG_FORM_TICKS = 10 * 60 * 20;

	/** v0.18.11: the rage tier, {@link #TIER_CALM} .. {@link #TIER_FULL}, for this much rage. */
	public static int rageTier(float rage) {
		int tier = TIER_CALM;
		while (tier < TIER_FULL && rage >= TIER_FROM[tier + 1]) {
			tier++;
		}
		return tier;
	}

	/** The rage a tier starts at. */
	public static float tierFrom(int tier) {
		return TIER_FROM[tier];
	}

	/** v0.18.11: the share of a hit he shrugs off at this much rage (0.5 .. 0.8), before any suppression. */
	public static float shrug(float rage) {
		return TIER_SHRUG[rageTier(rage)];
	}

	/** v0.18.11: health a second at this much rage (5 .. 15 by tier), before any suppression. */
	public static float regenPerSecond(float rage) {
		return TIER_REGEN[rageTier(rage)];
	}

	/**
	 * v0.18.12: what one hit counts towards the next {@link #RAGE_LIMIT_STEP} of his limit. {@code full}: the hit before anything was
	 * shrugged off; {@code landed}: what was left of it after; {@code lost}: the health it really cost him (less than {@code landed}
	 * when part of it ran into the moment of protection after the last hit, or into more than he had left). The full hit counts in
	 * the same proportion.
	 */
	public static float limitDamage(float full, float landed, float lost) {
		if (lost <= 0.0f || landed <= 0.0f) {
			return 0.0f;
		}
		return LIMIT_COUNTS_FULL_HIT ? full * Math.min(1.0f, lost / landed) : lost;
	}

	/** v0.18.11: what every hit he deals is multiplied by at this much rage. */
	public static float damageMultiplier(float rage) {
		return TIER_DAMAGE[rageTier(rage)];
	}

	/** v0.18.11 (user): "rage increases by 0.5 per damage received" -- the damage that got through his shrug. */
	public static final float HULK_RAGE_PER_DAMAGE_TAKEN = 0.5f;
	/** v0.18.11 (user): "every 100 damage increases hulks rage by 10". */
	public static final float HULK_RAGE_PER_DAMAGE_DEALT = 0.1f;
	/** v0.13.17: out of combat (no hit taken or dealt) this long, the Hulk's rage burns off at {@link #HULK_DRAIN_PER_SECOND}. */
	public static final int HULK_OUT_OF_COMBAT_TICKS = 5 * 20;
	/** Rage the Hulk burns every second once out of combat (v0.18.11 user: 2). */
	public static final float HULK_DRAIN_PER_SECOND = 2.0f;
	/**
	 * Banner calms down when left alone: rage bleeds off this fast once {@link #CALM_DELAY_TICKS} pass without being
	 * HURT (v0.13.17: 2 a second after 5 s; was 0.5 after 15 s of no fighting at all).
	 */
	public static final float CALM_DECAY_PER_SECOND = 2.0f;
	public static final int CALM_DELAY_TICKS = 5 * 20;
	/** v0.13.12: a Gamma Reactor within this many blocks feeds a Gamma player's rage... */
	public static final int REACTOR_RADIUS = 4;
	/** ...by this much a second (also counts as not being calm, so it never bleeds off beside one). */
	public static final float REACTOR_RAGE_PER_SECOND = 3.0f;

	// ---------------- the change ----------------
	/** Ticks the body takes to grow (or shrink back) -- the change the player chose with H, and every change back. */
	public static final int GROWTH_TICKS = 30;
	/**
	 * v0.13.15: the unwilling change (rage hit the top, or the death save) is slower and happens on his knees: Banner drops for
	 * {@link #FORCED_KNEEL_TICKS}, grows over {@link #FORCED_GROWTH_TICKS} while the Hulk takes him over, then rises and roars over
	 * {@link #FORCED_RISE_TICKS}. He cannot move or use abilities until it is over.
	 */
	public static final int FORCED_KNEEL_TICKS = 20;
	public static final int FORCED_GROWTH_TICKS = 60;
	public static final int FORCED_RISE_TICKS = 24;
	public static final int FORCED_CHANGE_TICKS = FORCED_KNEEL_TICKS + FORCED_GROWTH_TICKS + FORCED_RISE_TICKS;
	/** Anti-spam gate on H. */
	public static final int TOGGLE_DEBOUNCE_TICKS = 10;
	/** Health healed on top of the carried-over health percentage when the Hulk comes out. */
	public static final float TRANSFORM_HEAL = 20.0f;
	/**
	 * After an exhausting change back (v0.15.18: only after {@link #LONG_FORM_TICKS} as the Hulk): Weakness + Slowness for this long, and no rage can build.
	 */
	public static final int EXHAUSTED_TICKS = 8 * 20;

	// ---------------- Hulk stats (fixed-id transient attribute modifiers) ----------------
	/** Scale bonus: 1 + 0.8 = 1.8x (a 3.24-block Hulk). */
	public static final double SCALE_BONUS = 0.8;
	/** Punches land 15 at 0 rage (1 base + 14), times his rage tier ({@link #damageMultiplier}). */
	public static final double ATTACK_BONUS = 14.0;
	/** v0.13.14: punches throw things much further. */
	public static final double ATTACK_KNOCKBACK_BONUS = 1.5;
	/** v0.13.14: +50% movement -- a 1.8x body at normal speed looked like it was wading. v0.16.4 (user: "the hulk is still
	 * slow, make him faster"): +120%, so a 3.5-6 block body covers ground like one. */
	public static final double SPEED_BONUS = 1.2;
	/** v0.18.12 (user): 100 health (20 of his own + 80), whatever his rage. Was 500. */
	public static final double HEALTH_BONUS = 80.0;
	public static final double KNOCKBACK_RESISTANCE = 0.9;
	/** A bigger stride: steps straight up a full block. v0.16.4 (user): "give hulk a 4 blocks step assist" -- 0.6 base + 3.4 =
	 * he walks straight up 4 blocks, at every size. */
	public static final double STEP_HEIGHT_BONUS = 3.4;
	/** Longer arms for a bigger body. */
	public static final double REACH_BONUS = 1.5;
	/** His regeneration ({@link #regenPerSecond}) lands in small steps this many ticks apart. */
	public static final int REGEN_INTERVAL_TICKS = 5;
	/** v0.13.14: armour worn when he changes takes this much durability and falls off. */
	public static final int ARMOUR_TEAR_DAMAGE = 50;

	// ---------------- v0.16.4 (user): the Hulk rules revamp (docs/HULK_V0164_REVAMP_CONTRACT.md) ----------------
	/** Hold H this long as Banner and the Hulk comes out (the willing change). No rage or hunger needed. */
	public static final int HOLD_TO_CHANGE_TICKS = 40;
	/** The Hulk can't change back for this long after he came out (3 minutes). */
	public static final int DETRANSFORM_LOCK_TICKS = 3 * 60 * 20;
	/** After a WILLING Hulk changes back, hold H is locked out this long (dying as Banner still forces the change). */
	public static final int WILLING_COOLDOWN_TICKS = 60 * 20;
	/** The vanilla player's height: the Hulk's scale is his height over this. */
	public static final double PLAYER_HEIGHT = 1.8;
	/** The Hulk's height at 0 rage... */
	public static final double MIN_HULK_HEIGHT = 3.5;
	/** ...and at 100 rage (eased in between). */
	public static final double MAX_HULK_HEIGHT = 6.0;
	/** v0.16.4 (user nerf): every Hulk move's base damage was multiplied by this (new 15-damage punch / old 20). */
	public static final float DAMAGE_NERF = 0.75f;
	/** Most the body's scale moves in a tick when rage changes (the growth through the change itself has its own clock). */
	public static final double SIZE_EASE_PER_TICK = 0.02;
	/** Hulk-form death: flat on his back as the Hulk this long... */
	public static final int DEATH_LIE_TICKS = 40;
	/** ...then the slow change back to the regular player... */
	public static final int DEATH_REVERT_TICKS = 70;
	/** ...and he gets up as Banner this long after it is over (v0.17.7: it was a real death until then). */
	public static final int DEATH_FINAL_DELAY_TICKS = 40;
	/** v0.17.7: the health a downed Hulk's Banner gets up on (3 hearts). */
	public static final float DOWNED_BANNER_HEALTH = 6.0f;
	/** v0.17.7: nothing but /kill and the void hurts him for this long after he gets up. */
	public static final int DOWNED_SHIELD_TICKS = 2 * 20;
	/**
	 * v0.17.7: after being downed the Hulk is spent this long (3 minutes): hold-H is locked and Banner's death is real (or a
	 * squad knockdown) instead of bringing the Hulk out -- so downed -> Banner -> Hulk can't loop forever.
	 */
	public static final int DOWNED_SPENT_TICKS = 3 * 60 * 20;
	/** N as the Hulk: the roar. Low-level mobs (max health at or under {@link #ROAR_FLEE_MAX_HEALTH}) within the radius flee. */
	public static final double ROAR_RADIUS = 20.0;
	public static final double ROAR_FLEE_MAX_HEALTH = 40.0;
	public static final int ROAR_FLEE_TICKS = 6 * 20;
	public static final int ROAR_COOLDOWN_TICKS = 15 * 20;

	/** v0.16.4: the Hulk's height for this much rage (3.5 blocks at 0 to 6 at 100). */
	public static double heightForRage(float rage) {
		double f = Math.max(0.0, Math.min(1.0, rage / RAGE_FULL));
		return MIN_HULK_HEIGHT + (MAX_HULK_HEIGHT - MIN_HULK_HEIGHT) * f;
	}

	/** v0.16.4: the SCALE attribute value for this much rage (height / 1.8). */
	public static double scaleForRage(float rage) {
		return heightForRage(rage) / PLAYER_HEIGHT;
	}
}
