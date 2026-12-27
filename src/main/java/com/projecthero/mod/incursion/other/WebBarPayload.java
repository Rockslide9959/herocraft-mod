package com.projecthero.mod.incursion.other;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.11: the bar to break free of his webs. To the client: how it stands ({@code open} 0 = over). To the server: a click, {@code hits} 1 = in the green. */
public record WebBarPayload(int open, int hits, int misses, int seed) implements CustomPacketPayload {
	public static final Type<WebBarPayload> TYPE = new Type<>(ProjectHeroMod.id("web_bar"));
	public static final StreamCodec<RegistryFriendlyByteBuf, WebBarPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, WebBarPayload::open, ByteBufCodecs.VAR_INT, WebBarPayload::hits,
			ByteBufCodecs.VAR_INT, WebBarPayload::misses, ByteBufCodecs.VAR_INT, WebBarPayload::seed, WebBarPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
