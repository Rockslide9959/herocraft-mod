package com.projecthero.mod.ironman.suit;

import static com.projecthero.mod.ironman.suit.PortableForm.poseKey;

import com.projecthero.mod.ironman.gantry.GantryTimeline;

/**
 * v0.18.11 (user: "the suitcase suitups and suitdowns can be changed please and made better according to the video"): the
 * timetable of the Stark Attache's suit-up and suit-down, after the Monaco suitcase suit in Iron Man 2. Pure numbers, read by
 * the server ({@code EraOneAttache}: which tick a piece leaves the case, the sounds), by the client's plates and prop, and by
 * the gametests.
 *
 * <h2>Up ({@link #UP_TOTAL} ticks, on {@code age})</h2>
 * the case leaves the hand and drops flat in front of the feet; both halves flip open; a foot in on each side, the boots close
 * round them; he bends, takes the chest unit by its handles, stands up with it and it clamps on; the case's halves ride up beside
 * the head as the shoulders; arms thrown wide while the silver inner frame runs down the arms, the torso and the legs; the
 * reactor flashes; the coloured plates ripple shut from the chest outward and down; the helmet closes from behind the neck and
 * the faceplate drops.
 *
 * <h2>Down ({@link #DOWN_TOTAL} ticks, on {@code age}; its own staging, not the reverse)</h2>
 * the faceplate lifts and the helmet folds back into the collar; every plate opens, hands and feet first, down to the inner
 * frame; the frame draws back to the shoulders; the shoulders flip up; he pulls the chest unit off forward and pushes it down;
 * steps out of the boots; the halves flip shut over it, the case snaps closed, and he picks it up.
 */
public final class AttacheFilm {
	private AttacheFilm() {
	}

	public static final int UP_TOTAL = 78;
	public static final int DOWN_TOTAL = 76;

	// ---- up, on age
	public static final int UP_TOSS = 2, UP_LAND = 7, UP_OPEN = 12;
	/** The boots' petals close (the right, then the left). */
	public static final int UP_BOOT_R = 15, UP_BOOT_L = 18;
	/** Hands on the chest unit; it leaves the floor; it clamps to the chest. */
	public static final int UP_GRAB = 27, UP_LIFT = 29, UP_CLAMP = 38;
	/** The inner frame starts out of the chest unit. */
	public static final int UP_FRAME = 39;
	public static final int UP_REACTOR = 50;
	/** The first coloured plate (at the reactor) starts to close. */
	public static final int UP_PLATES = 51;
	public static final int UP_HELMET = 61, UP_FACE = 70, UP_SEAL = 74;

	// ---- down, on age
	public static final int DOWN_FACE = 1, DOWN_HELMET = 4, DOWN_PLATES = 9, DOWN_REACTOR = 25;
	public static final int DOWN_FRAME = 24, DOWN_SHOULDERS = 29, DOWN_PULL = 36, DOWN_FLOOR = 46;
	public static final int DOWN_BOOTS = 45, DOWN_STEP = 49, DOWN_CLOSE = 56, DOWN_SHUT = 62, DOWN_PICK = 66;

	/** How long one plate takes to swing shut (or open). */
	public static final float PLATE = 5f;

	// body parts, as the client's plates number them
	public static final int HEAD = 0, BODY = 1, R_ARM = 2, L_ARM = 3, R_LEG = 4, L_LEG = 5, R_BOOT = 6, L_BOOT = 7;

	/** How long after the chest's first plate the plates of row {@code row} (0 = top) of {@code part} go, front face. */
	private static float ripple(int part, int row) {
		return switch (part) {
			case BODY -> row == 0 ? 0f : row == 1 ? 1.2f : 2.6f;
			case R_ARM, L_ARM -> 2.2f + 1.7f * row;
			case R_LEG, L_LEG -> 4f + 2.2f * row;
			default -> 0f;
		};
	}

	/**
	 * Up: the age at which the plate starts to swing shut. {@code late} is how far round from the front its face is (0 front, 1
	 * side, 2 back), {@code row} 0 at the top.
	 */
	public static float shutAt(int part, int row, float late) {
		return switch (part) {
			case R_BOOT -> UP_BOOT_R + 0.6f * late;
			case L_BOOT -> UP_BOOT_L + 0.6f * late;
			// the helmet comes from behind the neck: back, crown, sides (late is counted from the back here)
			case HEAD -> UP_HELMET + 1.6f * late + (1 - row) * 0.6f;
			default -> UP_PLATES + ripple(part, row) + 0.9f * late;
		};
	}

