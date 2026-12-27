package com.projecthero.mod.city.jobs;

import java.util.UUID;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/** A player at work: which job, in which City, and how it is going. */
public final class Shift {
	public final UUID player;
	public final CityJob job;
	public final long city;
	public final ResourceKey<Level> dimension;
	int left;
	int rank;
	int done;
	int earned;
	/** Tasks handed out so far, to take turns between kinds. */
	int turn;
	/** Ticks until the next task. */
	int pause = 40;
	/** The crook of the last case or bounty, so the next one is somebody else. */
	int crook = -1;
	/** Ticks outside the City. */
	int away;
	Task task;

	Shift(UUID player, CityJob job, long city, ResourceKey<Level> dimension, int left) {
		this.player = player;
		this.job = job;
		this.city = city;
		this.dimension = dimension;
		this.left = left;
	}

	public int done() {
		return done;
	}

	public int secondsLeft() {
		return left / 20;
	}

	/** Without the task: after a restart there is a new one. */
	CompoundTag save() {
		CompoundTag t = new CompoundTag();
		t.putString("Job", job.id());
		t.putLong("City", city);
		t.putString("Dimension", dimension.location().toString());
		t.putInt("Left", left);
		t.putInt("Done", done);
		t.putInt("Earned", earned);
		t.putInt("Turn", turn);
		return t;
	}

	static Shift load(UUID player, CompoundTag t) {
		CityJob job = CityJob.byId(t.getString("Job"));
		ResourceLocation d = ResourceLocation.tryParse(t.getString("Dimension"));
		if (job == null || d == null || t.getInt("Left") <= 0) {
			return null;
		}
		Shift s = new Shift(player, job, t.getLong("City"), ResourceKey.create(Registries.DIMENSION, d), t.getInt("Left"));
		s.done = t.getInt("Done");
		s.earned = t.getInt("Earned");
		s.turn = t.getInt("Turn");
		return s;
	}
}
