package com.projecthero.mod.city.jobs;

import java.util.Locale;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** v0.18.11 City v2 part 5: the jobs a player can have in a City. */
public enum CityJob {
	POLICE(0xFF3F76D0), FIREFIGHTER(0xFFD8452E), BUILDER(0xFFE0A81E), COURIER(0xFF9A6A3A), PARAMEDIC(0xFF3FA86A), DETECTIVE(0xFF7A5AB0), BOUNTY_HUNTER(0xFF4A4F58);

	public static final int RANKS = 5;
	/** Finished tasks it takes to get to each rank. */
	private static final int[] FROM = {0, 5, 15, 35, 70};
	/** What a rank earns, against the first. */
	private static final double[] PAY = {1, 1.25, 1.5, 1.75, 2};
	/** What a City has to think of somebody before it hands them its cases. */
	public static final int DETECTIVE_REPUTATION = 150;

	public final int colour;

	CityJob(int colour) {
		this.colour = colour;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public MutableComponent title() {
		return Component.translatable("job.projecthero." + id());
	}

	public MutableComponent rankName(int rank) {
		return Component.translatable("job.projecthero." + id() + ".rank." + rank);
	}

	/** 0 to 4. */
	public static int rank(int tasks) {
		int r = 0;
		while (r < RANKS - 1 && tasks >= FROM[r + 1]) {
			r++;
		}
		return r;
	}

	public static int from(int rank) {
		return FROM[rank];
	}

	public static double pay(int rank) {
		return PAY[rank];
	}

	public static CityJob byId(String id) {
		for (CityJob j : values()) {
			if (j.id().equals(id)) {
				return j;
			}
		}
		return null;
	}

	public static CityJob of(int ordinal) {
		return ordinal < 0 || ordinal >= values().length ? null : values()[ordinal];
	}
}
