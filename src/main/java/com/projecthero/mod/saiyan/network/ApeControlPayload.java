package com.projecthero.mod.saiyan.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.5, server -> the ape's own client: the fight for control. {@code grip} 0..100 (the Saiyan's hold on the beast),
 * {@code surgeAge} ticks into the current surge (-1: none), {@code lost} the beast has the body (a rampage until the ape's time is
 * up), {@code target} the entity it is hunting (-1: none), {@code active} false once the ape is over (the HUD clears).
 */
public record ApeControlPayload(boolean active, float grip, int surgeAge, boolean lost, int target) implements CustomPacketPayload {
	public static final Type<ApeControlPayload> TYPE = new Type<>(ProjectHeroMod.id("saiyan_ape_control"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ApeControlPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeBoolean(p.active);
		buf.writeFloat(p.grip);
		buf.writeVarInt(p.surgeAge + 1);
		buf.writeBoolean(p.lost);
		buf.writeVarInt(p.target + 1);
	}, buf -> new ApeControlPayload(buf.readBoolean(), buf.readFloat(), buf.readVarInt() - 1, buf.readBoolean(), buf.readVarInt() - 1));

	public static ApeControlPayload off() {
		return new ApeControlPayload(false, 0f, -1, false, -1);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
