package com.projecthero.mod.client.shangchi;

import net.minecraft.client.Minecraft;

/** v0.18.11 Shang-Chi: this client's own ticks, with the part of the running one: smooth, and never set back by the server. */
final class ShangClock {
	private static long ticks;
	private static float partial;

	private ShangClock() {
	}

	static void tick() {
		if (!Minecraft.getInstance().isPaused()) {
			ticks++;
		}
	}

	static void frame(float p) {
		partial = p;
	}

	static double now() {
		return ticks + (double) partial;
	}
}
