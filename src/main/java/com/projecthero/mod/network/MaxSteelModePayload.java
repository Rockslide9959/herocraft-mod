package com.projecthero.mod.network;

import com.projecthero.mod.ProjectHeroMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.17.7 Max Steel revamp: client &rarr; server from the hold-V Turbo Mode wheel. {@code mode} is a
 * {@link com.projecthero.mod.maxsteel.MaxSteelMode} ordinal to switch to, or {@link #WHEEL_OPENED} -- V was held long enough
 * to open the wheel, so the pending V press must not fire the mode's tap-V utility. The server re-validates everything.
 */
public record MaxSteelModePayload(int mode) implements CustomPacketPayload {
	public static final int WHEEL_OPENED = -1;

	public static final CustomPacketPayload.Type<MaxSteelModePayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "max_steel_mode"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MaxSteelModePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, MaxSteelModePayload::mode, MaxSteelModePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
