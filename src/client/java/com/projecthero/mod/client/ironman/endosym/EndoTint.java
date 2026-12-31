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
		r[1] = now;
		return r[0];
	}

	/** What its (blue) light pictures are multiplied by. */
	public static int lights(Player p, float partial) {
		return mix(0xFFFFFFFF, 0xFFFF2A20, red(p, partial));
	}

	/** The same for anything that may wear it. */
	public static int lights(Entity wearer, int plain) {
		return wearer instanceof Player p ? mix(plain, 0xFFFF2A20, red(p, 0f)) : plain;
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
