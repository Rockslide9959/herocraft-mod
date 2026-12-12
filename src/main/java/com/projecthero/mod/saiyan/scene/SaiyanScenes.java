package com.projecthero.mod.saiyan.scene;

import com.projecthero.mod.cinematic.CameraKey;
import com.projecthero.mod.cinematic.CinematicScript;

import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5: the two Saiyan cutscenes' shared scripts -- the shot list, the camera and the body path -- straight from the approved
 * storyboards ({@code scratchpad/ssg_ritual}, {@code scratchpad/ssb_awakening}). The server cues ({@link GodRitual},
 * {@link BlueAwakening}) and the client's effects ({@code SaiyanSceneFx}) both read the shot times here. Ticks from the start.
 */
public final class SaiyanScenes {
	private SaiyanScenes() {
	}

	// ---------------------------------------------------------------- Super Saiyan God: the ritual, 45 s
	/** Shot starts: 1 the right-click, 2 the sky turns, 3 sunlight, 4 the rise, 5 Super Saiyan, 6 the aura grows, 7 the red orb, 8 the change, 9 God, 10 back to play. */
	public static final int G_CLICK = 0, G_SKY = 80, G_SUN = 180, G_RISE = 260, G_SSJ = 380, G_GROW = 440, G_ORB = 560, G_CHANGE = 620, G_GOD = 720,
			G_BACK = 800, G_END = 900;
	/** How high the ritual lifts the player. */
	public static final double G_HEIGHT = 20.0;
	/** The aura's largest radius (shot 6) and the red orb's (shot 7). */
	public static final float G_AURA_RADIUS = 10f, G_ORB_RADIUS = 5f;

	public static final CinematicScript GOD = CinematicScript.register(new CinematicScript("saiyan_god", G_END) {
		{
			keys(CameraKey.wide(G_CLICK, 90f), CameraKey.at(G_SKY - 1, 15.0, 4.5, 80f, 1.2),
					CameraKey.at(G_SKY, 6.0, 0.4, 20f, 5.0).cut(), CameraKey.at(G_SUN - 1, 5.5, 0.4, 0f, 6.0),
					CameraKey.at(G_SUN, 7.0, 0.4, -30f, 4.0).cut(), CameraKey.at(G_RISE - 1, 6.5, 0.4, -40f, 6.0),
					CameraKey.at(G_RISE, 9.0, 0.5, 200f, 1.4).cut(), CameraKey.at(G_SSJ - 1, 8.0, 0.2, 250f, 1.4),
					CameraKey.close(G_SSJ, 10f).cut().shake(0.25f), CameraKey.close(G_GROW - 1, 20f).shake(0.1f),
					CameraKey.close(G_GROW, 20f).cut(), CameraKey.at(G_GROW + 50, 26.0, 6.0, 40f, 1.0).shake(0.2f), CameraKey.at(G_ORB - 1, 30.0, 7.0, 55f, 1.0).shake(0.3f),
					CameraKey.at(G_ORB, 14.0, 1.0, 120f, 1.0).cut().shake(0.4f), CameraKey.at(G_CHANGE - 1, 13.0, 1.0, 130f, 1.0),
					CameraKey.at(G_CHANGE, 12.0, 1.0, 160f, 1.2).cut(), CameraKey.at(G_GOD - 1, 4.5, 1.4, 180f, 1.4),
					CameraKey.close(G_GOD, 0f).cut().shake(0.3f), CameraKey.close(G_GOD + 20, 0f), CameraKey.at(G_BACK - 1, 10.0, 2.5, 20f, 1.3),
					CameraKey.at(G_BACK, 16.0, 3.0, 70f, 1.0).cut(), CameraKey.at(G_END, 12.0, 3.0, 90f, 1.0));
		}

		@Override
		public Vec3 body(float t, float extra) {
			double up = G_HEIGHT * smooth((t - G_RISE) / (double) (G_SSJ - G_RISE));
			if (t > G_BACK) {
				up = G_HEIGHT * (1.0 - smooth((t - G_BACK) / (double) (G_END - 20 - G_BACK)));
			}
			return new Vec3(0, up, 0);
		}
	});

	// ---------------------------------------------------------------- Super Saiyan Blue: the awakening, 50 s
	/** Shot starts: 1 knocked down (thrown back by a stronger foe's hit, onto one knee, the foe in view), 2 God Ki stirs, 3 the charge begins, 4 the colours change, 5 straining, 6 breaking point, 7 the explosion, 8 the shell, 9 it cracks away, 10 Blue. */
	public static final int B_FALL = 0, B_STIR = 80, B_CHARGE = 160, B_COLOURS = 260, B_STRAIN = 380, B_BREAK = 500, B_BOOM = 580, B_SHELL = 640,
			B_CRACK = 720, B_BLUE = 840, B_END = 1000;
	/** How far back the hit throws them (blocks) and how long they kneel. */
	public static final double B_THROWN = 3.5;
	public static final int B_LAND = 18, B_RISE = B_CHARGE;
	/** v0.18.5: the crystal shell comes away a pixel at a time, from the feet up through the hair, over this long from {@link #B_CRACK}. */
	public static final int B_SWEEP = 110;
	/** How far the explosion pushes mobs back (no damage, no blocks); hostile mobs this close are frozen until it. */
	public static final double B_PUSH_RADIUS = 20.0;

