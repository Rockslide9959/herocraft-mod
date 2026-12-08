package com.projecthero.mod.space.mars.worm;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/** v0.18.2: the Sandworm rewards still owed (to fighters who were dead or offline when it died), and who has beaten one before. */
public final class WormData extends SavedData {
	private static final Factory<WormData> FACTORY = new Factory<>(WormData::new, WormData::load, null);
	private final Map<UUID, Integer> owed = new HashMap<>();
	private final Set<UUID> slayers = new HashSet<>();
	private long payAt;

	public static WormData get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "projecthero_sandworm");
	}

	public void owe(Collection<UUID> fighters, long from) {
		fighters.forEach(id -> owed.merge(id, 1, Integer::sum));
		payAt = from;
		setDirty();
	}

	public int owed(UUID id) {
		return owed.getOrDefault(id, 0);
	}

	/** Every second. */
	void tick(MinecraftServer server) {
		if (owed.isEmpty() || server.overworld().getGameTime() < payAt) {
			return;
		}
		for (UUID id : owed.keySet().toArray(UUID[]::new)) {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p != null && p.isAlive()) {
				int n = owed.remove(id);
				setDirty();
				for (int i = 0; i < n; i++) {
					MarsWorm.reward(p, slayers.add(id));
				}
			}
		}
	}

	private static WormData load(CompoundTag tag, HolderLookup.Provider lookup) {
		WormData d = new WormData();
		for (Tag t : tag.getList("owed", Tag.TAG_COMPOUND)) {
			d.owed.put(((CompoundTag) t).getUUID("player"), ((CompoundTag) t).getInt("count"));
		}
		tag.getList("slayers", Tag.TAG_INT_ARRAY).forEach(t -> d.slayers.add(NbtUtils.loadUUID(t)));
		return d;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
		ListTag list = new ListTag(), past = new ListTag();
		owed.forEach((id, n) -> {
			CompoundTag c = new CompoundTag();
			c.putUUID("player", id);
			c.putInt("count", n);
			list.add(c);
		});
		slayers.forEach(id -> past.add(new net.minecraft.nbt.IntArrayTag(UUIDUtil.uuidToIntArray(id))));
		tag.put("owed", list);
		tag.put("slayers", past);
		return tag;
	}
}
