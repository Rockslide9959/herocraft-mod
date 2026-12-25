package com.projecthero.mod.sentry.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to a Sentry (v0.18.11): CLOC has found something -- an event's name and where it is; the client shows the line for {@code ticks}. */
public record SentryClocPayload(Component name, BlockPos at, int ticks) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SentryClocPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("sentry_cloc"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SentryClocPayload> CODEC = StreamCodec.of((buf, p) -> {
		ComponentSerialization.STREAM_CODEC.encode(buf, p.name);
		buf.writeBlockPos(p.at);
		buf.writeVarInt(p.ticks);
	}, buf -> new SentryClocPayload(ComponentSerialization.STREAM_CODEC.decode(buf), buf.readBlockPos(), buf.readVarInt()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
