package com.projecthero.mod.doomarmour.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.11, client to server: double-tap Space in Doom's Armour (flight on / off). The server checks everything. */
public record DoomFlightPayload() implements CustomPacketPayload {
	public static final DoomFlightPayload INSTANCE = new DoomFlightPayload();
	public static final CustomPacketPayload.Type<DoomFlightPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("doom_armour_flight"));
	public static final StreamCodec<RegistryFriendlyByteBuf, DoomFlightPayload> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
