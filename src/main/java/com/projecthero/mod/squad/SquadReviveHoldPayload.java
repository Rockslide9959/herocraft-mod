package com.projecthero.mod.squad;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.2 squad revive: client &rarr; server, every 4 ticks while right-click is held on the knocked squadmate with this entity
 * id. The server checks squad, reach and the rest ({@link SquadKnockdown#holdRevive}).
 */
public record SquadReviveHoldPayload(int targetId) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SquadReviveHoldPayload> TYPE =
			new CustomPacketPayload.Type<>(ProjectHeroMod.id("squad_revive_hold"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SquadReviveHoldPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SquadReviveHoldPayload::targetId, SquadReviveHoldPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
