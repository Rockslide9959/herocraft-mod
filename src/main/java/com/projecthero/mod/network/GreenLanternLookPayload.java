package com.projecthero.mod.network;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.greenlantern.GreenLanternLook;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.11: client to server, Apply on the Lantern suit screen's Customize tab -- the whole look at once, so the suit re-forms once.
 * The server checks the power and brings every number back to a real choice ({@code GreenLanternSuit#applyLook}).
 */
public record GreenLanternLookPayload(GreenLanternLook look) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<GreenLanternLookPayload> TYPE =
			new CustomPacketPayload.Type<>(ProjectHeroMod.id("green_lantern_look"));
	public static final StreamCodec<RegistryFriendlyByteBuf, GreenLanternLookPayload> CODEC = StreamCodec.of(
			(buf, p) -> GreenLanternLook.STREAM_CODEC.encode(buf, p.look), buf -> new GreenLanternLookPayload(GreenLanternLook.STREAM_CODEC.decode(buf)));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
