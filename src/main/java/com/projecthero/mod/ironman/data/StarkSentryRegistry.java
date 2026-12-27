package com.projecthero.mod.ironman.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.17.7 (user: "make it so that you can call suits from anywhere in the same dimension, even if its in unloaded chunks"): where
 * every suit standing in Sentry Mode is, so one in an unloaded chunk can still be listed, found and recalled by the Micro-Repeaters.
 *
 * <p>The sentry entity writes its own record ({@code IronManSentryEntity}: when it is added, every second while it moves, and when
 * it is unloaded with its chunk) and removes it only when it is really gone (killed, discarded -- packed into a crate, stepped into,
 * called back). A record is the last known place; the recall loads that chunk under a ticket and finds the entity by its UUID
 * ({@code MicroRepeaterCall}); a record whose sentry is not there once the chunk has loaded is stale and dropped. Persistent world
 * data (the overworld's data storage), like {@link StarkPlatformRegistry} -- nothing static to reset.
 */
public final class StarkSentryRegistry extends SavedData {
	public static final String FILE_ID = ProjectHeroMod.MOD_ID + "_stark_sentries";

	/**
	 * One sentry: its owner, suit, dimension, last known feet block and when it first stepped out (game time). v0.18.11: {@code dock}, the
	 * platform it is flying home to, if it is.
	 */
	public record Entry(UUID sentry, UUID owner, String suitId, ResourceKey<Level> dimension, BlockPos pos, long since, Optional<BlockPos> dock,
			int charge, int integrity) {
		public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.CODEC.fieldOf("sentry").forGetter(Entry::sentry),
				UUIDUtil.CODEC.fieldOf("owner").forGetter(Entry::owner),
				Codec.STRING.fieldOf("suit").forGetter(Entry::suitId),
				ResourceKey.codec(Registries.DIMENSION).fieldOf("dim").forGetter(Entry::dimension),
				BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
				Codec.LONG.fieldOf("since").forGetter(Entry::since),
				BlockPos.CODEC.optionalFieldOf("dock").forGetter(Entry::dock),
				Codec.INT.optionalFieldOf("charge", -1).forGetter(Entry::charge), // (percent, for the menu; -1 = not known)
				Codec.INT.optionalFieldOf("integrity", -1).forGetter(Entry::integrity)).apply(i, Entry::new));
	}

	private final Map<UUID, Entry> bySentry = new HashMap<>();

	private static final SavedData.Factory<StarkSentryRegistry> FACTORY = new SavedData.Factory<>(
			StarkSentryRegistry::new, StarkSentryRegistry::load, DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);

	public static StarkSentryRegistry get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE_ID);
	}

	private static StarkSentryRegistry load(CompoundTag tag, HolderLookup.Provider registries) {
		StarkSentryRegistry reg = new StarkSentryRegistry();
		ListTag list = tag.getList("Sentries", Tag.TAG_COMPOUND);
		for (int i = 0; i < list.size(); i++) {
			Entry.CODEC.parse(NbtOps.INSTANCE, list.getCompound(i))
					.resultOrPartial(err -> ProjectHeroMod.LOGGER.warn("Dropping unreadable Stark sentry record: {}", err))
					.ifPresent(e -> reg.bySentry.put(e.sentry(), e));
		}
		return reg;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		ListTag list = new ListTag();
		for (Entry e : bySentry.values()) {
			Entry.CODEC.encodeStart(NbtOps.INSTANCE, e)
					.resultOrPartial(err -> ProjectHeroMod.LOGGER.warn("Failed to save Stark sentry record: {}", err))
					.ifPresent(list::add);
		}
		tag.put("Sentries", list);
		return tag;
	}

	/** Record (or move) a sentry. Keeps the first {@code since}; marks the data dirty only when something changed. */
	public void put(UUID sentry, UUID owner, String suitId, ResourceKey<Level> dimension, BlockPos pos, long now) {
		put(sentry, owner, suitId, dimension, pos, now, null);
	}

	/** {@code dock}: the platform it is flying home to, or null. */
	public void put(UUID sentry, UUID owner, String suitId, ResourceKey<Level> dimension, BlockPos pos, long now, BlockPos dock) {
		Optional<BlockPos> to = Optional.ofNullable(dock);
		Entry old = bySentry.get(sentry);
		if (old != null && old.owner().equals(owner) && old.suitId().equals(suitId) && old.dimension() == dimension && old.pos().equals(pos)
				&& old.dock().equals(to)) {
			return;
		}
		bySentry.put(sentry, new Entry(sentry, owner, suitId, dimension, pos, old == null ? now : old.since(), to, old == null ? -1 : old.charge(),
				old == null ? -1 : old.integrity()));
		setDirty();
	}

	/** v0.18.11: how full and how whole it is (percent). */
	public void condition(UUID sentry, int charge, int integrity) {
		Entry e = bySentry.get(sentry);
		if (e != null && (e.charge() != charge || e.integrity() != integrity)) {
			bySentry.put(sentry, new Entry(e.sentry(), e.owner(), e.suitId(), e.dimension(), e.pos(), e.since(), e.dock(), charge, integrity));
			setDirty();
		}
	}

	public void remove(UUID sentry) {
		if (bySentry.remove(sentry) != null) {
			setDirty();
		}
	}

	/** v0.18.11: every suit on its way to a platform. */
	public List<Entry> homebound() {
		List<Entry> out = new ArrayList<>();
		for (Entry e : bySentry.values()) {
			if (e.dock().isPresent()) {
				out.add(e);
			}
		}
		return out;
	}

	/** v0.18.11: it isn't going there any more. */
	public void undock(UUID sentry) {
		Entry e = bySentry.get(sentry);
		if (e != null && e.dock().isPresent()) {
			bySentry.put(sentry, new Entry(e.sentry(), e.owner(), e.suitId(), e.dimension(), e.pos(), e.since(), Optional.empty(), e.charge(), e.integrity()));
			setDirty();
		}
	}

	public Optional<Entry> get(UUID sentry) {
		return Optional.ofNullable(bySentry.get(sentry));
	}

	/** Every sentry {@code owner} has, newest (most recently stepped out of) first. */
	public List<Entry> ownedBy(UUID owner) {
		List<Entry> out = new ArrayList<>();
		for (Entry e : bySentry.values()) {
			if (e.owner().equals(owner)) {
				out.add(e);
			}
		}
		out.sort((a, b) -> Long.compare(b.since(), a.since()));
		return out;
	}
}
