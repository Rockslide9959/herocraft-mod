package com.projecthero.mod.adamwarlock.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server (v0.18.2 Adam Warlock): the double-tap-Space flight toggle (the server re-checks everything). */
public record AdamWarlockActionPayload(int action) implements CustomPacketPayload {
	public static final int TOGGLE_FLIGHT = 0;

	public static final CustomPacketPayload.Type<AdamWarlockActionPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("adam_warlock_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AdamWarlockActionPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, AdamWarlockActionPayload::action, AdamWarlockActionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
