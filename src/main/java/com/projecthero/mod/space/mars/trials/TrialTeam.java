package com.projecthero.mod.space.mars.trials;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.2 Trials of Ares: one group in the Trials. Saved with the world ({@link TrialsData}) except the running parts: a server that
 * stops during the kidnapping, the lift or a match brings everybody back in their cells.
 */
public final class TrialTeam {
	public enum Phase {
		/** The kidnapping ({@link Abduction}), up to waking in the cell. */
		ABDUCTION,
		PRISON,
		/** On the way up to the arena. */
		LIFT,
		FIGHT,
		/** The match is decided; the cheers (or the silence) before the black and the cells. */
		AFTER
	}

	public static final class Member {
		public final UUID id;
		public String name;
		public int cell;
		public int marks;
		/** Bought upgrades, kept for the whole run. */
		public int strength, vitality;
		/** Matches won with this team. */
		public int wins;
		/** Where they were taken from (or walked in as a champion). */
		public String dim = "";
		public double x, y, z;
		/** Down for this match: watching from the balcony. Not saved. */
		public boolean fallen;
		/** Took part in the running match. Not saved. */
		public boolean inMatch;
		/** Asked to surrender during a match: counts when it ends. */
		public boolean leaving;
		/** The team won while they were away: free when they come back. */
		public boolean wonAway;

		Member(UUID id, String name) {
			this.id = id;
			this.name = name;
		}
	}

	public final int id;
	public final int slot;
	public final boolean champion;
	public final Map<UUID, Member> members = new LinkedHashMap<>();
	/** The next (or running) match, 1..10. */
	public int match = 1;
	/** Losses in a row of that match. */
	public int losses;
	/** The Crowd bar, 0..100. */
	public float crowd;

	// ---- running state, not saved ----
	public Phase phase = Phase.PRISON;
	public int phaseTicks;
	@Nullable
	public Abduction abduction;
	@Nullable
	public ArenaRun run;
	/** Ticks everybody has stood on the lift. */
	int countdown;
	/** Ticks at least half of them have waited there for the others. */
	int waiting;
	boolean wonLast;
	public final java.util.Set<UUID> skipVotes = new java.util.HashSet<>();

	TrialTeam(int id, int slot, boolean champion) {
		this.id = id;
		this.slot = slot;
		this.champion = champion;
	}

	public Member add(ServerPlayer p) {
		Member m = members.get(p.getUUID());
		if (m == null) {
			m = new Member(p.getUUID(), p.getGameProfile().getName());
			boolean[] used = new boolean[64];
			members.values().forEach(o -> used[o.cell & 63] = true);
			while (m.cell < 63 && used[m.cell]) {
				m.cell++;
			}
			members.put(m.id, m);
		}
		m.dim = p.level().dimension().location().toString();
		m.x = p.getX();
		m.y = p.getY();
		m.z = p.getZ();
		return m;
	}

	public void phase(Phase p) {
		phase = p;
		phaseTicks = 0;
	}

	public List<ServerPlayer> online(MinecraftServer server) {
		List<ServerPlayer> out = new ArrayList<>();
		for (UUID id : members.keySet()) {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p != null) {
				out.add(p);
			}
		}
		return out;
	}

	CompoundTag save() {
		CompoundTag t = new CompoundTag();
		t.putInt("id", id);
		t.putInt("slot", slot);
		t.putBoolean("champion", champion);
		t.putInt("match", match);
		t.putInt("losses", losses);
		t.putFloat("crowd", crowd);
		ListTag list = new ListTag();
		for (Member m : members.values()) {
			CompoundTag c = new CompoundTag();
			c.putUUID("id", m.id);
			c.putString("name", m.name);
			c.putInt("cell", m.cell);
			c.putInt("marks", m.marks);
			c.putInt("strength", m.strength);
			c.putInt("vitality", m.vitality);
			c.putInt("wins", m.wins);
			c.putString("dim", m.dim);
			c.putDouble("x", m.x);
			c.putDouble("y", m.y);
			c.putDouble("z", m.z);
			c.putBoolean("leaving", m.leaving);
			c.putBoolean("won_away", m.wonAway);
			list.add(c);
		}
		t.put("members", list);
		return t;
	}

	static TrialTeam load(CompoundTag t) {
		TrialTeam team = new TrialTeam(t.getInt("id"), t.getInt("slot"), t.getBoolean("champion"));
		team.match = Math.max(1, t.getInt("match"));
		team.losses = t.getInt("losses");
		team.crowd = t.getFloat("crowd");
		for (Tag tag : t.getList("members", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) tag;
			Member m = new Member(c.getUUID("id"), c.getString("name"));
			m.cell = c.getInt("cell");
			m.marks = c.getInt("marks");
			m.strength = c.getInt("strength");
			m.vitality = c.getInt("vitality");
			m.wins = c.getInt("wins");
			m.dim = c.getString("dim");
			m.x = c.getDouble("x");
			m.y = c.getDouble("y");
			m.z = c.getDouble("z");
			m.leaving = c.getBoolean("leaving");
			m.wonAway = c.getBoolean("won_away");
			team.members.put(m.id, m);
		}
		return team;
	}
}
