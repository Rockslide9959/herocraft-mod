package com.projecthero.mod.client.ironman.endosym;

import java.util.HashMap;
import java.util.Map;

import com.projecthero.mod.ironman.endosym.EndoSymState;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** v0.18.11 Mk XVIII: its lights are blue, and turn red in a fight. */
public final class EndoTint {
	/** Entity id to how red it is (0..1) and the tick of that. */
	private static final Map<Integer, float[]> RED = new HashMap<>();

	private EndoTint() {
	}

	public static void clear() {
		RED.clear();
	}

	/** 0 blue .. 1 red, turning over a second. */
	public static float red(Player p, float partial) {
		float to = EndoSymState.of(p).fight() ? 1f : 0f, now = p.tickCount + partial;
		float[] r = RED.computeIfAbsent(p.getId(), k -> new float[] { to, now });
		float gone = Mth.clamp(now - r[1], 0f, 20f) / 20f;
		r[0] = r[0] < to ? Math.min(to, r[0] + gone) : Math.max(to, r[0] - gone);
		r[1] = now < r[1] - 20f ? now : Math.max(now, r[1]); // (a little figure of them on the screen may be a part of a tick ahead)
		return r[0];
	}

	/** Its lights when nothing is wrong. Deeper than they look: each is painted in it and then glows on top, which together is an icy blue. */
	public static final int CALM = 0xFF6B99FF;

	/** What its light pictures are multiplied by. */
	public static int lights(Player p, float partial) {
		return mix(CALM, 0xFFFF2A20, red(p, partial));
	}

	/** The same for anything that may wear it. */
	public static int lights(Entity wearer, int plain) {
		int calm = 0xFF000000;
		for (int s = 0; s < 24; s += 8) { // (dimmer as the suit runs low)
			calm |= (plain >>> s & 255) * (CALM >>> s & 255) / 255 << s;
		}
		return wearer instanceof Player p ? mix(calm, 0xFFFF2A20, red(p, 0f)) : calm;
	}

	/** Is the wearer inside the Hulkbuster Form? */
	public static boolean big(Player p) {
		return EndoSymState.swallowed(p);
	}

	public static int mix(int a, int b, float k) {
		int r = 0;
		for (int s = 0; s < 32; s += 8) {
			r |= Math.round(Mth.lerp(k, a >>> s & 255, b >>> s & 255)) << s;
		}
		return r;
	}
}
