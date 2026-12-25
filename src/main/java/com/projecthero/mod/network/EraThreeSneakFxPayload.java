package com.projecthero.mod.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: server -&gt; clients, "draw this part of a Sentry Age suit's Sneak+C move" (kinds and what {@code a}, {@code b} and {@code ticks}
 * mean for each: {@code ironman.ability.era3.sneakc.EraThreeSneakC}). Looks only; every hit is settled on the server.
 */
public record EraThreeSneakFxPayload(int kind, int owner, int target, Vec3 a, Vec3 b, int ticks) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<EraThreeSneakFxPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "era_three_sneak_fx"));

	public static final StreamCodec<RegistryFriendlyByteBuf, EraThreeSneakFxPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeVarInt(p.kind);
		buf.writeInt(p.owner);
		buf.writeInt(p.target);
		buf.writeVec3(p.a);
		buf.writeVec3(p.b);
		buf.writeVarInt(p.ticks);
	}, buf -> new EraThreeSneakFxPayload(buf.readVarInt(), buf.readInt(), buf.readInt(), buf.readVec3(), buf.readVec3(), buf.readVarInt()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
