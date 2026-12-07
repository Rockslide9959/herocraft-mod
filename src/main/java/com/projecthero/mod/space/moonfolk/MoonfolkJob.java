package com.projecthero.mod.space.moonfolk;

import java.util.Locale;

import com.projecthero.mod.space.village.VillagePlan;

/** v0.18.2: what a Moonfolk does all day. */
public enum MoonfolkJob {
	ELDER(VillagePlan.Use.ELDER), MINER(VillagePlan.Use.MINER), AIR_KEEPER(VillagePlan.Use.AIR_KEEPER), FARMER(VillagePlan.Use.FARMER), SMITH(VillagePlan.Use.SMITH),
	/** No trade: weavers, children, the old. */
	FOLK(null);

	private final VillagePlan.Use work;

	MoonfolkJob(VillagePlan.Use work) {
		this.work = work;
	}

	/** Where this job is done, or null. */
	public VillagePlan.Use work() {
		return work;
	}

	public boolean trades() {
		return this != ELDER && this != FOLK;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public static MoonfolkJob byIndex(int i) {
		return values()[Math.floorMod(i, values().length)];
	}
}
