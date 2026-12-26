package com.projecthero.mod.wolverine.chamber;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.2, client &rarr; server: "begin" on the warning ({@code begin}), or the minigame's report: how far the player's screen is
 * ({@code ms}) and the keys pressed since the last one, as time / lane pairs. The server plays them into its own copy.
 */
public record ChamberInputPayload(boolean begin, BlockPos pos, int ms, int[] presses) implements CustomPacketPayload {
	public static final Type<ChamberInputPayload> TYPE = new Type<>(ProjectHeroMod.id("adamantium_chamber_input"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ChamberInputPayload> CODEC = StreamCodec.ofMember((p, buf) -> {
		buf.writeBoolean(p.begin);
		buf.writeBlockPos(p.pos);
		buf.writeInt(p.ms);
		buf.writeVarIntArray(p.presses.length <= 256 ? p.presses : java.util.Arrays.copyOf(p.presses, 256)); // no more than is read back
	}, buf -> new ChamberInputPayload(buf.readBoolean(), buf.readBlockPos(), buf.readInt(), buf.readVarIntArray(256)));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
