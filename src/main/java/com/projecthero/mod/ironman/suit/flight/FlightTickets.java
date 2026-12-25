package com.projecthero.mod.ironman.suit.flight;

import java.util.Comparator;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/**
 * v0.18.11 suit flight: the land in front of a flying suit. Each chunk is asked for with a short ticket of our own that runs out by
 * itself two seconds after the last time it was wanted, so the loaded patch moves along with the suit and nothing is left behind. The
 * ticket only loads the blocks (level 33): no mobs, no crops, nothing ticks there. The server's own threads load and generate; nothing
 * here waits for them.
 */
final class FlightTickets {
	private static final TicketType<ChunkPos> TYPE = TicketType.create("projecthero_suit_flight", Comparator.comparingLong(ChunkPos::toLong), 40);
	/** Tickets asked for since the last {@link #take} (for the trials). */
	private static int asked;

	private FlightTickets() {
	}

	static void want(ServerLevel level, int cx, int cz) {
		if (level.getChunkSource().getChunkNow(cx, cz) == null) {
			asked++;
		}
		ChunkPos cp = new ChunkPos(cx, cz);
		level.getChunkSource().addRegionTicket(TYPE, cp, 0, cp);
	}

	static int take() {
		int n = asked;
		asked = 0;
		return n;
	}
}
