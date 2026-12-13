package com.projecthero.mod.space.viltrum;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.7 Planet Viltrum: the one packet, the Star Chart's hologram. */
public final class ViltrumNet {
	private ViltrumNet() {
	}

	/** Server to client: play the star-map hologram. {@code fresh}: Viltrum was newly unlocked. The arena's X/Z for the map's label. */
	public record ChartPayload(boolean fresh, int arenaX, int arenaZ) implements CustomPacketPayload {
		public static final Type<ChartPayload> TYPE = new Type<>(ProjectHeroMod.id("viltrum_chart"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ChartPayload> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeBoolean(p.fresh);
			buf.writeVarInt(p.arenaX);
			buf.writeVarInt(p.arenaZ);
		}, buf -> new ChartPayload(buf.readBoolean(), buf.readVarInt(), buf.readVarInt()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	static void initialize() {
		PayloadTypeRegistry.playS2C().register(ChartPayload.TYPE, ChartPayload.CODEC);
	}
}
