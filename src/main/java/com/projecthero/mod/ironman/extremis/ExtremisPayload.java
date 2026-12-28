package com.projecthero.mod.ironman.extremis;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.11 Client &rarr; server: {@link #JUMP}, Space again in the air, or {@link #COLOUR}, the inner suit's colour from the Extremis tab. Checked again there. */
public record ExtremisPayload(int action, int value) implements CustomPacketPayload {
	public static final int JUMP = 0, COLOUR = 1;

	public static final CustomPacketPayload.Type<ExtremisPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("extremis"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ExtremisPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ExtremisPayload::action,
			ByteBufCodecs.INT, ExtremisPayload::value, ExtremisPayload::new);

	static void initialize() {
		PayloadTypeRegistry.playC2S().register(TYPE, CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TYPE, (o, context) -> {
			if (o.action() == JUMP) {
				Undersheath.airJump(context.player());
			} else if (o.action() == COLOUR) {
				Undersheath.paint(context.player(), o.value());
			}
		});
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
