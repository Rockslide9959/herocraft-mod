package com.projecthero.mod.luffy.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.7 Luffy, server to client: a limb stretches. Sent to the player and everyone tracking him; the client draws the limb long
 * ({@code LuffyLimbs}) for {@code ticks}.
 *
 * @param limb   {@link #RIGHT_ARM}, {@link #LEFT_ARM}, {@link #RIGHT_LEG}, {@link #LEFT_LEG}, {@link #BOTH_ARMS}, {@link #GATLING}
 * @param length blocks from the shoulder / hip to the fist / foot
 * @param girth  how fat the limb is (Gear 3's giant fist, 1 = normal)
 * @param style  bit 1 = curve (Snakeman), bit 2 = fire, bit 4 = lightning, bit 8 = black (Armament / Snakeman arms)
 * @param pitch  the aim's pitch in degrees (so the limb points where he aimed)
 */
public record LuffyFxPayload(int entity, int limb, float length, float girth, int ticks, int style, float pitch) implements CustomPacketPayload {
	public static final int RIGHT_ARM = 0, LEFT_ARM = 1, RIGHT_LEG = 2, LEFT_LEG = 3, BOTH_ARMS = 4, GATLING = 5;
	public static final int CURVE = 1, FIRE = 2, LIGHTNING = 4, BLACK = 8;

	public static final CustomPacketPayload.Type<LuffyFxPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("luffy_fx"));

	public static final StreamCodec<RegistryFriendlyByteBuf, LuffyFxPayload> CODEC = StreamCodec.of((buf, p) -> {
		ByteBufCodecs.VAR_INT.encode(buf, p.entity());
		ByteBufCodecs.VAR_INT.encode(buf, p.limb());
		buf.writeFloat(p.length());
		buf.writeFloat(p.girth());
		ByteBufCodecs.VAR_INT.encode(buf, p.ticks());
		ByteBufCodecs.VAR_INT.encode(buf, p.style());
		buf.writeFloat(p.pitch());
	}, buf -> new LuffyFxPayload(ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), buf.readFloat(), buf.readFloat(),
			ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), buf.readFloat()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
