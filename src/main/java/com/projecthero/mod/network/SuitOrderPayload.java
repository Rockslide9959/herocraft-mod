package com.projecthero.mod.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.11 (user) Client &rarr; server: something picked in the Armour menu. Checked again there ({@code ironman.suit.SuitMenuOrders}). */
public record SuitOrderPayload(int action, String suitId, int number, String text) implements CustomPacketPayload {
	/** The menu is open: tell me what the suits do. */
	public static final int WATCH = 0;
	/** Open the menu (N, or the button of the I screen), in a suit or not. */
	public static final int OPEN = 1;
	/** Per suit; {@code number} 1 = on, 0 = off. */
	public static final int EMERGENCY = 2, GO_HOME_LOW = 3;
	/** {@code number} 1 = warnings on. */
	public static final int WARNINGS = 4;
	/** {@code number}: which of {@code SuitOrders.FAVOURITES}; {@code suitId} "" = none. */
	public static final int FAVOURITE = 5;
	/** {@code text}: the place's name. Save where I stand, forget it, or send {@code suitId} there. */
	public static final int PLACE_SAVE = 6, PLACE_DROP = 7, PLACE_GO = 8;
	/** {@code text}: the patrol's name. Where I stand is its next point, forget it, or {@code suitId} walks it. */
	public static final int ROUTE_ADD = 9, ROUTE_DROP = 10, ROUTE_GO = 11;
	/** Look into {@code suitId}'s cargo hold; it is to bring what I hold in my hand; no longer {@code text} (an item id); off it goes for them. */
	public static final int HOLD = 12, WANT = 13, UNWANT = 14, FETCH = 15;
	/** The House Party Protocol. */
	public static final int PARTY = 16;
	/** {@code suitId} comes; it goes home to a Suit Platform; all that are out do. */
	public static final int CALL = 17, SEND_HOME = 18, SEND_ALL_HOME = 19;
	/** v0.18.12 (user). {@code number} 1 = squad mates may get into {@code suitId} by themselves. */
	public static final int SQUAD_MAY_USE = 20;
	/** Who could {@code suitId} be sent to; off it goes to {@code text} (a player's or pet's UUID); back from whoever has it. */
	public static final int MATES = 21, SEND_TO = 22, CALL_BACK = 23;

	public static final CustomPacketPayload.Type<SuitOrderPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("suit_order"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SuitOrderPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SuitOrderPayload::action,
			ByteBufCodecs.stringUtf8(64), SuitOrderPayload::suitId, ByteBufCodecs.VAR_INT, SuitOrderPayload::number, ByteBufCodecs.stringUtf8(128),
			SuitOrderPayload::text, SuitOrderPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
