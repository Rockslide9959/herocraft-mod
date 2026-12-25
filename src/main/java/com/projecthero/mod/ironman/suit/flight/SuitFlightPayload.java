package com.projecthero.mod.ironman.suit.flight;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.11 suit flight, server to client: where the twelve parts coming for player {@code player} are this tick. {@code state}: a part's
 * {@link FlightBody} state in the low three bits, its count of knocks (a running number) above. {@code xyz}: offsets from the base.
 */
public record SuitFlightPayload(int player, long time, boolean waiting, double x, double y, double z, byte[] state, float[] xyz)
		implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SuitFlightPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("suit_flight"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SuitFlightPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeVarInt(p.player);
		buf.writeVarLong(p.time);
		buf.writeBoolean(p.waiting);
		buf.writeDouble(p.x);
		buf.writeDouble(p.y);
		buf.writeDouble(p.z);
		for (int i = 0; i < MicroRepeaterSchedule.COUNT; i++) {
			buf.writeByte(p.state[i]);
			if ((p.state[i] & 7) != FlightBody.LANDED) {
				for (int k = 0; k < 3; k++) {
					buf.writeFloat(p.xyz[i * 3 + k]);
				}
			}
		}
	}, buf -> {
		int player = buf.readVarInt();
		long time = buf.readVarLong();
		boolean waiting = buf.readBoolean();
		double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble();
		byte[] state = new byte[MicroRepeaterSchedule.COUNT];
		float[] xyz = new float[MicroRepeaterSchedule.COUNT * 3];
		for (int i = 0; i < MicroRepeaterSchedule.COUNT; i++) {
			state[i] = buf.readByte();
			if ((state[i] & 7) != FlightBody.LANDED) {
				for (int k = 0; k < 3; k++) {
					xyz[i * 3 + k] = buf.readFloat();
				}
			}
		}
		return new SuitFlightPayload(player, time, waiting, x, y, z, state, xyz);
	});

	public boolean landed(int part) {
		return (state[part] & 7) == FlightBody.LANDED;
	}

	/** On its last stretch onto the body. */
	public boolean docking(int part) {
		return (state[part] & 7) == FlightBody.DOCK;
	}

	public int knocks(int part) {
		return state[part] >> 3 & 15;
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
