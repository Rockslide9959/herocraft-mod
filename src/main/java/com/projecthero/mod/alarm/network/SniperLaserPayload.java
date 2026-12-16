package com.projecthero.mod.alarm.network;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.7, server to one player every 4 ticks while a Sniper guard near them is aiming (and once empty when the last one
 * stops): the laser sight lines as {@code [sniperId, targetId, bright]} triples. (The v0.17.7 alarm status payload, with
 * the HUD eye and "?" / "!" marks, is gone with the alarm.)
 */
public record SniperLaserPayload(List<Integer> lasers) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SniperLaserPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("sniper_lasers"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SniperLaserPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(96)), SniperLaserPayload::lasers,
			SniperLaserPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
