package com.projecthero.mod.ironman.drone;

import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;

/**
 * v0.18.11 (user: "fight with it from far away"): while a Mind Link holds, the game treats the suit as the place its pilot looks from. The
 * land round the suit is kept loaded with one ticket of the pilot's own, and the pilot is sent that land, the creatures on it and what is
 * heard and seen there instead of what is round their body (the {@code RemoteEyes*Mixin}s). The body's own land stays loaded on the server,
 * as for every player. One ticket a pilot; it goes with the link ({@link #release}), and runs out by itself if nobody renews it.
 */
public final class RemoteEyes {
	/** Whole chunks this far round the suit; creatures live two chunks less far. */
	public static final int CHUNKS = 6;
	private static final int RENEW = 20, LOOK_AROUND = 4;
	private static final TicketType<UUID> TICKET = TicketType.create("projecthero_mind_link", Comparator.<UUID>naturalOrder(), 60);

	private record Held(ServerLevel level, ChunkPos at) {
	}

	private static final Map<UUID, Held> HELD = new ConcurrentHashMap<>();

	private RemoteEyes() {
	}

	/** The suit this player looks out of, or null: they look out of their own eyes. */
	public static IronManDroneEntity of(ServerPlayer p) {
		IronManDroneEntity d = IronManDrones.raw(p.getUUID());
		return d != null && d.mind() && d.isPiloted() && !d.isRemoved() && d.level() == p.level() && p.isAlive() ? d : null;
	}

	/** Where this player looks from. */
	public static Entity at(ServerPlayer p) {
		IronManDroneEntity d = of(p);
		return d != null ? d : p;
	}

	/** Every tick of the player: the land moves along with the suit. */
	public static void tick(ServerPlayer p) {
		IronManDroneEntity d = of(p);
		if (d == null) {
			IronManDroneEntity lost = IronManDrones.raw(p.getUUID());
			if (lost != null && lost.mind() && lost.isPiloted() && !lost.isRemoved()) {
				lost.ownerGone(); // dead or in another dimension: the suit stands up while its land is still there
			}
			release(p.getUUID());
			return;
		}
		ServerLevel level = p.serverLevel();
		ChunkPos now = d.chunkPosition();
		Held had = HELD.get(p.getUUID());
		boolean moved = had == null || had.level() != level || !had.at().equals(now);
		if (moved) {
			level.getChunkSource().addRegionTicket(TICKET, now, CHUNKS, p.getUUID());
			HELD.put(p.getUUID(), new Held(level, now));
			if (had != null) {
				had.level().getChunkSource().removeRegionTicket(TICKET, had.at(), CHUNKS, p.getUUID());
			}
		} else if (p.tickCount % RENEW == 0) {
			level.getChunkSource().addRegionTicket(TICKET, now, CHUNKS, p.getUUID());
		}
		if (moved || p.tickCount % LOOK_AROUND == 0) {
			level.getChunkSource().move(p); // (their body sends no steps, and that is when the game looks who can see what)
		}
	}

	/** The link is over: its land goes, and the player is sent their own again. */
	static void release(UUID player) {
		Held had = HELD.remove(player);
		if (had != null) {
			had.level().getChunkSource().removeRegionTicket(TICKET, had.at(), CHUNKS, player);
		}
	}

	/** For the gametests: the chunk held for this player, or null. */
	public static ChunkPos held(ServerPlayer p) {
		Held h = HELD.get(p.getUUID());
		return h == null ? null : h.at();
	}

	static void clear() {
		HELD.clear(); // (tickets with a time are never saved)
	}

	/** {@code Mob.checkDespawn}: a linked suit counts as its pilot being there, or every monster more than 128 blocks from the body would vanish. */
	public static double nearer(Entity mob, double toPlayer) {
		double best = toPlayer;
		for (IronManDroneEntity d : IronManDrones.all()) {
			if (d.mind() && d.isPiloted() && !d.isRemoved() && d.level() == mob.level()) {
				best = Math.min(best, d.distanceToSqr(mob));
			}
		}
		return best;
	}
}