	public static final CinematicScript BLUE = CinematicScript.register(new CinematicScript("saiyan_blue", B_END) {
		{
			keys(CameraKey.at(B_FALL, 7.0, 2.4, 160f, 1.0), CameraKey.at(B_STIR - 1, 5.5, 1.6, 145f, 0.8),
					CameraKey.at(B_STIR, 1.7, 0.95, 55f, 0.85).cut(), CameraKey.at(B_CHARGE - 1, 1.5, 0.9, 60f, 0.85).shake(0.08f),
					CameraKey.at(B_CHARGE, 6.0, 1.0, 90f, 1.0).cut().shake(0.1f), CameraKey.at(B_COLOURS - 1, 6.0, 1.0, 95f, 1.0).shake(0.15f),
					CameraKey.at(B_COLOURS, 6.5, 1.5, 100f, 1.0).cut().shake(0.15f), CameraKey.at(B_STRAIN - 1, 14.0, 4.0, 130f, 1.2).shake(0.2f),
					CameraKey.at(B_STRAIN, 3.2, 1.2, 20f, 1.1).cut().shake(0.6f), CameraKey.at(B_BREAK - 1, 2.8, 1.1, 35f, 1.0).shake(0.75f),
					CameraKey.at(B_BREAK, 12.0, 0.3, 0f, 6.0).cut().shake(0.8f), CameraKey.at(B_BOOM - 1, 13.0, 0.3, 10f, 7.0).shake(1f),
					CameraKey.at(B_BOOM, 18.0, 5.0, 40f, 1.0).cut().shake(0.9f), CameraKey.at(B_SHELL - 1, 18.0, 5.0, 45f, 1.0),
					CameraKey.at(B_SHELL, 6.0, 1.2, 0f, 1.0).cut(), CameraKey.at(B_CRACK - 1, 4.0, 1.2, 0f, 1.1),
					CameraKey.close(B_CRACK, 10f).cut(), CameraKey.at(B_BLUE - 1, 2.6, 1.4, 20f, 1.2),
					CameraKey.at(B_BLUE, 4.0, 1.2, 0f, 1.2).cut(), CameraKey.at(B_BLUE + 60, 5.0, 1.4, 10f, 1.4), CameraKey.at(B_END, 12.0, 3.0, 40f, 1.4));
		}

		@Override
		public Vec3 body(float t, float extra) {
			return body(t, extra, 0f);
		}

		/** Shot 1: thrown back from where the hit landed ({@link #B_THROWN} toward the foe, {@code extra} up) in a low arc to the anchor. */
		@Override
		public Vec3 body(float t, float extra, float yaw) {
			double k = smooth(t / (double) B_LAND);
			if (k >= 1.0) {
				return Vec3.ZERO;
			}
			double a = Math.toRadians(yaw);
			double back = B_THROWN * (1.0 - k);
			return new Vec3(-Math.sin(a) * back, extra * (1.0 - k) + Math.sin(k * Math.PI) * 1.1, Math.cos(a) * back);
		}
	});

	// ---------------------------------------------------------------- v0.18.5 the Power Ball: Great Ape (16.5 s), extended to Golden, then to SSJ4
	/**
	 * Shot starts: 1 a Power Ball forms in the raised hand, 2 thrown up, 3 it bursts into a moon, 4 the face looks up (eyes go red,
	 * the heartbeat), 5 the change (the ape grows), 6 the roar at the moon. Golden goes on: 7 the moon turns gold, 8 the fur flares gold.
	 * Super Saiyan 4 goes further: 9 the beast clutches and shrinks, 10 Super Saiyan 4.
	 */
	// v0.18.5 (user: "make the power ball shootable but if you do that make the power ball raise higher in the sky"): the ball now climbs
	// for 4 s (A_THROW to A_BURST) to 40 blocks up, a real entity (PowerBallEntity) that can be shot down on the way; later shots moved 30 ticks.
	public static final int A_BALL = 0, A_THROW = 60, A_BURST = 140, A_GAZE = 180, A_GROW = 230, A_ROAR = 302, A_END = 360, A_GOLD = 360,
			A_GOLD_FLASH = 410, A_GOLD_END = 480, A_SHRINK = 480, A_SSJ4 = 530, A_SSJ4_END = 630;
	/** The artificial moon: this far ahead of the player and this high, at most this big (bigger now that it is twice as far up). */
	public static final double A_MOON_AHEAD = 20.0, A_MOON_UP = 40.0, A_MOON_RADIUS = 8.0;

