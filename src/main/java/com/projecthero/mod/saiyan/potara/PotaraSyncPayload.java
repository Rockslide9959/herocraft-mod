package com.projecthero.mod.saiyan.potara;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** v0.18.2: every Potara fusion on the server, sent whole to everyone whenever one starts or ends (and to a player who joins). */
public record PotaraSyncPayload(List<Entry> fusions) implements CustomPacketPayload {
	/** {@code start} / {@code end} are game times. */
	public record Entry(UUID controller, UUID partner, String name, long start, long end) {
	}

	public static final CustomPacketPayload.Type<PotaraSyncPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "potara_sync"));

	public static final StreamCodec<RegistryFriendlyByteBuf, PotaraSyncPayload> CODEC = StreamCodec.of((buf, p) -> {
		int count = Math.min(p.fusions.size(), 256); // no more than is read back
		buf.writeVarInt(count);
		for (Entry e : p.fusions.stream().limit(count).toList()) {
			buf.writeUUID(e.controller);
			buf.writeUUID(e.partner);
			buf.writeUtf(e.name, 64);
			buf.writeLong(e.start);
			buf.writeLong(e.end);
		}
	}, buf -> {
		int n = Math.min(buf.readVarInt(), 256);
		List<Entry> list = new ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			list.add(new Entry(buf.readUUID(), buf.readUUID(), buf.readUtf(64), buf.readLong(), buf.readLong()));
		}
		return new PotaraSyncPayload(list);
	});

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
