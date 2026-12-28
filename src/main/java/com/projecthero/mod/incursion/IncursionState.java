package com.projecthero.mod.incursion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

/** v0.18.11: where this world's Incursion stands ({@code data/projecthero_incursion.dat}). Everything a restart needs is in here. */
public final class IncursionState extends SavedData {
	private static final SavedData.Factory<IncursionState> FACTORY = new SavedData.Factory<>(IncursionState::new, IncursionState::load,
			DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);

	public enum Phase {
		/** Nothing going on. */
		NONE,
		/** The opening scene plays round the machine. */
		SCENE,
		/** The other Earth is on its way. */
		COUNTDOWN
	}

	public Phase phase = Phase.NONE;
	/** Where the machine stands or stood, and which way it fired. */
	public BlockPos gate = BlockPos.ZERO;
	public Direction facing = Direction.NORTH;
	/** Overworld game time the scene began, and whether it is the short one. */
	public long sceneStart;
	public boolean shortScene;
	/** Ticks with somebody online until the other Earth arrives, and how many there were at first. */
	public int remaining, total;
	/** How fast the days pass: 1 as usual, 0.5 half as fast, 0 they stand still. For whoever holds the other Earth up. */
	public float pace = 1;
	/** What of a tick has passed at that pace (never saved: less than a tick). */
	private float part;
	/** How far the other Earth is pushed back up on the last day, 0 to 1; only to look at. */
	public float lift;
	public boolean witchBeaten;
	/** Ticks with somebody online before the next one can be started. */
	public int rest;
	/** Ticks with somebody online that Latveria leaves its visitors alone (Doom was beaten there). */
	public int quiet;
	public int started;
	/** Who stands in the way in Doom's castle ({@code LatveriaCastle}), and how much of him is left (0..1, 0 = he hasn't fought yet). */
	public int castle;
	public float doomLeft;
	/** The Superior Spider-Man's answer ({@code OtherEarth}): 0 nobody has found him yet, 1 he helps, 2 he refuses. */
	public int answer;
	/** Ticks with somebody online that he stays down after he was beaten, and how much of him was left when the last one left him (0..1). */
	public int superiorDown;
	public float superiorLeft;
	/** The two machines ({@code machines.Machines}). */
	public final com.projecthero.mod.incursion.machines.MachineState machines = new com.projecthero.mod.incursion.machines.MachineState();
	/** Doom was beaten once: his Earth can be visited through the Gate. */
	public boolean visits;
	/** Who has met him in this Incursion. */
	public final java.util.Set<java.util.UUID> met = new java.util.HashSet<>();

	public static IncursionState get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "projecthero_incursion");
	}

	public boolean running() {
		return phase != Phase.NONE;
	}

	/** One tick with somebody online: whether one of the countdown is gone. */
	public boolean pass() {
		part += Math.max(0, Math.min(1, pace));
		if (part < 0.9999f) {
			return false;
		}
		part = Math.max(0, part - 1);
		remaining--;
		return true;
	}

	/** 1 on the first day. */
	public int day() {
		return phase == Phase.NONE ? 0 : 1 + Math.max(0, total - Math.max(1, remaining)) / Incursion.DAY;
	}

	public int days() {
		return Math.max(1, (total + Incursion.DAY - 1) / Incursion.DAY);
	}

	public static IncursionState load(CompoundTag tag, HolderLookup.Provider registries) {
		IncursionState s = new IncursionState();
		try {
			s.phase = Phase.valueOf(tag.getString("Phase"));
		} catch (IllegalArgumentException e) {
			s.phase = Phase.NONE;
		}
		s.gate = BlockPos.of(tag.getLong("Gate"));
		Direction d = Direction.byName(tag.getString("Facing"));
		s.facing = d == null || d.getAxis().isVertical() ? Direction.NORTH : d;
		s.sceneStart = tag.getLong("SceneStart");
		s.shortScene = tag.getBoolean("ShortScene");
		s.remaining = tag.getInt("Remaining");
		s.total = tag.getInt("Total");
		s.pace = tag.contains("Pace") ? tag.getFloat("Pace") : 1;
		s.lift = tag.getFloat("Lift");
		s.witchBeaten = tag.getBoolean("WitchBeaten");
		s.rest = tag.getInt("Rest");
		s.quiet = tag.getInt("LatveriaQuiet");
		s.started = tag.getInt("Started");
		s.castle = Math.max(0, Math.min(2, tag.getInt("Castle")));
		s.doomLeft = tag.getFloat("DoomLeft");
		s.answer = Math.max(0, Math.min(2, tag.getInt("Answer")));
		s.superiorDown = tag.getInt("SuperiorDown");
		s.superiorLeft = tag.getFloat("SuperiorLeft");
		s.visits = tag.getBoolean("Visits");
		s.machines.load(tag.getCompound("Machines"));
		for (net.minecraft.nbt.Tag t : tag.getList("Met", net.minecraft.nbt.Tag.TAG_INT_ARRAY)) {
			s.met.add(net.minecraft.nbt.NbtUtils.loadUUID(t));
		}
		return s;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putString("Phase", phase.name());
		tag.putLong("Gate", gate.asLong());
		tag.putString("Facing", facing.getName());
		tag.putLong("SceneStart", sceneStart);
		tag.putBoolean("ShortScene", shortScene);
		tag.putInt("Remaining", remaining);
		tag.putInt("Total", total);
		tag.putFloat("Pace", pace);
		tag.putFloat("Lift", lift);
		tag.putBoolean("WitchBeaten", witchBeaten);
		tag.putInt("Rest", rest);
		tag.putInt("LatveriaQuiet", quiet);
		tag.putInt("Started", started);
		tag.putInt("Castle", castle);
		tag.putFloat("DoomLeft", doomLeft);
		tag.putInt("Answer", answer);
		tag.putInt("SuperiorDown", superiorDown);
		tag.putFloat("SuperiorLeft", superiorLeft);
		tag.putBoolean("Visits", visits);
		tag.put("Machines", machines.save());
		net.minecraft.nbt.ListTag all = new net.minecraft.nbt.ListTag();
		met.forEach(id -> all.add(net.minecraft.nbt.NbtUtils.createUUID(id)));
		tag.put("Met", all);
		return tag;
	}
}
