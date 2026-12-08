package com.projecthero.mod.space.mars.city;

import java.util.Locale;

import net.minecraft.core.BlockPos;

/** v0.18.2: who lives in a Martian city and where. Part of the {@link CityPlan}; {@link CityLife} brings them out near players. */
public final class CityFolk {
	public enum Job {
		/** Traders. */
		SMITH, FARMER, COOK, JEWELLER, OUTFITTER, WEAVER, APOTHECARY,
		/** No trade. */
		GUARD, GATEKEEPER, HERALD, FIGHTER, SCHOLAR, FOLK;

		public boolean trades() {
			return ordinal() <= APOTHECARY.ordinal();
		}

		public boolean soldier() {
			return this == GUARD || this == GATEKEEPER;
		}

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}

		public static Job byIndex(int i) {
			return values()[Math.floorMod(i, values().length)];
		}
	}

	public enum Use {
		WORK, SIT, BED, WATCH, STAND, SPAR
	}

	/** Feet here, looking that way. */
	public record Place(BlockPos pos, float yaw, Use use) {
	}

	/** {@code age}: 0 grown, 1 a child, 2 old. */
	public record Resident(int id, Job job, boolean female, int age, int look, Place main, Place bed) {
	}

	private CityFolk() {
	}
}
