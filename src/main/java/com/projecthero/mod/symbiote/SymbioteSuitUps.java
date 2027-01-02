package com.projecthero.mod.symbiote;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.attachment.ModAttachments;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.12 (user: "for the symbiote suitups have it be all 3 of them in game but a random one plays everytime please"): which of the
 * three suit-ups is playing, and their shared timeline. The server picks one ({@link #pick}) and syncs it ({@link Look}) to everybody,
 * so every viewer sees the same one; the suit-down is the same film run backwards.
 *
 * <p>The films are longer than the old 3 s suit-up, but nothing a player can do waits for them: the suit protects and its moves work from
 * the first tick (as before), and H answers again after {@link #READY_TICKS}, exactly when it used to. Every suit-down takes the same
 * {@link Symbiote#RETRACT_TICKS} as before, whichever film it runs back.
 */
public final class SymbioteSuitUps {
	public static final int CRAWL = 0;
	public static final int SWALLOW = 1;
	public static final int FROM_INSIDE = 2;
	public static final int COUNT = 3;

	/** When H (and the ability poses) are free again after the suit-up starts: the old suit-up's length. */
	public static final int READY_TICKS = 60;

	private static final int[] TICKS = { 86, 89, 90 };
	/** When the white eyes open, and when the jaw tears open (seconds). */
	private static final float[] EYES = { 3.3f, 3.45f, 3.5f };
	private static final float[] JAW = { 3.55f, 3.7f, 3.75f };

	private SymbioteSuitUps() {
	}

	/**
	 * @param style which film ({@link #CRAWL}, {@link #SWALLOW}, {@link #FROM_INSIDE})
	 * @param run   how many times in a row it has come up now
	 * @param from  the film time (seconds) the running suit-down started at: the whole film, or less when the suit-up was cut short
	 * @param auto  the Symbiote wrapped its host by itself (their view is not covered then: it happens in the middle of a fight)
	 */
	public record Look(int style, int run, float from, boolean auto) {
		public static final Look NONE = new Look(0, 0, 0f, false);
		public static final Codec<Look> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.optionalFieldOf("style", 0).forGetter(Look::style),
				Codec.INT.optionalFieldOf("run", 0).forGetter(Look::run),
				Codec.FLOAT.optionalFieldOf("from", 0f).forGetter(Look::from),
				Codec.BOOL.optionalFieldOf("auto", false).forGetter(Look::auto)).apply(i, Look::new));

		public Look {
			style = Math.floorMod(style, COUNT);
		}

		Look goingOff(float at) {
			return new Look(style, run, at, auto);
		}
	}

	public static Look look(Player player) {
		return player.getAttachedOrElse(ModAttachments.SYMBIOTE_SUIT_UP, Look.NONE);
	}

	/** The next suit-up: equal chances, but never the same one three times in a row. */
	public static Look pick(Look last, RandomSource random, boolean auto) {
		int style;
		if (last.run() >= 2) {
			style = (last.style() + 1 + random.nextInt(COUNT - 1)) % COUNT;
		} else {
			style = random.nextInt(COUNT);
		}
		return new Look(style, style == last.style() && last.run() > 0 ? last.run() + 1 : 1, 0f, auto);
	}

	public static int ticks(int style) {
		return TICKS[style];
	}

	public static float seconds(int style) {
		return TICKS[style] / 20f;
	}

	public static float eyesAt(int style) {
		return EYES[style];
	}

	public static float jawAt(int style) {
		return JAW[style];
	}

	/** Where in its film {@code s} is at game time {@code now} (+ a partial tick): 0 = bare, {@link #seconds} = fully on. */
	public static float filmTime(SymbioteState s, Look look, double now) {
		float full = seconds(look.style());
		if (s.transformDir == SymbioteState.DIR_IDLE) {
			return s.active ? full : 0f;
		}
		float elapsed = (float) Math.max(0.0, now - s.transformStartTick);
		if (s.transformDir == SymbioteState.DIR_UP) {
			return Math.min(full, elapsed / 20f);
		}
		float x = Math.min(1f, elapsed / Math.max(1, s.transformDurationTicks));
		float from = look.from() <= 0f ? full : Math.min(full, look.from());
		return from * (1f - (0.55f * x + 0.45f * smooth(x)));
	}

	/** How much of the +50% size the host has at film time {@code t}: none until the jaw has torn open, then eased in. */
	public static float growth(int style, float t) {
		return smooth((t - JAW[style] - 0.08f) / 0.42f);
	}

	static float smooth(float x) {
		float u = Math.max(0f, Math.min(1f, x));
		return u * u * (3f - 2f * u);
	}
}
