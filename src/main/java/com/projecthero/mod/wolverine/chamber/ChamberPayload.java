package com.projecthero.mod.wolverine.chamber;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.2, server &rarr; the player at the chamber: the warning, a run starting (or picking up where it left off at {@code ms}), and its end. */
public record ChamberPayload(Kind kind, BlockPos pos, long seed, int ms, float pool) implements CustomPacketPayload {
	public enum Kind {
		WARN, START, WON, ENDED
	}

	public static final Type<ChamberPayload> TYPE = new Type<>(ProjectHeroMod.id("adamantium_chamber"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ChamberPayload> CODEC = StreamCodec.ofMember((p, buf) -> {
		buf.writeEnum(p.kind);
		buf.writeBlockPos(p.pos);
		buf.writeLong(p.seed);
		buf.writeInt(p.ms);
		buf.writeFloat(p.pool);
	}, buf -> new ChamberPayload(buf.readEnum(Kind.class), buf.readBlockPos(), buf.readLong(), buf.readInt(), buf.readFloat()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
