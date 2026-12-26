package com.projecthero.mod.dampener;

import com.projecthero.mod.config.VersionedConfig;

/**
 * v0.18.11: the Power Dampener's and the Power Cuffs' settings, {@code config/projecthero_dampener.json} (loaded through
 * {@link VersionedConfig}, see {@code docs/CONFIGS.md}). All of it is balance the mod tunes; what a server
 * decides (cuffs on players, prison cells, who may place a dampener) are the gamerules in {@link DampenerMod}.
 */
public final class DampenerConfig {
	public static final VersionedConfig<DampenerConfig> SPEC = VersionedConfig.builder(DampenerConfig.class, "projecthero_dampener.json", DampenerConfig::new)
			.balance("machine", "cuffs", "arrests")
			.introduce(1, "v0.18.11 Power Dampener and Power Cuffs")
			.build();

	private static DampenerConfig instance = new DampenerConfig();

	public Integer configVersion;
	public Machine machine = new Machine();
	public Cuffing cuffs = new Cuffing();
	public Arrests arrests = new Arrests();

	public static final class Machine {
		public float smallHealth = 60f;
		public float largeHealth = 120f;
		/** Seconds one redstone dust runs it. */
		public int smallSecondsPerDust = 60;
		public int largeSecondsPerDust = 30;
		/** It mends one health this often, once nothing has hit it for ten seconds. */
		public int secondsPerMend = 3;
	}

	public static final class Cuffing {
		/** Of full health; at or under it a player or criminal can be cuffed. */
		public double healthShare = 0.3;
		public double holdSeconds = 2.0;
		public double freeSeconds = 3.0;
		public int lastSeconds = 180;
		/** Taps of the jump key to break out, at most five a second. */
		public int strugglePresses = 90;
		/** How many times harder that is in a prison cell. */
		public int cellStruggleFactor = 5;
	}

	public static final class Arrests {
		public int emeraldsMin = 3;
		public int emeraldsMax = 5;
		public int experience = 12;
		/** A cuffed criminal nobody hands in slips away after this long. */
		public int slipAwaySeconds = 300;
	}

	public static Machine machine() {
		return instance.machine;
	}

	public static Cuffing cuffs() {
		return instance.cuffs;
	}

	public static Arrests arrests() {
		return instance.arrests;
	}

	public static DampenerConfig fresh() {
		return SPEC.fresh();
	}

	public static void load() {
		instance = SPEC.load();
	}

	/** Tests only: run against {@code config} instead of the loaded file. */
	public static void setForTest(DampenerConfig config) {
		instance = config;
	}
}
