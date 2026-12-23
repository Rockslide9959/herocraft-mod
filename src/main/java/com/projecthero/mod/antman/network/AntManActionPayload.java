package com.projecthero.mod.antman.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.11: the Ant-Man suit's own keys, which are not ability slots (the user assigned them): H shrinks / unshrinks, Shift+H
 * grows to Giant-Man / back, N folds the helmet into the collar / puts it back on.
 */
public record AntManActionPayload(Action action) implements CustomPacketPayload {
	public enum Action {
		SHRINK, GIANT, HELMET
	}

	public static final CustomPacketPayload.Type<AntManActionPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "antman_action"));

	public static final StreamCodec<RegistryFriendlyByteBuf, AntManActionPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.map(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal),
			AntManActionPayload::action,
			AntManActionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
