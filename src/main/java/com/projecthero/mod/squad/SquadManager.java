package com.projecthero.mod.squad;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The server-wide squad roster, persisted on the overworld's {@code DimensionDataStorage} exactly like
 * {@link com.projecthero.mod.hammer.MjolnirRegistry} (the conventional place for server-global
 * {@link SavedData}), so a squad survives a restart and a member's relog.
 *
 * <p>Pending invitations are deliberately <em>not</em> saved: an invite is a live social offer with a
 * short life, and one left dangling across a server restart is noise rather than useful state.
 */
public final class SquadManager extends SavedData {
	private static final String FILE_ID = ProjectHeroMod.MOD_ID + "_squads";
	private static final String TAG_SQUADS = "Squads";
	/** v0.18.5: kicked-while-offline players -> the squad name, told on their next login. */
	private static final String TAG_KICK_NOTICES = "KickNotices";

	/** How long an invitation stands before it lapses. */
	public static final long INVITE_TICKS = 60L * 20L;
	/** Hard cap, so one squad cannot swallow a whole server and make friendly fire meaningless. */
	public static final int MAX_MEMBERS = 12;
	public static final int MAX_NAME_LENGTH = 24;

	/**
	 * See {@link com.projecthero.mod.hammer.MjolnirRegistry}'s own factory for why the
	 * {@link DataFixTypes} must be non-null even though nothing here needs fixing.
	 */
	private static final SavedData.Factory<SquadManager> FACTORY = new SavedData.Factory<>(
			SquadManager::new, SquadManager::load, DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);

	private final Map<UUID, Squad> squads = new LinkedHashMap<>();
	/** invitee -> (squad id -> game time the offer lapses). Transient by design. */
	private final Map<UUID, Map<UUID, Long>> invites = new HashMap<>();
	/**
	 * v0.18.5: players kicked while offline -> the name of the squad they were kicked from. Saved (unlike invites), so
	 * "you were kicked" still reaches them after a restart; dropped the moment they log in and are told.
	 */
	private final Map<UUID, String> kickNotices = new LinkedHashMap<>();

