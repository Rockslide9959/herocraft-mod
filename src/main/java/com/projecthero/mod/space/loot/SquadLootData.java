package com.projecthero.mod.space.loot;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * v0.18.5: what a space structure chest knows instead of a vanilla loot table: the table and seed it was given, each squad's own copy
 * (keyed {@code squad:<id>} or {@code player:<uuid>} for someone in no squad), and which copy each player sees.
 * <p>
 * A player is tied to the copy they first saw at this chest for good, so joining, leaving or hopping squads never rolls the chest again
 * for them (at most one roll per player per chest). Someone who has not opened it yet sees their current squad's copy.
 */
public final class SquadLootData {
	public ResourceKey<LootTable> table;
	public long seed;
	final Map<String, SquadLootContainer> copies = new LinkedHashMap<>();
	final Map<UUID, String> bound = new LinkedHashMap<>();

	public SquadLootData(ResourceKey<LootTable> table) {
		this.table = table;
	}

	/** How many copies have been rolled so far. */
	/** v0.18.7 dungeon resets: every copy and every player's tie are forgotten. */
	public void clearRolls() {
		copies.clear();
		bound.clear();
	}

	public int copies() {
		return copies.size();
	}

	/** The copy {@code player} is tied to, or null if they have not opened this chest. */
	public String boundKey(UUID player) {
		return bound.get(player);
	}

	public SquadLootContainer copy(String key) {
		return copies.get(key);
	}

	CompoundTag save(HolderLookup.Provider lookup) {
		CompoundTag tag = new CompoundTag();
		tag.putString("Table", table.location().toString());
		tag.putLong("Seed", seed);
		ListTag rolls = new ListTag();
		copies.forEach((key, c) -> {
			CompoundTag r = new CompoundTag();
			r.putString("Key", key);
			ContainerHelper.saveAllItems(r, c.getItems(), true, lookup);
			rolls.add(r);
		});
		tag.put("Rolls", rolls);
		ListTag who = new ListTag();
		bound.forEach((id, key) -> {
			CompoundTag b = new CompoundTag();
			b.putUUID("P", id);
			b.putString("Key", key);
			who.add(b);
		});
		tag.put("Bound", who);
		return tag;
	}

	static SquadLootData load(CompoundTag tag, HolderLookup.Provider lookup, RandomizableContainerBlockEntity be) {
		ResourceLocation id = ResourceLocation.tryParse(tag.getString("Table"));
		if (id == null) {
			return null;
		}
		SquadLootData d = new SquadLootData(ResourceKey.create(Registries.LOOT_TABLE, id));
		d.seed = tag.getLong("Seed");
		for (Tag t : tag.getList("Rolls", Tag.TAG_COMPOUND)) {
			CompoundTag r = (CompoundTag) t;
			SquadLootContainer c = new SquadLootContainer(be, be.getContainerSize());
			ContainerHelper.loadAllItems(r, c.getItems(), lookup);
			d.copies.put(r.getString("Key"), c);
		}
		for (Tag t : tag.getList("Bound", Tag.TAG_COMPOUND)) {
			CompoundTag b = (CompoundTag) t;
			d.bound.put(b.getUUID("P"), b.getString("Key"));
		}
		return d;
	}
}
