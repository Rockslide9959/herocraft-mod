package com.projecthero.mod.incursion.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.11, server to client: the countdown ({@code total} 0 = there is none), how fast it runs and how far the other Earth is pushed back up. The client counts on by itself between two of these. */
public record IncursionPayload(int remaining, int total, float pace, float lift) implements CustomPacketPayload {
	public static final Type<IncursionPayload> TYPE = new Type<>(ProjectHeroMod.id("incursion"));
	public static final StreamCodec<RegistryFriendlyByteBuf, IncursionPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, IncursionPayload::remaining,
			ByteBufCodecs.VAR_INT, IncursionPayload::total, ByteBufCodecs.FLOAT, IncursionPayload::pace, ByteBufCodecs.FLOAT, IncursionPayload::lift, IncursionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
