package com.projecthero.mod.client.moonknight;

import com.projecthero.mod.moonknight.MoonKnightAlter;

import net.minecraft.util.Mth;

/**
 * v0.18.11: when each spot of him is wrapped, and when the suit's outer layer forms over it: one clock for the strips
 * ({@link MoonKnightWrap}) and the suit's own texels ({@link MoonKnightSuitForm}), so the suit is never seen where no strip has passed.
 * Everything starts at the middle of the back. Ticks of the scene, 0..60 ({@code MoonKnightTransform.scene}).
 *
 * <p>A spot is a body part (0 head, 1 torso, 2 / 3 right / left arm, 4 / 5 right / left leg), its height {@code y} on it (px, the part's own
 * space) and {@code a}, how far round it is: 0 the middle of the back .. 1 the middle of the front, on either side.
 */
public final class MoonKnightWeave {
	static final int HEAD = 0, BODY = 1, RIGHT_ARM = 2, LEFT_ARM = 3, RIGHT_LEG = 4, LEFT_LEG = 5;
	/** The parts' boxes, px: x0, y0, z0, x1, y1, z1. */
	static final float[][] BOX = { { -4, -8, -4, 4, 0, 4 }, { -4, 0, -2, 4, 12, 2 }, { -3, -2, -2, 1, 10, 2 }, { -1, -2, -2, 3, 10, 2 },
			{ -2, 0, -2, 2, 12, 2 }, { -2, 0, -2, 2, 12, 2 } };
	/** Cape and hood come out over this stretch. */
	static final float CAPE_FROM = 42f, CAPE_TO = 54f, HOOD_FROM = 43f, HOOD_TO = 54f;

	private MoonKnightWeave() {
	}

	private static float hash(float v) {
		float s = Mth.sin(v * 12.9898f) * 43758.547f;
		return s - Mth.floor(s);
	}

	/** When the strip lying at this height leaves his back. */
	static float leaves(MoonKnightAlter alter, int part, float y) {
		float t = switch (part) {
			case HEAD -> 14f - y * 0.55f;
			case BODY -> 1f + Math.abs(y - 2.5f) * 0.55f;
			case RIGHT_ARM, LEFT_ARM -> 4f + (y + 2f) * 0.85f;
			default -> 7f + y * 0.75f;
		};
		return switch (alter) {
			case STEVEN -> part == HEAD ? t + 22f : t * 1.15f; // calm, and the mask last
			case JAKE -> t * 0.8f + (hash(Mth.floor((y + 9f) / 2.8f) + part * 7.3f) - 0.3f) * 5f; // in snatches
			default -> t;
		};
	}

	/** How long it takes round to the front. */
	static float takes(MoonKnightAlter alter, int part) {
		float t = part == BODY ? 9f : part == HEAD ? 8f : 7f;
		return alter == MoonKnightAlter.JAKE ? t * 0.6f : t;
	}

	/** When a spot has been covered. */
	static float covered(MoonKnightAlter alter, int part, float y, float a) {
		return leaves(alter, part, y) + takes(alter, part) * a + 1.2f;
	}

	/** When the wrapping of a part is done and drawn tight into the suit. */
	static float done(MoonKnightAlter alter, int part) {
		return alter == MoonKnightAlter.STEVEN ? part == HEAD ? 50f : 30f : part == HEAD ? 28.5f : 29.5f;
	}

	/** When a spot of the outer layer is in place. */
	static float formed(MoonKnightAlter alter, int part, float y, float a, float z) {
		if (part == HEAD && alter != MoonKnightAlter.STEVEN) { // the hood: last of all, from the nape up and over to the brow
			return HOOD_FROM + (HOOD_TO - HOOD_FROM - 2f) * (-y * 0.9f + (4.5f - z) * 1.1f) / 17f;
		}
		float row = Mth.floor(y / 2f) * 2f, along = Mth.floor(a * 6f) / 6f, jitter = hash(row * 3.1f + along * 17f + part * 5.7f);
		switch (alter) {
			case STEVEN -> {
				if (part == HEAD) {
					return 51f + a * 3f;
				}
				if (part == BODY && a > 0.86f) {
					return 36f + Math.max(0f, 11f - y) * 0.95f; // shut from the bottom button up, the tie last
				}
				return part == BODY ? 29f + a * 8f : part <= LEFT_ARM ? 30f + (y + 2f) * 1.3f : 29f + y * 0.5f; // the cuffs last
			}
			case JAKE -> {
				return part == BODY ? 27f + along * 6f + jitter * 4f : part <= LEFT_ARM ? 30f + row * 0.7f + jitter * 4f + (y > 7f ? 5f : 0f)
						: 29f + row * 0.6f + jitter * 3f;
			}
			default -> {
				float start = part == BODY ? 29.5f + Math.abs(row - 2f) * 0.3f : part <= LEFT_ARM ? 30f + (row + 2f) * 0.4f : 30f + row * 0.4f;
				return start + along * 8f + jitter * 1.6f;
			}
		}
	}

	/** When the strips over a spot are drawn into the suit: as the outer layer reaches it, from the spine round. */
	static float sinks(MoonKnightAlter alter, int part, float a) {
		return done(alter, part) + (alter == MoonKnightAlter.STEVEN ? 3f : 8f) * a;
	}

	/** His own hat layer stands out further than the wrapping: gone once the head is covered. */
	static boolean headCovered(MoonKnightAlter alter, float scene) {
		return scene >= done(alter, HEAD) - 0.5f;
	}
}
