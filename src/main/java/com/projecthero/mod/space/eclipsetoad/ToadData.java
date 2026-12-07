package com.projecthero.mod.space.eclipsetoad;

import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.18.2: what the Eclipse Toad must not forget (saved with the Overworld): the blocks its open stomachs replaced, put back when
 * the toad is gone for any reason (a crash included), and the rewards owed to fighters who were dead or offline when it died.
 */
public final class ToadData extends SavedData {
	private static final Factory<ToadData> FACTORY = new Factory<>(ToadData::new, ToadData::load, null);

	private record Room(ResourceLocation dimension, BlockPos corner, CompoundTag blocks) {
	}

	private final Map<UUID, Room> rooms = new HashMap<>();
	private final Map<UUID, Integer> owed = new HashMap<>();
	private long payAt;

	public static ToadData get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "projecthero_eclipse_toad");
	}

	void keep(UUID toad, ServerLevel level, BlockPos corner, StructureTemplate blocks) {
		rooms.put(toad, new Room(level.dimension().location(), corner, blocks.save(new CompoundTag())));
		setDirty();
	}

	/** Puts the rock back where this toad's stomach was. */
	void restore(MinecraftServer server, UUID toad) {
		Room r = rooms.remove(toad);
		if (r == null) {
			return;
		}
		setDirty();
		ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, r.dimension));
		if (level != null) {
			StructureTemplate t = new StructureTemplate();
			t.load(BuiltInRegistries.BLOCK.asLookup(), r.blocks);
			t.placeInWorld(level, r.corner, r.corner, new StructurePlaceSettings().setIgnoreEntities(true).setKnownShape(true), RandomSource.create(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
	}

	boolean hasRoom(UUID toad) {
		return rooms.containsKey(toad);
	}

	void owe(Collection<UUID> fighters, long from) {
		fighters.forEach(id -> owed.merge(id, 1, Integer::sum));
		payAt = from;
		setDirty();
	}

	public int owed(UUID player) {
		return owed.getOrDefault(player, 0);
	}

	/** Every second: rooms whose toad is gone are filled in, and rewards are handed over. */
	void tick(MinecraftServer server) {
		for (UUID id : rooms.keySet().toArray(UUID[]::new)) {
			ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, rooms.get(id).dimension));
			if (level == null || level.getEntity(id) == null) {
				restore(server, id);
			}
		}
		if (owed.isEmpty() || server.overworld().getGameTime() < payAt) {
			return;
		}
		for (Iterator<Map.Entry<UUID, Integer>> it = owed.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, Integer> e = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			if (p != null && p.isAlive()) {
				it.remove();
				setDirty();
				for (int i = 0; i < e.getValue(); i++) {
					EclipseToads.reward(p);
				}
			}
		}
	}

	private static ToadData load(CompoundTag tag, HolderLookup.Provider registries) {
		ToadData d = new ToadData();
		for (Tag x : tag.getList("rooms", Tag.TAG_COMPOUND)) {
			CompoundTag r = (CompoundTag) x;
			d.rooms.put(r.getUUID("toad"), new Room(ResourceLocation.parse(r.getString("dimension")), BlockPos.of(r.getLong("corner")), r.getCompound("blocks")));
		}
		for (Tag x : tag.getList("owed", Tag.TAG_COMPOUND)) {
			d.owed.put(((CompoundTag) x).getUUID("player"), ((CompoundTag) x).getInt("count"));
		}
		return d;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		ListTag list = new ListTag();
		rooms.forEach((id, r) -> {
			CompoundTag c = new CompoundTag();
			c.putUUID("toad", id);
			c.putString("dimension", r.dimension.toString());
			c.putLong("corner", r.corner.asLong());
			c.put("blocks", r.blocks);
			list.add(c);
		});
		tag.put("rooms", list);
		ListTag debts = new ListTag();
		owed.forEach((id, n) -> {
			CompoundTag c = new CompoundTag();
			c.putUUID("player", id);
			c.putInt("count", n);
			debts.add(c);
		});
		tag.put("owed", debts);
		return tag;
	}
}