	public static SquadManager get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE_ID);
	}

	public static SquadManager get(ServerLevel level) {
		return get(level.getServer());
	}

	private static SquadManager load(CompoundTag tag, HolderLookup.Provider registries) {
		SquadManager manager = new SquadManager();
		ListTag list = tag.getList(TAG_SQUADS, Tag.TAG_COMPOUND);
		for (int i = 0; i < list.size(); i++) {
			Squad.CODEC.parse(NbtOps.INSTANCE, list.getCompound(i))
					.resultOrPartial(error -> ProjectHeroMod.LOGGER.warn("Dropping unreadable squad: {}", error))
					.ifPresent(squad -> manager.squads.put(squad.id(), squad));
		}
		CompoundTag notices = tag.getCompound(TAG_KICK_NOTICES);
		for (String key : notices.getAllKeys()) {
			try {
				manager.kickNotices.put(UUID.fromString(key), notices.getString(key));
			} catch (IllegalArgumentException ignored) {
				// a hand-edited save: skip the line rather than lose the roster
			}
		}
		return manager;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		ListTag list = new ListTag();
		for (Squad squad : squads.values()) {
			Squad.CODEC.encodeStart(NbtOps.INSTANCE, squad)
					.resultOrPartial(error -> ProjectHeroMod.LOGGER.warn("Failed to save squad: {}", error))
					.ifPresent(list::add);
		}
		tag.put(TAG_SQUADS, list);
		if (!kickNotices.isEmpty()) {
			CompoundTag notices = new CompoundTag();
			kickNotices.forEach((id, name) -> notices.putString(id.toString(), name));
			tag.put(TAG_KICK_NOTICES, notices);
		}
		return tag;
	}

	// ---------------- lookups ----------------

	public Squad squadOf(UUID player) {
		for (Squad squad : squads.values()) {
			if (squad.has(player)) {
				return squad;
			}
		}
		return null;
	}

	public Squad byId(UUID id) {
		return squads.get(id);
	}

	public List<Squad> all() {
		return new ArrayList<>(squads.values());
	}

	public boolean sameSquad(UUID a, UUID b) {
		if (a.equals(b)) {
			return false; // you can always hurt yourself
		}
		Squad squad = squadOf(a);
		return squad != null && squad.has(b) || com.projecthero.mod.space.mars.trials.Trials.sameTeam(a, b); // v0.18.2: one Trials team, one squad
	}

	// ---------------- mutation ----------------

	public Squad create(String name, UUID leader) {
		Squad squad = Squad.create(name, leader);
		squads.put(squad.id(), squad);
		setDirty();
		return squad;
	}

	public void addMember(Squad squad, UUID player) {
		squad.add(player);
		kickNotices.remove(player); // v0.18.5: rejoined before logging back in -- the old news is stale
		clearInvites(player);
		setDirty();
	}

	/**
	 * Take a player out of their squad. The leader leaving hands the squad to whoever is left; the last
	 * member leaving disbands it, so an empty squad can never linger and block the name.
	 */
	public void removeMember(Squad squad, UUID player) {
		squad.remove(player);
		if (squad.size() == 0) {
			squads.remove(squad.id());
		} else if (squad.leader().equals(player)) {
			squad.setLeader(squad.members().iterator().next());
		}
		setDirty();
	}

	/** v0.18.5: remember to tell {@code player} on their next login that they were kicked from {@code squadName}. */
	public void noteKick(UUID player, String squadName) {
		kickNotices.put(player, squadName);
		setDirty();
	}

	/** v0.18.5: the squad {@code player} was kicked from while offline (forgotten as it is read), or null. */
	public String takeKickNotice(UUID player) {
		String name = kickNotices.remove(player);
		if (name != null) {
			setDirty();
		}
		return name;
	}

	/** v0.18.5: a kick notice still waiting for {@code player}'s next login, or null (tests). */
	public String pendingKickNotice(UUID player) {
		return kickNotices.get(player);
	}

	public void disband(Squad squad) {
		squads.remove(squad.id());
		setDirty();
	}

	public void rename(Squad squad, String name) {
		squad.setName(name);
		setDirty();
	}

	/** v0.14.16: the leader's friendly-fire switch. */
	public void setFriendlyFire(Squad squad, boolean on) {
		squad.setFriendlyFire(on);
		setDirty();
	}

	// ---------------- invitations ----------------

	public void invite(Squad squad, UUID invitee, long now) {
		invites.computeIfAbsent(invitee, k -> new HashMap<>()).put(squad.id(), now + INVITE_TICKS);
	}

	/** The squad this player has a live invitation to, or {@code null}. {@code squadId} may be null for "any". */
	public Squad pendingInvite(UUID invitee, UUID squadId, long now) {
		Map<UUID, Long> pending = invites.get(invitee);
		if (pending == null) {
			return null;
		}
		pending.values().removeIf(expiry -> expiry <= now);
		for (Map.Entry<UUID, Long> e : pending.entrySet()) {
			if (squadId != null && !squadId.equals(e.getKey())) {
				continue;
			}
			Squad squad = squads.get(e.getKey());
			if (squad != null) {
				return squad;
			}
		}
		return null;
	}

	public List<Squad> pendingInvites(UUID invitee, long now) {
		List<Squad> out = new ArrayList<>();
		Map<UUID, Long> pending = invites.get(invitee);
		if (pending == null) {
			return out;
		}
		pending.values().removeIf(expiry -> expiry <= now);
		for (UUID id : pending.keySet()) {
			Squad squad = squads.get(id);
			if (squad != null) {
				out.add(squad);
			}
		}
		return out;
	}

	public void clearInvites(UUID invitee) {
		invites.remove(invitee);
	}
}
