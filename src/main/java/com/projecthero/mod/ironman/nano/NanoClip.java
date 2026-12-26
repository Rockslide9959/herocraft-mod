package com.projecthero.mod.ironman.nano;

import com.projecthero.mod.attachment.ModAttachments;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11 Mk XII nanotech: what every viewer is told about a player's chest unit -- is a suit folded into it ({@code unit}), and the
 * suit-up or suit-down that is running. The clip time (seconds, the times of {@code NanoRig}) comes from the world's clock alone, so
 * everybody sees and hears the same moment. {@code rush} = the tick danger came (0 = none): from there it runs {@link #RUSH} times as
 * fast. {@code from} = where the clip starts: a combat suit-up skips the tap on the unit. {@code done} = the armour has changed places;
 * what is left of the clip is only light.
 */
public record NanoClip(boolean unit, int kind, long start, long rush, float from, boolean done) {
	public static final int NONE = 0, UP = 1, DOWN = 2;
	/** Suit-up: the suit is online (its eyes light up) / the last ripple has run out. */
	public static final float UP_DONE = 4.5f, UP_END = 5.75f;
	/** Suit-down: everything is back in the unit / its light has faded. */
	public static final float DOWN_DONE = 2.7f, DOWN_END = 3.3f;
	public static final float RUSH = 2.2f;
	/** A combat suit-up starts here: the unit is already awake. 1.8 s from here to {@link #UP_DONE}. */
	public static final float COMBAT_FROM = 0.52f;

	public static final NanoClip IDLE = new NanoClip(false, NONE, 0L, 0L, 0f, true);

	public static final StreamCodec<RegistryFriendlyByteBuf, NanoClip> STREAM_CODEC = StreamCodec.of((buf, c) -> {
		buf.writeByte(c.kind | (c.unit ? 4 : 0) | (c.done ? 8 : 0));
		if (c.kind != NONE) {
			buf.writeVarLong(c.start);
			buf.writeVarLong(c.rush);
			buf.writeFloat(c.from);
		}
	}, buf -> {
		int b = buf.readByte();
		int kind = b & 3;
		return kind == NONE ? idle((b & 4) != 0)
				: new NanoClip((b & 4) != 0, kind, buf.readVarLong(), buf.readVarLong(), buf.readFloat(), (b & 8) != 0);
	});

	public static NanoClip of(Player p) {
		return p.getAttachedOrElse(ModAttachments.NANO_CLIP, IDLE);
	}

	/** Nothing running, only the unit (or not even that). */
	public static NanoClip idle(boolean unit) {
		return new NanoClip(unit, NONE, 0L, 0L, 0f, true);
	}

	public boolean active() {
		return kind != NONE;
	}

	public boolean up() {
		return kind == UP;
	}

	/** Is the suit still going on or coming off (not just its last light)? */
	public boolean running() {
		return active() && !done;
	}

	public NanoClip rushed(long now) {
		return rush != 0L || !running() ? this : new NanoClip(unit, kind, start, now, from, false);
	}

	NanoClip finished(boolean hasUnit) {
		return new NanoClip(hasUnit, kind, start, rush, from, true);
	}

	/** Seconds into the clip at {@code now} (game time + partial tick); runs on past the end. */
	public float time(double now) {
		double e = Math.max(0.0, now - start);
		if (rush != 0L && now > rush) {
			e += (now - Math.max(rush, start)) * (RUSH - 1f);
		}
		return from + (float) (e / 20.0);
	}

	public float doneAt() {
		return up() ? UP_DONE : DOWN_DONE;
	}

	public float end() {
		return up() ? UP_END : DOWN_END;
	}
}
