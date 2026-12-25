package com.projecthero.mod.hammer;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: where the owner's weapon is while it is far off or waits outside, for the small icon and arrow
 * ({@code client/thor/WeaponFlightHud}). Only ever sent to that owner. {@code state}: 0 = gone, 1 = on its way, 2 = waiting for a way in.
 */
public record WeaponFlightPayload(boolean axe, int state, double x, double y, double z) implements CustomPacketPayload {
	/** Nearer than this, and not waiting, there is no sign. */
	static final double FAR = 48;

	public static final CustomPacketPayload.Type<WeaponFlightPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("weapon_flight"));
	public static final StreamCodec<RegistryFriendlyByteBuf, WeaponFlightPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeBoolean(p.axe);
		buf.writeByte(p.state);
		buf.writeDouble(p.x);
		buf.writeDouble(p.y);
		buf.writeDouble(p.z);
	}, buf -> new WeaponFlightPayload(buf.readBoolean(), buf.readByte(), buf.readDouble(), buf.readDouble(), buf.readDouble()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	static void show(ServerPlayer owner, ThorWeapon weapon, Vec3 at, boolean waiting) {
		send(owner, new WeaponFlightPayload(weapon == ThorWeapon.STORMBREAKER, waiting ? 2 : 1, at.x, at.y, at.z));
	}

	static void clear(ServerPlayer owner) {
		send(owner, new WeaponFlightPayload(false, 0, 0, 0, 0));
	}

	private static void send(ServerPlayer owner, WeaponFlightPayload p) {
		if (!owner.hasDisconnected() && ServerPlayNetworking.canSend(owner, TYPE)) {
			ServerPlayNetworking.send(owner, p);
		}
	}
}
