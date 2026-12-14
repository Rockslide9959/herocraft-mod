package com.projecthero.mod.saiyan.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.7 server to client: open the Saiyan path picker ({@code SaiyanPathScreen}); {@code current} is the path now (0 Goku, 1 Vegeta),
 * pre-selected. The answer comes back as {@link SaiyanActionPayload.Action#SET_PATH}.
 */
public record SaiyanPathPayload(int current) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SaiyanPathPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "saiyan_path"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SaiyanPathPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SaiyanPathPayload::current, SaiyanPathPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
