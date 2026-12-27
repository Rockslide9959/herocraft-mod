package com.projecthero.mod.cinematic;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.11: skipping a cutscene people watch together. Client to server: this player wants to (the numbers mean nothing). Server to
 * client: {@code votes} of the {@code of} who are in it want to; it ends when all do.
 */
public record CinematicSkipPayload(int votes, int of) implements CustomPacketPayload {
	public static final Type<CinematicSkipPayload> TYPE = new Type<>(ProjectHeroMod.id("cinematic_skip"));
	public static final StreamCodec<RegistryFriendlyByteBuf, CinematicSkipPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, CinematicSkipPayload::votes,
			ByteBufCodecs.VAR_INT, CinematicSkipPayload::of, CinematicSkipPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
