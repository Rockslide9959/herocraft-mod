package com.projecthero.mod.city;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import it.unimi.dsi.fastutil.ints.Int2ObjectRBTreeMap;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.16.2 City part B: per-dimension City state that has to survive a restart. For each City:
 * <ul>
 * <li>its damage, in 16x16 columns: which block belongs at each broken spot, and whether that is ground, road or
 * building. v0.18.11: only broken spots are stored, never the whole City, at 4 bytes a spot plus one shared palette;</li>
 * <li>the spots a player placed or dug by hand (one bit each, in 4x4x4 cells), which are never repaired;</li>
 * <li>its opt-out cells (renovated by a player), its builders and its counts.</li>
 * </ul>
 * Plus the level-wide "repaired recently, drops nothing" spots and any repair scaffolding still standing.
 */
public final class CitySavedData extends SavedData {
	private static final String FILE_ID = "projecthero_city";
	private static final SavedData.Factory<CitySavedData> FACTORY = new SavedData.Factory<>(CitySavedData::new, CitySavedData::load, null);
	private static final CityLayout.Kind[] KINDS = CityLayout.Kind.values();
	private static final int Y_OFFSET = 2048;

	private final Long2ObjectOpenHashMap<CityRecord> cities = new Long2ObjectOpenHashMap<>();
	/** 4x4x4 cell -> {one bit per repaired block that drops nothing, until this game time}. */
	private final Long2ObjectOpenHashMap<long[]> noDrop = new Long2ObjectOpenHashMap<>();
	/** A repaired block that was just broken: its drops are held back until this game time (not saved). */
	private final Long2LongOpenHashMap spent = new Long2LongOpenHashMap();
	/** Repair scaffolding still in the world (removed when its trip ends, or on the next tick after a restart). */
	private final LongOpenHashSet scaffolds = new LongOpenHashSet();

