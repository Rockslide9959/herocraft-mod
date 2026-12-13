package com.projecthero.mod.viltrumite;

import com.projecthero.mod.cinematic.CameraKey;
import com.projecthero.mod.cinematic.CinematicScript;

import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the scout's arrival cutscene on the shared cinematic camera. Anchored at the player's feet, facing the scout, who floats
 * {@code forward} blocks ahead and {@code up} blocks above them; both packed into the scene's free number ({@link #pack}) so every
 * watcher of a squad gets a camera aimed right from where they stand. Ticks from the scene's start.
 *
 * <p>0 a wide shot from behind the player, the scout hanging in the sky; LINE1 close on him; LINE2 down over his shoulder at the
 * player; LINE3 close on him again; PULL a side shot of both; END the fight.
 */
public final class ViltrumScenes {
	private ViltrumScenes() {
	}

	public static final int LINE1 = 40, LINE1_END = 100, LINE2 = 104, LINE2_END = 150, LINE3 = 154, LINE3_END = 205, PULL = 200, END = 215;

	public static final CinematicScript SCOUT = CinematicScript.register(new CinematicScript("viltrum_scout", END) {
		{
			keys(CameraKey.at(0, 6.0, 1.6, 196f, 0.6), CameraKey.at(LINE1 - 1, 5.0, 1.4, 188f, 0.8),
					CameraKey.at(LINE1, 2.9, 1.5, 180f, 1.55).cut(), CameraKey.at(LINE1_END + 3, 2.4, 1.5, 172f, 1.55),
					CameraKey.at(LINE2, 6.0, 4.5, 8f, 1.0).cut(), CameraKey.at(LINE2_END + 3, 5.2, 4.0, 14f, 1.1),
					CameraKey.at(LINE3, 2.6, 1.5, 164f, 1.55).cut(), CameraKey.at(PULL - 1, 2.2, 1.5, 170f, 1.55),
					CameraKey.at(PULL, 12.0, 3.0, 92f, 0.5).cut().shake(0.15f), CameraKey.at(END, 13.0, 3.5, 100f, 0.5));
		}

		@Override
		public Vec3 body(float t, float extra) {
			return Vec3.ZERO;
		}

		@Override
		public Vec3 focus(float t, float extra, float yaw) {
			Vec3 scout = at(yaw, forward(extra), 0).add(0, up(extra), 0);
			if (t < LINE1 || t >= PULL) {
				return scout.scale(0.5); // between them
			}
			if (t >= LINE2 && t < LINE3) {
				return Vec3.ZERO; // the player
			}
			return scout;
		}
	});

	/** The scene's free number: the scout's distance ahead (0..99) and height above (0..99), to a tenth. */
	public static float pack(double forward, double up) {
		return Math.round(Math.min(99, up) * 10) * 1000 + (float) Math.round(Math.min(99, forward) * 10);
	}

	public static double forward(float extra) {
		return (Math.round(extra) % 1000) / 10.0;
	}

	public static double up(float extra) {
		return (Math.round(extra) / 1000) / 10.0;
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
