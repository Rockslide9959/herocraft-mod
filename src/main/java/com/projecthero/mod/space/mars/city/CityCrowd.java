package com.projecthero.mod.space.mars.city;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.2: the thousands in the seats of a city's arenas. They aren't entities: the server only tells the client where the arenas of the
 * city it's in are, and {@code CityCrowdRenderer} fills the seats. Living Martians sit beside the stairs ({@code CityLayout.seats}).
 */
public final class CityCrowd {
	private CityCrowd() {
	}

	/** Round (x, z): sand at {@code floor} as far as {@code inner}, seats rising to {@code outer} - 5. */
	public record Arena(int x, int z, int inner, int outer, int floor) {
		/** The Y somebody on the seat at this offset has their feet at. */
		public int feet(int dx, int dz) {
			return floor + 5 + (int) ((Math.hypot(dx, dz) - inner) * CityLandmarks.RISE);
		}

		/** A seat with nothing on it, off the stairs. */
		public boolean free(int dx, int dz) {
			double d = Math.hypot(dx, dz);
			return d >= inner + 2 && d < outer - 6 && Math.min(Math.abs(dx), Math.abs(dz)) > 2
					&& !((int) d % 9 == 4 && Math.floorMod((int) Math.floor(Math.atan2(dz, dx) * outer), 22) == 11);
		}

		/** A seat of the drawn crowd's. */
		public boolean crowd(int dx, int dz) {
			return free(dx, dz) && Math.min(Math.abs(dx), Math.abs(dz)) > 5 && (int) Math.hypot(dx, dz) % 2 == 0;
		}
	}

	public record Payload(List<Arena> arenas) implements CustomPacketPayload {
		public static final Type<Payload> TYPE = new Type<>(ProjectHeroMod.id("mars_city_crowd"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.of((b, p) -> b.writeCollection(p.arenas, (o, a) -> {
			o.writeInt(a.x);
			o.writeInt(a.z);
			o.writeVarInt(a.inner);
			o.writeVarInt(a.outer);
			o.writeInt(a.floor);
		}), b -> new Payload(b.readCollection(ArrayList::new, i -> new Arena(i.readInt(), i.readInt(), i.readVarInt(), i.readVarInt(), i.readInt()))));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	static void initialize() {
		PayloadTypeRegistry.playS2C().register(Payload.TYPE, Payload.CODEC);
	}
}
