package com.projecthero.mod.dinocharge.trial;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.2: the Energem Resonance minigame's two packets. */
public final class ResonancePayloads {
	private ResonancePayloads() {
	}

	/** Server to client: open the Resonance screen for the altar at {@code pos} (its Energem's colour, 0xRRGGBB). */
	public record Open(BlockPos pos, int color) implements CustomPacketPayload {
		public static final Type<Open> TYPE = new Type<>(ProjectHeroMod.id("energem_resonance_open"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Open> CODEC = StreamCodec.composite(
				BlockPos.STREAM_CODEC, Open::pos,
				ByteBufCodecs.INT, Open::color,
				Open::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client to server: the minigame ended -- won, or {@code failedRuns} runs lost (3 = the Energem goes dark). */
	public record Result(BlockPos pos, boolean success, int failedRuns) implements CustomPacketPayload {
		public static final Type<Result> TYPE = new Type<>(ProjectHeroMod.id("energem_resonance_result"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Result> CODEC = StreamCodec.composite(
				BlockPos.STREAM_CODEC, Result::pos,
				ByteBufCodecs.BOOL, Result::success,
				ByteBufCodecs.VAR_INT, Result::failedRuns,
				Result::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
