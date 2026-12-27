package com.projecthero.mod.incursion.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.11, server to client: Heliodor's scream turned this player's controls around for {@code ticks}. */
public record BrokenMindPayload(int ticks) implements CustomPacketPayload {
	public static final Type<BrokenMindPayload> TYPE = new Type<>(ProjectHeroMod.id("broken_mind"));
	public static final StreamCodec<RegistryFriendlyByteBuf, BrokenMindPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, BrokenMindPayload::ticks,
			BrokenMindPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
