package com.projecthero.mod.doctordoom;

import java.util.UUID;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.18.7: the world's Doomsday Clock bookkeeping: a scheduled start (1-2 days after a squad's third big boss), the replay
 * cooldown, and the tally of wins and losses. Overworld data storage ({@code projecthero_doctor_doom}).
 */
public final class DoomWorldState extends SavedData {
	private static final SavedData.Factory<DoomWorldState> FACTORY = new SavedData.Factory<>(DoomWorldState::new, DoomWorldState::load,
			DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);

	/** Overworld game time the event is due, or -1. */
	public long pendingAt = -1;
	/** Who earned it (the event opens near them if they are online). */
	public UUID pendingFor;
	/** The event may not be scheduled again before this overworld day. */
	public long cooldownUntilDay = -1;
	public int wins, losses, started;

	public static DoomWorldState get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "projecthero_doctor_doom");
	}

	public boolean onCooldown(long day) {
		return day < cooldownUntilDay;
	}

	private static DoomWorldState load(CompoundTag tag, HolderLookup.Provider registries) {
		DoomWorldState s = new DoomWorldState();
		s.pendingAt = tag.contains("PendingAt") ? tag.getLong("PendingAt") : -1;
		s.pendingFor = tag.hasUUID("PendingFor") ? tag.getUUID("PendingFor") : null;
		s.cooldownUntilDay = tag.contains("CooldownUntil") ? tag.getLong("CooldownUntil") : -1;
		s.wins = tag.getInt("Wins");
		s.losses = tag.getInt("Losses");
		s.started = tag.getInt("Started");
		return s;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putLong("PendingAt", pendingAt);
		if (pendingFor != null) {
			tag.putUUID("PendingFor", pendingFor);
		}
		tag.putLong("CooldownUntil", cooldownUntilDay);
		tag.putInt("Wins", wins);
		tag.putInt("Losses", losses);
		tag.putInt("Started", started);
		return tag;
	}
}
