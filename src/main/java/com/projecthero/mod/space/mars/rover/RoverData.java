package com.projecthero.mod.space.mars.rover;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: every Mars Rover and wreck in the world, with what is in its storage (saved with the Overworld). This is the truth; the entity is
 * only its body. A body whose {@code epoch} is behind its record's is a leftover and removes itself, and a record whose body is missing gets
 * a new one, so a rover can't be lost or doubled.
 */
public final class RoverData extends SavedData {
	private static final Factory<RoverData> FACTORY = new Factory<>(RoverData::new, RoverData::load, null);
	public static final int SLOTS = 27;

	public static final class Record {
		public final UUID id;
		/** Null until it has been repaired. */
		public UUID owner;
		/** The {@link Rovers.Fix} bits already done. */
		public int fixed;
		public int epoch = 1;
		public float yaw;
		public ResourceKey<Level> dim = Level.OVERWORLD;
		public Vec3 pos = Vec3.ZERO;
		/** The last firm ground it stood on, for when it falls out of the world. */
		public BlockPos safe = BlockPos.ZERO;
		/** Game time it was last driven. */
		public long used;
		/** v0.18.5: the wreck site ({@link RoverWrecks}' cell key) this rover came from, until it is driven away from it; null for none. */
		public Long site;
		/** v0.18.5: where its wreck lay. */
		public BlockPos sitePos = BlockPos.ZERO;
		public final SimpleContainer items = new SimpleContainer(SLOTS);
		int missing;

		Record(UUID id) {
			this.id = id;
		}

		public boolean running() {
			return fixed == Rovers.ALL_FIXED;
		}
	}

	private final Map<UUID, Record> rovers = new LinkedHashMap<>();
	/** The wreck sites that already have (or had) their wreck. */
	private final Set<Long> sites = new HashSet<>();
	/**
	 * v0.18.5: wreck sites waiting for a new wreck, and the game time they may have one ({@code -1}: the timer starts at the next check).
	 * A site is released when its rover is repaired and driven away, leaves Mars or is destroyed.
	 */
	private final Map<Long, Long> rearm = new java.util.HashMap<>();
	/** v0.18.5: sites from before 0.18.5 have been matched to their wrecks. */
	boolean sitesLinked;

	public static RoverData get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "projecthero_rovers");
	}

	public Record get(UUID id) {
		return rovers.get(id);
	}

	public Collection<Record> all() {
		return rovers.values();
	}

	public List<Record> of(UUID owner) {
		return rovers.values().stream().filter(r -> owner.equals(r.owner)).toList();
	}

	private Record add(UUID id) {
		Record r = new Record(id);
		r.items.addListener(c -> setDirty());
		rovers.put(id, r);
		return r;
	}

	public Record create(UUID id) {
		setDirty();
		return add(id);
	}

	public void remove(UUID id) {
		Record r = rovers.remove(id);
		if (r != null && r.site != null) {
			rearm.put(r.site, -1L);
		}
		setDirty();
	}

	/** v0.18.5: the site's rover has gone: a new wreck may lie there one Minecraft day from {@code now}. */
	public void release(Record r, long now) {
		if (r.site != null) {
			rearm.put(r.site, now + RoverWrecks.REARM_TICKS);
			r.site = null;
			setDirty();
		}
	}

	/** v0.18.5: may this used site have a new wreck now? Starts a pending timer. */
	public boolean rearmReady(long site, long now) {
		Long at = rearm.get(site);
		if (at == null) {
			return false;
		}
		if (at < 0) {
			rearm.put(site, now + RoverWrecks.REARM_TICKS);
			setDirty();
			return false;
		}
		return now >= at;
	}

	/** v0.18.5: the game time a released site re-arms, or null if it isn't waiting. */
	public Long rearmAt(long site) {
		return rearm.get(site);
	}

	void waitFor(long site, long at) {
		rearm.put(site, at);
		setDirty();
	}

	Set<Long> sites() {
		return sites;
	}

	/** Marks a site as used up. */
	public void claim(long site) {
		sites.add(site);
		rearm.remove(site);
		setDirty();
	}

	public boolean claimed(long site) {
		return sites.contains(site);
	}

	public static RoverData load(CompoundTag tag, HolderLookup.Provider lookup) {
		RoverData d = new RoverData();
		for (Tag t : tag.getList("Rovers", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) t;
			Record r = d.add(c.getUUID("Id"));
			r.owner = c.hasUUID("Owner") ? c.getUUID("Owner") : null;
			r.fixed = c.getInt("Fixed");
			r.epoch = c.getInt("Epoch");
			r.yaw = c.getFloat("Yaw");
			r.dim = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(c.getString("Dim")));
			r.pos = new Vec3(c.getDouble("X"), c.getDouble("Y"), c.getDouble("Z"));
			r.safe = BlockPos.of(c.getLong("Safe"));
			r.used = c.getLong("Used");
			if (c.contains("Site")) {
				r.site = c.getLong("Site");
				r.sitePos = BlockPos.of(c.getLong("SitePos"));
			}
			ContainerHelper.loadAllItems(c, r.items.getItems(), lookup);
		}
		for (long s : tag.getLongArray("Sites")) {
			d.sites.add(s);
		}
		for (Tag t : tag.getList("Rearm", Tag.TAG_COMPOUND)) {
			d.rearm.put(((CompoundTag) t).getLong("Site"), ((CompoundTag) t).getLong("At"));
		}
		d.sitesLinked = tag.getBoolean("SitesLinked");
		return d;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
		ListTag list = new ListTag();
		for (Record r : rovers.values()) {
			CompoundTag c = new CompoundTag();
			c.putUUID("Id", r.id);
			if (r.owner != null) {
				c.putUUID("Owner", r.owner);
			}
			c.putInt("Fixed", r.fixed);
			c.putInt("Epoch", r.epoch);
			c.putFloat("Yaw", r.yaw);
			c.putString("Dim", r.dim.location().toString());
			c.putDouble("X", r.pos.x);
			c.putDouble("Y", r.pos.y);
			c.putDouble("Z", r.pos.z);
			c.putLong("Safe", r.safe.asLong());
			c.putLong("Used", r.used);
			if (r.site != null) {
				c.putLong("Site", r.site);
				c.putLong("SitePos", r.sitePos.asLong());
			}
			ContainerHelper.saveAllItems(c, r.items.getItems(), lookup);
			list.add(c);
		}
		tag.put("Rovers", list);
		tag.put("Sites", new LongArrayTag(sites.stream().mapToLong(l -> l).toArray()));
		ListTag wait = new ListTag();
		rearm.forEach((s, at) -> {
			CompoundTag c = new CompoundTag();
			c.putLong("Site", s);
			c.putLong("At", at);
			wait.add(c);
		});
		tag.put("Rearm", wait);
		tag.putBoolean("SitesLinked", sitesLinked);
		return tag;
	}
}
