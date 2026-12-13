package com.projecthero.mod.ironman.sorter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.Nameable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;

/**
 * v0.18.7: the Sorting Station's search index -- every item in the containers the station sorts into (the same
 * {@link SortPlan#scan} set: chests, trapped chests and barrels within {@value SortingStationBlockEntity#RADIUS}
 * blocks, a double chest once), plus the station's own slots ("in station"). Built on the server only; the client
 * gets it in {@link SorterNet.SyncPayload} and never reads a chest itself.
 *
 * <p>Unloaded chunks are skipped ({@link SortPlan#scan} checks {@code isLoaded}, and a double chest whose other half
 * is not loaded is left out), so building the index never loads a chunk.
 */
public final class SorterIndex {
	/** Most distinct items sent (the rest are dropped, biggest counts kept). */
	public static final int MAX_ENTRIES = 1500;
	/** Most containers listed per item (the tooltip says "+N more"). */
	public static final int MAX_SPOTS = 6;

	public static final byte KIND_STATION = 0;
	public static final byte KIND_CHEST = 1;
	public static final byte KIND_DOUBLE = 2;
	public static final byte KIND_BARREL = 3;

	/** One place an item is: a container (or the station itself), how many, and the container's custom name ("" if none). */
	public record Spot(BlockPos pos, byte kind, int count, String name) {
	}

	/** One distinct item (same item, same components): its counts and where it is, biggest pile first. */
	public record Entry(ItemStack proto, int inChests, int inStation, List<Spot> spots, int moreSpots) {
	}

	/** One queued fetch, for the screen: the item, how many were asked for, how many have arrived. */
	public record QueueLine(ItemStack proto, int amount, int fetched) {
	}

	private SorterIndex() {
	}

	/** Identity of an item for grouping: same item and components (count ignored). */
	private record Key(ItemStack stack, int hash) {
		static Key of(ItemStack s) {
			return new Key(s, ItemStack.hashItemAndComponents(s));
		}

		@Override
		public boolean equals(Object o) {
			return o instanceof Key k && k.hash == hash && ItemStack.isSameItemSameComponents(k.stack, stack);
		}

		@Override
		public int hashCode() {
			return hash;
		}
	}

	private static final class Builder {
		final ItemStack proto;
		int inChests;
		int inStation;
		final Map<BlockPos, Spot> spots = new LinkedHashMap<>();

		Builder(ItemStack proto) {
			this.proto = proto;
		}

		void add(BlockPos pos, byte kind, int count, String name) {
			spots.merge(pos, new Spot(pos, kind, count, name), (a, b) -> new Spot(a.pos(), a.kind(), a.count() + b.count(), a.name()));
		}
	}

	/** True when every block of {@code t} is in a loaded chunk. */
	public static boolean loaded(Level level, SortPlan.Target t) {
		for (BlockPos p : t.blocks()) {
			if (!level.isLoaded(p)) {
				return false;
			}
		}
		return true;
	}

	/** How many of {@code proto} (same item and components) {@code c} holds. */
	public static int count(Container c, ItemStack proto) {
		int n = 0;
		for (int i = 0; i < c.getContainerSize(); i++) {
			ItemStack s = c.getItem(i);
			if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, proto)) {
				n += s.getCount();
			}
		}
		return n;
	}

	/** The index for {@code station} over {@code targets} (from {@link SortPlan#scan}). */
	public static List<Entry> build(Level level, SortingStationBlockEntity station, List<SortPlan.Target> targets) {
		Map<Key, Builder> map = new LinkedHashMap<>();
		BlockPos home = station.getBlockPos();
		for (int i = 0; i < station.getContainerSize(); i++) {
			ItemStack s = station.getItem(i);
			if (!s.isEmpty()) {
				Builder b = map.computeIfAbsent(Key.of(s), k -> new Builder(s.copyWithCount(1)));
				b.inStation += s.getCount();
				b.add(home, KIND_STATION, s.getCount(), "");
			}
		}
		for (SortPlan.Target t : targets) {
			if (!loaded(level, t)) {
				continue;
			}
			Container c = t.resolve(level);
			if (c == null) {
				continue;
			}
			byte kind = level.getBlockState(t.key()).getBlock() instanceof BarrelBlock ? KIND_BARREL
					: t.blocks().size() > 1 ? KIND_DOUBLE : KIND_CHEST;
			String name = "";
			for (BlockPos p : t.blocks()) {
				if (level.getBlockEntity(p) instanceof Nameable n && n.hasCustomName() && n.getCustomName() != null) {
					name = n.getCustomName().getString();
					if (name.length() > 40) {
						name = name.substring(0, 40);
					}
					break;
				}
			}
			for (int i = 0; i < c.getContainerSize(); i++) {
				ItemStack s = c.getItem(i);
				if (s.isEmpty()) {
					continue;
				}
				Builder b = map.computeIfAbsent(Key.of(s), k -> new Builder(s.copyWithCount(1)));
				b.inChests += s.getCount();
				b.add(t.key(), kind, s.getCount(), name);
			}
		}
		List<Entry> out = new ArrayList<>(map.size());
		for (Builder b : map.values()) {
			List<Spot> spots = new ArrayList<>(b.spots.values());
			// the station first (it is "here"), then the biggest piles
			spots.sort(Comparator.comparingInt((Spot s) -> s.kind() == KIND_STATION ? 0 : 1)
					.thenComparing(Comparator.comparingInt(Spot::count).reversed()));
			int more = Math.max(0, spots.size() - MAX_SPOTS);
			out.add(new Entry(b.proto, b.inChests, b.inStation, List.copyOf(spots.subList(0, Math.min(MAX_SPOTS, spots.size()))), more));
		}
		out.sort(Comparator.comparingInt((Entry e) -> e.inChests() + e.inStation()).reversed());
		if (out.size() > MAX_ENTRIES) {
			out = new ArrayList<>(out.subList(0, MAX_ENTRIES));
		}
		return out;
	}

	// ------------------------------------------------------------------ wire format

	public static void write(RegistryFriendlyByteBuf buf, Entry e) {
		ItemStack.STREAM_CODEC.encode(buf, e.proto());
		buf.writeVarInt(e.inChests());
		buf.writeVarInt(e.inStation());
		buf.writeVarInt(e.spots().size());
		for (Spot s : e.spots()) {
			buf.writeBlockPos(s.pos());
			buf.writeByte(s.kind());
			buf.writeVarInt(s.count());
			buf.writeUtf(s.name(), 64);
		}
		buf.writeVarInt(e.moreSpots());
	}

	public static Entry read(RegistryFriendlyByteBuf buf) {
		ItemStack proto = ItemStack.STREAM_CODEC.decode(buf);
		int inChests = buf.readVarInt();
		int inStation = buf.readVarInt();
		int n = buf.readVarInt();
		if (n < 0 || n > 64) {
			throw new IllegalArgumentException("bad spot count " + n);
		}
		List<Spot> spots = new ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			spots.add(new Spot(buf.readBlockPos(), buf.readByte(), buf.readVarInt(), buf.readUtf(64)));
		}
		return new Entry(proto, inChests, inStation, spots, buf.readVarInt());
	}

	public static void write(RegistryFriendlyByteBuf buf, QueueLine q) {
		ItemStack.STREAM_CODEC.encode(buf, q.proto());
		buf.writeVarInt(q.amount());
		buf.writeVarInt(q.fetched());
	}

	public static QueueLine readQueue(RegistryFriendlyByteBuf buf) {
		return new QueueLine(ItemStack.STREAM_CODEC.decode(buf), buf.readVarInt(), buf.readVarInt());
	}
}
