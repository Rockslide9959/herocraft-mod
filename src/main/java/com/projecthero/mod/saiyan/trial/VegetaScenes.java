package com.projecthero.mod.saiyan.trial;

import com.projecthero.mod.cinematic.CameraKey;
import com.projecthero.mod.cinematic.CinematicScript;

import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the Saiyan Blood trial's three cutscenes on the shared cinematic camera ({@code cinematic/Cinematics}): the shot times, the
 * camera keys and where Vegeta stands, read by the server cues ({@link VegetaTrial}) and the client's effects ({@code VegetaTrialFx}).
 * Ticks from each scene's start. Every scene is anchored at the player's feet and faces the scene's yaw; the player stays put.
 *
 * <p>Places are offsets from the anchor: {@link #at}{@code (yaw, forward, right)}. CameraKey yaws are measured from the scene's facing
 * (0 = in front of the player looking back at them, +90 = on the player's right).
 */
public final class VegetaScenes {
	private VegetaScenes() {
	}

	// ---------------------------------------------------------------- 1. the intro: he stops the drink and takes the bottle

	/**
	 * 0 the bottle at the lips; FLASH Vegeta appears beside them and grabs the wrist; LINE1 his line; LINE2 theirs; BLITZ he speed-blitzes
	 * round them (afterimages) and SNATCH takes the bottle; LINE3 "prove it"; END the trial starts.
	 */
	public static final int I_FLASH = 14, I_LINE1 = 28, I_LINE1_END = 92, I_LINE2 = 98, I_LINE2_END = 134, I_BLITZ = 140, I_SNATCH = 146,
			I_LINE3 = 156, I_END = 214;
	/** Where he grabs from (beside the drinking hand, a little forward) and where he lands after the blitz. */
	public static final double GRAB_FORWARD = 0.4, GRAB_RIGHT = 0.95, STAND_FORWARD = 3.5;

	public static final CinematicScript INTRO = CinematicScript.register(new CinematicScript("vegeta_intro", I_END) {
		{
			keys(CameraKey.at(0, 3.0, 1.5, 28f, 1.55), CameraKey.at(I_FLASH - 1, 2.8, 1.5, 34f, 1.55),
					CameraKey.at(I_FLASH, 4.2, 1.3, 62f, 1.35).cut().shake(0.35f), CameraKey.at(I_LINE1 - 1, 4.0, 1.3, 58f, 1.35),
					CameraKey.at(I_LINE1, 2.3, 1.62, -40f, 1.62).cut(), CameraKey.at(I_LINE1_END + 5, 2.1, 1.62, -48f, 1.62),
					CameraKey.at(I_LINE2, 2.4, 1.55, -32f, 1.55).cut(), CameraKey.at(I_BLITZ - 1, 2.1, 1.55, -40f, 1.55),
					CameraKey.at(I_BLITZ, 6.5, 2.4, 25f, 1.1).cut().shake(0.3f), CameraKey.at(I_LINE3 - 1, 6.0, 2.2, 32f, 1.1),
					CameraKey.at(I_LINE3, 2.6, 0.9, 205f, 1.75).cut(), CameraKey.at(I_END - 10, 2.3, 1.0, 195f, 1.7),
					CameraKey.at(I_END, 4.0, 2.0, 160f, 1.4));
		}

		@Override
		public Vec3 body(float t, float extra) {
			return Vec3.ZERO;
		}

		@Override
		public Vec3 focus(float t, float extra, float yaw) {
			if (t >= I_LINE1 && t < I_LINE2) {
				return at(yaw, GRAB_FORWARD, GRAB_RIGHT); // on Vegeta
			}
			if (t >= I_LINE3) {
				return at(yaw, STAND_FORWARD, 0); // on Vegeta, bottle in hand
			}
			return Vec3.ZERO;
		}
	});

	// ---------------------------------------------------------------- 2. won: a grudging word, the bottle tossed back, the drink

	/** LINE his line; TOSS the bottle leaves his hand, CATCH it lands in theirs; DRINK..DRINK_END they drink; FLASH he leaves; END the power. */
	public static final int W_LINE = 10, W_LINE_END = 72, W_TOSS = 76, W_CATCH = 90, W_DRINK = 96, W_DRINK_END = 134, W_LINE2 = 146,
			W_LINE2_END = 222, W_FLASH = 228, W_END = 252;

	public static final CinematicScript WIN = CinematicScript.register(new CinematicScript("vegeta_win", W_END) {
		{
			keys(CameraKey.at(0, 5.0, 1.8, 70f, 1.3), CameraKey.at(W_LINE - 1, 5.0, 1.8, 72f, 1.3),
					CameraKey.at(W_LINE, 2.4, 1.62, 160f, 1.62).cut(), CameraKey.at(W_LINE_END + 2, 2.2, 1.62, 168f, 1.62),
					CameraKey.at(W_TOSS - 2, 5.2, 1.5, 90f, 1.2).cut(), CameraKey.at(W_DRINK - 1, 5.0, 1.5, 85f, 1.2),
					CameraKey.at(W_DRINK, 2.3, 1.45, 30f, 1.5).cut(), CameraKey.at(W_DRINK_END, 2.0, 1.45, 22f, 1.5),
					CameraKey.at(W_DRINK_END + 1, 4.5, 1.7, 40f, 1.4).cut().shake(0.2f), CameraKey.at(W_LINE2 - 1, 4.7, 1.75, 44f, 1.4),
					// v0.18.7 (user): after the drink, "come find me on New Vegeta", then he leaves
					CameraKey.at(W_LINE2, 2.4, 1.62, 152f, 1.62).cut(), CameraKey.at(W_LINE2_END + 2, 2.2, 1.62, 162f, 1.62),
					CameraKey.at(W_FLASH - 2, 5.0, 1.8, 60f, 1.3).cut().shake(0.25f), CameraKey.at(W_END, 5.4, 2.0, 55f, 1.3));
		}

		@Override
		public Vec3 body(float t, float extra) {
			return Vec3.ZERO;
		}

		@Override
		public Vec3 focus(float t, float extra, float yaw) {
			return t >= W_LINE && t < W_TOSS - 2 || t >= W_LINE2 && t < W_FLASH - 2 ? at(yaw, STAND_FORWARD, 0) : Vec3.ZERO;
		}
	});

	// ---------------------------------------------------------------- 3. lost: "Pathetic." and he leaves with the bottle

	public static final int F_LINE = 8, F_LINE_END = 62, F_FLASH = 66, F_END = 90;

	public static final CinematicScript FAIL = CinematicScript.register(new CinematicScript("vegeta_fail", F_END) {
		{
			keys(CameraKey.at(0, 2.5, 1.62, 160f, 1.62), CameraKey.at(F_LINE_END, 2.2, 1.62, 170f, 1.62),
					CameraKey.at(F_FLASH - 2, 5.0, 1.8, 60f, 1.3).cut().shake(0.25f), CameraKey.at(F_END, 5.4, 2.0, 55f, 1.3));
		}

		@Override
		public Vec3 body(float t, float extra) {
			return Vec3.ZERO;
		}

		@Override
		public Vec3 focus(float t, float extra, float yaw) {
			return t < F_FLASH - 2 ? at(yaw, STAND_FORWARD, 0) : Vec3.ZERO;
		}
	});

	/** Forces the classes to load (the scripts register themselves). */
	public static void init() {
	}

	/** An offset from the anchor of a scene facing {@code yaw} (degrees): {@code forward} blocks ahead and {@code right} to the right. */
	public static Vec3 at(float yaw, double forward, double right) {
		double r = Math.toRadians(yaw);
		double fx = -Math.sin(r), fz = Math.cos(r);
		return new Vec3(fx * forward - fz * right, 0, fz * forward + fx * right);
	}
}
