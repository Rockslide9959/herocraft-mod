package com.projecthero.mod.arthur.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.5: client to server Arthur Pendragon requests that are not ability slots: H (into the form / out of it) and the left-click
 * Knight's Combo (sent instead of a vanilla attack while he holds Excalibur in the form). v0.18.7: N, the Arthur uniform on / off.
 */
public record ArthurActionPayload(Action action) implements CustomPacketPayload {
	public enum Action {
		TOGGLE_FORM,
		COMBO,
		/** v0.18.7: N -- the Arthur uniform on / off (looks and the armour rule only; never refused by power suppression). */
		TOGGLE_UNIFORM
	}

	public static final CustomPacketPayload.Type<ArthurActionPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "arthur_action"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ArthurActionPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.map(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal),
			ArthurActionPayload::action,
			ArthurActionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
