package com.projecthero.mod.saiyan.scene;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.5, server -> client: a ritual that couldn't start. Show the 20-block ring round the Ritual Beacon at {@code beacon} on the
 * ground for {@code ticks}, with a gold mark over each helper that counted ({@code helpers}: entity ids).
 */
public record RitualRingPayload(BlockPos beacon, int ticks, int[] helpers) implements CustomPacketPayload {
	public static final Type<RitualRingPayload> TYPE = new Type<>(ProjectHeroMod.id("ritual_ring"));

	public static final StreamCodec<RegistryFriendlyByteBuf, RitualRingPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeBlockPos(p.beacon);
		buf.writeVarInt(p.ticks);
		int count = Math.min(p.helpers.length, 64); // no more than is read back
		buf.writeVarInt(count);
		for (int id : java.util.Arrays.copyOf(p.helpers, count)) {
			buf.writeVarInt(id);
		}
	}, buf -> {
		BlockPos pos = buf.readBlockPos();
		int ticks = buf.readVarInt();
		int n = Math.min(64, buf.readVarInt());
		int[] ids = new int[n];
		for (int i = 0; i < n; i++) {
			ids[i] = buf.readVarInt();
		}
		return new RitualRingPayload(pos, ticks, ids);
	});

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
