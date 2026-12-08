package com.projecthero.mod.space.mars.worm;

import com.projecthero.mod.config.VersionedConfig;

/** v0.18.2: the Sandworm's balance, at {@code config/projecthero_sandworm.json} (docs/CONFIGS.md). An optional boss, a little under the Ares Colossus. */
public final class SandwormConfig {
	public static final VersionedConfig<SandwormConfig> SPEC = VersionedConfig.builder(SandwormConfig.class, "projecthero_sandworm.json", SandwormConfig::new)
			.balance("stats", "attacks", "noise").introduce(1, "v0.18.2: the Sandworm").build();

	private static SandwormConfig instance = new SandwormConfig();

	public Integer configVersion;
	public Stats stats = new Stats();
	public Attacks attacks = new Attacks();
	public Noise noise = new Noise();

	public static final class Stats {
		public double health = 1800;
		/** Extra health for every fighter after the first (a fraction of {@code health}). */
		public double healthPerPlayer = 0.35;
		public double armor = 6;
		public double phase2At = 0.6;
		public double phase3At = 0.25;
		/** Hits in the open mouth, hits that reach it some other way than straight at a gap (blasts), and hits from outside the fight. */
		public float mouth = 1.5f;
		public float blast = 0.6f;
		public float outside = 0.1f;
		/** It dives once it has lost this much of its full health since it came up. */
		public double diveAfter = 0.15;
		public double arenaRadius = 64;
		public double arenaHeight = 48;
		public int resetTicks = 15 * 20;
		public int experience = 500;
	}

	public static final class Attacks {
		/** No single hit takes more than this fraction of a player's full health. */
		public float maxHitFraction = 0.8f;
		/** Against anything over 5 blocks tall. */
		public float giants = 1.8f;
		public float burst = 18;
		public float crash = 16;
		public float lunge = 20;
		public float shockwave = 8;
		public double shockwaveRadius = 22;
		public float body = 8;
		public float sky = 18;
		public float spit = 8;
		/** Ticks between two attacks, in phases 1 to 3. */
		public int[] rest = { 60, 45, 30 };
	}

	public static final class Noise {
		/** Noise a second; the worm comes at 100. */
		public double sprint = 1.7;
		public double rover = 2.2;
		public double walk = 0.25;
		/** Noise lost a second while sneaking or standing still. */
		public double quiet = 4;
		public double hit = 3;
		public double explosion = 25;
		/** After one has come, the dunes are quiet this long (a Thumper still works). */
		public int cooldownTicks = 10 * 60 * 20;
	}

	private SandwormConfig() {
	}

	public static Stats stats() {
		return instance.stats;
	}

	public static Attacks attacks() {
		return instance.attacks;
	}

	public static Noise noise() {
		return instance.noise;
	}

	public static void load() {
		instance = SPEC.load();
	}
}
