package com.projecthero.mod.saiyan.ape;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * v0.18.2: what every client needs to draw a Great Ape. On a player only while he is an ape (or shrinking back): never saved, gone
 * on death. Times are game times.
 *
 * @param since when the change began
 * @param exitAt when he began to shrink back, or 0
 * @param move one of {@link SaiyanApe}'s {@code MOVE_*}
 * @param charge the Mouth Blast's charge when it was let go, 0..1
 */
public record ApeState(boolean golden, long since, long exitAt, int move, long moveAt, float charge) {
	public static final StreamCodec<FriendlyByteBuf, ApeState> CODEC = StreamCodec.of((buf, s) -> {
		buf.writeBoolean(s.golden);
		buf.writeVarLong(s.since);
		buf.writeVarLong(s.exitAt);
		buf.writeVarInt(s.move);
		buf.writeVarLong(s.moveAt);
		buf.writeFloat(s.charge);
	}, buf -> new ApeState(buf.readBoolean(), buf.readVarLong(), buf.readVarLong(), buf.readVarInt(), buf.readVarLong(), buf.readFloat()));

	public boolean exiting() {
		return exitAt > 0L;
	}

	ApeState withMove(int m, long at, float c) {
		return new ApeState(golden, since, exitAt, m, at, c);
	}

	ApeState leaving(long at) {
		return new ApeState(golden, since, at, SaiyanApe.MOVE_NONE, at, 0f);
	}
}
