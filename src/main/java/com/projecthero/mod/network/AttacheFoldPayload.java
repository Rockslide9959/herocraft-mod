package com.projecthero.mod.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.17.7 (user: "if the player presses middle mouse button on any part of the armour while the full armour is in your inventory then it
 * transforms into the suitcase"): client &rarr; server, the player inventory slot ({@code Inventory} index) whose suit piece was
 * middle-clicked. The server re-checks everything ({@code EraOneAttache.foldFromInventory}).
 */
public record AttacheFoldPayload(int slot) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<AttacheFoldPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("attache_fold"));

	public static final StreamCodec<RegistryFriendlyByteBuf, AttacheFoldPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, AttacheFoldPayload::slot,
			AttacheFoldPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
