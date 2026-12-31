package com.projecthero.mod.city.metro;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What the metro's client and server tell each other. */
public final class MetroPayloads {
	private MetroPayloads() {
	}

	/** Player to server: my place in the train's cabin now, or that I sit down, or step out of the door. */
	public record Walk(int train, float a, float s, int pose) implements CustomPacketPayload {
		public static final int STAND = 0;
		public static final int SIT = 1;
		public static final int OUT = 2;
		public static final Type<Walk> TYPE = new Type<>(ProjectHeroMod.id("metro_walk"));
		public static final StreamCodec<FriendlyByteBuf, Walk> CODEC = StreamCodec.of((b, p) -> {
			b.writeVarInt(p.train);
			b.writeFloat(p.a);
			b.writeFloat(p.s);
			b.writeByte(p.pose);
		}, b -> new Walk(b.readVarInt(), b.readFloat(), b.readFloat(), b.readByte()));

		@Override
		public Type<Walk> type() {
			return TYPE;
		}
	}

	/** Player to server: this many tickets, please. */
	public record Buy(BlockPos machine, int count) implements CustomPacketPayload {
		public static final Type<Buy> TYPE = new Type<>(ProjectHeroMod.id("metro_buy"));
		public static final StreamCodec<FriendlyByteBuf, Buy> CODEC = StreamCodec.of((b, p) -> {
			b.writeBlockPos(p.machine);
			b.writeVarInt(p.count);
		}, b -> new Buy(b.readBlockPos(), b.readVarInt()));

		@Override
		public Type<Buy> type() {
			return TYPE;
		}
	}

	/** One train's next call: where it goes to, in how many ticks it comes (0: it is here), from which side of the platform. */
	public record Call(int end, int next, int ticks, int side, boolean held) {
	}

	/** One station near the player: the middle of it at walking height, which stop of which line, and the trains coming. */
	public record Stop(BlockPos middle, int line, int stop, List<Call> calls) {
	}

	/** Server to player, once a second near a station: the lines (names of their stops) and the stations around. */
	public record Info(List<List<String>> lines, List<Stop> stops) implements CustomPacketPayload {
		public static final Type<Info> TYPE = new Type<>(ProjectHeroMod.id("metro_info"));
		public static final StreamCodec<FriendlyByteBuf, Info> CODEC = StreamCodec.of((b, p) -> {
			b.writeCollection(p.lines, (o, l) -> o.writeCollection(l, FriendlyByteBuf::writeUtf));
			b.writeCollection(p.stops, (o, s) -> {
				o.writeBlockPos(s.middle);
				o.writeVarInt(s.line);
				o.writeVarInt(s.stop);
				o.writeCollection(s.calls, (q, c) -> {
					q.writeVarInt(c.end);
					q.writeVarInt(c.next);
					q.writeVarInt(c.ticks);
					q.writeByte(c.side);
					q.writeBoolean(c.held);
				});
			});
		}, b -> new Info(b.readCollection(ArrayList::new, o -> o.readCollection(ArrayList::new, FriendlyByteBuf::readUtf)),
				b.readCollection(ArrayList::new, o -> new Stop(o.readBlockPos(), o.readVarInt(), o.readVarInt(),
						o.readCollection(ArrayList::new, q -> new Call(q.readVarInt(), q.readVarInt(), q.readVarInt(), q.readByte(), q.readBoolean()))))));

		@Override
		public Type<Info> type() {
			return TYPE;
		}
	}

	/** Server to player: open the ticket machine's screen. */
	public record Machine(BlockPos pos) implements CustomPacketPayload {
		public static final Type<Machine> TYPE = new Type<>(ProjectHeroMod.id("metro_machine"));
		public static final StreamCodec<FriendlyByteBuf, Machine> CODEC = StreamCodec.of((b, p) -> b.writeBlockPos(p.pos), b -> new Machine(b.readBlockPos()));

		@Override
		public Type<Machine> type() {
			return TYPE;
		}
	}
}
