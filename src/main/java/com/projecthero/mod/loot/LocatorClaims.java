package com.projecthero.mod.loot;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.18.8 (user): "each dungeon gets 1 locator". When a Locator locks onto a place, that place is claimed world-wide and
 * every other Locator skips it ({@link LocatorSearch} filters claimed starts out of the ring search). A claim is keyed
 * by dimension + the chunk of the structure start (the chunk of the position the search returns), and is permanent
 * unless the claiming Locator re-aims (sneak + right-click), which frees its old place. Stored with the Overworld, so
 * there is no static state to clear.
 */
public final class LocatorClaims extends SavedData {
	private static final String FILE_ID = "projecthero_locator_claims";
	private static final SavedData.Factory<LocatorClaims> FACTORY = new SavedData.Factory<>(LocatorClaims::new, LocatorClaims::load, null);

	/** dimension id -> start chunk (ChunkPos#toLong) -> structure id. */
	private final Map<String, Long2ObjectOpenHashMap<ResourceLocation>> claims = new HashMap<>();

	public static LocatorClaims get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE_ID);
	}

	private static long key(BlockPos pos) {
		return ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
	}

	public boolean isClaimed(GlobalPos at) {
		Long2ObjectOpenHashMap<ResourceLocation> m = claims.get(at.dimension().location().toString());
		return m != null && m.containsKey(key(at.pos()));
	}

	/** The structure claimed at {@code at}'s start chunk, if any. */
	public Optional<ResourceLocation> claimAt(GlobalPos at) {
		Long2ObjectOpenHashMap<ResourceLocation> m = claims.get(at.dimension().location().toString());
		return m == null ? Optional.empty() : Optional.ofNullable(m.get(key(at.pos())));
	}

	public void claim(GlobalPos at, ResourceLocation structure) {
		claims.computeIfAbsent(at.dimension().location().toString(), k -> new Long2ObjectOpenHashMap<>()).put(key(at.pos()), structure);
		setDirty();
	}

	public boolean release(GlobalPos at) {
		Long2ObjectOpenHashMap<ResourceLocation> m = claims.get(at.dimension().location().toString());
		if (m != null && m.remove(key(at.pos())) != null) {
			setDirty();
			return true;
		}
		return false;
	}

	public int count() {
		int n = 0;
		for (Long2ObjectOpenHashMap<ResourceLocation> m : claims.values()) {
			n += m.size();
		}
		return n;
	}

	/** Frees every claim (the {@code /projecthero locator_claims clear} command). Returns how many were freed. */
	public int clear() {
		int n = count();
		claims.clear();
		setDirty();
		return n;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		ListTag list = new ListTag();
		claims.forEach((dim, m) -> m.long2ObjectEntrySet().forEach(e -> {
			CompoundTag c = new CompoundTag();
			c.putString("dim", dim);
			c.putLong("chunk", e.getLongKey());
			c.putString("structure", e.getValue().toString());
			list.add(c);
		}));
		tag.put("claims", list);
		return tag;
	}

	private static LocatorClaims load(CompoundTag tag, HolderLookup.Provider registries) {
		LocatorClaims out = new LocatorClaims();
		ListTag list = tag.getList("claims", Tag.TAG_COMPOUND);
		for (int i = 0; i < list.size(); i++) {
			CompoundTag c = list.getCompound(i);
			ResourceLocation id = ResourceLocation.tryParse(c.getString("structure"));
			if (id != null) {
				out.claims.computeIfAbsent(c.getString("dim"), k -> new Long2ObjectOpenHashMap<>()).put(c.getLong("chunk"), id);
			}
		}
		return out;
	}
}
