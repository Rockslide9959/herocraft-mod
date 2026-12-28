package com.projecthero.mod.incursion.latveria;

import com.projecthero.mod.cinematic.CinematicScript;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the times of Latveria's scenes, in seconds of the approved previews (2 An Earth in the sky, 3 First step into Latveria, 4 Doom comes
 * himself, 5 Thrown out, 13 The throne, 14 Doom falls). {@code extra} is the player's place in the row, 0 first. Pictures: {@code LatveriaFx}.
 */
public final class LatveriaScenes {
	public static final float STRIKE = 2.5f, THROWN = 1.15f, CLOUDS = 3.05f, LANDED = 4.75f, BLOW = .85f, KNEELS = 2.35f, OUT = 7.35f, RISE = 11.7f;
	/** Beside the first one, and behind him. */
	private static final double[][] ROW = { { 0, 0 }, { 2.1, 1 }, { -2, .9 }, { 4.1, 1.8 }, { -4, 1.7 }, { 1, 2.9 }, { -1.2, 3.1 }, { 3.2, 3.6 } };

	/** One scene: black for {@code lead} ticks (the land arrives meanwhile), then the preview from second {@code from} to {@code to}. */
	public static final class Cut extends CinematicScript {
		public final int lead;
		public final float from, to;
		private final boolean bars, skips;

		public Cut(String id, int lead, float from, float to, boolean bars, boolean skips) {
			super(id, lead + Math.round((to - from) * 20));
			this.lead = lead;
			this.from = from;
			this.to = to;
			this.bars = bars;
			this.skips = skips;
		}

		/** The preview's second at tick {@code t}; before {@code from} it is still black. */
		public float at(float t) {
			return Math.min(to, from + (t - lead) / 20f);
		}

		@Override
		public boolean skippable() {
			return skips;
		}

		@Override
		public float bars(float t) {
			return bars ? super.bars(t) : 0;
		}

		@Override
		public Vec3 body(float tick, float extra) {
			float t = Math.max(from, at(tick));
			int i = (int) extra;
			if (this == FIRST) {
				return new Vec3(0, 0, t < 3 ? -88 /* on the bridge, unseen: so that the castle behind it is there for the flight */ : -2.6 * Mth.clamp((t - 3) / 1.5, 0, 1));
			}
			if (this == COMES) {
				double u = Mth.clamp((t - 8.5 - i * .1) / 1.6, 0, 1);
				return new Vec3(0, 0, (t > STRIKE ? .9 * (1 - Math.exp(-(t - STRIKE) * 4)) : 0) - 3.2 * u * u * u);
			}
			if (this == THRONE) {
				return new Vec3(0, 0, 12.4 * Math.pow(1 - Mth.clamp(t / 5.2, 0, 1), 3));
			}
			if (this == FALLS) {
				double go = Mth.clamp((t + .05) / BLOW, 0, 1), x = ROW[i % ROW.length][0] * Mth.lerp(go, 1.7, .75), z = Mth.lerp(go * go * go, 312.5, i == 0 ? 305.7 : 306.1) - 304.2;
				if (t > 9.3) {
					return new Vec3(ROW[i % ROW.length][0], 0, 5.8 + ROW[i % ROW.length][1]);
				}
				return new Vec3(x, 0, z + .9 * smooth((t - 1.6) / 1));
			}
			return Vec3.ZERO;
		}
	}

	public static final Cut SKY = script("incursion_sky", 4, 0, 8, true, true), FIRST = script("latveria_first", 50, 0, 8, true, true), COMES = script("latveria_doom_comes", 40, 0, 10, true, true),
			THROW = script("latveria_thrown", 0, 0, CLOUDS, false, false), LAND = script("latveria_landing", 24, CLOUDS, 6, false, false), FALLS = script("latveria_doom_falls", 30, 0, 12, true, true),
			THRONE = script("latveria_throne", 20, 0, 14, true, true), THRONE_SHORT = script("latveria_throne_short", 16, 9.9f, 14, true, true);

	private LatveriaScenes() {
	}

	private static Cut script(String id, int lead, float from, float to, boolean bars, boolean skips) {
		return CinematicScript.register(new Cut(id, lead, from, to, bars, skips));
	}

	static void initialize() {
		// the fields register them
	}

	/** Where the {@code i}th player stands: {right, back}. */
	public static double[] row(int i) {
		return ROW[i % ROW.length];
	}
}
