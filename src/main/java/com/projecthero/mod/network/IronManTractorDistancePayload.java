package com.projecthero.mod.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.17.7 (user) Iron Man Mk IV Tractor Beam, client &rarr; server: the scroll wheel set the distance (blocks) the beam holds its
 * target at. Only a request: the server checks the beam is latched and clamps it to 2..30 ({@code EraOneMk4Moves.setTractorDistance}).
 */
public record IronManTractorDistancePayload(float distance) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<IronManTractorDistancePayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "iron_man_tractor_distance"));

	public static final StreamCodec<RegistryFriendlyByteBuf, IronManTractorDistancePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.FLOAT, IronManTractorDistancePayload::distance,
			IronManTractorDistancePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
