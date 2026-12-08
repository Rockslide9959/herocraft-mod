package com.projecthero.mod.space.suit;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.2 Space Suit, client to server: which jets burn now ({@link SpaceSuit#UP} and friends), sent when it changes. */
public record JetPayload(int thrust) implements CustomPacketPayload {
	public static final Type<JetPayload> TYPE = new Type<>(ProjectHeroMod.id("space_suit_jets"));
	public static final StreamCodec<RegistryFriendlyByteBuf, JetPayload> CODEC = StreamCodec.of((b, p) -> b.writeByte(p.thrust),
			b -> new JetPayload(b.readByte()));

	@Override
	public Type<JetPayload> type() {
		return TYPE;
	}
}
