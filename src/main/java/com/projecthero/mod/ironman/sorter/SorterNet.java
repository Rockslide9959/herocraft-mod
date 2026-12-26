package com.projecthero.mod.ironman.sorter;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.7: the Sorting Station search / fetch packets.
 * <ul>
 *   <li>{@link SyncPayload} (server -> client): the search index, the fetch queue and the last fetch note. Sent when
 *       the screen asks ({@link RequestPayload}: on open, on switching to Search, every few seconds while searching),
 *       and pushed to everyone viewing the station whenever the queue changes or a load arrives.</li>
 *   <li>{@link FetchPayload} (client -> server): fetch an item. The server checks the player really has this
 *       station's menu open and in reach, and that the mode is one of the four amounts.</li>
 * </ul>
 */
public final class SorterNet {
	private SorterNet() {
	}

	/** Server -> client: the index for the station at {@code pos}. */
	public record SyncPayload(BlockPos pos, List<SorterIndex.Entry> entries, List<SorterIndex.QueueLine> queue,
			Component note) implements CustomPacketPayload {
		public static final Type<SyncPayload> TYPE = new Type<>(ProjectHeroMod.id("sorter_sync"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SyncPayload> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeBlockPos(p.pos());
			int count = Math.min(p.entries().size(), SorterIndex.MAX_ENTRIES), queued = Math.min(p.queue().size(), SortingStationBlockEntity.MAX_FETCH_QUEUE); // no more than is read back
			buf.writeVarInt(count);
			for (SorterIndex.Entry e : p.entries().subList(0, count)) {
				SorterIndex.write(buf, e);
			}
			buf.writeVarInt(queued);
			for (SorterIndex.QueueLine q : p.queue().subList(0, queued)) {
				SorterIndex.write(buf, q);
			}
			ComponentSerialization.STREAM_CODEC.encode(buf, p.note());
		}, buf -> {
			BlockPos pos = buf.readBlockPos();
			int n = buf.readVarInt();
			if (n < 0 || n > SorterIndex.MAX_ENTRIES) {
				throw new IllegalArgumentException("bad entry count " + n);
			}
			List<SorterIndex.Entry> entries = new ArrayList<>(n);
			for (int i = 0; i < n; i++) {
				entries.add(SorterIndex.read(buf));
			}
			int q = buf.readVarInt();
			if (q < 0 || q > SortingStationBlockEntity.MAX_FETCH_QUEUE) {
				throw new IllegalArgumentException("bad queue size " + q);
			}
			List<SorterIndex.QueueLine> queue = new ArrayList<>(q);
			for (int i = 0; i < q; i++) {
				queue.add(SorterIndex.readQueue(buf));
			}
			return new SyncPayload(pos, entries, queue, ComponentSerialization.STREAM_CODEC.decode(buf));
		});

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: send me the index for the station whose screen I have open. */
	public record RequestPayload(BlockPos pos) implements CustomPacketPayload {
		public static final Type<RequestPayload> TYPE = new Type<>(ProjectHeroMod.id("sorter_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, RequestPayload> CODEC = StreamCodec.of(
				(buf, p) -> buf.writeBlockPos(p.pos()), buf -> new RequestPayload(buf.readBlockPos()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: fetch {@code proto} (count ignored) with one of the {@code FETCH_*} amounts. */
	public record FetchPayload(BlockPos pos, ItemStack proto, int mode) implements CustomPacketPayload {
		public static final Type<FetchPayload> TYPE = new Type<>(ProjectHeroMod.id("sorter_fetch"));
		public static final StreamCodec<RegistryFriendlyByteBuf, FetchPayload> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeBlockPos(p.pos());
			ItemStack.STREAM_CODEC.encode(buf, p.proto());
			buf.writeVarInt(p.mode());
		}, buf -> new FetchPayload(buf.readBlockPos(), ItemStack.STREAM_CODEC.decode(buf), buf.readVarInt()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public static void register() {
		PayloadTypeRegistry.playS2C().register(SyncPayload.TYPE, SyncPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(RequestPayload.TYPE, RequestPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(FetchPayload.TYPE, FetchPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(RequestPayload.TYPE, (p, ctx) -> {
			SortingStationBlockEntity be = stationFor(ctx.player(), p.pos());
			if (be != null) {
				be.sendSync(ctx.player());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(FetchPayload.TYPE, (p, ctx) -> {
			ServerPlayer player = ctx.player();
			SortingStationBlockEntity be = stationFor(player, p.pos());
			if (be == null || p.proto().isEmpty() || p.mode() < SortingStationBlockEntity.FETCH_ONE
					|| p.mode() > SortingStationBlockEntity.FETCH_ALL) {
				return;
			}
			Component msg = be.enqueueFetch(player, p.proto(), p.mode());
			if (!msg.getString().isEmpty()) {
				player.sendSystemMessage(msg);
			}
		});
	}

	/** The station {@code player} has open at {@code pos}, still in reach -- or null (a stale or forged packet). */
	public static SortingStationBlockEntity stationFor(ServerPlayer player, BlockPos pos) {
		if (player == null || pos == null || !(player.containerMenu instanceof SortingStationMenu menu)) {
			return null;
		}
		SortingStationBlockEntity be = menu.station();
		if (be == null || be.isRemoved() || !be.getBlockPos().equals(pos) || !menu.stillValid(player)) {
			return null;
		}
		return be;
	}
}
