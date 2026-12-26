package com.projecthero.mod.viltrumite;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.7: the invasion's two server -> client packets. */
public final class ViltrumNet {
	private ViltrumNet() {
	}

	public static void initialize() {
		PayloadTypeRegistry.playS2C().register(Shadow.TYPE, Shadow.CODEC);
		PayloadTypeRegistry.playS2C().register(Territory.TYPE, Territory.CODEC);
	}

	/** The small dark figure trailing a homeward rocket: on for its riders only. */
	public record Shadow(boolean on) implements CustomPacketPayload {
		public static final Type<Shadow> TYPE = new Type<>(ProjectHeroMod.id("viltrum_shadow"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Shadow> CODEC = StreamCodec.of((b, p) -> b.writeBoolean(p.on),
				b -> new Shadow(b.readBoolean()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * One outpost's territory: centre (the core), radius, whether a boss holds it; v0.18.8 the HUD panel's numbers too: Shield Pylons
	 * left and planned, crew alive, the boss's kind id ("" for a squad's) and whether that boss still guards the core.
	 */
	public record Zone(int x, int y, int z, int radius, boolean boss, int pylons, int pylonsMax, int crew, String bossKind, boolean guarded) {
		/** No pylon left and no boss guarding: the core can be broken. */
		public boolean exposed() {
			return pylons <= 0 && !guarded;
		}
	}

	/** The invasion as the overworld HUD sees it (sent every 2 s while it runs, and once empty when it ends). */
	public record Territory(int stage, float day, float pressure, List<Zone> zones) implements CustomPacketPayload {
		public static final Type<Territory> TYPE = new Type<>(ProjectHeroMod.id("viltrum_territory"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Territory> CODEC = StreamCodec.of((b, p) -> {
			b.writeVarInt(p.stage);
			b.writeFloat(p.day);
			b.writeFloat(p.pressure);
			int count = Math.min(p.zones.size(), 64); // no more than is read back
			b.writeVarInt(count);
			for (Zone z : p.zones.stream().limit(count).toList()) {
				b.writeVarInt(z.x);
				b.writeVarInt(z.y);
				b.writeVarInt(z.z);
				b.writeVarInt(z.radius);
				b.writeBoolean(z.boss);
				b.writeVarInt(z.pylons);
				b.writeVarInt(z.pylonsMax);
				b.writeVarInt(z.crew);
				b.writeUtf(z.bossKind, 32);
				b.writeBoolean(z.guarded);
			}
		}, b -> {
			int stage = b.readVarInt();
			float day = b.readFloat(), pressure = b.readFloat();
			int n = Math.min(64, b.readVarInt());
			List<Zone> zones = new ArrayList<>();
			for (int i = 0; i < n; i++) {
				zones.add(new Zone(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
						b.readUtf(32), b.readBoolean()));
			}
			return new Territory(stage, day, pressure, zones);
		});

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
