package com.projecthero.mod.ironman.suit.flight;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.11 suit flight, server to client: where the twelve parts coming for player {@code player} are this tick. {@code state}: a part's
 * {@link FlightBody} state in the low three bits, its count of knocks (a running number) above. {@code xyz}: offsets from the base; {@code w}: the wearer's feet.
 * {@code suitId} / {@code yaw}: what it looks like and how it stood, for those who see it pass without seeing its owner.
 */
public record SuitFlightPayload(int player, long time, String suitId, float yaw, boolean waiting, boolean whole, double x, double y, double z,
		double wx, double wy, double wz, byte[] state, float[] xyz)
		implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SuitFlightPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("suit_flight"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SuitFlightPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeVarInt(p.player);
		buf.writeVarLong(p.time);
		buf.writeUtf(p.suitId);
		buf.writeFloat(p.yaw);
		buf.writeBoolean(p.waiting);
		buf.writeBoolean(p.whole);
		buf.writeDouble(p.x);
		buf.writeDouble(p.y);
		buf.writeDouble(p.z);
		buf.writeDouble(p.wx);
		buf.writeDouble(p.wy);
		buf.writeDouble(p.wz);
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
		String suit = buf.readUtf();
		float yaw = buf.readFloat();
		boolean waiting = buf.readBoolean(), whole = buf.readBoolean();
		double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble();
		double wx = buf.readDouble(), wy = buf.readDouble(), wz = buf.readDouble();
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
		return new SuitFlightPayload(player, time, suit, yaw, waiting, whole, x, y, z, wx, wy, wz, state, xyz);
	});

	/** Just coming off the suit. */
	public boolean fresh(int part) {
		return (state[part] & 7) == FlightBody.BURST;
	}

	/** Still on the suit: its {@code xyz} is where the suit's feet are. */
	public boolean held(int part) {
		return (state[part] & 7) == FlightBody.HELD;
	}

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
