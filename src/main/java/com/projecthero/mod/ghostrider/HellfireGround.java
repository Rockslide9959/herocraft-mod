package com.projecthero.mod.ghostrider;

import java.util.ArrayDeque;
import java.util.Iterator;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the real fire Ghost Rider's chain and breath leave on the ground. One place lights it, so one set of rules holds: only
 * where he may build, only in air over something it can stand on, and never within reach of anything that burns, so it can't spread
 * into a build. Every patch goes out by itself after {@link GhostRiderConfig#GROUND_FIRE_TICKS}, and all of them when the server stops.
 */
public final class HellfireGround {
	private record Patch(ResourceKey<Level> dimension, BlockPos pos, long until) {
	}

	private static final ArrayDeque<Patch> PATCHES = new ArrayDeque<>();

	private HellfireGround() {
	}

	static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(server -> putOut(server, server.overworld().getGameTime()));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> putOut(server, Long.MAX_VALUE));
	}

	static void clearSessionState() {
		PATCHES.clear();
	}

	/** Lights the block at {@code pos} for a moment if the rules allow it. True if it burns now. */
	public static boolean light(ServerPlayer owner, BlockPos pos) {
		ServerLevel level = (ServerLevel) owner.level();
		if (PATCHES.size() >= GhostRiderConfig.GROUND_FIRE_MAX || !owner.mayBuild() || !level.isLoaded(pos) || !level.mayInteract(owner, pos)
				|| !level.getBlockState(pos).isAir() || !BaseFireBlock.canBePlacedAt(level, pos, Direction.UP) || nearFuel(level, pos)) {
			return false;
		}
		BlockPos at = pos.immutable();
		level.setBlock(at, BaseFireBlock.getState(level, at), 11);
		PATCHES.addLast(new Patch(level.dimension(), at, level.getServer().overworld().getGameTime() + GhostRiderConfig.GROUND_FIRE_TICKS));
		return true;
	}

	/** {@link #light} on the floor under or just above {@code at}. */
	public static boolean lightFloor(ServerPlayer owner, Vec3 at) {
		return light(owner, BlockPos.containing(at.x, GhostRiderAbilities.groundY(GhostRiderAbilities.level(owner), at) + 0.1, at.z));
	}

	/** Can fire at {@code pos} reach something that burns (vanilla spread: one sideways, one down, four up)? */
	public static boolean nearFuel(ServerLevel level, BlockPos pos) {
		for (BlockPos q : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 4, 1))) {
			if (level.isLoaded(q) && level.getBlockState(q).ignitedByLava()) {
				return true;
			}
		}
		return false;
	}

	/** Patches burning now (tests). */
	public static int burning() {
		return PATCHES.size();
	}

	private static void putOut(MinecraftServer server, long now) {
		for (Iterator<Patch> it = PATCHES.iterator(); it.hasNext();) {
			Patch p = it.next();
			if (p.until() > now) {
				return; // (lit in order: the rest are younger)
			}
			it.remove();
			ServerLevel level = server.getLevel(p.dimension());
			if (level != null) {
				BlockState s = level.getBlockState(p.pos());
				if (s.is(Blocks.FIRE) || s.is(Blocks.SOUL_FIRE)) {
					level.removeBlock(p.pos(), false);
				}
			}
		}
	}
}
