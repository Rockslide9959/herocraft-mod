package com.projecthero.mod.client.sorter;

import java.util.List;

import com.projecthero.mod.ironman.sorter.SorterIndex;
import com.projecthero.mod.ironman.sorter.SorterNet;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * v0.18.7: the last search index / fetch queue the server sent for the Sorting Station screen that is open. Plain
 * data (item stacks and positions, no worlds or entities), cleared when the screen closes.
 */
public final class SorterSearchClient {
	private static BlockPos pos;
	private static List<SorterIndex.Entry> entries = List.of();
	private static List<SorterIndex.QueueLine> queue = List.of();
	private static Component note = Component.empty();
	/** Bumped on every sync, so the screen knows to re-filter. */
	private static int version;

	private SorterSearchClient() {
	}

	public static void accept(SorterNet.SyncPayload p) {
		pos = p.pos();
		entries = p.entries();
		queue = p.queue();
		note = p.note();
		version++;
	}

	public static boolean has(BlockPos station) {
		return pos != null && pos.equals(station);
	}

	public static List<SorterIndex.Entry> entries(BlockPos station) {
		return has(station) ? entries : List.of();
	}

	public static List<SorterIndex.QueueLine> queue(BlockPos station) {
		return has(station) ? queue : List.of();
	}

	public static Component note(BlockPos station) {
		return has(station) ? note : Component.empty();
	}

	public static int version() {
		return version;
	}

	public static void clear() {
		pos = null;
		entries = List.of();
		queue = List.of();
		note = Component.empty();
		version++;
	}
}
