package com.projecthero.mod.space;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.17.7 space travel: sent to a player the moment before {@link SpaceTravel#seamless} moves them to another dimension, so their
 * client skips the "Loading terrain" screen for that one change ({@code SpaceSeamlessScreenMixin}).
 */
public record SpaceSeamlessPayload(ResourceLocation target) implements CustomPacketPayload {
	public static final Type<SpaceSeamlessPayload> TYPE = new Type<>(ProjectHeroMod.id("space_seamless"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SpaceSeamlessPayload> CODEC = StreamCodec.of(
			(buf, p) -> buf.writeResourceLocation(p.target), buf -> new SpaceSeamlessPayload(buf.readResourceLocation()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