	/** Down: the age at which the plate starts to swing open: hands and feet first, in to the chest. */
	public static float openAt(int part, int row, float late) {
		return switch (part) {
			case R_BOOT -> DOWN_BOOTS + 0.5f * (2f - late);
			case L_BOOT -> DOWN_BOOTS + 2.5f + 0.5f * (2f - late);
			case HEAD -> DOWN_HELMET + 1.2f * (2f - late) + row * 0.6f;
			default -> DOWN_PLATES + (9.1f - ripple(part, row)) + 0.6f * (2f - late);
		};
	}

	/** The faceplate, 0 = up out of the way, 1 = shut. */
	public static float face(boolean up, float age) {
		return up ? clamp((age - UP_FACE) / (UP_SEAL - UP_FACE)) : 1f - clamp((age - DOWN_FACE) / 3.5f);
	}

	/**
	 * Is {@code player}'s faceplate off right now because the attache is putting the suit on or taking it off? The display, the
	 * highlight and J.A.R.V.I.S.' greeting wait for it to seal, and go dark the moment it lifts. Either side (read off the synced
	 * pose clock).
	 */
	public static boolean visorOff(net.minecraft.world.entity.player.Player player) {
		IronManSuitFx fx = IronManSuitFx.of(player);
		if (!fx.portable() || player.level() == null) {
			return false;
		}
		PortableForm form = PortableForms.byPoseKind(fx.poseKind());
		boolean up = form == PortableForms.MK3_ATTACHE_UNFOLD;
		if (!up && form != PortableForms.MK3_ATTACHE_FOLD) {
			return false;
		}
		float age = fx.poseAge(player.level().getGameTime(), 0f);
		return age >= 0f && (up ? age < UP_SEAL + 2 : age >= DOWN_FACE);
	}

	/** How far (0..1) band {@code row} (0 = top) of the inner frame on {@code part} is out of the chest unit. */
	public static float frameOut(boolean up, int part, int row, float age) {
		float d = switch (part) {
			case BODY -> row * 1.4f;
			case R_ARM, L_ARM -> 1.5f + row * 2f;
			default -> 4f + row * 2f;
		};
		return up ? smooth((age - UP_FRAME - d) / 3f) : 1f - smooth((age - DOWN_FRAME - (9.5f - d)) / 3f);
	}

	/** The chest reactor's own light while the plates are off it, 0..1.6 (over 1 = the flash as it starts). */
	public static float reactor(boolean up, float age) {
		if (up) {
			if (age < UP_REACTOR - 1) {
				return age >= UP_GRAB ? 0.25f : 0f;
			}
			return age < UP_REACTOR + 1 ? 1.6f : Math.max(1f, 1.6f - (age - UP_REACTOR - 1) * 0.12f);
		}
		return age < DOWN_REACTOR ? 1f : Math.max(age < DOWN_SHUT ? 0.2f : 0f, 1f - (age - DOWN_REACTOR) / 5f);
	}

	// ---------------- the forms' tables

	static PortableForm.Beats upBeats() {
		return new PortableForm.Beats(UP_TOSS, UP_LAND, UP_OPEN, UP_SEAL, UP_CLAMP, UP_TOTAL);
	}

	/** The fold's frames run {@code total - age}. */
	static PortableForm.Beats downBeats() {
		int t = DOWN_TOTAL;
		return new PortableForm.Beats(t - 74, t - DOWN_PICK, t - DOWN_SHUT, t - DOWN_FACE, t - DOWN_CLOSE, t);
	}

	static int[][] upStages() {
		int p = UP_PLATES;
		return PortableForm.stages(PortableForm.noStages(),
				GantryTimeline.R_BOOT, UP_BOOT_R - 1, UP_BOOT_R + 6, GantryTimeline.L_BOOT, UP_BOOT_R - 1, UP_BOOT_L + 6,
				GantryTimeline.TORSO_TOP, p - 1, p + 8, GantryTimeline.TORSO_BOTTOM, p, p + 9, GantryTimeline.JACKET, p - 1, p + 9,
				GantryTimeline.R_ARM, p + 2, p + 10, GantryTimeline.L_ARM, p + 2, p + 10,
				GantryTimeline.R_SLEEVE, p + 2, p + 13, GantryTimeline.L_SLEEVE, p + 2, p + 13,
				GantryTimeline.R_GAUNTLET, p + 7, p + 14, GantryTimeline.L_GAUNTLET, p + 7, p + 14,
				GantryTimeline.THIGH_TOP, p + 3, p + 11, GantryTimeline.THIGH_BOTTOM, p + 5, p + 13,
				GantryTimeline.HELMET, UP_HELMET - 1, UP_HELMET + 9, GantryTimeline.FACEPLATE, UP_FACE, UP_SEAL);
	}

