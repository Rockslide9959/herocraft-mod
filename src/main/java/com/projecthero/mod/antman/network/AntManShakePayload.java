package com.projecthero.mod.antman.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** v0.18.11: server to client -- Giant-Man's stomp / landing / clap shakes this player's camera for {@code ticks}. */
public record AntManShakePayload(int ticks, float strength) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<AntManShakePayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "antman_shake"));

	public static final StreamCodec<RegistryFriendlyByteBuf, AntManShakePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, AntManShakePayload::ticks,
			ByteBufCodecs.FLOAT, AntManShakePayload::strength,
			AntManShakePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
