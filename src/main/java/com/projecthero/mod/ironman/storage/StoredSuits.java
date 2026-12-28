package com.projecthero.mod.ironman.storage;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.18.11 (user: "Iron Man armours should be able to fly to you from storage boxes like chests"): where each player has put Iron Man pieces away.
 * Notes only, never the pieces: the container is asked again before anything leaves it. One file for the whole server, so that nobody's note is
 * made for a piece somebody else put there.
 */
public final class StoredSuits extends SavedData {
	private static final String FILE_ID = ProjectHeroMod.MOD_ID + "_stored_suits";

	/** {@code mask}: 1 helmet, 2 chest, 4 legs, 8 boots. {@code charge} / {@code integrity}: shares, as last seen. */
	public record Note(UUID owner, GlobalPos at, String suitId, int mask, float charge, float integrity, long since) {
		static final Codec<Note> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("owner").forGetter(Note::owner),
				GlobalPos.CODEC.fieldOf("at").forGetter(Note::at), Codec.STRING.fieldOf("suit").forGetter(Note::suitId), Codec.INT.fieldOf("mask").forGetter(Note::mask),
				Codec.FLOAT.fieldOf("charge").forGetter(Note::charge), Codec.FLOAT.fieldOf("integrity").forGetter(Note::integrity),
				Codec.LONG.fieldOf("since").forGetter(Note::since)).apply(i, Note::new));

		boolean same(UUID who, GlobalPos where, String suit) {
			return owner.equals(who) && at.equals(where) && suitId.equals(suit);
		}

		public boolean whole() {
			return mask == 15;
		}
	}

	private final List<Note> all = new ArrayList<>();

	public static StoredSuits get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(StoredSuits::new, StoredSuits::load, null), FILE_ID);
	}

	private static StoredSuits load(CompoundTag tag, HolderLookup.Provider registries) {
		StoredSuits s = new StoredSuits();
		Note.CODEC.listOf().parse(NbtOps.INSTANCE, tag.get("Suits")).resultOrPartial(ProjectHeroMod.LOGGER::warn).ifPresent(s.all::addAll);
		return s;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		Note.CODEC.listOf().encodeStart(NbtOps.INSTANCE, all).resultOrPartial(ProjectHeroMod.LOGGER::warn).ifPresent(t -> tag.put("Suits", t));
		return tag;
	}

	/** What {@code owner} has put away, wherever, the latest first. */
	public List<Note> of(UUID owner) {
		return all.stream().filter(n -> n.owner().equals(owner)).sorted((a, b) -> Long.compare(b.since(), a.since())).toList();
	}

	public List<Note> at(GlobalPos where) {
		return all.stream().filter(n -> n.at().equals(where)).toList();
	}

	public Optional<Note> find(UUID owner, GlobalPos where, String suitId) {
		return all.stream().filter(n -> n.same(owner, where, suitId)).findFirst();
	}

	/** {@code mask}'s pieces of {@code suitId} in there are {@code owner}'s, too. */
	public void add(UUID owner, GlobalPos where, String suitId, int mask, float charge, float integrity, long now) {
		int had = find(owner, where, suitId).map(Note::mask).orElse(0);
		set(new Note(owner, where, suitId, had | mask, charge, integrity, now));
	}

	/** Those pieces have left: their notes go too. */
	public void drop(UUID owner, GlobalPos where, String suitId, int mask) {
		find(owner, where, suitId).ifPresent(n -> set(new Note(owner, where, suitId, n.mask() & ~mask, n.charge(), n.integrity(), n.since())));
	}

	/** Of {@code suitId} only {@code there} is left at {@code where}, whoever's it is. */
	void only(GlobalPos where, String suitId, int there) {
		for (Note n : at(where)) {
			if (n.suitId().equals(suitId)) {
				drop(n.owner(), where, suitId, ~there);
			}
		}
	}

	private void set(Note now) {
		boolean was = all.removeIf(n -> n.same(now.owner(), now.at(), now.suitId()));
		if (now.mask() != 0) {
			all.add(now);
		}
		if (was || now.mask() != 0) {
			setDirty();
		}
	}
}
