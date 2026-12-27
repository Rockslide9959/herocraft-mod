package com.projecthero.mod.incursion;

import com.projecthero.mod.config.VersionedConfig;

/** v0.18.11: The Incursion's settings, at {@code config/projecthero_incursion.json} (see {@code docs/CONFIGS.md}). */
public final class IncursionConfig {
	public static final VersionedConfig<IncursionConfig> SPEC = VersionedConfig.builder(IncursionConfig.class, "projecthero_incursion.json", IncursionConfig::new)
			.balance("countdownDays", "restDays", "heliodorHealth", "heliodorHealthPerExtraFighter")
			.introduce(1, "v0.18.11 The Incursion")
			.build();

	private static IncursionConfig instance = new IncursionConfig();

	public Integer configVersion;
	/** The Multiverse Gate can start the Incursion. Off: the machine only says that it is switched off here. */
	public boolean enabled = true;
	/** Minecraft days (20 real minutes each) until the other Earth arrives. */
	public int countdownDays = 4;
	/** Days before the next one can be started. */
	public int restDays = 3;
	/** The ground shakes on the last day. */
	public boolean tremors = true;
	public double heliodorHealth = 500;
	public double heliodorHealthPerExtraFighter = 250;

	private IncursionConfig() {
	}

	public static void load() {
		instance = SPEC.load();
	}

	public static IncursionConfig get() {
		return instance;
	}

	public int countdownTicks() {
		return Math.max(1, countdownDays) * Incursion.DAY;
	}

	public int restTicks() {
		return Math.max(0, restDays) * Incursion.DAY;
	}
}
