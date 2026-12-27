package com.projecthero.mod.city;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.11 City v2 part 4, server to whoever has the City Table or the Crime Board open: everything on it. {@code open}
 * brings the screen up, later ones only refresh it.
 */
public record CityOfficePayload(boolean board, boolean open, CompoundTag data) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<CityOfficePayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("city_office"));

	public static final StreamCodec<RegistryFriendlyByteBuf, CityOfficePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, CityOfficePayload::board,
			ByteBufCodecs.BOOL, CityOfficePayload::open,
			ByteBufCodecs.TRUSTED_COMPOUND_TAG, CityOfficePayload::data,
			CityOfficePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	/** The City from above, once per player and City: {@code size} x {@code size} colours and as many shades, deflated. */
	public record Map(long city, int size, byte[] data) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<Map> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("city_map"));

		public static final StreamCodec<RegistryFriendlyByteBuf, Map> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_LONG, Map::city,
				ByteBufCodecs.VAR_INT, Map::size,
				ByteBufCodecs.byteArray(1_000_000), Map::data,
				Map::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client to server: {@code project} paid for at the table that is open, or -1 when the screen is closed. */
	public record Action(int project) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<Action> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("city_office_action"));

		public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Action::project,
				Action::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
