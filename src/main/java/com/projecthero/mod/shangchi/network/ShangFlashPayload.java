package com.projecthero.mod.shangchi.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.11 Shang-Chi, server to the clients near him: a ring (or a fist full of them) struck here; the client draws the flash in {@code colour}. */
public record ShangFlashPayload(int colour, float x, float y, float z, float power) implements CustomPacketPayload {
	public static final Type<ShangFlashPayload> TYPE = new Type<>(ProjectHeroMod.id("shang_chi_flash"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ShangFlashPayload> CODEC = StreamCodec.composite(ByteBufCodecs.INT, ShangFlashPayload::colour, ByteBufCodecs.FLOAT,
			ShangFlashPayload::x, ByteBufCodecs.FLOAT, ShangFlashPayload::y, ByteBufCodecs.FLOAT, ShangFlashPayload::z, ByteBufCodecs.FLOAT, ShangFlashPayload::power,
			ShangFlashPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
