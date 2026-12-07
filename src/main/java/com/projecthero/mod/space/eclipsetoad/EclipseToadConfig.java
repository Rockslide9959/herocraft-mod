package com.projecthero.mod.space.eclipsetoad;

import com.projecthero.mod.config.VersionedConfig;

/**
 * v0.18.2: the Eclipse Toad's balance, at {@code config/projecthero_eclipse_toad.json} (docs/CONFIGS.md). A step above the Ares
 * Colossus (2000 health, hits of 10-18), below the 3000-health endgame bosses.
 */
public final class EclipseToadConfig {
	public static final VersionedConfig<EclipseToadConfig> SPEC = VersionedConfig
			.builder(EclipseToadConfig.class, "projecthero_eclipse_toad.json", EclipseToadConfig::new)
			.balance("stats", "attacks", "swallow")
			.introduce(1, "v0.18.2: the Eclipse Toad")
			.build();

	private static EclipseToadConfig instance = new EclipseToadConfig();

	public Integer configVersion;
	public Stats stats = new Stats();
	public Attacks attacks = new Attacks();
	public Swallow swallow = new Swallow();

	public static final class Stats {
		public double health = 2500.0;
		/** Extra health for every fighter after the first (a fraction of {@code health}). */
		public double healthPerPlayer = 0.35;
		public double armor = 10.0;
		public double armorToughness = 4.0;
		/** Blocks it covers with one heave (one a second). */
		public double stride = 3.2;
		/** Health fractions where phases 2 and 3 begin. */
		public double phase2At = 0.66;
		public double phase3At = 0.33;
		/** Phase 3 cooldowns are multiplied by this. */
		public double frenzyCooldown = 0.7;
		/** Who counts as in the fight: blocks to the side of and above its home. Hits from outside do {@code outsideDamage} of their damage. */
		public double arenaRadius = 60.0;
		public double arenaHeight = 56.0;
		public double outsideDamage = 0.1;
		/** With nobody to fight for this long it sinks back into the floor. */
		public int resetTicks = 15 * 20;
		public int experience = 600;
	}

	public static final class Attacks {
		/** No single hit takes more than this fraction of a player's full health. */
		public float maxHitFraction = 0.8f;
		public float bite = 20f;
		public int biteCooldown = 70;
		public float swat = 14f;
		public int swatCooldown = 50;
		public float slam = 18f;
		public float shockwave = 10f;
		public double shockwaveRadius = 34.0;
		public int slamCooldown = 150;
		public int inhaleTicks = 80;
		public double inhaleRange = 38.0;
		public int inhaleCooldown = 340;
		/** Damage done to it while it inhales that chokes it like an explosion would. */
		public float gagDamage = 110f;
		public int stunTicks = 120;
		public float tongue = 12f;
		public double tongueRange = 52.0;
		public int tongueCooldown = 240;
		/** Damage done to it that makes it let go of whoever is on its tongue. */
		public float tongueBreakDamage = 60f;
		/** The leap's landing and the burst out of the ground. */
		public float crush = 26f;
		public int hopCooldown = 260;
		public int diveCooldown = 360;
		public int hollowPerWave = 3;
		public int hollowCap = 6;
		public int hollowCooldown = 30 * 20;
	}

	public static final class Swallow {
		/** The heart's health, and the extra for every other player inside with you. */
		public double heartHealth = 110.0;
		public double heartHealthPerPlayer = 0.6;
		/** What bursting its heart's shell costs it, as a fraction of its full health. */
		public double burstDamage = 0.1;
		/** It spits everyone out after this long, whatever happens. */
		public int maxTicks = 22 * 20;
		/** Stomach acid: damage a second, and standing in the bile. */
		public float acid = 1f;
		public float bile = 3f;
	}

	private EclipseToadConfig() {
	}

	public static Stats stats() {
		return instance.stats;
	}

	public static Attacks attacks() {
		return instance.attacks;
	}

	public static Swallow swallow() {
		return instance.swallow;
	}

	public static void load() {
		instance = SPEC.load();
	}
}
