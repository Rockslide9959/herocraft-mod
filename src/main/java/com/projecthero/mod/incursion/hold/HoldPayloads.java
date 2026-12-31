package com.projecthero.mod.incursion.hold;

import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: what travels while somebody holds up the other Earth. */
public final class HoldPayloads {
	public static final int OFF = 0, ON = 1, THROWN = 2;

	/** To the one who holds: whether they do, the seed of the notes, how much strength is left, how long they must rest (ticks). */
	public record State(int state, long seed, float strength, int rest) implements CustomPacketPayload {
		public static final Type<State> TYPE = new Type<>(ProjectHeroMod.id("incursion_hold"));
		static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, State::state, ByteBufCodecs.VAR_LONG, State::seed,
				ByteBufCodecs.FLOAT, State::strength, ByteBufCodecs.VAR_INT, State::rest, State::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** To everybody: the ground overhead shakes. */
	public record Shake(float much) implements CustomPacketPayload {
		public static final Type<Shake> TYPE = new Type<>(ProjectHeroMod.id("incursion_hold_shake"));
		static final StreamCodec<RegistryFriendlyByteBuf, Shake> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Shake::much, Shake::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * To everybody in his world, however far off: Shang-Chi's rings are up against the other Earth, or come down again.
	 *
	 * @param at    where he stands
	 * @param since the game time he began at
	 * @param push  how hard it pushes back, 0 to 1
	 */
	public record Sky(UUID who, boolean up, Vec3 at, float yaw, int colour, long since, float push, float losing) implements CustomPacketPayload {
		public static final Type<Sky> TYPE = new Type<>(ProjectHeroMod.id("incursion_hold_rings"));
		static final StreamCodec<RegistryFriendlyByteBuf, Sky> CODEC = StreamCodec.of((b, s) -> {
			b.writeUUID(s.who);
			b.writeBoolean(s.up);
			b.writeVec3(s.at);
			b.writeFloat(s.yaw);
			b.writeInt(s.colour);
			b.writeVarLong(s.since);
			b.writeFloat(s.push);
			b.writeFloat(s.losing);
		}, b -> new Sky(b.readUUID(), b.readBoolean(), b.readVec3(), b.readFloat(), b.readInt(), b.readVarLong(), b.readFloat(), b.readFloat()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** From the player: begin, or let go. */
	public record Act(boolean begin) implements CustomPacketPayload {
		public static final Type<Act> TYPE = new Type<>(ProjectHeroMod.id("incursion_hold_act"));
		static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Act::begin, Act::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** From the player: what became of note {@code index} ({@link Hold#MISS} and so on). */
	public record Answer(int index, int result) implements CustomPacketPayload {
		public static final Type<Answer> TYPE = new Type<>(ProjectHeroMod.id("incursion_hold_note"));
		static final StreamCodec<RegistryFriendlyByteBuf, Answer> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Answer::index, ByteBufCodecs.VAR_INT, Answer::result, Answer::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private HoldPayloads() {
	}

	static void register() {
		PayloadTypeRegistry.playS2C().register(State.TYPE, State.CODEC);
		PayloadTypeRegistry.playS2C().register(Shake.TYPE, Shake.CODEC);
		PayloadTypeRegistry.playS2C().register(Sky.TYPE, Sky.CODEC);
		PayloadTypeRegistry.playC2S().register(Act.TYPE, Act.CODEC);
		PayloadTypeRegistry.playC2S().register(Answer.TYPE, Answer.CODEC);
	}
}
