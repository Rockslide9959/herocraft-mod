package com.projecthero.mod.stand.data;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * v0.18.2 Tusk Act 4's <b>Spin</b> on a victim ({@code ModAttachments.TUSK_SPIN}, synced to everyone, never saved). Nothing ticks it: what
 * is left of it is worked out from the last hit's time ({@link #at}).
 *
 * @param count  how far it was wound up by the last hit, 0-{@link #MAX}
 * @param hitAt  game time of that hit
 * @param spunAt game time the victim last began to spin helplessly (0: never)
 * @param whirl  its body really turned (a boss is only slowed)
 */
public record TuskSpin(int count, long hitAt, long spunAt, boolean whirl) {
	public static final int MAX = 10;
	/** The helpless spin. */
	public static final int SPUN_TICKS = 40;
	/** Untouched this long, it starts to unwind, one every {@link #FADE_EVERY} ticks. */
	public static final int HOLD = 120, FADE_EVERY = 10;
	/** After the helpless spin, this long before the next one can start. */
	public static final int IMMUNE_MOB = 80, IMMUNE_PLAYER = 200;

	public static final TuskSpin NONE = new TuskSpin(0, 0L, 0L, false);

	public static final StreamCodec<RegistryFriendlyByteBuf, TuskSpin> STREAM_CODEC = StreamCodec.of((b, s) -> {
		b.writeByte(s.count);
		b.writeVarLong(s.hitAt);
		b.writeVarLong(s.spunAt);
		b.writeBoolean(s.whirl);
	}, b -> new TuskSpin(b.readByte(), b.readVarLong(), b.readVarLong(), b.readBoolean()));

	/** The Spin left at game time {@code now}. */
	public int at(long now) {
		long over = now - hitAt - HOLD;
		return over < 0 ? count : (int) Math.max(0L, count - 1 - over / FADE_EVERY);
	}

	/** Ticks into the helpless spin, or -1. */
	public float spinning(long now, float partial) {
		float age = spunAt == 0L ? -1f : now - spunAt + partial;
		return age >= 0f && age < SPUN_TICKS ? age : -1f;
	}

	public boolean canSpin(long now, boolean player) {
		return spunAt == 0L || now < spunAt || now >= spunAt + SPUN_TICKS + (player ? IMMUNE_PLAYER : IMMUNE_MOB);
	}
}
