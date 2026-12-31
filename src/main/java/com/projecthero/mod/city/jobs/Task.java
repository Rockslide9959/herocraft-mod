package com.projecthero.mod.city.jobs;

import java.util.List;

import com.projecthero.mod.waypoint.Guide;
import com.projecthero.mod.waypoint.SoftMark;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** One thing to do on a shift. Whatever it puts into the world it takes out again in {@link #clear}. */
abstract class Task {
	enum State {
		GOING, DONE,
		/** Over without the player: no pay. {@link #lost} says why. */
		LOST
	}

	final Shift shift;
	/** Where it is, for the address on the HUD. */
	BlockPos place;
	int age;

	Task(Shift shift) {
		this.shift = shift;
	}

	/** Finds something to do near the player. False if there is nothing of the kind right now. */
	abstract boolean start(ServerLevel level, ServerPlayer player);

	/** Every tick. */
	abstract State tick(ServerLevel level, ServerPlayer player);

	void clear(ServerLevel level) {
	}

	/** What to do, one or two short lines on the HUD. */
	abstract Component text();

	abstract void marks(ServerLevel level, List<JobPayloads.Mark> out);

	/** v0.18.11: the same as soft waypoints on the player's screen. */
	void guide(ServerLevel level, Guide g) {
		List<JobPayloads.Mark> all = new java.util.ArrayList<>();
		marks(level, all);
		all.forEach(m -> g.at(icon(), m.pos(), m.label()));
	}

	SoftMark.Icon icon() {
		return SoftMark.Icon.PLACE;
	}

	/** Emeralds for a player of the first rank. */
	abstract int pay();

	abstract int reputation();

	/** Why it is over, or null for nothing worth saying. */
	Component lost() {
		return null;
	}

	/** The work tool was used by the player on this shift. True if it did something. */
	boolean use(ServerLevel level, ServerPlayer player, JobToolItem.Kind tool, BlockPos at) {
		return false;
	}

	static MutableComponent tr(String key, Object... args) {
		return Component.translatable("job.projecthero.task." + key, args);
	}

	static double flat(LivingEntity e, BlockPos p) {
		return Math.hypot(e.getX() - p.getX() - 0.5, e.getZ() - p.getZ() - 0.5);
	}

	static boolean near(LivingEntity e, BlockPos p, double r) {
		return flat(e, p) <= r && Math.abs(e.getY() - p.getY()) <= r + 3;
	}
}
