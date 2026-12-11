package com.projecthero.mod.space.ares;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.18.5: the Ares Colossus rewards still owed. Every player who hurt it gets their own roll of {@code entities/ares_colossus} (the Core
 * included) and its experience, straight into their inventory once its death is over -- or when they are next online and alive, as the
 * Sandworm's {@code WormData} does.
 */
public final class AresData extends SavedData {
	private static final Factory<AresData> FACTORY = new Factory<>(AresData::new, AresData::load, null);
	private final Map<UUID, Integer> owed = new HashMap<>();
	private long payAt;

	public static AresData get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "projecthero_ares");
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
					AresArena.reward(p);
				}
			}
		}
	}

	private static AresData load(CompoundTag tag, HolderLookup.Provider lookup) {
		AresData d = new AresData();
		for (Tag t : tag.getList("owed", Tag.TAG_COMPOUND)) {
			d.owed.put(((CompoundTag) t).getUUID("player"), ((CompoundTag) t).getInt("count"));
		}
		d.payAt = tag.getLong("payAt");
		return d;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
		ListTag list = new ListTag();
		owed.forEach((id, n) -> {
			CompoundTag c = new CompoundTag();
			c.putUUID("player", id);
			c.putInt("count", n);
			list.add(c);
		});
		tag.put("owed", list);
		tag.putLong("payAt", payAt);
		return tag;
	}
}
