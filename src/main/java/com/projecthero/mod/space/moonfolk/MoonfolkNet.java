package com.projecthero.mod.space.moonfolk;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** v0.18.2: the Moon quest's packets; each goes to the one player it is about. */
public final class MoonfolkNet {
	private MoonfolkNet() {
	}

	/**
	 * Where the player stands with the Moonfolk.
	 *
	 * @param elder  the Elder's entity id to open their screen with, 0 = only the tracker changed
	 * @param inside in a village now (the tracker shows)
	 * @param given  the quest items the Elder has ({@link MoonfolkQuest#ITEMS}, one bit each)
	 * @param have   the quest items the player carries, the same way
	 * @param flags  {@link #HORN}, {@link #BEATEN}, {@link #LOST_HORN}, {@link #SEARCHING}
	 */
	public record Info(int elder, boolean inside, int trust, int given, int have, int flags) implements CustomPacketPayload {
		public static final int HORN = 1, BEATEN = 2, LOST_HORN = 4, SEARCHING = 8;
		public static final Info NONE = new Info(0, false, 0, 0, 0, 0);
		public static final Type<Info> TYPE = new Type<>(ProjectHeroMod.id("moonfolk_info"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Info> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Info::elder, ByteBufCodecs.BOOL,
				Info::inside, ByteBufCodecs.VAR_INT, Info::trust, ByteBufCodecs.VAR_INT, Info::given, ByteBufCodecs.VAR_INT, Info::have, ByteBufCodecs.VAR_INT,
				Info::flags, Info::new);

		public boolean is(int flag) {
			return (flags & flag) != 0;
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** A button on the Elder's screen. */
	public record Action(int elder, int action) implements CustomPacketPayload {
		public static final int HAND_OVER = 1, MAP = 2, HORN = 3;
		public static final Type<Action> TYPE = new Type<>(ProjectHeroMod.id("moonfolk_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Action::elder,
				ByteBufCodecs.VAR_INT, Action::action, Action::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	static void initialize() {
		PayloadTypeRegistry.playS2C().register(Info.TYPE, Info.CODEC);
		PayloadTypeRegistry.playC2S().register(Action.TYPE, Action.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Action.TYPE, (a, ctx) -> MoonfolkQuest.act(ctx.player(), a.elder(), a.action()));
	}

	static void send(ServerPlayer p, Info info) {
		if (p.connection != null && ServerPlayNetworking.canSend(p, Info.TYPE)) {
			ServerPlayNetworking.send(p, info);
		}
	}
}
