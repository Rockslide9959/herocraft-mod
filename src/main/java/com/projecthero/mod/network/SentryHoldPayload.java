package com.projecthero.mod.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** v0.18.11: client -&gt; server "I let go of Shift + right-click on my standing suit {@code suit}" (held for a second it powers the suit down). */
public record SentryHoldPayload(int suit) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SentryHoldPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "sentry_hold"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SentryHoldPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SentryHoldPayload::suit, SentryHoldPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
