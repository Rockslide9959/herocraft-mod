package com.projecthero.mod.space.mars.trials;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

import com.projecthero.mod.space.mars.trials.place.TrialsDetail;
import com.projecthero.mod.space.mars.trials.place.TrialsPlan;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Trials of Ares: the blocks of the Trials' dimension. Nothing a player, a mob or a power does can change the stone
 * ({@code TrialsSetBlockMixin} asks {@link #allows} for every block change). During a match powers may put blocks into the open air of
 * the arena (ice, webs, walls of earth) and take those away again; all of it is remembered and undone after the match. The chunks are
 * never saved, so even a crash leaves nothing behind.
 */
public final class TrialsWorld {
	/** Silent updates: no neighbour reactions, sent to the clients. */
	static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

	private static final TicketType<ChunkPos> TICKET = TicketType.create("projecthero_trials", Comparator.comparingLong(ChunkPos::toLong), 100);

	/** Blocks changed since the slot was last clean, and the hazards' own blocks (nobody may break those). By slot. */
	private static final Map<Integer, LongSet> CHANGED = new HashMap<>();
	private static final Map<Integer, LongSet> HELD = new HashMap<>();
	private static boolean building;

	private TrialsWorld() {
	}

	static void clearSessionState() {
		CHANGED.clear();
		HELD.clear();
		building = false;
	}

	/** Null when the datapack dimension is missing (gametest servers). */
	public static ServerLevel level(MinecraftServer server) {
		return server.getLevel(TrialsPlan.TRIALS);
	}

	/** The gate for every block change in the dimension. Server thread. */
	public static boolean allows(Level level, BlockPos pos, BlockState state) {
		if (building) {
			return true;
		}
		int slot = TrialsPlan.slotOf(pos.getX());
		TrialTeam team = Trials.teamInSlot(level.getServer(), slot);
		int x = pos.getX() - TrialsPlan.originX(slot);
		if (team == null || team.phase != TrialTeam.Phase.FIGHT && team.phase != TrialTeam.Phase.AFTER || pos.getY() < TrialsPlan.PIT_FLOOR
				|| (double) x * x + pos.getZ() * pos.getZ() > 156 * 156) {
			return false;
		}
		LongSet held = HELD.get(slot);
		if (held != null && held.contains(pos.asLong())) {
			return false;
		}
		LongSet changed = CHANGED.computeIfAbsent(slot, k -> new LongOpenHashSet());
		if (!changed.contains(pos.asLong())) {
			if (!TrialsDetail.original(x, pos.getY(), pos.getZ()).isAir()) {
				return false;
			}
			changed.add(pos.asLong());
		}
		return true;
	}

	/** The Trials' own block change. {@code held}: nobody can break it. */
	static void set(ServerLevel level, int slot, int x, int y, int z, BlockState state, boolean held) {
		BlockPos p = TrialsPlan.blockPos(slot, x, y, z);
		building = true;
		try {
			level.setBlock(p, state, QUIET, 64);
		} finally {
			building = false;
		}
		CHANGED.computeIfAbsent(slot, k -> new LongOpenHashSet()).add(p.asLong());
		LongSet h = HELD.computeIfAbsent(slot, k -> new LongOpenHashSet());
		if (held) {
			h.add(p.asLong());
		} else {
			h.remove(p.asLong());
		}
	}

	static void clear(ServerLevel level, int slot, int x, int y, int z) {
		set(level, slot, x, y, z, Blocks.AIR.defaultBlockState(), false);
	}

	/** Puts one block back as the slot was made. */
	static void restore(ServerLevel level, int slot, int x, int y, int z) {
		set(level, slot, x, y, z, TrialsDetail.original(x, y, z), false);
	}

	/** Puts everything back. */
	static void reset(ServerLevel level, int slot) {
		HELD.remove(slot);
		LongSet changed = CHANGED.remove(slot);
		if (changed == null) {
			return;
		}
		int ox = TrialsPlan.originX(slot);
		building = true;
		try {
			changed.forEach(l -> {
				BlockPos p = BlockPos.of(l);
				BlockState want = TrialsDetail.original(p.getX() - ox, p.getY(), p.getZ());
				if (level.hasChunkAt(p) && level.getBlockState(p) != want) {
					level.setBlock(p, want, QUIET, 64);
				}
			});
		} finally {
			building = false;
		}
	}

	/** Keeps the chunks round a slot-local spot loaded for the next 5 s. Call every couple of seconds. */
	static void keepLoaded(ServerLevel level, int slot, Vec3 local, int radius) {
		ChunkPos cp = new ChunkPos(BlockPos.containing(TrialsPlan.world(slot, local.x, local.y, local.z)));
		level.getChunkSource().addRegionTicket(TICKET, cp, radius, cp);
	}
}
