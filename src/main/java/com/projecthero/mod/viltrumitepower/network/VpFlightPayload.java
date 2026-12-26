package com.projecthero.mod.viltrumitepower.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.11 double-tap jump: take off or drop out of the Viltrumite power's flight (the server checks). */
public record VpFlightPayload() implements CustomPacketPayload {
	public static final VpFlightPayload INSTANCE = new VpFlightPayload();
	public static final Type<VpFlightPayload> TYPE = new Type<>(ProjectHeroMod.id("viltrumite_power_flight"));
	public static final StreamCodec<RegistryFriendlyByteBuf, VpFlightPayload> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
