package com.projecthero.mod.incursion.machines;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.11: the defence for the screen: ticks left (0 = nothing), the machine's side one is on (-1 = neither), how near each is to breaking (0..100), what is beaten (bits), seconds until one is back on one's feet. */
public record MachinePayload(int left, int side, int breakHome, int breakThere, int beaten, int fallen) implements CustomPacketPayload {
	public static final Type<MachinePayload> TYPE = new Type<>(ProjectHeroMod.id("incursion_machines"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MachinePayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, MachinePayload::left, ByteBufCodecs.INT, MachinePayload::side, ByteBufCodecs.VAR_INT, MachinePayload::breakHome,
			ByteBufCodecs.VAR_INT, MachinePayload::breakThere, ByteBufCodecs.VAR_INT, MachinePayload::beaten, ByteBufCodecs.VAR_INT, MachinePayload::fallen, MachinePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
