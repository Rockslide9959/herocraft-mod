package com.projecthero.mod.saiyan.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.5, server -> the ape's own client: the fight for control. {@code surgeAge} ticks into the current surge (-1: none), {@code lost}
 * the beast has the body (a rampage until the ape's time is up), {@code target} the entity it is hunting (-1: none), {@code active}
 * false once the ape is over (the HUD clears).
 * <p>v0.18.7 Chain Break: {@code chain} chains broken so far (0..{@code CHAINS}), {@code strain} 0..100 on the one being pulled,
 * {@code side} the arm that pulled last (0 left, 1 right, -1 none yet), {@code lock} 0 calm / 1 warning / 2 red, {@code lockAge}
 * ticks into that lock phase.
 */
public record ApeControlPayload(boolean active, int surgeAge, boolean lost, int target, int chain, float strain, int side, int lock, int lockAge)
		implements CustomPacketPayload {
	public static final Type<ApeControlPayload> TYPE = new Type<>(ProjectHeroMod.id("saiyan_ape_control"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ApeControlPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeBoolean(p.active);
		buf.writeVarInt(p.surgeAge + 1);
		buf.writeBoolean(p.lost);
		buf.writeVarInt(p.target + 1);
		buf.writeVarInt(p.chain);
		buf.writeFloat(p.strain);
		buf.writeVarInt(p.side + 1);
		buf.writeVarInt(p.lock);
		buf.writeVarInt(p.lockAge);
	}, buf -> new ApeControlPayload(buf.readBoolean(), buf.readVarInt() - 1, buf.readBoolean(), buf.readVarInt() - 1, buf.readVarInt(), buf.readFloat(),
			buf.readVarInt() - 1, buf.readVarInt(), buf.readVarInt()));

	public static ApeControlPayload off() {
		return new ApeControlPayload(false, -1, false, -1, 0, 0f, -1, 0, 0);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
