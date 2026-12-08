package com.projecthero.mod.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.2 C2S: the sprint key was pressed twice while sprint-flying ({@code flight.FlightBoost}). */
public record FlightBoostPayload() implements CustomPacketPayload {
	public static final Type<FlightBoostPayload> TYPE = new Type<>(ProjectHeroMod.id("flight_boost"));
	public static final StreamCodec<RegistryFriendlyByteBuf, FlightBoostPayload> CODEC = StreamCodec.unit(new FlightBoostPayload());

	@Override
	public Type<FlightBoostPayload> type() {
		return TYPE;
	}
}
