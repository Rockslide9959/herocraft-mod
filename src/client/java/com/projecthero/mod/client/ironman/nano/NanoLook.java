package com.projecthero.mod.client.ironman.nano;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.nanite.NaniteLooks;
import com.projecthero.mod.ironman.suit.EraFour;

import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/**
 * v0.18.11: what tells one nanotech suit's clip from another's: its pictures, the colour of everything hot, and its chest unit. The Mk XII
 * ({@link #WRAITH}) has no colours here: the painter's own numbers are its, and stay exactly as the user approved them.
 */
final class NanoLook {
	static final NanoLook WRAITH = new NanoLook("mark_12", null);
	private static final Map<String, NanoLook> ALL = new HashMap<>();

	final String suit;
	final ResourceLocation texture, glow;
	/** Linear: the hot colour; null for the Mk XII. */
	final float[] hot;
	/** The hot colour as it is drawn (RGB). */
	final int light;
	/** Which chest unit it has ({@link NanoUnits}), and the colour of the soft light in front of it: two of them have the film's or the comic's own. */
	final int mark, unit;

	private NanoLook(String suit, NaniteLooks.Look l) {
		this.suit = suit;
		texture = ProjectHeroMod.id("textures/armor/" + suit + ".png");
		glow = ProjectHeroMod.id("textures/armor/" + suit + "_glowmask.png");
		light = l == null ? 0xFF2A20 : l.glow();
		hot = l == null ? null : linear(l.glow(), 1f);
		mark = Integer.parseInt(suit.substring(5));
		unit = switch (mark) {
			case 12 -> 0xFF3020;
			case 16 -> 0xFF8A30; // warmer than its nanites' gold: that turned the lamp green
			case 17 -> 0x86E7EA;
			case 18 -> 0x80D4FF;
			case 20 -> 0xFFE2C4;
			default -> light;
		};
	}

	private static float[] linear(int rgb, float k) {
		return new float[] { NanoPainter.lin(rgb >> 16) * k, NanoPainter.lin(rgb >> 8) * k, NanoPainter.lin(rgb) * k };
	}

	/** Render thread only. */
	static NanoLook of(String suit) {
		return EraFour.is(suit) ? ALL.computeIfAbsent(suit, s -> new NanoLook(s, NaniteLooks.of(s))) : WRAITH;
	}
}
