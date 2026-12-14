package com.projecthero.mod.arthur.network;

import com.projecthero.mod.ProjectHeroMod;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.7 the Trial of the Stone ({@code StoneTrial}), server to client: his attempt (the stone, the step, this step's gold zone and
 * width, the marker's period and the game tick the step began, so the client sweeps the same marker) and what the last press did.
 * Inactive = the Worthiness bar goes away. {@link Grip}: who holds a hilt (the grip pose, sent to everyone watching).
 * {@link Press}: client to server, a right-click during the trial with where the client saw the marker.
 */
public record StoneTrialPayload(boolean active, BlockPos pos, int step, float zone, float width, int period, long stepStart, int result)
		implements CustomPacketPayload {
	public static final int NONE = 0, HIT = 1, MISSED = 2, WON = 3;

	public static final Type<StoneTrialPayload> TYPE = new Type<>(ProjectHeroMod.id("arthur_stone_trial"));

	public static final StreamCodec<FriendlyByteBuf, StoneTrialPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeBoolean(p.active);
		buf.writeBlockPos(p.pos);
		buf.writeVarInt(p.step);
		buf.writeFloat(p.zone);
		buf.writeFloat(p.width);
		buf.writeVarInt(p.period);
		buf.writeLong(p.stepStart);
		buf.writeVarInt(p.result);
	}, buf -> new StoneTrialPayload(buf.readBoolean(), buf.readBlockPos(), buf.readVarInt(), buf.readFloat(), buf.readFloat(),
			Math.max(1, buf.readVarInt()), buf.readLong(), buf.readVarInt()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	/** Who grips a hilt, for the pose. */
	public record Grip(int entityId, boolean gripping, BlockPos pos) implements CustomPacketPayload {
		public static final Type<Grip> TYPE = new Type<>(ProjectHeroMod.id("arthur_stone_grip"));
		public static final StreamCodec<ByteBuf, Grip> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Grip::entityId,
				ByteBufCodecs.BOOL, Grip::gripping,
				BlockPos.STREAM_CODEC, Grip::pos,
				Grip::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** A right-click during the trial: where the client's marker was (0..1). */
	public record Press(float marker) implements CustomPacketPayload {
		public static final Type<Press> TYPE = new Type<>(ProjectHeroMod.id("arthur_stone_press"));
		public static final StreamCodec<ByteBuf, Press> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Press::marker, Press::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
