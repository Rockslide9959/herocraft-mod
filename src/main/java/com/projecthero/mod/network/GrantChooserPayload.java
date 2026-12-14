package com.projecthero.mod.network;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.hero.GrantChoices;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server &rarr; client (v0.18.7): open the grant chooser for {@code power} -- a title and up to 9 cards, all text built by the
 * server ({@link GrantChoices}), so a new power's choice needs no client code. {@code current} is the option id to
 * outline ("" for none). The answer comes back as a {@link GrantChoicePayload}.
 */
public record GrantChooserPayload(String power, net.minecraft.network.chat.Component title, String current,
		List<GrantChoices.Option> options) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<GrantChooserPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "grant_chooser"));

	private static final StreamCodec<RegistryFriendlyByteBuf, GrantChoices.Option> OPTION = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, GrantChoices.Option::id,
			ComponentSerialization.STREAM_CODEC, GrantChoices.Option::name,
			ComponentSerialization.STREAM_CODEC, GrantChoices.Option::detail,
			ComponentSerialization.STREAM_CODEC, GrantChoices.Option::description,
			GrantChoices.Option::new);

	public static final StreamCodec<RegistryFriendlyByteBuf, GrantChooserPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, GrantChooserPayload::power,
			ComponentSerialization.STREAM_CODEC, GrantChooserPayload::title,
			ByteBufCodecs.STRING_UTF8, GrantChooserPayload::current,
			ByteBufCodecs.collection(ArrayList::new, OPTION, 9), p -> new ArrayList<>(p.options()),
			GrantChooserPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
