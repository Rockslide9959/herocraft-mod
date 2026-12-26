package com.projecthero.mod.shangchi.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.11 Shang-Chi: this player wants to skip the cutscene of that Temple Master. */
public record MasterSkipPayload(int master) implements CustomPacketPayload {
	public static final Type<MasterSkipPayload> TYPE = new Type<>(ProjectHeroMod.id("temple_master_skip"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MasterSkipPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, MasterSkipPayload::master, MasterSkipPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
