package com.projecthero.mod.network;

import com.projecthero.mod.ProjectHeroMod;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.2, server to one player when it changes (and every 5 s): is their armour locked by a transformation
 * ({@link com.projecthero.mod.armor.TransformArmourLock}). The client uses it so its own guess of an armour click or right-click agrees
 * with the server.
 */
public record ArmourLockPayload(boolean locked) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ArmourLockPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("armour_lock"));

	public static final StreamCodec<ByteBuf, ArmourLockPayload> CODEC = ByteBufCodecs.BOOL.map(ArmourLockPayload::new, ArmourLockPayload::locked);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
