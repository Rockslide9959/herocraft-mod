package com.projecthero.mod.cinematic;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.5, server -> client: cutscene {@code scene} ({@link CinematicScript#id}; empty = it stopped) of the player with entity id
 * {@code owner} plays, anchored at ({@code x, y, z}) facing {@code yaw}, already {@code elapsed} ticks in. The owner's own client
 * takes the camera; everyone else only sees the scene's effects in the world. {@code focus} is a second point the scene uses (the
 * beacon, the fallen boss), {@code extra} a free number, {@code ids} entity ids it follows (the ritual's helpers).
 */
public record CinematicPayload(String scene, int owner, double x, double y, double z, float yaw, int elapsed, double fx, double fy, double fz,
		float extra, int[] ids) implements CustomPacketPayload {
	public static final Type<CinematicPayload> TYPE = new Type<>(ProjectHeroMod.id("cinematic"));

	public static final StreamCodec<RegistryFriendlyByteBuf, CinematicPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeUtf(p.scene, 64);
		buf.writeVarInt(p.owner);
		buf.writeDouble(p.x);
		buf.writeDouble(p.y);
		buf.writeDouble(p.z);
		buf.writeFloat(p.yaw);
		buf.writeVarInt(p.elapsed);
		buf.writeDouble(p.fx);
		buf.writeDouble(p.fy);
		buf.writeDouble(p.fz);
		buf.writeFloat(p.extra);
		int count = Math.min(p.ids.length, 64); // no more than is read back
		buf.writeVarInt(count);
		for (int id : java.util.Arrays.copyOf(p.ids, count)) {
			buf.writeVarInt(id);
		}
	}, buf -> {
		String scene = buf.readUtf(64);
		int owner = buf.readVarInt();
		double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble();
		float yaw = buf.readFloat();
		int elapsed = buf.readVarInt();
		double fx = buf.readDouble(), fy = buf.readDouble(), fz = buf.readDouble();
		float extra = buf.readFloat();
		int n = Math.min(64, buf.readVarInt());
		int[] ids = new int[n];
		for (int i = 0; i < n; i++) {
			ids[i] = buf.readVarInt();
		}
		return new CinematicPayload(scene, owner, x, y, z, yaw, elapsed, fx, fy, fz, extra, ids);
	});

	public static CinematicPayload stop(int owner) {
		return new CinematicPayload("", owner, 0, 0, 0, 0f, 0, 0, 0, 0, 0f, new int[0]);
	}

	public boolean stops() {
		return scene.isEmpty();
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
