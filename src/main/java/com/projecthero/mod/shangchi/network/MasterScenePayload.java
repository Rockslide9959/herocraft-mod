package com.projecthero.mod.shangchi.network;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: a cutscene of the Temple Master's fight begins (or, with 0, stops).
 * @param middle the scene's own middle, {@code turn} which way its north is
 * @param extra  what that scene needs to know (which pieces still float)
 * @param seen   this player may skip it
 */
public record MasterScenePayload(int scene, int master, Vec3 middle, float turn, int extra, boolean seen, List<Integer> fighters) implements CustomPacketPayload {
	public static final Type<MasterScenePayload> TYPE = new Type<>(ProjectHeroMod.id("temple_master_scene"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MasterScenePayload> CODEC = StreamCodec.of((b, p) -> {
		b.writeVarInt(p.scene);
		b.writeVarInt(p.master);
		b.writeVec3(p.middle);
		b.writeFloat(p.turn);
		b.writeVarInt(p.extra);
		b.writeBoolean(p.seen);
		ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(64)).encode(b, p.fighters);
	}, b -> new MasterScenePayload(b.readVarInt(), b.readVarInt(), b.readVec3(), b.readFloat(), b.readVarInt(), b.readBoolean(),
			new ArrayList<>(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(64)).decode(b))));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
