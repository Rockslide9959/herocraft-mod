package com.projecthero.mod.space.mars.api;

import org.jetbrains.annotations.Nullable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** v0.18.2 Mars: what the other Mars packages ask the Trials. Implemented by {@code space/mars/trials}. */
public final class MarsTrials {
	/** Filled in by the trials package at start-up. */
	public interface Backend {
		boolean captive(Player player);

		@Nullable
		TrialArena arenaOf(Entity entity);

		boolean enterAsChampion(ServerPlayer player);
	}

	private static Backend backend;

	private MarsTrials() {
	}

	public static void backend(Backend b) {
		backend = b;
	}

	/** Being kidnapped, in the prison or in the arena right now. Works on both sides for a client's own player. */
	public static boolean captive(Player player) {
		return backend != null && backend.captive(player);
	}

	/** The running match this entity (an enemy or a fighting player) belongs to, or null. Server only. */
	@Nullable
	public static TrialArena arenaOf(Entity entity) {
		return backend == null ? null : backend.arenaOf(entity);
	}

	/**
	 * A free player asks to fight again (an arena gate or herald in a city): takes them and willing squadmates nearby to the harder
	 * version. False (with a message to them) if it can't happen now. They can leave it whenever they like.
	 */
	public static boolean enterAsChampion(ServerPlayer player) {
		return backend != null && backend.enterAsChampion(player);
	}
}
