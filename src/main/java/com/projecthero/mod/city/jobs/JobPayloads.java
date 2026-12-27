package com.projecthero.mod.city.jobs;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.18.11 City v2 part 5: what goes over the network for the Job Board and a shift. */
public final class JobPayloads {
	private JobPayloads() {
	}

	/** Server to whoever stands at a Job Board: everything on it. {@code open} brings the screen up. */
	public record Board(boolean open, CompoundTag data) implements CustomPacketPayload {
		public static final Type<Board> TYPE = new Type<>(ProjectHeroMod.id("job_board"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Board> CODEC = StreamCodec.composite(
				ByteBufCodecs.BOOL, Board::open,
				ByteBufCodecs.TRUSTED_COMPOUND_TAG, Board::data,
				Board::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client to server, from the open board. */
	public record Action(int what, int job, int rank) implements CustomPacketPayload {
		public static final int CLOSE = 0, START = 1, STOP = 2, BUY = 3;
		public static final Type<Action> TYPE = new Type<>(ProjectHeroMod.id("job_board_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Action::what,
				ByteBufCodecs.VAR_INT, Action::job,
				ByteBufCodecs.VAR_INT, Action::rank,
				Action::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Something to go to. */
	public record Mark(BlockPos pos, Component label) {
	}

	/** The shift a player is on, twice a second; {@code job} -1 when it is over. */
	public record OnShift(int job, int rank, int seconds, int done, int earned, Component text, Component where, List<Mark> marks) implements CustomPacketPayload {
		public static final OnShift OVER = new OnShift(-1, 0, 0, 0, 0, Component.empty(), Component.empty(), List.of());
		public static final Type<OnShift> TYPE = new Type<>(ProjectHeroMod.id("city_shift"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OnShift> CODEC = StreamCodec.of((b, p) -> {
			b.writeVarInt(p.job + 1);
			b.writeVarInt(p.rank);
			b.writeVarInt(p.seconds);
			b.writeVarInt(p.done);
			b.writeVarInt(p.earned);
			ComponentSerialization.TRUSTED_STREAM_CODEC.encode(b, p.text);
			ComponentSerialization.TRUSTED_STREAM_CODEC.encode(b, p.where);
			b.writeVarInt(p.marks.size());
			for (Mark m : p.marks) {
				b.writeBlockPos(m.pos);
				ComponentSerialization.TRUSTED_STREAM_CODEC.encode(b, m.label);
			}
		}, b -> {
			int job = b.readVarInt() - 1;
			int rank = b.readVarInt();
			int seconds = b.readVarInt();
			int done = b.readVarInt();
			int earned = b.readVarInt();
			Component text = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(b);
			Component where = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(b);
			List<Mark> marks = new ArrayList<>();
			for (int n = b.readVarInt(); n > 0; n--) {
				marks.add(new Mark(b.readBlockPos(), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(b)));
			}
			return new OnShift(job, rank, seconds, done, earned, text, where, marks);
		});

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
