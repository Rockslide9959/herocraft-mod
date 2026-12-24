package com.projecthero.mod.antman.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.11: the Ant-Man suit's own keys, which are not ability slots (the user assigned them). v0.18.11 round 10: H packs the worn
 * suit into its miniature ({@link Action#SUIT}), N folds the helmet, and C is read on the client (a tap is {@link Action#COMMAND},
 * held it opens the ant wheel whose pick is {@link Action#WHEEL} with the slice in {@code arg}).
 */
public record AntManActionPayload(Action action, int arg) implements CustomPacketPayload {
	public enum Action {
		SUIT, HELMET, COMMAND, WHEEL
	}

	public AntManActionPayload(Action action) {
		this(action, 0);
	}

	public static final CustomPacketPayload.Type<AntManActionPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "antman_action"));

	public static final StreamCodec<RegistryFriendlyByteBuf, AntManActionPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.map(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal),
			AntManActionPayload::action,
			ByteBufCodecs.VAR_INT,
			AntManActionPayload::arg,
			AntManActionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
