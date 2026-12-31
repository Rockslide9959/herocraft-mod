package com.projecthero.mod.symbiote.trial;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * v0.18.11: what the player in the mind trial needs to see (synced to that player only, never saved).
 *
 * @param part     which part runs ({@link #SINK} ... {@link #LOST})
 * @param partAt   game time it began
 * @param will     will-power, 0-100
 * @param progress how far the part is, 0-1
 * @param tideZ    where the black tide's front stands at {@code tideAt} (blocks along the course); it moves on by itself after that
 * @param line     which line the Symbiote is saying ({@code hud.projecthero.symbiote_trial.voice.<line>}), 0 = none
 * @param hurtAt   game time the last blow to the will landed
 * @param sparks   which sparks on the way are taken already (one bit each, {@link TrialCourse#SPARKS})
 */
public record TrialState(int part, long partAt, float will, float progress, float tideZ, long tideAt, float tideSpeed, int line, long lineAt,
		long hurtAt, BlockPos origin, int sparks) {
	/** Sinking into the black, the three parts, and the two ways out. */
	public static final int SINK = 0, RUN = 1, FACE = 2, HOLD = 3, WON = 4, LOST = 5;

	public static final StreamCodec<FriendlyByteBuf, TrialState> STREAM_CODEC = StreamCodec.of((b, s) -> {
		b.writeByte(s.part);
		b.writeLong(s.partAt);
		b.writeFloat(s.will);
		b.writeFloat(s.progress);
		b.writeFloat(s.tideZ);
		b.writeLong(s.tideAt);
		b.writeFloat(s.tideSpeed);
		b.writeVarInt(s.line);
		b.writeLong(s.lineAt);
		b.writeLong(s.hurtAt);
		b.writeBlockPos(s.origin);
		b.writeVarInt(s.sparks);
	}, b -> new TrialState(b.readByte(), b.readLong(), b.readFloat(), b.readFloat(), b.readFloat(), b.readLong(), b.readFloat(), b.readVarInt(),
			b.readLong(), b.readLong(), b.readBlockPos(), b.readVarInt()));

	/** The tide's front at game time {@code now}, in blocks along the course. */
	public float tide(double now) {
		return tideZ + (float) Math.max(0, now - tideAt) * tideSpeed;
	}
}
