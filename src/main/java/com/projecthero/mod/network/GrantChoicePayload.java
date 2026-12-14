package com.projecthero.mod.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client &rarr; server (v0.18.7): the grant chooser's pick. Only a choice that is pending for this player is made
 * ({@link com.projecthero.mod.hero.GrantChoices#choose}); anything else is ignored.
 */
public record GrantChoicePayload(String power, String option) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<GrantChoicePayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "grant_choice"));

	public static final StreamCodec<RegistryFriendlyByteBuf, GrantChoicePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(64), GrantChoicePayload::power,
			ByteBufCodecs.stringUtf8(64), GrantChoicePayload::option,
			GrantChoicePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
