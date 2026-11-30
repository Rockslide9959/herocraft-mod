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
 * v0.17.7 round 3 (user) Mk III Oil Slick: server -&gt; client "these are the oil puddles near you" -- the whole list each time
 * (every few ticks while there is oil, and once empty when the last one near you is gone). Purely visual: the client
 * ({@code client.ironman.IronManOilRenderer}) draws each as a glossy black decal on the ground, burning ones on fire. All the
 * slowing / burning / explosions are server-side ({@code EraOneMk3Moves}).
 */
public record IronManOilPayload(List<Puddle> puddles) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<IronManOilPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "iron_man_oil"));

	/** One puddle: a stable id, its centre on the ground, radius, burning, ticks until it dries up. */
	public record Puddle(int id, Vec3 centre, float radius, boolean burning, int ticksLeft) {
	}

	/** Never more than this many in one packet (the closest are sent first by nothing -- the server caps per wearer anyway). */
	public static final int MAX = 384; // round 4: strips are many small puddles (192 per wearer)

	public static final StreamCodec<RegistryFriendlyByteBuf, IronManOilPayload> CODEC = StreamCodec.of((buf, msg) -> {
		int n = Math.min(MAX, msg.puddles().size());
		buf.writeVarInt(n);
		for (int i = 0; i < n; i++) {
			Puddle p = msg.puddles().get(i);
			buf.writeVarInt(p.id());
			buf.writeDouble(p.centre().x);
			buf.writeDouble(p.centre().y);
			buf.writeDouble(p.centre().z);
			buf.writeFloat(p.radius());
			buf.writeBoolean(p.burning());
			buf.writeVarInt(Math.max(0, p.ticksLeft()));
		}
	}, buf -> {
		int n = Math.min(MAX, buf.readVarInt());
		List<Puddle> out = new ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			int id = buf.readVarInt();
			Vec3 c = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
			float r = buf.readFloat();
			boolean burning = buf.readBoolean();
			int left = buf.readVarInt();
			out.add(new Puddle(id, c, r, burning, left));
		}
		return new IronManOilPayload(out);
	});

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
