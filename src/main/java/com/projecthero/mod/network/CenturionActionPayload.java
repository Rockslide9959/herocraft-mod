package com.projecthero.mod.network;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.17.7 (user) client -&gt; server gestures of the Mk VII Silver Centurion ({@code ironman.ability.era1.EraOneMk7Moves}): the
 * Afterburner (two sprint-key presses while sprint-flying) and the use key (right-click) going down / up while a weapon module is
 * out (Blade Whirl, the Energy Shield's block / bash, the Tractor Beam's grab / throw). Everything is re-validated server-side.
 */
public record CenturionActionPayload(Action action) implements CustomPacketPayload {
	public enum Action {
		AFTERBURNER,
		USE_DOWN,
		USE_UP
	}

	public static final CustomPacketPayload.Type<CenturionActionPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "centurion_action"));

	public static final StreamCodec<RegistryFriendlyByteBuf, CenturionActionPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.idMapper(i -> Action.values()[i], Action::ordinal), CenturionActionPayload::action,
			CenturionActionPayload::new);

	private static boolean registered;

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	/** Mod init: the payload type and its server receiver (called from {@code IronManEraOne.initialize}). */
	public static void registerServer() {
		if (registered) {
			return;
		}
		registered = true;
		PayloadTypeRegistry.playC2S().register(TYPE, CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> {
			switch (payload.action()) {
				case AFTERBURNER -> com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.requestAfterburner(context.player());
				case USE_DOWN -> com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.useKey(context.player(), true);
				case USE_UP -> com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.useKey(context.player(), false);
			}
		});
	}
}
