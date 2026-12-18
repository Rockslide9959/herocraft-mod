package com.projecthero.mod.doctordoom;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.7 server -> client: the Doomsday Clock's cracked sky. {@code intensity} 0..1 grows as the clock runs down; {@code stage}
 * 0 = clock, 1 = finale (the great rift), 2 = Doom has won. v0.18.8: {@code strikes} = how many times the clock has struck (the
 * other Earth in the sky grows with it; 0 = not there yet).
 */
public record DoomSkyPayload(boolean active, float intensity, int stage, int strikes) implements CustomPacketPayload {
	public static final Type<DoomSkyPayload> TYPE = new Type<>(ProjectHeroMod.id("doom_sky"));
	public static final StreamCodec<RegistryFriendlyByteBuf, DoomSkyPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeBoolean(p.active);
		buf.writeFloat(p.intensity);
		buf.writeVarInt(p.stage);
		buf.writeVarInt(p.strikes);
	}, buf -> new DoomSkyPayload(buf.readBoolean(), buf.readFloat(), buf.readVarInt(), buf.readVarInt()));

	public DoomSkyPayload(boolean active, float intensity, int stage) {
		this(active, intensity, stage, 0);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
