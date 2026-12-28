package com.projecthero.mod.incursion;

import com.projecthero.mod.config.VersionedConfig;

/** v0.18.11: The Incursion's settings, at {@code config/projecthero_incursion.json} (see {@code docs/CONFIGS.md}). */
public final class IncursionConfig {
	public static final VersionedConfig<IncursionConfig> SPEC = VersionedConfig.builder(IncursionConfig.class, "projecthero_incursion.json", IncursionConfig::new)
			.balance("countdownDays", "restDays", "heliodorHealth", "heliodorHealthPerExtraFighter", "captainHealth", "captainHealthPerExtraFighter", "doomHealth", "doomHealthPerExtraFighter",
					"pairHealth", "pairHealthPerExtraFighter", "castleDoomHealth", "castleDoomHealthPerExtraFighter", "godHealth", "godHealthPerExtraFighter", "godDamage", "doomDamage",
					"superiorHelpsChance", "superiorHealth", "superiorHealthPerExtraFighter", "superiorAllyHealth")
			.introduce(1, "v0.18.11 The Incursion")
			.reset(2, "v0.18.11 the witches are as strong as Thragg, and Doom needs two", "heliodorHealth", "heliodorHealthPerExtraFighter", "pairHealth", "pairHealthPerExtraFighter",
					"doomHealth", "doomHealthPerExtraFighter", "castleDoomHealth", "castleDoomHealthPerExtraFighter", "godHealth", "godHealthPerExtraFighter")
			.reset(4, "v0.18.11 the Superior Spider-Man's new fight: health 900 -> 2400, 400 -> 1100 for each further player", "superiorHealth", "superiorHealthPerExtraFighter")
			.reset(5, "v0.18.11 God Emperor Doom measured with four strong heroes: health 24000 -> 6000, 5000 -> 1500 for each player after the fourth, his blows at 0.35; Doom's at 0.75, since who falls to him is gone for a while", "godHealth", "godHealthPerExtraFighter", "godDamage", "doomDamage")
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
	public double heliodorHealth = 2600;
	public double heliodorHealthPerExtraFighter = 1300;

	/** Latveria defends itself: waves for whoever enters, patrols while the other Earth is coming. Off: only the land is there. */
	public boolean latveriaDefends = true;
	public double captainHealth = 260;
	public double captainHealthPerExtraFighter = 120;
	/** Doctor Doom with his first two stages, as he fights outside his castle. */
	public double doomHealth = 6500;
	/** From the third fighter on: he is made for two. */
	public double doomHealthPerExtraFighter = 2600;

	/** Emerald and Amethyst, each. */
	public double pairHealth = 2600;
	public double pairHealthPerExtraFighter = 1300;
	/** Doom in his castle, with all four stages. */
	public double castleDoomHealth = 6500;
	public double castleDoomHealthPerExtraFighter = 2600;

	/** The countdown ends in Battleworld. Off: the other Earth drifts past and nothing happens. */
	public boolean battleworld = true;
	/** When Doom falls in Battleworld the old world comes back as it was. Off: it is lost for ever, and Battleworld stays home. */
	public boolean oldWorldReturns = true;
	/** God Emperor Doom on his throne in Battleworld: made for four. */
	public double godHealth = 6000;
	/** From the fifth fighter on. */
	public double godHealthPerExtraFighter = 1500;
	/** How hard he hits, as a share of the numbers in {@code Might}. */
	public double godDamage = 0.35;
	/** The same for Doom himself, in Latveria and at the machines. */
	public double doomDamage = 0.75;

	/** While it is on its way, the other Earth can be visited. Off: nobody gets there. */
	public boolean otherEarth = true;
	/** How likely the Superior Spider-Man sides with the players, 0 to 1; thrown once per Incursion. */
	public double superiorHelpsChance = 0.5;
	public double superiorHealth = 2400;
	public double superiorHealthPerExtraFighter = 1100;
	/** On the players' side. */
	public double superiorAllyHealth = 200;

	/** Doom's two machines can be stolen and guarded to stop the Incursion. Off: beating him in his castle is the only way. */
	public boolean machines = true;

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
