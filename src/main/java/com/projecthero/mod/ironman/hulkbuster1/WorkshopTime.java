package com.projecthero.mod.ironman.hulkbuster1;

/**
 * v0.18.11 Hulkbuster I: the one timetable of its suit-up and take-off. Every side works the clip time out from the same three synced
 * numbers (when the pod was called, when it began to hurry, which clip), so nothing is sent while it runs and everybody sees the same.
 */
public final class WorkshopTime {
	/** Coming off, the same clip runs backwards this fast. */
	public static final float DOWN_RATE = 2f;
	/** In danger everything runs this much faster. */
	public static final float RUSH = 2.5f;

	/** What a pod's plan number says: which clip, whether the pilot hangs in the air, and how damaged the suit looks. */
	public record Plan(int variant, boolean hovering, int damageTier) {
		public int pack() {
			return variant & 3 | (hovering ? 4 : 0) | (damageTier & 15) << 4;
		}

		public static Plan of(int packed) {
			return new Plan(packed & 3, (packed & 4) != 0, packed >> 4 & 15);
		}
	}

	private WorkshopTime() {
	}

	/** The clip time at world time {@code now}; {@code rush} 0 = not hurrying. Going up it runs 0 .. length, coming off length .. 0. */
	public static float clip(double now, long start, long rush, boolean up, WorkshopClip.Track track) {
		double age = Math.max(0.0, now - start);
		if (rush > 0L && now > rush) {
			double before = Math.max(0.0, rush - start);
			age = before + (now - Math.max(rush, start)) * RUSH;
		}
		return (float) (up ? age : track.length - age * DOWN_RATE);
	}

	/** Over and gone, pod and all. */
	public static boolean over(float t, boolean up, WorkshopClip.Track track) {
		return up ? t >= track.length : t <= 0f;
	}

	/** Where the pilot is let go: at the end going up; once the clamps have set them down coming off. */
	public static float releaseAt(boolean up, WorkshopClip.Track track) {
		return up ? track.end : track.pod() ? WorkshopClip.REACH : 1f;
	}

	/** Is the pilot still held at clip time {@code t}? */
	public static boolean held(float t, boolean up, WorkshopClip.Track track) {
		return up ? t < track.end : t > releaseAt(false, track);
	}

	/** Real ticks from the call to being let go, unhurried. */
	public static int ticks(boolean up, WorkshopClip.Track track) {
		return up ? Math.round(track.end) : Math.round((track.length - releaseAt(false, track)) / DOWN_RATE);
	}
}
