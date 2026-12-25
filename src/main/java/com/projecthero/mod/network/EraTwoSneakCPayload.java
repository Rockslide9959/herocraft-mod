package com.projecthero.mod.network;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 server -&gt; client: a beat of the Mk VI-IX Sneak+C attacks to draw ({@code client.ironman.EraTwoSneakCFx}). Looks only. */
public record EraTwoSneakCPayload(int kind, int playerId, Vec3 a, Vec3 b, int data) implements CustomPacketPayload {
	/** The wearer's running effect is called off. */
	public static final int STOP = 0;
	/** Mk VI: a = where they pop, b = (yaw, ground height, 0). */
	public static final int FLARES = 1;
	/** Mk VI: a shot at {@code a} is thrown off. */
	public static final int DECOYED = 2;
	/** Mk VII: a = the clump. */
	public static final int MAGNET = 3;
	public static final int CRUSH = 4;
	/** Mk VIII: a = the ground it tears out of, data = the block. */
	public static final int RIP = 5;
	/** Mk VIII: a = from, b = blocks a tick. */
	public static final int HURL = 6;
	/** Mk VIII: a = where it broke, b = its way. */
	public static final int SHATTER = 7;
	/** Mk IX: a = the ground. */
	public static final int CRACK = 8;
	/** Mk IX: the crack is under a target that walks: a = where it is now. */
	public static final int CRACK_MOVE = 9;
	public static final int ERUPT = 10;

	public static final Type<EraTwoSneakCPayload> TYPE = new Type<>(ProjectHeroMod.id("era_two_sneak_c"));

	private static final StreamCodec<RegistryFriendlyByteBuf, Vec3> VEC3 = StreamCodec.composite(ByteBufCodecs.DOUBLE, Vec3::x,
			ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);

	public static final StreamCodec<RegistryFriendlyByteBuf, EraTwoSneakCPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, EraTwoSneakCPayload::kind, ByteBufCodecs.VAR_INT, EraTwoSneakCPayload::playerId,
			VEC3, EraTwoSneakCPayload::a, VEC3, EraTwoSneakCPayload::b, ByteBufCodecs.VAR_INT, EraTwoSneakCPayload::data,
			EraTwoSneakCPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public static void register() {
		PayloadTypeRegistry.playS2C().register(TYPE, CODEC);
	}
}
