package com.projecthero.mod.incursion.other;

import java.util.List;

import com.projecthero.mod.cinematic.CinematicScript;
import com.projecthero.mod.incursion.latveria.LatveriaScenes.Cut;

/**
 * v0.18.11: the two answers of the Superior Spider-Man (previews 6a and 6b), in the previews' seconds. Both begin with the same moment: he hangs
 * from a sign in the rain. Everything is measured from the middle of the laboratory's deck ({@link OtherPlan#roof}). Pictures: {@code SuperiorFx}.
 */
public final class OtherScenes {
	/** He lets go of the sign; {@link #HELPS} goes on 1.7 s and {@link #REFUSES} 3 s behind its own clock (see the preview). */
	public static final float HOLD = 3.6f;
	public static final Cut HELPS = CinematicScript.register(new Cut("superior_helps", 20, 0, 11.7f, true, true)), REFUSES = CinematicScript.register(new Cut("superior_refuses", 20, 0, 12.6f, true, true));
	/** Where the visitors stand: x, z from the middle of the deck. */
	public static final double[][] PARTY = { { 0.2, 5.2 }, { 2.3, 5.7 }, { -2, 5.8 }, { 4.2, 6.6 }, { -4, 6.7 }, { 1.2, 7.4 }, { -1, 7.6 }, { 3.2, 8.4 } };

	private OtherScenes() {
	}

	static void initialize() {
		// the fields register them
	}

	public static List<Cut> all() {
		return List.of(HELPS, REFUSES);
	}
}
