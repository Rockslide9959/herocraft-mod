package com.projecthero.mod.client.incursion;

import java.util.BitSet;

import com.projecthero.mod.incursion.hold.HoldChart;
import com.projecthero.mod.incursion.hold.HoldChart.Note;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;

/** TEMP-HARNESS (not shipped): plays the notes with real key presses, once a frame. */
public final class HoldBot {
	public static boolean on = true;
	private static final BitSet hit = new BitSet();
	private static final int[] until = new int[HoldChart.LANES];
	private static boolean was;

	public static void frame(float partial) {
		boolean now = HoldClient.holding();
		if (now != was) {
			hit.clear();
			java.util.Arrays.fill(until, 0);
			was = now;
		}
		if (!now) {
			return;
		}
		int t = HoldClient.clock(partial);
		for (int i = 0; i < until.length; i++) {
			if (until[i] > 0 && t >= until[i]) {
				until[i] = 0;
				KeyMapping.set(KeyBindingHelper.getBoundKeyOf(HoldClient.key(i)), false);
			}
		}
		if (!on) {
			return;
		}
		for (Note n : HoldClient.upcoming(t + 20)) {
			if (n.at() <= t + 20 && n.at() > t - 130 && !hit.get(n.index())) {
				hit.set(n.index());
				KeyMapping.set(KeyBindingHelper.getBoundKeyOf(HoldClient.key(n.lane())), true);
				until[n.lane()] = n.length() > 0 ? n.end() - 20 : t + 70;
			}
		}
	}

	public static String state() {
		return "holding " + HoldClient.holding() + " clock " + HoldClient.clock(0) + " strength " + HoldClient.strength() + " locked " + HoldClient.locked();
	}

	public static void use() {
		var k = KeyBindingHelper.getBoundKeyOf(net.minecraft.client.Minecraft.getInstance().options.keyUse);
		KeyMapping.set(k, true);
		KeyMapping.click(k);
	}

	public static void useUp() {
		KeyMapping.set(KeyBindingHelper.getBoundKeyOf(net.minecraft.client.Minecraft.getInstance().options.keyUse), false);
	}
}
