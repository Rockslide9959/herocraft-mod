package com.projecthero.mod.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 Mk VII round (user: "give the Pulse Bolt real VFX"): server -&gt; client, one step of a Mk VII Pulse Bolt in flight (the bolt
 * itself is a virtual projectile in {@code EraOneMk7Moves}; nothing is resolved here). Sent every tick a bolt moves to the players
 * near it; the client ({@code client.ironman.IronManPulseBoltClient}) draws the glowing violet-white plasma orb, its ribbon trail and
 * light flicker between steps, and the impact burst / ring.
 *
 * @param id     the bolt's id (per server session), to join the steps of one bolt
 * @param pos    where it is now (or where it hit, for an impact)
 * @param power  0..1: how hot it is -- the damage it would deal now over the Pulse Bolt's max (the orb grows with it; an impact
 *               ring is scaled by it)
 * @param phase  {@link #FLYING}, {@link #IMPACT} (hit something: burst + ring) or {@link #FIZZLE} (wall / out of range: small pop)
 */
public record PulseBoltPayload(int id, Vec3 pos, float power, int phase) implements CustomPacketPayload {
	public static final int FLYING = 0;
	public static final int IMPACT = 1;
	public static final int FIZZLE = 2;

	public static final CustomPacketPayload.Type<PulseBoltPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "pulse_bolt"));

	private static final StreamCodec<RegistryFriendlyByteBuf, Vec3> VEC3 = StreamCodec.composite(
			ByteBufCodecs.DOUBLE, Vec3::x,
			ByteBufCodecs.DOUBLE, Vec3::y,
			ByteBufCodecs.DOUBLE, Vec3::z,
			Vec3::new);

	public static final StreamCodec<RegistryFriendlyByteBuf, PulseBoltPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, PulseBoltPayload::id,
			VEC3, PulseBoltPayload::pos,
			ByteBufCodecs.FLOAT, PulseBoltPayload::power,
			ByteBufCodecs.VAR_INT, PulseBoltPayload::phase,
			PulseBoltPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
