package com.projecthero.mod.network;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.12: server -&gt; the WEARER alone: who near them is not what they look like (angry, friend, in the fight, another player). Each
 * number is an entity id shifted by 3 and its {@code IronManTargetFilter.Kind}. The whole list every time.
 */
public record IronManTargetKindsPayload(List<Integer> kinds) implements CustomPacketPayload {
	public static final int MAX = 256;
	public static final CustomPacketPayload.Type<IronManTargetKindsPayload> TYPE =
			new CustomPacketPayload.Type<>(ProjectHeroMod.id("iron_man_target_kinds"));

	public static final StreamCodec<RegistryFriendlyByteBuf, IronManTargetKindsPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(MAX)), IronManTargetKindsPayload::kinds,
			IronManTargetKindsPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