	static int[][] downStages() {
		int t = DOWN_TOTAL, p = DOWN_PLATES;
		return PortableForm.stages(PortableForm.noStages(),
				GantryTimeline.R_BOOT, t - DOWN_BOOTS - 9, t - DOWN_BOOTS, GantryTimeline.L_BOOT, t - DOWN_BOOTS - 11, t - DOWN_BOOTS,
				GantryTimeline.TORSO_TOP, t - p - 15, t - p, GantryTimeline.TORSO_BOTTOM, t - p - 14, t - p,
				GantryTimeline.JACKET, t - p - 15, t - p,
				GantryTimeline.R_ARM, t - p - 13, t - p, GantryTimeline.L_ARM, t - p - 13, t - p,
				GantryTimeline.R_SLEEVE, t - p - 13, t - p, GantryTimeline.L_SLEEVE, t - p - 13, t - p,
				GantryTimeline.R_GAUNTLET, t - p - 8, t - p, GantryTimeline.L_GAUNTLET, t - p - 8, t - p,
				GantryTimeline.THIGH_TOP, t - p - 11, t - p, GantryTimeline.THIGH_BOTTOM, t - p - 9, t - p,
				GantryTimeline.HELMET, t - DOWN_HELMET - 9, t - DOWN_HELMET, GantryTimeline.FACEPLATE, t - 5, t - DOWN_FACE);
	}

	// ---------------- the body

	/** Up, on age. */
	static float[][] upPoses() {
		return new float[][] {
				poseKey(0, 0f, 0f, 0.05f, 0f, 0f, -0.05f, 0f, 0f, 0f, 0f, 0.1f, 0f),
				// the case is let go forward and drops
				poseKey(3, -0.75f, 0f, 0.05f, 0.15f, 0f, -0.1f, 0f, 0f, 0f, 0f, 0.35f, 0f),
				poseKey(8, -0.15f, 0f, 0.12f, 0f, 0f, -0.12f, 0f, 0f, 0f, 0f, 0.6f, 0f),
				// right foot in, then the left
				poseKey(11, 0f, 0f, 0.2f, -0.1f, 0f, -0.2f, -0.65f, 0.03f, 0.05f, 0f, 0.65f, 0.1f),
				poseKey(14, 0f, 0f, 0.2f, 0f, 0f, -0.2f, 0f, 0.03f, 0f, 0f, 0.65f, 0f),
				poseKey(15.5f, -0.1f, 0f, 0.2f, 0f, 0f, -0.2f, 0.05f, 0.03f, -0.65f, -0.03f, 0.65f, -0.1f),
				poseKey(18, 0f, 0f, 0.15f, 0f, 0f, -0.15f, 0f, 0.03f, 0f, -0.03f, 0.6f, 0f),
				// down to the handles
				poseKey(26, -0.2f, 0.05f, -0.08f, -0.2f, -0.05f, 0.08f, 0f, 0.03f, 0f, -0.03f, 0.45f, 0f),
				poseKey(29, -0.2f, 0.05f, -0.08f, -0.2f, -0.05f, 0.08f, 0f, 0.03f, 0f, -0.03f, 0.45f, 0f),
				// up with it, onto the chest
				poseKey(36, -1.05f, -0.25f, 0.05f, -1.05f, 0.25f, -0.05f, 0f, 0.03f, 0f, -0.03f, 0.3f, 0f),
				poseKey(38.5f, -0.85f, -0.35f, 0.05f, -0.85f, 0.35f, -0.05f, 0f, 0.03f, 0f, -0.03f, 0.05f, 0f),
				// arms thrown wide
				poseKey(42, 0.05f, 0f, 1.5f, 0.05f, 0f, -1.5f, 0f, 0.03f, 0f, -0.03f, -0.22f, 0f),
				poseKey(52, 0f, 0f, 1.35f, 0f, 0f, -1.35f, 0f, 0.03f, 0f, -0.03f, -0.05f, 0f),
				// the plates run down the arms: he watches one hand, then settles
				poseKey(58, -0.15f, 0f, 0.95f, -0.15f, 0f, -0.95f, 0f, 0.03f, 0f, -0.03f, 0.1f, 0.45f),
				poseKey(64, -0.1f, 0f, 0.45f, -0.1f, 0f, -0.45f, 0f, 0.03f, 0f, -0.03f, 0.05f, 0f),
				poseKey(70, 0f, 0f, 0.3f, 0f, 0f, -0.3f, 0f, 0.03f, 0f, -0.03f, -0.15f, 0f),
				// the faceplate drops
				poseKey(74, 0f, 0f, 0.22f, 0f, 0f, -0.22f, 0f, 0.03f, 0f, -0.03f, 0.16f, 0f),
				poseKey(78, 0f, 0f, 0.1f, 0f, 0f, -0.1f, 0f, 0.03f, 0f, -0.03f, 0f, 0f) };
	}

