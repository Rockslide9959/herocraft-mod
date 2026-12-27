package com.projecthero.mod.city;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import com.projecthero.mod.config.VersionedConfig;

/**
 * v0.16.2 City part B: the City's systems, at {@code config/projecthero_city.json} (loaded through {@link VersionedConfig},
 * see {@code docs/CONFIGS.md}). {@code repair.enabled} and the bank switches are the server's; the numbers are balance.
 * Times are in ticks (20 a second, 24000 an in-game day) unless the name says otherwise.
 */
public final class CityConfig {
	public static final VersionedConfig<CityConfig> SPEC = VersionedConfig.builder(CityConfig.class, "projecthero_city.json", CityConfig::new)
			.balance("cops", "doctor", "firefighter", "bulletin")
			.introduce(1, "v0.16.2 City part B: repair, cops, doctor, firefighter, bank, Daily Bulletin")
			.custom(2, "v0.18.11 City v2: builders come 30 seconds after the last damage, and a City's size sets how many it has",
					CityConfig::teamsOfBuilders)
			.custom(3, "v0.18.11 City v2: more people in a big City (250 to 500)", CityConfig::morePeople)
			.build();

	private static CityConfig instance = new CityConfig();

	public Integer configVersion;
	public Repair repair = new Repair();
	public Cops cops = new Cops();
	public Doctor doctor = new Doctor();
	public Firefighter firefighter = new Firefighter();
	public Bank bank = new Bank();
	public Bulletin bulletin = new Bulletin();
	public BigCity bigCity = new BigCity();
	public Jobs jobs = new Jobs();

	/** v0.18.11 City v2 part 5: jobs for players, from the Job Board. */
	public static final class Jobs {
		public boolean enabled = true;
		/** How long a shift is, in real minutes. */
		public int shiftMinutes = 10;
		/** Times the emeralds for every task. */
		public double payMultiplier = 1.0;
		/** Lower prices and rarer goods for those a City thinks well of. */
		public boolean reputationTrades = true;
	}

	/** v0.18.11 City v2: the 600 x 600 City. Changes only touch land nobody has explored yet. */
	public static final class BigCity {
		/** Big Cities in unexplored land. Off: v0.16.2's 240-block City, as before. */
		public boolean enabled = true;
		/** Blocks along one side, fields included (300-1200). Bigger means more districts. */
		public int sizeBlocks = 600;
		/** The map is split into squares this wide, with at most one City in each (about two in three have one). */
		public int spacingBlocks = 3200;
		/** How many villagers a new City starts out with (at 600 blocks; a smaller or larger one has its share). */
		public int villagers = 500;
		/** Villagers of a big City have names, homes, jobs and a day of their own. Off: ordinary villagers. */
		public boolean villagerLives = true;
	}

	/** The self-repairing city (damage tracking, Repair Worker trips). */
	public static final class Repair {
		/** Repairs on/off. Damage is still not recorded while off. The {@code projectheroCityRepair} gamerule also gates it. */
		public boolean enabled = true;
		/** Builders come once an area and everything around it has been quiet for this long (100-72000). */
		public int repairDelayTicks = 600;
		/** Ticks between two swings of a builder. A swing is one block of a road or building... */
		public int ticksPerBlock = 10;
		/** ...or this many blocks of earth into a hole. */
		public int groundBlocksPerSwing = 3;
		/** Builders per City; 0 goes by its size (one for every 50 blocks it is wide). With fewer alive the depot hires. */
		public int builders = 0;
		/** Ticks between two hires while nothing is broken, and while something is. */
		public int hireDelayTicks = 24000;
		public int hireDelayDamagedTicks = 2400;
		/** Extra builders come for a big repair, or when none is near, and leave when it is done: one every {@link #reliefEveryTicks}. */
		public boolean reliefBuilders = true;
		public int reliefEveryTicks = 100;
		/** From this many broken blocks on, a City's builders work day and night. */
		public int roundTheClockBlocks = 40;
		/** A builder still walking after this long clambers over to its work spot. */
		public int reachTimeoutTicks = 1200;
		/** With no builder at all for this long, the damage fills in on its own, a block every {@link #selfRepairTicksPerBlock} (more after a big attack). */
		public int selfRepairAfterTicks = 24000;
		public int selfRepairTicksPerBlock = 40;
		/** A repaired block drops nothing if broken again within this long (anti-dupe). */
		public int noDropTicks = 24000;
		/** A player block placed within this long of blueprint damage in the same 4x4x4 cell marks the cell "renovated". */
		public int renovationWindowTicks = 2400;
		/** The audit sweep: every this many ticks one loaded City chunk is diffed against the blueprint. */
		public int sweepIntervalTicks = 40;
		/** A chunk is swept again only after this long. */
		public int sweepChunkEveryTicks = 48000;
		/** Repair positions protected by vanilla spawn protection (dedicated servers) too. */
		public boolean repairInsideSpawnProtection = false;
		/** Small repairs only happen by day (day time 0-12000). */
		public boolean workHoursOnly = true;
	}

