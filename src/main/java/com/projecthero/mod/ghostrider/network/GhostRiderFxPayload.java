package com.projecthero.mod.ghostrider.network;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Server to every client near it (v0.18.11): a one-off Ghost Rider effect at a spot. {@code size} is its radius or reach. */
public record GhostRiderFxPayload(int kind, double x, double y, double z, float yaw, float size) implements CustomPacketPayload {
	/** The ground split open by a chain slam. */
	public static final int CRACK = 0;
	/** A ring of fire running out over the ground. */
	public static final int RING = 1;
	/** Added to either while his fire burns blue. */
	public static final int BLUE = 2;

	public static int crack(ServerPlayer rider) {
		return CRACK + (com.projecthero.mod.ghostrider.GhostRider.blue(rider) ? BLUE : 0);
	}

	public static int ring(ServerPlayer rider) {
		return RING + (com.projecthero.mod.ghostrider.GhostRider.blue(rider) ? BLUE : 0);
	}

	public static final CustomPacketPayload.Type<GhostRiderFxPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "ghost_rider_fx"));

	public static final StreamCodec<RegistryFriendlyByteBuf, GhostRiderFxPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, GhostRiderFxPayload::kind,
			ByteBufCodecs.DOUBLE, GhostRiderFxPayload::x,
			ByteBufCodecs.DOUBLE, GhostRiderFxPayload::y,
			ByteBufCodecs.DOUBLE, GhostRiderFxPayload::z,
			ByteBufCodecs.FLOAT, GhostRiderFxPayload::yaw,
			ByteBufCodecs.FLOAT, GhostRiderFxPayload::size,
			GhostRiderFxPayload::new);

	public static void send(ServerLevel level, int kind, Vec3 at, float yaw, double size) {
		GhostRiderFxPayload payload = new GhostRiderFxPayload(kind, at.x, at.y, at.z, yaw, (float) size);
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(at) < 64 * 64) {
				ServerPlayNetworking.send(p, payload);
			}
		}
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
