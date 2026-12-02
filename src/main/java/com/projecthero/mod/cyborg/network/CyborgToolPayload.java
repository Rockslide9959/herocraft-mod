package com.projecthero.mod.cyborg.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.17.7 Cyborg revamp, client to server: the Tool Wheel (Shift + hold V). {@code tool} is the {@code CyborgTools} index picked, or
 * {@link #WHEEL_OPENED} -- Shift+V was held long enough for the wheel to open, so V's pending Shift+tap (next tool) must lapse.
 */
public record CyborgToolPayload(int tool) implements CustomPacketPayload {
	public static final int WHEEL_OPENED = -1;

	public static final CustomPacketPayload.Type<CyborgToolPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "cyborg_tool"));

	public static final StreamCodec<RegistryFriendlyByteBuf, CyborgToolPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, CyborgToolPayload::tool, CyborgToolPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
