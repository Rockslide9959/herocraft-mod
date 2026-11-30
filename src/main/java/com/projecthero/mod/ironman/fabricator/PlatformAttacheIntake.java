package com.projecthero.mod.ironman.fabricator;

/**
 * v0.17.7 (user: "when player right clicks the attache suitcases into the suit platforms the player should drop the armour on
 * the floor and arms from the suit platform should pick up with armour, unfold it and place the parts 1 by 1 onto the suit
 * platform"): the timetable of a Stark attache case (the folded Mk III / Mk V) being racked on a Suit Platform. Pure numbers,
 * shared by the block entity (sounds, sparks, the end), the renderer (arms, case, pieces) and the gametests.
 *
 * <p>The pieces move into the rack in the click's tick (so nothing can ever be lost: they are saved with the block entity and
 * dropped with it if it is broken); this only decides what every viewer SEES and when the rack unlocks. Frames:
 * <ol>
 *   <li>{@link #SET} 0-10: the case is set down on the front of the pad, standing on its feet;</li>
 *   <li>{@link #REACH} 10-22: two arms rise out of the pad's front corners and close on the case's sides;</li>
 *   <li>{@link #LIFT} 22-34: they lift it to chest height in front of the rack;</li>
 *   <li>{@link #OPEN} 34-44: it splits down its seam and the halves swing open (the attache unfold's opening), the suit's glow
 *       inside;</li>
 *   <li>{@link #SET_HALVES} 44-54: each arm stands its half on a front corner of the pad;</li>
 *   <li>{@link #PIECES} 54-102: four {@link #PIECE_WINDOW}-tick windows, boots, leggings, chestplate, helmet (the right arm the
 *       boots and chest out of the right half, the left the leggings and helmet out of the left): reach into the half, grip,
 *       carry it up onto the rack, clamp it on at {@link #placeAt} (sparks, clamp sound), let go;</li>
 *   <li>{@link #CLOSE} 102-114: the empty halves slide back together and sink into the pad hatch, the arms fold away.</li>
 * </ol>
 * {@link #TOTAL} = 114 ticks (5.7 s).
 */
public final class PlatformAttacheIntake {
	public static final int SET = 0, REACH = 10, LIFT = 22, OPEN = 34, SET_HALVES = 44, PIECES = 54;
	public static final int PIECE_WINDOW = 12;
	public static final int CLOSE = PIECES + 4 * PIECE_WINDOW; // 102
	public static final int TOTAL = CLOSE + 12; // 114
	/** Rack slots (0 HEAD .. 3 FEET) in the order they are placed: boots, leggings, chestplate, helmet. */
	public static final int[] ORDER = { 3, 2, 1, 0 };

	private PlatformAttacheIntake() {
	}

	/** The window index (0..3) of rack slot {@code slot}. */
	public static int windowOf(int slot) {
		for (int k = 0; k < ORDER.length; k++) {
			if (ORDER[k] == slot) {
				return k;
			}
		}
		return 0;
	}

	/** The frame window {@code k} starts. */
	public static int windowStart(int k) {
		return PIECES + k * PIECE_WINDOW;
	}

	/** The frame rack slot {@code slot}'s piece is clamped onto the rack (75% into its window). */
	public static int placeAt(int slot) {
		return windowStart(windowOf(slot)) + PIECE_WINDOW * 3 / 4;
	}

	/** Is rack slot {@code slot} shown on the rack at {@code frame}? */
	public static boolean placed(int slot, float frame) {
		return frame >= placeAt(slot);
	}

	/** The right arm (+1) carries the boots and the chestplate, the left (-1) the leggings and the helmet. */
	public static int armOf(int slot) {
		return windowOf(slot) % 2 == 0 ? 1 : -1;
	}
}
