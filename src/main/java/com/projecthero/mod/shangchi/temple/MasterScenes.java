package com.projecthero.mod.shangchi.temple;

import java.util.List;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.11 Shang-Chi: where the cutscenes of the Temple Master's fight hook in. {@link #begin} is called once at the start of each change, before
 * anyone is moved or anything of the arena is made; until he is done with it nothing hurts anyone ({@link TempleMaster#scene}). A scene that takes
 * longer than what happens now makes {@link #length} larger: the change waits for it.
 */
public final class MasterScenes {
	/** The change into phase 1..5 is that number. */
	public static final int VICTORY = 6;

	private MasterScenes() {
	}

	/** {@code to}: the phase that begins, or {@link #VICTORY}. */
	static void begin(TempleMaster m, int to, List<ServerPlayer> all) {
		// (the cutscenes themselves: not built yet)
	}

	/** How many ticks the change into {@code to} waits before it goes on. */
	static int length(int to) {
		return 0;
	}
}
