package com.projecthero.mod.flight;

import java.util.Comparator;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: loads the world ahead of a fast flier. Vanilla loads a player's chunks four at a time, all around them, which is too slow
 * for a 100 b/s boost: the flier kept catching up with the edge and {@link DirectionalFlightModel#edgeLimit} held them back. This asks
 * for a narrow strip along the way they are flying first. The tickets run out by themselves.
 */
public final class FlightChunks {
	/** Blocks a tick below which vanilla keeps up alone (50 b/s). */
	public static final double FROM = 2.5;
	private static final int AHEAD_TICKS = 30, MAX_CHUNKS = 16;
	private static final TicketType<ChunkPos> TICKET = TicketType.create("projecthero_flight", Comparator.comparingLong(ChunkPos::toLong), 40);

	private FlightChunks() {
	}

	/** How many chunks ahead to load at {@code speed} blocks a tick: none when vanilla keeps up. */
	public static int ahead(double speed) {
		return speed < FROM ? 0 : Math.min(MAX_CHUNKS, Mth.ceil(speed * AHEAD_TICKS / 16.0) + 3);
	}

	static void tick(ServerPlayer p) {
		if (p.tickCount % 2 != 0) {
			return;
		}
		Vec3 v = p.getKnownMovement().multiply(1, 0, 1);
		int chunks = ahead(v.length());
		if (chunks == 0 || FlightSpeeds.of(p) == null) {
			return;
		}
		ServerLevel level = p.serverLevel();
		Vec3 step = v.normalize().scale(16.0);
		for (int i = 1; i <= chunks; i++) {
			ChunkPos c = new ChunkPos(Mth.floor(p.getX() + step.x * i) >> 4, Mth.floor(p.getZ() + step.z * i) >> 4);
			level.getChunkSource().addRegionTicket(TICKET, c, 2, c);
		}
	}
}
