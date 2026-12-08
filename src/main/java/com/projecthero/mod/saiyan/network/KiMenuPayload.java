package com.projecthero.mod.saiyan.network;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: open the Instant Transmission menu. {@code blocked}: why they can't go anywhere now (a lang key), or empty. */
public record KiMenuPayload(List<Entry> entries, int cooldown, String blocked) implements CustomPacketPayload {
	/**
	 * @param id       what {@link KiTravelPayload} sends back: "m/" and a squadmate's UUID, or "b/" and a beacon's dimension and position
	 * @param owner    the beacon's owner when it is a squadmate's, else empty
	 * @param distance blocks, or -1 in another dimension
	 * @param blocked  why not there (a lang key), or empty
	 * @param airless  they can't breathe there
	 */
	public record Entry(String id, String name, String owner, String dim, int distance, String blocked, boolean airless) {
		public boolean mate() {
			return id.startsWith("m/");
		}
	}

	public static final Type<KiMenuPayload> TYPE = new Type<>(ProjectHeroMod.id("ki_menu"));
	public static final StreamCodec<RegistryFriendlyByteBuf, KiMenuPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeCollection(p.entries, (b, e) -> {
			b.writeUtf(e.id);
			b.writeUtf(e.name);
			b.writeUtf(e.owner);
			b.writeUtf(e.dim);
			b.writeVarInt(e.distance + 1);
			b.writeUtf(e.blocked);
			b.writeBoolean(e.airless);
		});
		buf.writeVarInt(p.cooldown);
		buf.writeUtf(p.blocked);
	}, buf -> new KiMenuPayload(buf.readList(b -> new Entry(b.readUtf(), b.readUtf(), b.readUtf(), b.readUtf(), b.readVarInt() - 1, b.readUtf(), b.readBoolean())),
			buf.readVarInt(), buf.readUtf()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