	/** City Cop villagers. */
	public static final class Cops {
		public double maxHealth = 40.0;
		public double armor = 8.0;
		/** Baton damage against a monster (a crook takes {@link #crookDamageMultiplier} of it). */
		public float attackDamage = 6.0f;
		public int attackCooldownTicks = 20;
		public double attackReach = 2.4;
		/** Monsters within this range are attacked. */
		public int monsterRange = 12;
		/** Patrol radius around the Precinct Desk during work hours. */
		public int patrolRadius = 32;
		/** Cops within this range of a crime in their City answer it. */
		public int crimeResponseRange = 64;
		/** Cops only engage a crime's crooks once the crime has run this long, so a player gets the first chance. */
		public int crimeEngageDelaySeconds = 20;
		/** Damage multiplier against crime crooks (cops help, the hero still matters). */
		public float crookDamageMultiplier = 0.5f;
		/** Below this fraction of health a cop stops fighting and flees like any villager. */
		public double fleeHealthFraction = 0.25;
		/** Out-of-combat healing, HP a second. */
		public float regenPerSecond = 0.5f;
	}

	/** Clerics working in the City hospital. */
	public static final class Doctor {
		/** Healing splash at hurt players / villagers within this range of the doctor, once per {@link #splashCooldownTicks}. */
		public int splashRange = 8;
		public int splashCooldownTicks = 1200;
		/** Regeneration amplifier (1 = Regeneration II) for everyone in the hospital ward, refreshed every 2 s. */
		public int wardRegenAmplifier = 1;
		/** Sneak + use a doctor holding emeralds: pay this much for a full heal (clears poison, wither, hunger). */
		public int healCostEmeralds = 2;
	}

	/** Leatherworkers working in the City fire station. */
	public static final class Firefighter {
		/** Fire blocks within this range of the firefighter are put out, one every {@link #ticksPerFire}. */
		public int extinguishRadius = 3;
		public int ticksPerFire = 10;
		/** Fires within this range of the station are answered. */
		public int responseRange = 128;
	}

	/** The City Bank's Safe Deposit (per-player emerald vault). */
	public static final class Bank {
		public boolean interestEnabled = true;
		/** Interest per in-game day, in percent of the vault's emerald value. */
		public double interestPercentPerDay = 1.0;
		/** Total interest one account can ever earn, in emeralds. */
		public int interestCapEmeralds = 64;
	}

	/** The Daily Bulletin newspaper. */
	public static final class Bulletin {
		/** Crimes and world events within this range are reported. */
		public int reportRange = 1024;
		public int priceEmeralds = 1;
	}

	/** Config step 2: a number a server set itself stays; the old defaults become today's. */
	private static void teamsOfBuilders(JsonObject file, JsonObject defaults) {
		if (!(file.get("repair") instanceof JsonObject repair)) {
			return;
		}
		if (repair.get("repairDelayTicks") instanceof JsonPrimitive p && p.isNumber() && p.getAsInt() == 12000) {
			repair.remove("repairDelayTicks");
		}
		if (repair.get("reachTimeoutTicks") instanceof JsonPrimitive p && p.isNumber() && p.getAsInt() == 600) {
			repair.remove("reachTimeoutTicks");
		}
		if (repair.get("workersPerCity") instanceof JsonPrimitive p && p.isNumber() && p.getAsInt() != 2) {
			repair.addProperty("builders", p.getAsInt());
		}
	}

	/** Config step 3: only a file that still has the old default gets the new one. */
	private static void morePeople(JsonObject file, JsonObject defaults) {
		if (file.get("bigCity") instanceof JsonObject big && big.get("villagers") instanceof JsonPrimitive p && p.isNumber() && p.getAsInt() == 250) {
			big.remove("villagers");
		}
	}

	public static CityConfig get() {
		return instance;
	}

	public static Repair repair() {
		return instance.repair;
	}

	public static Cops cops() {
		return instance.cops;
	}

	public static Doctor doctor() {
		return instance.doctor;
	}

	public static Firefighter firefighter() {
		return instance.firefighter;
	}

	public static Bank bank() {
		return instance.bank;
	}

	public static Bulletin bulletin() {
		return instance.bulletin;
	}

	public static CityConfig fresh() {
		return SPEC.fresh();
	}

	public static void load() {
		instance = SPEC.load();
		instance.repair.repairDelayTicks = Math.max(100, Math.min(72000, instance.repair.repairDelayTicks));
	}

	/** Tests only: run against {@code config} instead of the loaded file. */
	public static void setForTest(CityConfig config) {
		instance = config;
	}
}