	public static CitySavedData get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(FACTORY, FILE_ID);
	}

	/** A damaged 16x16 column of one City. */
	public static final class DamageArea {
		public final long chunk;
		public long lastDamage;
		public long firstDamage;
		/** pos -> kind and block state id, packed (state id 0: the City's layout knows the block). */
		private final Long2IntOpenHashMap blocks = new Long2IntOpenHashMap();
		/** The same spots in the order they are repaired: by kind, then from the bottom up. */
		final Int2ObjectRBTreeMap<LongOpenHashSet> layers = new Int2ObjectRBTreeMap<>();
		private final int[] count = new int[KINDS.length];
		/** Blocks that were ever missing in this area since it was last whole (for the percentage). */
		int total;
		// ---- the repair crew's notes (not saved)
		/** Spots put off until this game time (someone stands there, no way to reach them yet). */
		final Long2LongOpenHashMap later = new Long2LongOpenHashMap();
		/** How often a builder had to give this area up. From {@link CityRepair#STUCK_FAR} on it is worked from afar. */
		int stuck;
		long nextTry;

		DamageArea(long chunk) {
			this.chunk = chunk;
			blocks.defaultReturnValue(-1);
		}

		public int size() {
			return blocks.size();
		}

		public int count(CityLayout.Kind kind) {
			return count[kind.ordinal()];
		}

		public boolean contains(long pos) {
			return blocks.containsKey(pos);
		}

		private static int layer(long pos, int packed) {
			return packed >>> 28 << 16 | BlockPos.getY(pos) + Y_OFFSET;
		}

		static CityLayout.Kind layerKind(int layer) {
			return KINDS[layer >> 16];
		}

		static int layerY(int layer) {
			return (layer & 0xffff) - Y_OFFSET;
		}

		boolean put(long pos, CityLayout.Kind kind, int stateId) {
			if (blocks.containsKey(pos)) {
				return false; // the first thing that broke here is the one that belongs here
			}
			int packed = kind.ordinal() << 28 | stateId;
			blocks.put(pos, packed);
			layers.computeIfAbsent(layer(pos, packed), k -> new LongOpenHashSet()).add(pos);
			count[kind.ordinal()]++;
			total++;
			return true;
		}

		boolean take(long pos) {
			int packed = blocks.remove(pos);
			if (packed == -1) {
				return false;
			}
			int layer = layer(pos, packed);
			LongOpenHashSet set = layers.get(layer);
			set.remove(pos);
			if (set.isEmpty()) {
				layers.remove(layer);
			}
			later.remove(pos);
			count[packed >>> 28]--;
			return true;
		}

		public CityLayout.Kind kindAt(long pos) {
			int packed = blocks.get(pos);
			return packed == -1 ? null : KINDS[packed >>> 28];
		}

		/** The remembered block at {@code pos}, or null when the layout knows it. */
		public BlockState stateAt(long pos) {
			int packed = blocks.get(pos);
			int id = packed == -1 ? 0 : packed & 0xfffffff;
			return id == 0 ? null : Block.stateById(id);
		}
	}

	/** One builder on a City's books. */
	public static final class Builder {
		public final UUID id;
		/** Called in for a big repair; leaves when it is done. */
		public final boolean relief;
		public long lastPos;
		int missed;
		int idle;

		Builder(UUID id, boolean relief, long lastPos) {
			this.id = id;
			this.relief = relief;
			this.lastPos = lastPos;
		}
	}

	public static final class CityRecord {
		public final long id;
		public final Long2ObjectOpenHashMap<DamageArea> areas = new Long2ObjectOpenHashMap<>();
		/** 4x4x4 cells (packed with {@link BlockPos#asLong} on the cell coordinates) a player renovated. */
		public final LongOpenHashSet optOut = new LongOpenHashSet();
		/** 4x4x4 cell -> one bit per spot a player placed or dug by hand. Those are the player's: never repaired. */
		private final Long2LongOpenHashMap byHand = new Long2LongOpenHashMap();
		/** cell -> last time building damage happened in it (for the renovation window; not saved). */
		final Long2LongOpenHashMap recentCellDamage = new Long2LongOpenHashMap();
		public long lastHire = -1;
		long lastRelief = Long.MIN_VALUE / 2;
		/** chunk -> last audit sweep time. */
		public final Long2LongOpenHashMap swept = new Long2LongOpenHashMap();
		/** Chunks that were searched once for holes from before the City remembered its ground. */
		final LongOpenHashSet searched = new LongOpenHashSet();
		public final Map<UUID, Builder> builders = new HashMap<>();
		/** Repairs finished (a whole hole or ruin put right) and blocks rebuilt, since the City was found. */
		public int repairsFinished;
		public long blocksRebuilt;

		CityRecord(long id) {
			this.id = id;
		}

		public int pendingBlocks() {
			int n = 0;
			for (DamageArea a : areas.values()) {
				n += a.size();
			}
			return n;
		}

		public int pending(CityLayout.Kind kind) {
			int n = 0;
			for (DamageArea a : areas.values()) {
				n += a.count(kind);
			}
			return n;
		}

		DamageArea areaOf(long pos) {
			return areas.get(ChunkPos.asLong(BlockPos.getX(pos) >> 4, BlockPos.getZ(pos) >> 4));
		}

		boolean isPending(int x, int y, int z) {
			DamageArea a = areas.get(ChunkPos.asLong(x >> 4, z >> 4));
			return a != null && a.contains(BlockPos.asLong(x, y, z));
		}
	}

	public static long cellOf(BlockPos pos) {
		return BlockPos.asLong(pos.getX() >> 2, pos.getY() >> 2, pos.getZ() >> 2);
	}

	private static long bitOf(BlockPos pos) {
		return 1L << (pos.getX() & 3 | (pos.getY() & 3) << 2 | (pos.getZ() & 3) << 4);
	}

	public CityRecord city(long id) {
		return cities.computeIfAbsent(id, CityRecord::new);
	}

	public CityRecord cityIfPresent(long id) {
		return cities.get(id);
	}

	public Iterable<CityRecord> allCities() {
		return cities.values();
	}

	/** Records building damage at {@code pos} whose block the layout knows. False if the cell is opted out. */
	public boolean addDamage(long cityId, BlockPos pos, long now) {
		return addDamage(cityId, pos, now, CityLayout.Kind.BUILDING, null);
	}

	/**
	 * Records damage at {@code pos}: {@code state} belongs there ({@code null}: ask the layout). False if the spot is a
	 * player's (its cell opted out, or placed or dug by hand).
	 */
	public boolean addDamage(long cityId, BlockPos pos, long now, CityLayout.Kind kind, BlockState state) {
		CityRecord rec = city(cityId);
		long cell = cellOf(pos);
		if (rec.optOut.contains(cell) || isByHand(cityId, pos)) {
			return false;
		}
		DamageArea area = rec.areas.computeIfAbsent(ChunkPos.asLong(pos), DamageArea::new);
		if (area.size() == 0) {
			area.firstDamage = now;
		}
		area.put(pos.asLong(), kind, state == null ? 0 : Block.getId(state));
		area.lastDamage = now;
		area.stuck = 0;
		area.nextTry = 0;
		if (kind == CityLayout.Kind.BUILDING) {
			rec.recentCellDamage.put(cell, now);
		}
		setDirty();
		return true;
	}

	/** Drops {@code pos} from the queue (repaired, or no longer repairable). True if it was in it. */
	public boolean removeDamage(long cityId, BlockPos pos) {
		CityRecord rec = cities.get(cityId);
		DamageArea area = rec == null ? null : rec.areaOf(pos.asLong());
		if (area == null || !area.take(pos.asLong())) {
			return false;
		}
		if (area.size() == 0) {
			rec.areas.remove(area.chunk);
		}
		setDirty();
		return true;
	}

	public boolean isQueued(long cityId, BlockPos pos) {
		CityRecord rec = cities.get(cityId);
		return rec != null && rec.isPending(pos.getX(), pos.getY(), pos.getZ());
	}

	public CityLayout.Kind queuedKind(long cityId, BlockPos pos) {
		CityRecord rec = cities.get(cityId);
		DamageArea area = rec == null ? null : rec.areaOf(pos.asLong());
		return area == null ? null : area.kindAt(pos.asLong());
	}

	/** Marks the 4x4x4 cell around {@code pos} as renovated: its queued damage is dropped and it is never repaired. */
	public void optOut(long cityId, BlockPos pos) {
		if (city(cityId).optOut.add(cellOf(pos))) {
			for (BlockPos p : cell(pos)) {
				removeDamage(cityId, p);
			}
			setDirty();
		}
	}

	private static Iterable<BlockPos> cell(BlockPos pos) {
		BlockPos min = new BlockPos(pos.getX() >> 2 << 2, pos.getY() >> 2 << 2, pos.getZ() >> 2 << 2);
		return BlockPos.betweenClosed(min, min.offset(3, 3, 3));
	}

	/** True if anything in the 4x4x4 cell around {@code pos} is waiting for repair. */
	boolean cellHasDamage(long cityId, BlockPos pos) {
		for (BlockPos p : cell(pos)) {
			if (isQueued(cityId, p)) {
				return true;
			}
		}
		return false;
	}

	public boolean isOptedOut(long cityId, BlockPos pos) {
		CityRecord rec = cities.get(cityId);
		return rec != null && rec.optOut.contains(cellOf(pos));
	}

	/** A player placed a block here, or dug the ground out by hand: the spot is theirs. */
	public boolean isByHand(long cityId, BlockPos pos) {
		CityRecord rec = cities.get(cityId);
		return rec != null && (rec.byHand.get(cellOf(pos)) & bitOf(pos)) != 0;
	}

	/** Marks (or clears) a spot as a player's own. Returns how many of its 4x4x4 cell are now theirs. */
	public int setByHand(long cityId, BlockPos pos, boolean theirs) {
		CityRecord rec = city(cityId);
		long cell = cellOf(pos);
		long bits = theirs ? rec.byHand.get(cell) | bitOf(pos) : rec.byHand.get(cell) & ~bitOf(pos);
		if (bits == 0) {
			rec.byHand.remove(cell);
		} else {
			rec.byHand.put(cell, bits);
		}
		setDirty();
		return Long.bitCount(bits);
	}

	/** Op command: forget everything players did in the cell around {@code pos}. */
	void resetCell(long cityId, BlockPos pos) {
		CityRecord rec = city(cityId);
		rec.optOut.remove(cellOf(pos));
		rec.byHand.remove(cellOf(pos));
		setDirty();
	}

	public long lastCellDamage(long cityId, BlockPos pos) {
		CityRecord rec = cities.get(cityId);
		return rec == null ? Long.MIN_VALUE / 2 : rec.recentCellDamage.getOrDefault(cellOf(pos), Long.MIN_VALUE / 2);
	}

	// ---------------------------------------------------------------- no-drop + scaffolds

	public void markRepaired(BlockPos pos, long until) {
		long[] cell = noDrop.computeIfAbsent(cellOf(pos), k -> new long[2]);
		cell[0] |= bitOf(pos);
		cell[1] = Math.max(cell[1], until);
		setDirty();
	}

	/** True if a block repaired at {@code pos} still drops nothing at {@code now}. */
	public boolean noDropAt(BlockPos pos, long now) {
		long[] cell = noDrop.get(cellOf(pos));
		return cell != null && (cell[0] & bitOf(pos)) != 0 && cell[1] >= now || spent.getOrDefault(pos.asLong(), Long.MIN_VALUE) >= now;
	}

	/** The repaired block at {@code pos} was replaced: keep the no-drop for this tick's drops only, then forget it. */
	public void consumeRepaired(BlockPos pos, long now) {
		long[] cell = noDrop.get(cellOf(pos));
		if (cell != null && (cell[0] & bitOf(pos)) != 0) {
			cell[0] &= ~bitOf(pos);
			if (cell[1] >= now) {
				spent.put(pos.asLong(), now + 2);
			}
			setDirty();
		}
	}

	public void prune(long now) {
		spent.long2LongEntrySet().removeIf(e -> e.getLongValue() < now);
		if (noDrop.values().removeIf(c -> c[0] == 0 || c[1] < now)) {
			setDirty();
		}
		long window = now - CityConfig.repair().renovationWindowTicks;
		for (CityRecord rec : cities.values()) {
			rec.recentCellDamage.long2LongEntrySet().removeIf(e -> e.getLongValue() < window);
			for (DamageArea a : rec.areas.values()) {
				a.later.long2LongEntrySet().removeIf(e -> e.getLongValue() < now);
			}
		}
	}

	public boolean hasNoDropEntries() {
		return !noDrop.isEmpty() || !spent.isEmpty();
	}

	public LongOpenHashSet scaffolds() {
		return scaffolds;
	}

	// ---------------------------------------------------------------- save / load

	private static CitySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
		CitySavedData d = new CitySavedData();
		var blocks = registries.lookupOrThrow(Registries.BLOCK);
		ListTag list = tag.getList("cities", Tag.TAG_COMPOUND);
		for (int i = 0; i < list.size(); i++) {
			CompoundTag c = list.getCompound(i);
			CityRecord rec = d.city(c.getLong("id"));
			rec.lastHire = c.getLong("lastHire");
			rec.repairsFinished = c.getInt("finished");
			rec.blocksRebuilt = c.getLong("rebuilt");
			for (long cell : c.getLongArray("optOut")) {
				rec.optOut.add(cell);
			}
			long[] hand = c.getLongArray("byHand");
			for (int j = 0; j + 1 < hand.length; j += 2) {
				rec.byHand.put(hand[j], hand[j + 1]);
			}
			for (long chunk : c.getLongArray("searched")) {
				rec.searched.add(chunk);
			}
			ListTag staff = c.getList("builders", Tag.TAG_COMPOUND);
			for (int j = 0; j < staff.size(); j++) {
				CompoundTag b = staff.getCompound(j);
				UUID id = b.getUUID("id");
				rec.builders.put(id, new Builder(id, b.getBoolean("relief"), b.getLong("pos")));
			}
			ListTag palette = c.getList("palette", Tag.TAG_COMPOUND);
			int[] ids = new int[palette.size()];
			for (int j = 0; j < ids.length; j++) {
				ids[j] = Block.getId(NbtUtils.readBlockState(blocks, palette.getCompound(j)));
			}
			ListTag areas = c.getList("areas", Tag.TAG_COMPOUND);
			for (int j = 0; j < areas.size(); j++) {
				CompoundTag a = areas.getCompound(j);
				DamageArea area = new DamageArea(a.getLong("chunk"));
				area.lastDamage = a.getLong("last");
				area.firstDamage = a.getLong("first");
				for (long p : a.getLongArray("pos")) { // before v0.18.11: building blocks only, the layout knows them all
					area.put(p, CityLayout.Kind.BUILDING, 0);
				}
				ChunkPos cp = new ChunkPos(area.chunk);
				for (CityLayout.Kind kind : KINDS) {
					int[] spots = a.getIntArray(kind.name());
					for (int k = 0; k + 1 < spots.length; k += 2) {
						int s = spots[k];
						int id = spots[k + 1] > 0 && spots[k + 1] <= ids.length ? ids[spots[k + 1] - 1] : 0;
						area.put(BlockPos.asLong(cp.getMinBlockX() + (s & 15), (s >> 8) - Y_OFFSET, cp.getMinBlockZ() + (s >> 4 & 15)), kind, id);
					}
				}
				area.total = Math.max(area.size(), a.getInt("total"));
				if (area.size() > 0) {
					rec.areas.put(area.chunk, area);
				}
			}
		}
		long[] nd = tag.getLongArray("noDrop"); // before v0.18.11: one entry a block
		for (int i = 0; i + 1 < nd.length; i += 2) {
			d.markRepaired(BlockPos.of(nd[i]), nd[i + 1]);
		}
		long[] cells = tag.getLongArray("noDropCells");
		for (int i = 0; i + 2 < cells.length; i += 3) {
			d.noDrop.put(cells[i], new long[] {cells[i + 1], cells[i + 2]});
		}
		for (long p : tag.getLongArray("scaffolds")) {
			d.scaffolds.add(p);
		}
		return d;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		ListTag list = new ListTag();
		for (CityRecord rec : cities.values()) {
			if (rec.id >= 0) { // registered (test) cities are never saved
				list.add(write(rec));
			}
		}
		tag.put("cities", list);
		long[] nd = new long[noDrop.size() * 3];
		int i = 0;
		for (Long2ObjectMap.Entry<long[]> e : noDrop.long2ObjectEntrySet()) {
			nd[i++] = e.getLongKey();
			nd[i++] = e.getValue()[0];
			nd[i++] = e.getValue()[1];
		}
		tag.putLongArray("noDropCells", nd);
		tag.putLongArray("scaffolds", scaffolds.toLongArray());
		return tag;
	}

	private static CompoundTag write(CityRecord rec) {
		CompoundTag c = new CompoundTag();
		c.putLong("id", rec.id);
		c.putLong("lastHire", rec.lastHire);
		c.putInt("finished", rec.repairsFinished);
		c.putLong("rebuilt", rec.blocksRebuilt);
		c.putLongArray("optOut", rec.optOut.toLongArray());
		c.putLongArray("searched", rec.searched.toLongArray());
		long[] hand = new long[rec.byHand.size() * 2];
		int h = 0;
		for (Long2LongMap.Entry e : rec.byHand.long2LongEntrySet()) {
			hand[h++] = e.getLongKey();
			hand[h++] = e.getLongValue();
		}
		c.putLongArray("byHand", hand);
		ListTag staff = new ListTag();
		for (Builder b : rec.builders.values()) {
			CompoundTag t = new CompoundTag();
			t.putUUID("id", b.id);
			t.putBoolean("relief", b.relief);
			t.putLong("pos", b.lastPos);
			staff.add(t);
		}
		c.put("builders", staff);
		Map<Integer, Integer> index = new HashMap<>();
		ListTag palette = new ListTag();
		ListTag areas = new ListTag();
		for (DamageArea area : rec.areas.values()) {
			CompoundTag a = new CompoundTag();
			a.putLong("chunk", area.chunk);
			a.putLong("last", area.lastDamage);
			a.putLong("first", area.firstDamage);
			a.putInt("total", area.total);
			int[][] spots = new int[KINDS.length][];
			int[] at = new int[KINDS.length];
			for (int k = 0; k < KINDS.length; k++) {
				spots[k] = new int[area.count[k] * 2];
			}
			for (Long2IntMap.Entry e : area.blocks.long2IntEntrySet()) {
				long p = e.getLongKey();
				int k = e.getIntValue() >>> 28;
				int id = e.getIntValue() & 0xfffffff;
				int entry = id == 0 ? 0 : index.computeIfAbsent(id, key -> {
					palette.add(NbtUtils.writeBlockState(Block.stateById(key)));
					return palette.size();
				});
				spots[k][at[k]++] = BlockPos.getX(p) & 15 | (BlockPos.getZ(p) & 15) << 4 | BlockPos.getY(p) + Y_OFFSET << 8;
				spots[k][at[k]++] = entry;
			}
			for (int k = 0; k < KINDS.length; k++) {
				a.putIntArray(KINDS[k].name(), spots[k]);
			}
			areas.add(a);
		}
		c.put("palette", palette);
		c.put("areas", areas);
		return c;
	}

	/** Tests: write one City's record and read it back, as a restart would. */
	public void reloadForTest(long cityId, HolderLookup.Provider registries) {
		CityRecord rec = cities.get(cityId);
		CompoundTag c = write(rec);
		CompoundTag all = new CompoundTag();
		all.put("cities", new ListTag());
		all.getList("cities", Tag.TAG_COMPOUND).add(c);
		cities.put(cityId, load(all, registries).cities.get(cityId));
	}

	/** Tests: forget a registered (test) City's record. */
	public void forget(long cityId) {
		cities.remove(cityId);
	}

	/** The areas of {@code rec} right around {@code chunk} (itself not included). */
	static List<DamageArea> neighbours(CityRecord rec, long chunk) {
		List<DamageArea> out = new ArrayList<>(8);
		int cx = ChunkPos.getX(chunk), cz = ChunkPos.getZ(chunk);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				DamageArea a = dx == 0 && dz == 0 ? null : rec.areas.get(ChunkPos.asLong(cx + dx, cz + dz));
				if (a != null) {
					out.add(a);
				}
			}
		}
		return out;
	}
}
