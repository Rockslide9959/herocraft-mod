package com.projecthero.mod.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.11 (user) Client &rarr; server: something picked in the Call Armour menu. Checked again there ({@code ironman.suit.SuitMenuOrders}). */
public record SuitOrderPayload(int action, String suitId, int number, String text) implements CustomPacketPayload {
	/** The menu is open: tell me what the suits do. */
	public static final int WATCH = 0;
	/** Open the menu (from the I screen, a suit on). */
	public static final int OPEN = 1;
	/** Per suit; {@code number} 1 = on, 0 = off. */
	public static final int EMERGENCY = 2, GO_HOME_LOW = 3;
	/** {@code number} 1 = warnings on. */
	public static final int WARNINGS = 4;

	public static final CustomPacketPayload.Type<SuitOrderPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("suit_order"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SuitOrderPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SuitOrderPayload::action,
			ByteBufCodecs.stringUtf8(64), SuitOrderPayload::suitId, ByteBufCodecs.VAR_INT, SuitOrderPayload::number, ByteBufCodecs.stringUtf8(128),
			SuitOrderPayload::text, SuitOrderPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
