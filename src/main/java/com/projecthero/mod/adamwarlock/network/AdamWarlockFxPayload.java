package com.projecthero.mod.adamwarlock.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Server to client (v0.18.7 Adam Warlock VFX): a one-off effect for {@code client.adamwarlock.AdamWarlockFx} to draw. {@link #BLAST}: a
 * Quantum Blast left {@code from} (his hand) and lands at {@code to}. {@link #PORTAL_PASS}: something went into the portal at
 * {@code from} and came out at {@code to} (both ends shimmer). {@code colour} is the portal pair's / bolt's RGB.
 */
public record AdamWarlockFxPayload(int kind, Vec3 from, Vec3 to, int colour) implements CustomPacketPayload {
	public static final int BLAST = 0;
	public static final int PORTAL_PASS = 1;

	public static final CustomPacketPayload.Type<AdamWarlockFxPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("adam_warlock_fx"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AdamWarlockFxPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeVarInt(p.kind);
		buf.writeVec3(p.from);
		buf.writeVec3(p.to);
		buf.writeInt(p.colour);
	}, buf -> new AdamWarlockFxPayload(buf.readVarInt(), buf.readVec3(), buf.readVec3(), buf.readInt()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
