package com.projecthero.mod.network;

import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.5 Client &rarr; server: the squad screen's (P) Kick button, after its "Kick &lt;name&gt;?" confirmation --
 * "take {@code target} out of my squad". By UUID, so it works on a member who is offline. Only a request: the server
 * re-checks that the sender leads the squad and the target is still in it ({@link com.projecthero.mod.squad.Squads#kick}),
 * exactly as {@code /squad kick} does.
 */
public record SquadKickPayload(UUID target) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SquadKickPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "squad_kick"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SquadKickPayload> CODEC =
			StreamCodec.composite(UUIDUtil.STREAM_CODEC, SquadKickPayload::target, SquadKickPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
