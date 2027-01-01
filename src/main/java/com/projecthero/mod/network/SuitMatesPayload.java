package com.projecthero.mod.network;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.12 (user) Server &rarr; client: who {@code suitId} could be sent to, twice a second while that list is open ({@code ironman.suit.SuitSendTo}). */
public record SuitMatesPayload(String suitId, List<Mate> mates) implements CustomPacketPayload {
	/** {@code distance} in blocks from the player, -1 = not in this dimension; {@code why}: what keeps them from it ("" = nothing; the end of {@code screen.projecthero.suit_call.mate.*}). */
	public record Mate(UUID id, String name, boolean pet, int distance, String why) {
	}

	private static final int MOST = 64;
	public static final CustomPacketPayload.Type<SuitMatesPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("suit_mates"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SuitMatesPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeUtf(p.suitId);
		buf.writeVarInt(Math.min(MOST, p.mates.size()));
		p.mates.stream().limit(MOST).forEach(m -> {
			buf.writeUUID(m.id);
			buf.writeUtf(m.name);
			buf.writeBoolean(m.pet);
			buf.writeInt(m.distance);
			buf.writeUtf(m.why);
		});
	}, buf -> {
		String suit = buf.readUtf();
		int n = Math.min(MOST, buf.readVarInt());
		List<Mate> out = new ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			out.add(new Mate(buf.readUUID(), buf.readUtf(), buf.readBoolean(), buf.readInt(), buf.readUtf()));
		}
		return new SuitMatesPayload(suit, out);
	});

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
