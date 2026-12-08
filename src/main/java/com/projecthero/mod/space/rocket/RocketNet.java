package com.projecthero.mod.space.rocket;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** v0.18.2: the rocket's packets. */
public final class RocketNet {
	private RocketNet() {
	}

	/** Somebody aboard. {@code air}: seconds of air they brought for outside, -1 = never needs any, 0 = none. */
	public record Crew(String name, int air) {
		static final StreamCodec<RegistryFriendlyByteBuf, Crew> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Crew::name, ByteBufCodecs.VAR_INT, Crew::air, Crew::new);
		static final StreamCodec<RegistryFriendlyByteBuf, List<Crew>> LIST = CODEC.apply(ByteBufCodecs.list());
	}

	/** Opens (or refreshes) the flight screen. {@code carried}: the fuel in the player's pockets. */
	public record Info(int rocket, boolean open, boolean pilot, int carried, List<Crew> crew, BlockPos at) implements CustomPacketPayload {
		public static final Type<Info> TYPE = new Type<>(ProjectHeroMod.id("rocket_info"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Info> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Info::rocket, ByteBufCodecs.BOOL, Info::open,
				ByteBufCodecs.BOOL, Info::pilot, ByteBufCodecs.VAR_INT, Info::carried, Crew.LIST, Info::crew, BlockPos.STREAM_CODEC, Info::at, Info::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Where the player's own rockets stand. */
	public record Parked(List<GlobalPos> spots) implements CustomPacketPayload {
		public static final Type<Parked> TYPE = new Type<>(ProjectHeroMod.id("rocket_parked"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Parked> CODEC = StreamCodec.of((b, p) -> b.writeCollection(p.spots, (o, g) -> GlobalPos.STREAM_CODEC.encode(o, g)),
				b -> new Parked(b.readList(o -> GlobalPos.STREAM_CODEC.decode(o))));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record Action(int rocket, int action, int arg) implements CustomPacketPayload {
		public static final int LAUNCH = 0, ABORT = 1, SKIP = 2, REFUEL = 3;
		public static final Type<Action> TYPE = new Type<>(ProjectHeroMod.id("rocket_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Action::rocket, ByteBufCodecs.VAR_INT, Action::action,
				ByteBufCodecs.VAR_INT, Action::arg, Action::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	static void initialize() {
		PayloadTypeRegistry.playS2C().register(Info.TYPE, Info.CODEC);
		PayloadTypeRegistry.playS2C().register(Parked.TYPE, Parked.CODEC);
		PayloadTypeRegistry.playC2S().register(Action.TYPE, Action.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Action.TYPE, (a, ctx) -> {
			// only ever the rocket you are sitting in
			if (ctx.player().getVehicle() instanceof RocketEntity r && r.getId() == a.rocket()) {
				r.act(ctx.player(), a.action(), a.arg());
			}
		});
	}

	static void send(ServerPlayer p, CustomPacketPayload m) {
		if (p.connection != null && ServerPlayNetworking.canSend(p, m.type())) {
			ServerPlayNetworking.send(p, m);
		}
	}
}
