package com.projecthero.mod.spin.quest;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: the Steel Ball Run's packets. Everything goes to the one player it is about. */
public final class QuestNet {
	private QuestNet() {
	}

	/** The quest screen's numbers; {@code open} = the ticket was used, show the screen. */
	public record Info(boolean open, int stage, int distance, int biomes, int fences, int kills, int perfects, String horse, boolean racing,
			boolean hasSpin) implements CustomPacketPayload {
		public static final Type<Info> TYPE = new Type<>(ProjectHeroMod.id("spin_quest_info"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Info> CODEC = StreamCodec.of((b, p) -> {
			b.writeBoolean(p.open);
			b.writeVarInt(p.stage);
			b.writeVarInt(p.distance);
			b.writeVarInt(p.biomes);
			b.writeVarInt(p.fences);
			b.writeVarInt(p.kills);
			b.writeVarInt(p.perfects);
			b.writeUtf(p.horse, 256);
			b.writeBoolean(p.racing);
			b.writeBoolean(p.hasSpin);
		}, b -> new Info(b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
				b.readUtf(256), b.readBoolean(), b.readBoolean()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** The race course: the gates, the start line first. Empty = the race is over. */
	public record Course(List<Vec3> gates) implements CustomPacketPayload {
		public static final Type<Course> TYPE = new Type<>(ProjectHeroMod.id("spin_race_course"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Course> CODEC = StreamCodec.of((b, p) -> {
			int count = Math.min(p.gates.size(), 64); // no more than is read back
			b.writeVarInt(count);
			for (Vec3 v : p.gates.stream().limit(count).toList()) {
				b.writeVec3(v);
			}
		}, b -> {
			int n = Math.min(64, b.readVarInt());
			List<Vec3> l = new ArrayList<>();
			for (int i = 0; i < n; i++) {
				l.add(b.readVec3());
			}
			return new Course(l);
		});

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** The race HUD: the next gate (0 = ride to the start), how far ahead the player is (negative = behind), running or not. */
	public record Standing(int next, int lead, boolean running, int remount) implements CustomPacketPayload {
		public static final Type<Standing> TYPE = new Type<>(ProjectHeroMod.id("spin_race_standing"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Standing> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Standing::next,
				ByteBufCodecs.VAR_INT, Standing::lead, ByteBufCodecs.BOOL, Standing::running, ByteBufCodecs.VAR_INT, Standing::remount, Standing::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** The quest screen's button ({@link #GYRO}), its once-a-second refresh, or giving the race up. */
	public record Action(int action) implements CustomPacketPayload {
		public static final int REFRESH = 0;
		public static final int GYRO = 1;
		public static final int QUIT = 2;
		public static final Type<Action> TYPE = new Type<>(ProjectHeroMod.id("spin_quest_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Action::action, Action::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	static void initialize() {
		PayloadTypeRegistry.playS2C().register(Info.TYPE, Info.CODEC);
		PayloadTypeRegistry.playS2C().register(Course.TYPE, Course.CODEC);
		PayloadTypeRegistry.playS2C().register(Standing.TYPE, Standing.CODEC);
		PayloadTypeRegistry.playC2S().register(Action.TYPE, Action.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Action.TYPE, (payload, context) -> SpinQuest.action(context.player(), payload.action()));
	}

	static void send(ServerPlayer p, CustomPacketPayload payload) {
		try {
			if (ServerPlayNetworking.canSend(p, payload.type())) {
				ServerPlayNetworking.send(p, payload);
			}
		} catch (RuntimeException e) {
			// a gametest mock player has no real connection
		}
	}
}
