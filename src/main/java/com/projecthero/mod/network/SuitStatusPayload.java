package com.projecthero.mod.network;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.11 (user) Server &rarr; client: what every Iron Man suit of the player's is doing, sent twice a second while their Call Armour menu is
 * open ({@code ironman.suit.SuitStatus}).
 */
public record SuitStatusPayload(List<Row> rows) implements CustomPacketPayload {
	/**
	 * One suit. {@code state}: a {@code SuitStatus.State}; {@code source}: what a click on it sends ({@link IronManSuitListPayload}'s sources), -1 =
	 * it can't be called; {@code distance} in blocks, -1 = another dimension ({@code where} names it); {@code eta} in seconds, -1 = not on its way
	 * anywhere; charge and integrity 0..100, -1 = not known; {@code cargo}: how many of its nine slots are full.
	 */
	public record Row(String suitId, int state, int source, int distance, int eta, int charge, int integrity, String where, int cargo) {
		private static final StreamCodec<RegistryFriendlyByteBuf, Row> CODEC = StreamCodec.of((buf, r) -> {
			buf.writeUtf(r.suitId);
			buf.writeVarInt(r.state);
			buf.writeByte(r.source);
			buf.writeInt(r.distance);
			buf.writeShort(r.eta);
			buf.writeByte(r.charge);
			buf.writeByte(r.integrity);
			buf.writeUtf(r.where);
			buf.writeByte(r.cargo);
		}, buf -> new Row(buf.readUtf(), buf.readVarInt(), buf.readByte(), buf.readInt(), buf.readShort(), buf.readByte(), buf.readByte(), buf.readUtf(), buf.readByte()));
	}

	public static final CustomPacketPayload.Type<SuitStatusPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("suit_status"));
	/** No more than this many suits are told of. */
	private static final int MOST = 64;
	public static final StreamCodec<RegistryFriendlyByteBuf, SuitStatusPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeVarInt(Math.min(MOST, p.rows.size()));
		p.rows.stream().limit(MOST).forEach(r -> Row.CODEC.encode(buf, r));
	}, buf -> {
		int n = Math.min(MOST, buf.readVarInt());
		java.util.ArrayList<Row> out = new java.util.ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			out.add(Row.CODEC.decode(buf));
		}
		return new SuitStatusPayload(out);
	});

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
