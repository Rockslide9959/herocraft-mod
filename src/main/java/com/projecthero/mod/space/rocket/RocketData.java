package com.projecthero.mod.space.rocket;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.18.2: every rocket in the world (saved with the Overworld). This is the truth; the entity is only its body. An entity whose
 * {@code epoch} is behind its record's is a leftover copy and removes itself, and a record whose entity is missing gets a new one, so a
 * rocket can't be lost or doubled by a crash, an unloaded chunk or a recall.
 */
public final class RocketData extends SavedData {
	private static final Factory<RocketData> FACTORY = new Factory<>(RocketData::new, RocketData::load, null);

	public static final class Record {
		public final UUID id;
		public UUID owner;
		public int stage = 1, fuel, facing, epoch = 1;
		public ResourceKey<Level> dim = Level.OVERWORLD;
		public BlockPos base = BlockPos.ZERO;
		/** The pad it goes home to on Earth. */
		public BlockPos home;
		/** Where it last stood on each place, by {@link RocketMath.Place} ordinal. */
		public final BlockPos[] last = new BlockPos[RocketMath.Place.values().length];
		/** Set while it flies: where it will land. */
		public GlobalPos dest;
		/** Seconds its body has been missing (not saved). */
		int missing;

		Record(UUID id) {
			this.id = id;
		}

		public boolean flying() {
			return dest != null;
		}
	}

	private final Map<UUID, Record> rockets = new LinkedHashMap<>();

	public static RocketData get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "projecthero_rockets");
	}

	public Record get(UUID id) {
		return rockets.get(id);
	}

	public Collection<Record> all() {
		return rockets.values();
	}

	public List<Record> of(UUID owner) {
		return rockets.values().stream().filter(r -> owner.equals(r.owner)).toList();
	}

	Record create(UUID id) {
		Record r = new Record(id);
		rockets.put(id, r);
		setDirty();
		return r;
	}

	void remove(UUID id) {
		rockets.remove(id);
		setDirty();
	}

	/** Whether another rocket stands, or is about to land, within 9 blocks. */
	public boolean taken(ResourceKey<Level> dim, BlockPos at, UUID except) {
		for (Record r : rockets.values()) {
			if (!r.id.equals(except) && (!r.flying() && r.dim == dim && near(r.base, at) || r.flying() && r.dest.dimension() == dim && near(r.dest.pos(), at))) {
				return true;
			}
		}
		return false;
	}

	private static boolean near(BlockPos a, BlockPos b) {
		return Math.abs(a.getX() - b.getX()) < 9 && Math.abs(a.getZ() - b.getZ()) < 9;
	}

	static RocketData load(CompoundTag tag, HolderLookup.Provider lookup) {
		RocketData d = new RocketData();
		for (Tag t : tag.getList("Rockets", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) t;
			Record r = new Record(c.getUUID("Id"));
			r.owner = c.hasUUID("Owner") ? c.getUUID("Owner") : null;
			r.stage = c.getInt("Stage");
			r.fuel = c.getInt("Fuel");
			r.facing = c.getInt("Facing");
			r.epoch = c.getInt("Epoch");
			r.dim = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(c.getString("Dim")));
			r.base = BlockPos.of(c.getLong("Base"));
			r.home = c.contains("Home") ? BlockPos.of(c.getLong("Home")) : null;
			for (int i = 0; i < r.last.length; i++) {
				r.last[i] = c.contains("Last" + i) ? BlockPos.of(c.getLong("Last" + i)) : null;
			}
			r.dest = c.contains("Dest") ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, c.get("Dest")).result().orElse(null) : null;
			d.rockets.put(r.id, r);
		}
		return d;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
		ListTag list = new ListTag();
		for (Record r : rockets.values()) {
			CompoundTag c = new CompoundTag();
			c.putUUID("Id", r.id);
			if (r.owner != null) {
				c.putUUID("Owner", r.owner);
			}
			c.putInt("Stage", r.stage);
			c.putInt("Fuel", r.fuel);
			c.putInt("Facing", r.facing);
			c.putInt("Epoch", r.epoch);
			c.putString("Dim", r.dim.location().toString());
			c.putLong("Base", r.base.asLong());
			if (r.home != null) {
				c.putLong("Home", r.home.asLong());
			}
			for (int i = 0; i < r.last.length; i++) {
				if (r.last[i] != null) {
					c.putLong("Last" + i, r.last[i].asLong());
				}
			}
			if (r.dest != null) {
				GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, r.dest).result().ifPresent(t -> c.put("Dest", t));
			}
			list.add(c);
		}
		tag.put("Rockets", list);
		return tag;
	}
}
