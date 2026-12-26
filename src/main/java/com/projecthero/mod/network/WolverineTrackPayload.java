package com.projecthero.mod.network;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2, server &rarr; the tracking Wolverine only: the scent trail he follows ({@code ticks} left, the target's name, the points on the
 * ground from him to it). No points = the trail is gone.
 */
public record WolverineTrackPayload(int ticks, String name, List<Vec3> points) implements CustomPacketPayload {
	public static final WolverineTrackPayload NONE = new WolverineTrackPayload(0, "", List.of());
	public static final CustomPacketPayload.Type<WolverineTrackPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "wolverine_track"));
	public static final StreamCodec<RegistryFriendlyByteBuf, WolverineTrackPayload> CODEC = StreamCodec.ofMember(WolverineTrackPayload::write, WolverineTrackPayload::read);

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(ticks);
		buf.writeUtf(name, 256);
		int count = Math.min(points.size(), 512); // no more than is read back
		buf.writeVarInt(count);
		for (Vec3 p : points.stream().limit(count).toList()) {
			buf.writeVec3(p);
		}
	}

	private static WolverineTrackPayload read(RegistryFriendlyByteBuf buf) {
		int ticks = buf.readVarInt();
		String name = buf.readUtf(256);
		int n = Math.min(512, buf.readVarInt());
		List<Vec3> points = new ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			points.add(buf.readVec3());
		}
		return new WolverineTrackPayload(ticks, name, points);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
