package com.projecthero.mod.incursion.hold;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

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
		PayloadTypeRegistry.playC2S().register(Act.TYPE, Act.CODEC);
		PayloadTypeRegistry.playC2S().register(Answer.TYPE, Answer.CODEC);
	}
}
