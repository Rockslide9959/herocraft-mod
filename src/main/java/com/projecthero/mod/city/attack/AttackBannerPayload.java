package com.projecthero.mod.city.attack;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** City v2 part 7, server to client: the red banner across the top of the screen ({@code alarm}), or a green one when it is over. */
public record AttackBannerPayload(Component title, Component text, int ticks, boolean alarm) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<AttackBannerPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("city_attack_banner"));

	public static final StreamCodec<RegistryFriendlyByteBuf, AttackBannerPayload> CODEC = StreamCodec.composite(
			ComponentSerialization.TRUSTED_STREAM_CODEC, AttackBannerPayload::title,
			ComponentSerialization.TRUSTED_STREAM_CODEC, AttackBannerPayload::text,
			ByteBufCodecs.VAR_INT, AttackBannerPayload::ticks,
			ByteBufCodecs.BOOL, AttackBannerPayload::alarm,
			AttackBannerPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
