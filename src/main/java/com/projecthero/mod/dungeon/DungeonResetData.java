package com.projecthero.mod.dungeon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.18.7: what this dimension knows about its resettable dungeons ({@code data/projecthero_dungeon_resets.dat}). One
 * entry per structure start (structure id + start chunk), made the first time something happens there: a Hero Vault or
 * loot chest opened, a guard or the boss killed. The reset clock runs from {@link Entry#clockStart}.
 *
 * <p>World storage, not a static map: nothing for {@code ServerStateReset}.
 */
public final class DungeonResetData extends SavedData {
	private static final String FILE_ID = ProjectHeroMod.MOD_ID + "_dungeon_resets";
	/** Players remembered per dungeon for the "stirs again" hint (oldest drop first). */
	public static final int MAX_HINTED = 128;

	public static final class Entry {
		public final ResourceLocation structure;
		public final long startChunk;
		public final BoundingBox box;
		/** Game time the reset clock started (-1: nothing to reset). Restarted by a boss kill. */
		public long clockStart = -1L;
		/** Day time (the clock /time and sleeping move) when the clock started; time skipped by sleeping or /time add counts too. */
		public long clockStartDay = -1L;
		/** The boss fell since the last reset. */
		public boolean bossDown;
		public int resets;
		/** Game time of the last reset (-1: never). */
		public long lastReset = -1L;
		/** Players already told it stirred again since {@link #lastReset}. */
		public final Set<UUID> hinted = new LinkedHashSet<>();

		Entry(ResourceLocation structure, long startChunk, BoundingBox box) {
			this.structure = structure;
			this.startChunk = startChunk;
			this.box = box;
		}

		public String key() {
			return DungeonResetData.key(structure, startChunk);
		}

		public ChunkPos start() {
			return new ChunkPos(startChunk);
		}

		/** Is the clock done at {@code now} for a {@code days}-day reset? (0 days: never.) */
		public boolean due(long now, int days) {
			return days > 0 && clockStart >= 0 && now - clockStart >= days * 24000L;
		}

		/** Due by game time or by day time, whichever has moved further (sleeping and /time add skip day time only). */
		public boolean due(long nowGame, long nowDay, int days) {
			if (due(nowGame, days)) {
				return true;
			}
			return days > 0 && clockStart >= 0 && clockStartDay >= 0 && nowDay - clockStartDay >= days * 24000L;
		}

		/** Starts the clock now. */
		public void start(long nowGame, long nowDay) {
			clockStart = nowGame;
			clockStartDay = nowDay;
		}
	}

	public static String key(ResourceLocation structure, long startChunk) {
		return structure + "@" + startChunk;
	}

	private final Map<String, Entry> entries = new LinkedHashMap<>();
	/** The old-save pass (cleared dungeons from before resets existed) has run in this dimension. */
	boolean migrated;

	private static final SavedData.Factory<DungeonResetData> FACTORY = new SavedData.Factory<>(
			DungeonResetData::new, DungeonResetData::load, DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);

	public static DungeonResetData get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(FACTORY, FILE_ID);
	}

	public Entry get(String key) {
		return entries.get(key);
	}

	public Entry getOrCreate(ResourceLocation structure, long startChunk, BoundingBox box) {
		String k = key(structure, startChunk);
		Entry e = entries.get(k);
		if (e == null) {
			e = new Entry(structure, startChunk, box);
			entries.put(k, e);
			setDirty();
		}
		return e;
	}

	public List<Entry> all() {
		return Collections.unmodifiableList(new ArrayList<>(entries.values()));
	}

	public boolean isEmpty() {
		return entries.isEmpty();
	}

	/** Test seam. */
	public void clearForTest() {
		entries.clear();
		migrated = false;
		setDirty();
	}

	public void changed() {
		setDirty();
	}

	private static DungeonResetData load(CompoundTag tag, HolderLookup.Provider registries) {
		DungeonResetData d = new DungeonResetData();
		d.migrated = tag.getBoolean("Migrated");
		for (Tag t : tag.getList("Dungeons", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) t;
			ResourceLocation id = ResourceLocation.tryParse(c.getString("Structure"));
			int[] b = c.getIntArray("Box");
			if (id == null || b.length != 6) {
				continue;
			}
			Entry e = new Entry(id, c.getLong("Start"), new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]));
			e.clockStart = c.getLong("ClockStart");
			e.clockStartDay = c.contains("ClockStartDay") ? c.getLong("ClockStartDay") : -1L;
			e.bossDown = c.getBoolean("BossDown");
			e.resets = c.getInt("Resets");
			e.lastReset = c.contains("LastReset") ? c.getLong("LastReset") : -1L;
			for (Tag h : c.getList("Hinted", Tag.TAG_INT_ARRAY)) {
				e.hinted.add(NbtUtils.loadUUID(h));
			}
			d.entries.put(e.key(), e);
		}
		return d;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putBoolean("Migrated", migrated);
		ListTag list = new ListTag();
		for (Entry e : entries.values()) {
			CompoundTag c = new CompoundTag();
			c.putString("Structure", e.structure.toString());
			c.putLong("Start", e.startChunk);
			BoundingBox b = e.box;
			c.putIntArray("Box", new int[] {b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()});
			c.putLong("ClockStart", e.clockStart);
			c.putLong("ClockStartDay", e.clockStartDay);
			c.putBoolean("BossDown", e.bossDown);
			c.putInt("Resets", e.resets);
			c.putLong("LastReset", e.lastReset);
			ListTag hinted = new ListTag();
			for (UUID u : e.hinted) {
				hinted.add(NbtUtils.createUUID(u));
			}
			c.put("Hinted", hinted);
			list.add(c);
		}
		tag.put("Dungeons", list);
		return tag;
	}
}
