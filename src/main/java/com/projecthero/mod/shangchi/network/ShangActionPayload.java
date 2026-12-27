package com.projecthero.mod.shangchi.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.11 Shang-Chi, client to server: the Ring Wheel opened ({@link #WHEEL_OPENED}: that V was no tap) or a pick from it (its index), or his rings' new colour ({@link #COLOUR} + 0xRRGGBB). */
public record ShangActionPayload(int action) implements CustomPacketPayload {
	public static final int WHEEL_OPENED = 100, /** H */ TOGGLE = 101, /** Shift + H held */ DROP = 102, /** right-click on what lies about */ FETCH = 103, /** + how high he wants to stand on the stilts, in hundredths of a block */ HEIGHT = 1000, COLOUR = 1 << 24;
	public static final Type<ShangActionPayload> TYPE = new Type<>(ProjectHeroMod.id("shang_chi_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ShangActionPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, ShangActionPayload::action, ShangActionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
