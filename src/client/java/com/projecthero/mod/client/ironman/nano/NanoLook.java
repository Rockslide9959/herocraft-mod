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
	/** Linear: the hot colour, the unit's claws and its housing; null for the Mk XII. */
	final float[] hot, plate, dark;
	/** The hot colour as it is drawn (RGB). */
	final int light;

	private NanoLook(String suit, NaniteLooks.Look l) {
		this.suit = suit;
		texture = ProjectHeroMod.id("textures/armor/" + suit + ".png");
		glow = ProjectHeroMod.id("textures/armor/" + suit + "_glowmask.png");
		light = l == null ? 0xFF2A20 : l.glow();
		hot = l == null ? null : linear(l.glow(), 1f);
		plate = l == null ? null : linear(l.plate(), .5f);
		dark = l == null ? null : linear(l.dark(), .7f);
	}

	private static float[] linear(int rgb, float k) {
		return new float[] { NanoPainter.lin(rgb >> 16) * k, NanoPainter.lin(rgb >> 8) * k, NanoPainter.lin(rgb) * k };
	}

	/** Render thread only. */
	static NanoLook of(String suit) {
		return EraFour.is(suit) ? ALL.computeIfAbsent(suit, s -> new NanoLook(s, NaniteLooks.of(s))) : WRAITH;
	}
}
