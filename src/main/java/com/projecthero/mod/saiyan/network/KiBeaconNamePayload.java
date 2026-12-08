package com.projecthero.mod.saiyan.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The Ki Beacon at {@code pos} and its name. To the client: open the naming screen ({@code fresh}: just placed). To the server: the new name. */
public record KiBeaconNamePayload(BlockPos pos, String name, boolean fresh) implements CustomPacketPayload {
	public static final Type<KiBeaconNamePayload> TYPE = new Type<>(ProjectHeroMod.id("ki_beacon_name"));
	public static final StreamCodec<RegistryFriendlyByteBuf, KiBeaconNamePayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeBlockPos(p.pos);
		buf.writeUtf(p.name, 64);
		buf.writeBoolean(p.fresh);
	}, buf -> new KiBeaconNamePayload(buf.readBlockPos(), buf.readUtf(64), buf.readBoolean()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
