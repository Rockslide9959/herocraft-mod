package com.projecthero.mod.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client &rarr; server (v0.18.3): a suit picked on Thor's N screen -- {@code suit} is a {@link com.projecthero.mod.thorarmor.ThorSuit}
 * ordinal. Re-validated in {@link com.projecthero.mod.thorarmor.ThorSuit#handleRequest}.
 */
public record ThorSuitPayload(int suit) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ThorSuitPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "thor_suit"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ThorSuitPayload> CODEC = StreamCodec.of(
			(buf, p) -> buf.writeByte(p.suit),
			buf -> new ThorSuitPayload(buf.readByte()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
