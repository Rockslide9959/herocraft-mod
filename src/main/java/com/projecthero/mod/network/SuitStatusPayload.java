package com.projecthero.mod.network;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.11 (user) Server &rarr; client: what every Iron Man suit of the player's is doing, sent twice a second while their Armour menu is
 * open ({@code ironman.suit.SuitStatus}).
 */
public record SuitStatusPayload(List<Row> rows, int party) implements CustomPacketPayload {
	/**
	 * One suit. {@code state}: a {@code SuitStatus.State}; {@code source}: what a click on it sends ({@link IronManSuitListPayload}'s sources), -1 =
	 * it can't be called; {@code distance} in blocks, -1 = another dimension ({@code where} names it); {@code eta} in seconds, -1 = not on its way
	 * anywhere; charge and integrity 0..100, -1 = not known; {@code cargo}: how many of its nine slots are full;
	 * {@code partyWorn}: it was at a House Party and takes long to repair. {@code why}: what keeps it from being called ("" = it can; the end of
	 * {@code screen.projecthero.suit_call.why.*}); {@code home}: the same for sending it home, {@code SuitSummon.NOTHING} = no such button;
	 * {@code cost}: percent of its charge the way here takes, -1 = none; {@code way}: how the Mk XIII comes from
	 * another dimension ({@link IronManSuitListPayload#SOURCE_ABROAD}). v0.18.12: {@code send}: what keeps it from being sent to somebody, as {@code why};
	 * {@code who} has it, with a {@code >} in front while it is on its way to them ("" = nobody).
	 */
	public record Row(String suitId, int state, int source, int distance, int eta, int charge, int integrity, String where, java.util.List<Held> cargo, boolean partyWorn,
			String why, String home, int cost, int way, String send, String who) {
		public Row(String suitId, int state, int source, int distance, int eta, int charge, int integrity, String where, java.util.List<Held> cargo, boolean partyWorn) {
			this(suitId, state, source, distance, eta, charge, integrity, where, cargo, partyWorn, "", "", -1, 0, "", "");
		}

		public Row with(String why, String home, int cost, int way, String send, String who) {
			return new Row(suitId, state, source, distance, eta, charge, integrity, where, cargo, partyWorn, why, home, cost, way, send, who);
		}

		private static final StreamCodec<RegistryFriendlyByteBuf, Row> CODEC = StreamCodec.of((buf, r) -> {
			buf.writeUtf(r.suitId);
			buf.writeVarInt(r.state);
			buf.writeByte(r.source);
			buf.writeInt(r.distance);
			buf.writeShort(r.eta);
			buf.writeByte(r.charge);
			buf.writeByte(r.integrity);
			buf.writeUtf(r.where);
			buf.writeByte(r.cargo.size());
			r.cargo.forEach(h -> {
				buf.writeVarInt(h.item);
				buf.writeByte(h.count);
			});
			buf.writeBoolean(r.partyWorn);
			buf.writeUtf(r.why);
			buf.writeUtf(r.home);
			buf.writeByte(r.cost);
			buf.writeByte(r.way);
			buf.writeUtf(r.send);
			buf.writeUtf(r.who);
		}, buf -> new Row(buf.readUtf(), buf.readVarInt(), buf.readByte(), buf.readInt(), buf.readShort(), buf.readByte(), buf.readByte(), buf.readUtf(), held(buf), buf.readBoolean(),
				buf.readUtf(), buf.readUtf(), buf.readByte(), buf.readByte(), buf.readUtf(), buf.readUtf()));

		private static java.util.List<Held> held(RegistryFriendlyByteBuf buf) {
			java.util.ArrayList<Held> out = new java.util.ArrayList<>();
			for (int i = Math.min(com.projecthero.mod.ironman.suit.SuitHold.SLOTS, buf.readByte()); i > 0; i--) {
				out.add(new Held(buf.readVarInt(), buf.readByte()));
			}
			return java.util.List.copyOf(out);
		}
	}

	/** One slot of a suit's hold: the item's number in the registry, and how many. */
	public record Held(int item, int count) {
	}

	public static final CustomPacketPayload.Type<SuitStatusPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("suit_status"));
	/** No more than this many suits are told of. */
	private static final int MOST = 64;
	public static final StreamCodec<RegistryFriendlyByteBuf, SuitStatusPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeVarInt(Math.min(MOST, p.rows.size()));
		p.rows.stream().limit(MOST).forEach(r -> Row.CODEC.encode(buf, r));
		buf.writeByte(p.party);
	}, buf -> {
		int n = Math.min(MOST, buf.readVarInt());
		java.util.ArrayList<Row> out = new java.util.ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			out.add(Row.CODEC.decode(buf));
		}
		return new SuitStatusPayload(out, buf.readByte());
	});

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