	private static CameraKey[] apeKeys() {
		return new CameraKey[] { CameraKey.at(A_BALL, 3.0, 1.2, 35f, 1.6), CameraKey.at(A_THROW - 1, 2.6, 1.0, 45f, 1.7),
				CameraKey.at(A_THROW, 5.0, -0.2, 160f, 3.5).cut(), CameraKey.at(A_BURST - 1, 5.0, -0.4, 172f, 9.5),
				CameraKey.at(A_BURST, 6.5, 0.6, 180f, 9.5).cut(), CameraKey.at(A_GAZE - 1, 7.5, 0.6, 176f, 10.0),
				CameraKey.close(A_GAZE, 0f).cut(), CameraKey.close(A_GROW - 1, 12f).shake(0.12f),
				CameraKey.at(A_GROW, 9.0, 1.0, 30f, 1.8).cut().shake(0.3f), CameraKey.at(A_ROAR - 1, 14.0, 4.0, 55f, 4.5).shake(0.5f),
				CameraKey.at(A_ROAR, 12.0, -0.5, 10f, 7.0).cut().shake(0.8f), CameraKey.at(A_END - 1, 16.0, 2.0, 20f, 6.0).shake(0.2f) };
	}

	private static CameraKey[] goldKeys() {
		return new CameraKey[] { CameraKey.at(A_GOLD, 14.0, 4.0, 60f, 5.0).cut(), CameraKey.at(A_GOLD_FLASH - 1, 13.0, 4.0, 72f, 5.0).shake(0.3f),
				CameraKey.at(A_GOLD_FLASH, 9.0, 2.0, 0f, 5.0).cut().shake(0.9f), CameraKey.at(A_GOLD_END - 1, 18.0, 5.0, 30f, 5.0).shake(0.2f) };
	}

	private static CameraKey[] ssj4Keys() {
		return new CameraKey[] { CameraKey.at(A_SHRINK, 16.0, 3.0, 330f, 4.0).cut().shake(0.5f), CameraKey.at(A_SSJ4 - 1, 9.0, 1.5, 340f, 2.0).shake(0.6f),
				CameraKey.close(A_SSJ4, 0f).cut().shake(0.4f), CameraKey.close(A_SSJ4 + 40, 15f), CameraKey.at(A_SSJ4_END, 7.0, 1.6, 30f, 1.3) };
	}

	private static final class Ape extends CinematicScript {
		Ape(String id, int length, int stage) {
			super(id, length);
			keys(apeKeys());
			if (stage >= 1) {
				keys(goldKeys());
			}
			if (stage >= 2) {
				keys(ssj4Keys());
			}
		}

		@Override
		public Vec3 body(float t, float extra) {
			return Vec3.ZERO; // on the ground the whole time (the ape grows from it)
		}
	}

	public static final CinematicScript APE = CinematicScript.register(new Ape("saiyan_ape", A_END, 0));
	public static final CinematicScript APE_GOLD = CinematicScript.register(new Ape("saiyan_ape_gold", A_GOLD_END, 1));
	public static final CinematicScript APE_SSJ4 = CinematicScript.register(new Ape("saiyan_ape_ssj4", A_SSJ4_END, 2));

	/** Where the artificial moon hangs for a scene anchored at {@code anchor} facing {@code yaw}. */
	public static Vec3 moon(Vec3 anchor, float yaw) {
		double a = Math.toRadians(yaw);
		return anchor.add(-Math.sin(a) * A_MOON_AHEAD, A_MOON_UP, Math.cos(a) * A_MOON_AHEAD);
	}

	/** The Power Ball in the raised right hand of a scene anchored at {@code anchor} facing {@code yaw}. */
	public static Vec3 hand(Vec3 anchor, float yaw) {
		double a = Math.toRadians(yaw);
		Vec3 f = new Vec3(-Math.sin(a), 0, Math.cos(a));
		Vec3 right = new Vec3(-f.z, 0, f.x);
		return anchor.add(f.scale(0.35)).add(right.scale(-0.35)).add(0, 2.15, 0);
	}

	/** 0..1 of the way up at scene tick {@code t} (eased out: it leaves the hand fast and slows as it nears the top). */
	public static double rise(float t) {
		double k = Math.max(0.0, Math.min(1.0, (t - (A_THROW + 4)) / (double) (A_BURST - A_THROW - 4)));
		return 1.0 - (1.0 - k) * (1.0 - k);
	}

	/** Where the thrown Power Ball is at scene tick {@code t}: the server's entity and the client's trail both follow it. */
	public static Vec3 ball(Vec3 anchor, float yaw, float t) {
		double k = rise(t);
		return hand(anchor, yaw).lerp(moon(anchor, yaw), k).add(0, Math.sin(k * Math.PI) * 4, 0);
	}

	/** Loads the class (registers every script). */
	public static void init() {
	}
}
