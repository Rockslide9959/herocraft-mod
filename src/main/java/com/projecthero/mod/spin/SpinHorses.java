package com.projecthero.mod.spin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.18.5 (user: "you must always call the same horse to your location unless that horse died, never spawn in a duplicate horse"):
 * where each player's one horse (Valkyrie or the quest horse) is, so a whistle can always fetch <i>that</i> horse.
 *
 * <p>One record per owner, in the overworld's saved data (it keeps up while the owner is offline): the horse's UUID, its dimension
 * and last known block (written while it is loaded, as it loads and as its chunk unloads), whether it died (written in its death
 * event, never guessed from "can't find it"), and -- while it is sent away -- the whole horse, UUID included, so the next whistle
 * brings the same horse back. Persistent world data: nothing static to reset.
 */
public final class SpinHorses extends SavedData {
	private static final String NAME = "projecthero_spin_horses";

	public static final class Entry {
		public UUID horse;
		public ResourceKey<Level> dimension = Level.OVERWORLD;
		public BlockPos pos = BlockPos.ZERO;
		public boolean dead;
		public long deadAt;
		/** The sent-away horse, whole (with its id and UUID); empty while it is in the world. */
		public CompoundTag stash = new CompoundTag();

		public boolean stowed() {
			return !stash.isEmpty();
		}
	}

	private final Map<UUID, Entry> byOwner = new HashMap<>();

	public static SpinHorses get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(SpinHorses::new, SpinHorses::load, null), NAME);
	}

	private static SpinHorses load(CompoundTag tag, HolderLookup.Provider registries) {
		SpinHorses s = new SpinHorses();
		CompoundTag all = tag.getCompound("owners");
		for (String key : all.getAllKeys()) {
			CompoundTag c = all.getCompound(key);
			try {
				Entry e = new Entry();
				e.horse = c.getUUID("horse");
				ResourceLocation dim = ResourceLocation.tryParse(c.getString("dim"));
				e.dimension = dim == null ? Level.OVERWORLD : ResourceKey.create(Registries.DIMENSION, dim);
				e.pos = BlockPos.of(c.getLong("pos"));
				e.dead = c.getBoolean("dead");
				e.deadAt = c.getLong("deadAt");
				e.stash = c.getCompound("stash");
				s.byOwner.put(UUID.fromString(key), e);
			} catch (RuntimeException ignored) {
				// a damaged entry
			}
		}
		return s;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		CompoundTag all = new CompoundTag();
		byOwner.forEach((owner, e) -> {
			CompoundTag c = new CompoundTag();
			c.putUUID("horse", e.horse);
			c.putString("dim", e.dimension.location().toString());
			c.putLong("pos", e.pos.asLong());
			c.putBoolean("dead", e.dead);
			c.putLong("deadAt", e.deadAt);
			c.put("stash", e.stash);
			all.put(owner.toString(), c);
		});
		tag.put("owners", all);
		return tag;
	}

	public Entry entry(UUID owner) {
		return byOwner.get(owner);
	}

	/** {@code owner}'s record, but only if it is about {@code horse} (the one the Spin state names). */
	public Entry entryFor(UUID owner, String horse) {
		Entry e = byOwner.get(owner);
		return e != null && horse != null && e.horse.toString().equals(horse) ? e : null;
	}

	/** {@code horse} is {@code owner}'s horse and is in the world here, alive. */
	public void track(UUID owner, AbstractHorse horse) {
		Entry e = byOwner.get(owner);
		BlockPos at = horse.blockPosition();
		ResourceKey<Level> dim = horse.level().dimension();
		if (e != null && e.horse.equals(horse.getUUID()) && !e.dead && !e.stowed() && e.dimension == dim && e.pos.equals(at)) {
			return;
		}
		if (e == null || !e.horse.equals(horse.getUUID())) {
			e = new Entry();
			e.horse = horse.getUUID();
			byOwner.put(owner, e);
		}
		e.dimension = dim;
		e.pos = at;
		e.dead = false;
		e.stash = new CompoundTag();
		setDirty();
	}

	/** Only moves the record if it is about this horse (an old copy loading somewhere never takes it over). */
	public void trackIfRecorded(UUID owner, AbstractHorse horse) {
		Entry e = byOwner.get(owner);
		if (e != null && e.horse.equals(horse.getUUID()) && !e.dead && !e.stowed()) {
			track(owner, horse);
		}
	}

	/** It died (its death event). */
	public void markDead(UUID owner, UUID horse, long now) {
		Entry e = byOwner.get(owner);
		if (e != null && e.horse.equals(horse)) {
			e.dead = true;
			e.deadAt = now;
			e.stash = new CompoundTag();
			setDirty();
		}
	}

	/** Sent away: keep the whole horse, UUID and all. */
	public void stash(UUID owner, AbstractHorse horse, CompoundTag whole) {
		track(owner, horse);
		byOwner.get(owner).stash = whole;
		setDirty();
	}

	/** Its chunk loaded and it was not there: it is gone for good. */
	public void forget(UUID owner) {
		if (byOwner.remove(owner) != null) {
			setDirty();
		}
	}
}
