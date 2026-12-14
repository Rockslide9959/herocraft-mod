package com.projecthero.mod.luffy.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.7 Luffy, client to server: H (the next Gear, a wheel pick, back to Base). The moves go through the ability slots. */
public record LuffyActionPayload(Action action, int arg) implements CustomPacketPayload {
	public enum Action {
		NEXT_GEAR,
		/** arg = the {@code LuffyGear} ordinal. */
		PICK_GEAR,
		BASE
	}

	public static final CustomPacketPayload.Type<LuffyActionPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("luffy_action"));

	public static final StreamCodec<RegistryFriendlyByteBuf, LuffyActionPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.map(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal), LuffyActionPayload::action,
			ByteBufCodecs.VAR_INT, LuffyActionPayload::arg,
			LuffyActionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
