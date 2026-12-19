package com.projecthero.mod.network;

import com.projecthero.mod.ProjectHeroMod;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.8, server to one player when it changes (and every 5 s): do they count as powered for the armour made for players without powers
 * ({@link com.projecthero.mod.armor.PowerlessArmour}). The client uses it so its own guess of an armour click agrees with the server.
 */
public record PowerlessArmourPayload(boolean powered) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<PowerlessArmourPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("powerless_armour"));

	public static final StreamCodec<ByteBuf, PowerlessArmourPayload> CODEC = ByteBufCodecs.BOOL.map(PowerlessArmourPayload::new, PowerlessArmourPayload::powered);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
