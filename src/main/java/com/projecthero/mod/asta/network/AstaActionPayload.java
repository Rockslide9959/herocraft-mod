package com.projecthero.mod.asta.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** v0.18.7 client to server: Asta's H (forms). The moves go through the ability slots. */
public record AstaActionPayload(Action action, int arg) implements CustomPacketPayload {
	public enum Action {
		/** H tapped: the next unlocked form (never Devil Union). */
		NEXT_FORM,
		/** The H wheel: {@code arg} = the form's ordinal. */
		PICK_FORM
	}

	public static final CustomPacketPayload.Type<AstaActionPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "asta_action"));

	public static final StreamCodec<RegistryFriendlyByteBuf, AstaActionPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.map(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal),
			AstaActionPayload::action,
			ByteBufCodecs.VAR_INT,
			AstaActionPayload::arg,
			AstaActionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
