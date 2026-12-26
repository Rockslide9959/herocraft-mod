package com.projecthero.mod.city;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.11 City v2, server to everyone who sees a builder: a few words over its head for {@code ticks} (they go away by
 * themselves, so none can stay behind). {@code kind}: 0 none, 1 "STUCK", 2 "I take over".
 */
public record CityBuilderMarkPayload(int entity, int kind, int ticks) implements CustomPacketPayload {
	public static final int NONE = 0, STUCK = 1, TAKES_OVER = 2;

	public static final CustomPacketPayload.Type<CityBuilderMarkPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("city_builder_mark"));

	public static final StreamCodec<RegistryFriendlyByteBuf, CityBuilderMarkPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, CityBuilderMarkPayload::entity,
			ByteBufCodecs.VAR_INT, CityBuilderMarkPayload::kind,
			ByteBufCodecs.VAR_INT, CityBuilderMarkPayload::ticks,
			CityBuilderMarkPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