	/** Down, on age (turned into the fold's backward frames by {@link #downPoses}). */
	private static float[][] downKeys() {
		return new float[][] {
				poseKey(0, 0f, 0f, 0.1f, 0f, 0f, -0.1f, 0f, 0.03f, 0f, -0.03f, 0f, 0f),
				poseKey(5, 0f, 0f, 0.25f, 0f, 0f, -0.25f, 0f, 0.03f, 0f, -0.03f, -0.2f, 0f),
				// the helmet is back: a breath, arms coming out from the body
				poseKey(12, 0f, 0f, 0.7f, 0f, 0f, -0.7f, 0f, 0.03f, 0f, -0.03f, 0.1f, -0.3f),
				poseKey(20, 0f, 0f, 1.3f, 0f, 0f, -1.3f, 0f, 0.03f, 0f, -0.03f, 0.1f, 0.3f),
				poseKey(27, 0.05f, 0f, 1.45f, 0.05f, 0f, -1.45f, 0f, 0.03f, 0f, -0.03f, -0.05f, 0f),
				// hands to the chest unit
				poseKey(34, -0.85f, -0.35f, 0.05f, -0.85f, 0.35f, -0.05f, 0f, 0.03f, 0f, -0.03f, 0.35f, 0f),
				// off, forward
				poseKey(39, -1.25f, -0.1f, 0.05f, -1.25f, 0.1f, -0.05f, 0f, 0.03f, 0f, -0.03f, 0.4f, 0f),
				// and down
				poseKey(46, -0.2f, 0.05f, -0.08f, -0.2f, -0.05f, 0.08f, 0f, 0.03f, 0f, -0.03f, 0.45f, 0f),
				poseKey(49, -0.1f, 0f, 0.1f, -0.1f, 0f, -0.1f, 0f, 0.03f, 0f, -0.03f, 0.55f, 0f),
				// out of the boots, one foot then the other
				poseKey(51.5f, 0f, 0f, 0.2f, 0f, 0f, -0.2f, -0.6f, 0.03f, 0.05f, 0f, 0.6f, 0f),
				poseKey(54, 0f, 0f, 0.15f, 0f, 0f, -0.15f, 0f, 0f, -0.6f, -0.03f, 0.6f, 0f),
				poseKey(57, 0f, 0f, 0.1f, 0f, 0f, -0.1f, 0f, 0f, 0f, 0f, 0.6f, 0f),
				// picks the case up
				poseKey(65, -0.25f, 0f, 0f, 0.25f, 0f, -0.1f, 0f, 0f, 0f, 0f, 0.45f, 0f),
				poseKey(67, -0.25f, 0f, 0f, 0.25f, 0f, -0.1f, 0f, 0f, 0f, 0f, 0.45f, 0f),
				poseKey(76, 0f, 0f, 0.05f, 0f, 0f, -0.05f, 0f, 0f, 0f, 0f, 0.1f, 0f) };
	}

	static float[][] downPoses() {
		float[][] keys = downKeys();
		float[][] out = new float[keys.length][];
		for (int i = 0; i < keys.length; i++) {
			float[] k = keys[keys.length - 1 - i].clone();
			k[0] = DOWN_TOTAL - k[0];
			out[i] = k;
		}
		return out;
	}

	private static final float[][] UP_BEND = { { 0, 0f }, { 7, 0.08f }, { 18, 0.1f }, { 26, 1.12f }, { 29, 1.12f }, { 36, 0.05f },
			{ 42, -0.14f }, { 52, -0.08f }, { 60, 0f }, { 78, 0f } };
	private static final float[][] DOWN_BEND = { { 0, 0f }, { 10, 0f }, { 27, -0.12f }, { 34, 0.05f }, { 39, 0.12f }, { 46, 1.12f },
			{ 49, 0.5f }, { 52, 0.1f }, { 58, 0.12f }, { 65, 1.02f }, { 67, 1.02f }, { 74, 0f }, { 76, 0f } };

	/** How far he is bent over at the hips (radians, forward positive). */
	public static float bend(boolean up, float age) {
		float[][] k = up ? UP_BEND : DOWN_BEND;
		for (int i = 0; i + 1 < k.length; i++) {
			if (age <= k[i + 1][0]) {
				return k[i][1] + (k[i + 1][1] - k[i][1]) * smooth((age - k[i][0]) / (k[i + 1][0] - k[i][0]));
			}
		}
		return 0f;
	}

	public static float smooth(float x) {
		return PortableForm.smooth(x);
	}

	public static float clamp(float x) {
		return PortableForm.clamp(x);
	}
}
