package com.projecthero.mod.saiyan.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: go to this entry of the Instant Transmission menu. {@code sure}: there is no air there and they know. */
public record KiTravelPayload(String id, boolean sure) implements CustomPacketPayload {
	public static final Type<KiTravelPayload> TYPE = new Type<>(ProjectHeroMod.id("ki_travel"));
	public static final StreamCodec<RegistryFriendlyByteBuf, KiTravelPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeUtf(p.id, 200);
		buf.writeBoolean(p.sure);
	}, buf -> new KiTravelPayload(buf.readUtf(200), buf.readBoolean()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
