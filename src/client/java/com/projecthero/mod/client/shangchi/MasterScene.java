package com.projecthero.mod.client.shangchi;

/** v0.18.11 Shang-Chi: one cutscene of the Temple Master's fight. All times are seconds from its start; {@link MasterStage} plays it. */
interface MasterScene {
	/** A figure black on white, or white and glowing on black. */
	int WHITE = 1, BLACK = 2;

	double length();

	Stage.Shot camera(Stage.Cast c, double t);

	/** The scene's world in this frame. */
	void draw(Stage s, Stage.Cast c);

	/** (time, first picture, second picture ...) each: stark pictures at a hit, a thirtieth of a second each. */
	default double[][] impacts() {
		return new double[0][];
	}

	/** 0 = the screen is black .. 1. */
	double fade(double t);

	/** What he says: (lang key, when it comes, is there, begins to go, is gone), or null. */
	default Line line() {
		return null;
	}

	/** The one that belongs to {@code t}, if there are more. */
	default Line line(double t) {
		return line();
	}

	/** White over everything, 0..1. */
	default double white(double t) {
		return 0;
	}

	/** Black over everything but the fade, 0..1 (his eyes closing). */
	default double dark(double t) {
		return 0;
	}

	/** Red at the edge of the picture, 0..1. */
	default double red(double t) {
		return 0;
	}

	/** It begins, or goes on somewhere else ({@code c.extra()}). */
	default void begin(Stage.Cast c) {
	}

	/** It is over or was cut short: nothing of it stays. */
	default void end() {
	}

	/** The time stands still here until the other world is there. */
	default boolean waits(Stage.Cast c, double t) {
		return false;
	}

	/** (when, which, how loud, how high) */
	default Cue[] cues() {
		return new Cue[0];
	}

	default void sounds(Stage.Cast c, double from, double to) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		for (Cue q : cues()) {
			if (q.at > from && q.at <= to && mc.level != null) {
				net.minecraft.world.phys.Vec3 p = mc.gameRenderer.getMainCamera().getPosition();
				mc.level.playLocalSound(p.x, p.y, p.z, q.sound, net.minecraft.sounds.SoundSource.HOSTILE, q.loud, q.high, false);
			}
		}
	}

	record Cue(double at, net.minecraft.sounds.SoundEvent sound, float loud, float high) {
	}

	record Line(String key, double in, double full, double out, double gone) {
	}
}
