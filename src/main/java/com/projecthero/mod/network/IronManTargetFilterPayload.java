package com.projecthero.mod.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.12: client -&gt; server: my suits' new targeting choice ({@code IronManTargetFilter#pack}). */
public record IronManTargetFilterPayload(int packed) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<IronManTargetFilterPayload> TYPE =
			new CustomPacketPayload.Type<>(ProjectHeroMod.id("iron_man_target_filter"));

	public static final StreamCodec<RegistryFriendlyByteBuf, IronManTargetFilterPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, IronManTargetFilterPayload::packed, IronManTargetFilterPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
