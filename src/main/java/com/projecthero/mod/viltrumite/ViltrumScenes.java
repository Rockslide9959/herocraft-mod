package com.projecthero.mod.viltrumite;

import com.projecthero.mod.cinematic.CameraKey;
import com.projecthero.mod.cinematic.CinematicScript;

import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7, longer v0.18.8: the invasion's cutscenes on the shared cinematic camera. Each is anchored at the watching player's feet
 * (their body stays put), facing the Viltrumite it is about, whose distance ahead and height above (or below) are packed into the
 * scene's free number ({@link #pack}), so every watcher of a squad gets a camera aimed right from where they stand.
 *
 * <ul>
 * <li>{@link #SCOUT} (v0.18.8, ~15.6 s): he drops out of the sky ({@link #SCOUT_DESCEND} ticks from 40 up), brakes into a hover, folds
 * his arms and talks (five lines), unfolds them on the last, and the fight starts with him dashing in.</li>
 * <li>{@link #THRAGG} (v0.18.8, 17 s): a ring of soldiers comes down, Thragg descends slowly through it from 60 up
 * ({@link #THRAGG_LAND} ticks) and lands with a shockwave, the camera goes low and looks up at him, four lines, the fight.</li>
 * <li>{@link #DOWN} (v0.18.8, 6 s): beaten on Earth, he drops to one knee, one line, the fleet rises away.</li>
 * </ul>
 */
public final class ViltrumScenes {
	private ViltrumScenes() {
	}

	// ---------------------------------------------------------------- the scout
	public static final int SCOUT_DESCEND = 36, SCOUT_DROP = 40;
	public static final int LINE1 = 50, LINE1_END = 100, LINE2 = 104, LINE2_END = 150, LINE3 = 154, LINE3_END = 200, LINE4 = 204, LINE4_END = 250,
			LINE5 = 254, LINE5_END = 300, PULL = 296, END = 312;

	public static final CinematicScript SCOUT = CinematicScript.register(new CinematicScript("viltrum_scout", END) {
		{
			keys(CameraKey.at(0, 7.0, -1.0, 196f, 1.0), CameraKey.at(SCOUT_DESCEND, 6.0, -0.4, 190f, 1.0).shake(0.25f),
					CameraKey.at(SCOUT_DESCEND + 6, 5.2, 0.6, 188f, 1.0), CameraKey.at(LINE1 - 1, 4.8, 0.8, 186f, 1.2),
					CameraKey.at(LINE1, 2.9, 1.5, 180f, 1.55).cut(), CameraKey.at(LINE1_END + 3, 2.4, 1.5, 172f, 1.55),
					CameraKey.at(LINE2, 6.0, 4.5, 8f, 1.0).cut(), CameraKey.at(LINE2_END + 3, 5.2, 4.0, 14f, 1.1),
					CameraKey.at(LINE3, 3.4, 0.4, 140f, 1.55).cut(), CameraKey.at(LINE3_END + 3, 3.0, 0.6, 150f, 1.55),
					CameraKey.at(LINE4, 7.5, 1.5, 100f, 0.5).cut(), CameraKey.at(LINE4_END + 3, 7.0, 1.8, 110f, 0.6),
					CameraKey.at(LINE5, 2.6, 1.5, 164f, 1.55).cut(), CameraKey.at(PULL - 1, 2.2, 1.5, 170f, 1.55),
					CameraKey.at(PULL, 3.0, 1.8, 168f, 1.5).shake(0.15f), CameraKey.at(END, 4.6, 2.6, 172f, 1.4));
		}

		@Override
		public Vec3 body(float t, float extra) {
			return Vec3.ZERO;
		}

		@Override
		public Vec3 focus(float t, float extra, float yaw) {
			Vec3 scout = at(yaw, forward(extra), 0).add(0, up(extra) + drop(t, SCOUT_DESCEND, SCOUT_DROP), 0);
			if (t >= LINE2 && t < LINE3) {
				return Vec3.ZERO; // the player, over his shoulder
			}
			if (t >= LINE4 && t < LINE5) {
				return scout.scale(0.5); // a side shot of both
			}
			return t >= PULL ? scout.scale(0.5) : scout;
		}
	});

	// ---------------------------------------------------------------- Thragg arrives
	public static final int THRAGG_DROP = 60, THRAGG_LAND = 170, ESCORT_LAND = 70;
	public static final int T_LINE1 = 186, T_LINE1_END = 230, T_LINE2 = 234, T_LINE2_END = 278, T_LINE3 = 282, T_LINE3_END = 305, T_LINE4 = 308,
			T_LINE4_END = 336, ARRIVE_END = 340;

	public static final CinematicScript THRAGG = CinematicScript.register(new CinematicScript("viltrum_thragg", ARRIVE_END) {
		{
			keys(CameraKey.at(0, 30.0, -50.0, 200f, 0.0).fov(10f), CameraKey.at(ESCORT_LAND, 26.0, -40.0, 196f, 0.0),
					CameraKey.at(ESCORT_LAND + 1, 14.0, -6.0, 170f, 2.0).cut(), CameraKey.at(THRAGG_LAND - 10, 10.0, -3.0, 150f, 2.0),
					CameraKey.at(THRAGG_LAND, 9.0, 0.8, 160f, 2.0).shake(0.9f), CameraKey.at(THRAGG_LAND + 12, 8.0, 1.0, 165f, 2.2),
					CameraKey.at(T_LINE1, 4.2, 0.2, 180f, 2.6).cut().fov(-6f), CameraKey.at(T_LINE1_END + 3, 3.8, 0.1, 176f, 2.6),
					CameraKey.at(T_LINE2, 8.0, 5.5, 20f, 0.6).cut(), CameraKey.at(T_LINE2_END + 3, 7.2, 5.0, 26f, 0.8),
					CameraKey.at(T_LINE3, 3.0, -0.4, 200f, 2.6).cut().fov(-10f), CameraKey.at(ARRIVE_END, 4.5, 0.6, 186f, 2.4));
		}

		@Override
		public Vec3 body(float t, float extra) {
			return Vec3.ZERO;
		}

		@Override
		public Vec3 focus(float t, float extra, float yaw) {
			Vec3 thragg = at(yaw, forward(extra), 0).add(0, up(extra) + drop(t, THRAGG_LAND, THRAGG_DROP), 0);
			if (t >= T_LINE2 && t < T_LINE3) {
				return Vec3.ZERO; // looking down on the players
			}
			return thragg;
		}
	});

	// ---------------------------------------------------------------- Thragg beaten
	public static final int DOWN_LINE = 12, DOWN_LINE_END = 70, DOWN_FLEET = 60, DOWN_END = 120;

	public static final CinematicScript DOWN = CinematicScript.register(new CinematicScript("viltrum_thragg_down", DOWN_END) {
		{
			keys(CameraKey.at(0, 6.0, 1.5, 150f, 1.2), CameraKey.at(DOWN_LINE, 3.6, 0.4, 175f, 1.6).cut(), CameraKey.at(DOWN_LINE_END, 3.2, 0.4, 185f, 1.6),
					CameraKey.at(DOWN_LINE_END + 1, 10.0, -3.0, 200f, 6.0).cut().fov(8f), CameraKey.at(DOWN_END, 12.0, -4.0, 210f, 9.0));
		}

		@Override
		public Vec3 body(float t, float extra) {
			return Vec3.ZERO;
		}

		@Override
		public Vec3 focus(float t, float extra, float yaw) {
			return at(yaw, forward(extra), 0).add(0, up(extra), 0);
		}
	});

	/** How far above its resting spot a figure dropping {@code from} blocks over {@code ticks} still is at {@code t}. */
	public static double drop(float t, int ticks, double from) {
		if (t >= ticks) {
			return 0;
		}
		float k = Math.max(0f, t) / ticks;
		k = k * k * (3 - 2 * k);
		return from * (1 - k);
	}

	/**
	 * The scene's free number: the figure's distance ahead (0..99) and its height above the watcher's feet (-50..49), to a tenth.
	 * (v0.18.7 packed the height with no offset; a negative height never happened for the scout.)
	 */
	public static float pack(double forward, double up) {
		double u = Math.max(0, Math.min(99, up + 50));
		return Math.round(u * 10) * 1000 + (float) Math.round(Math.max(0, Math.min(99, forward)) * 10);
	}

	public static double forward(float extra) {
		return (Math.round(extra) % 1000) / 10.0;
	}

	public static double up(float extra) {
		return (Math.round(extra) / 1000) / 10.0 - 50;
	}

	public static void init() {
	}

	/** An offset from the anchor of a scene facing {@code yaw}: {@code forward} ahead and {@code right} to the right. */
	public static Vec3 at(float yaw, double forward, double right) {
		double r = Math.toRadians(yaw);
		double fx = -Math.sin(r), fz = Math.cos(r);
		return new Vec3(fx * forward - fz * right, 0, fz * forward + fx * right);
	}
}
