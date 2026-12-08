package com.projecthero.mod.space.mars.trials;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.space.mars.trials.place.TrialsPlan;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** v0.18.2 Trials of Ares: every team, saved with the overworld. This is the truth about who is a prisoner. */
public final class TrialsData extends SavedData {
	private static final String NAME = "projecthero_mars_trials";

	private final Map<Integer, TrialTeam> teams = new LinkedHashMap<>();
	private int nextId = 1;

	public static TrialsData get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(TrialsData::new, TrialsData::load, null), NAME);
	}

	private static TrialsData load(CompoundTag tag, HolderLookup.Provider regs) {
		TrialsData d = new TrialsData();
		d.nextId = Math.max(1, tag.getInt("next"));
		for (Tag t : tag.getList("teams", Tag.TAG_COMPOUND)) {
			TrialTeam team = TrialTeam.load((CompoundTag) t);
			if (!team.members.isEmpty()) {
				d.teams.put(team.id, team);
			}
		}
		return d;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider regs) {
		tag.putInt("next", nextId);
		ListTag list = new ListTag();
		teams.values().forEach(t -> list.add(t.save()));
		tag.put("teams", list);
		return tag;
	}

	public Collection<TrialTeam> teams() {
		return teams.values();
	}

	@Nullable
	public TrialTeam team(int id) {
		return teams.get(id);
	}

	@Nullable
	public TrialTeam teamOf(UUID player) {
		for (TrialTeam t : teams.values()) {
			if (t.members.containsKey(player)) {
				return t;
			}
		}
		return null;
	}

	/** A new team in the first free slot, or null when all {@link TrialsPlan#MAX_SLOTS} are taken. */
	@Nullable
	TrialTeam create(boolean champion) {
		boolean[] used = new boolean[TrialsPlan.MAX_SLOTS];
		for (TrialTeam t : teams.values()) {
			if (t.slot >= 0 && t.slot < used.length) {
				used[t.slot] = true;
			}
		}
		for (int s = 0; s < used.length; s++) {
			if (!used[s]) {
				TrialTeam t = new TrialTeam(nextId++, s, champion);
				teams.put(t.id, t);
				setDirty();
				return t;
			}
		}
		return null;
	}

	void remove(TrialTeam t) {
		teams.remove(t.id);
		setDirty();
	}
}
