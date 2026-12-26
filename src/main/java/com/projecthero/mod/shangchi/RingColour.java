package com.projecthero.mod.shangchi;

import com.projecthero.mod.shangchi.data.ShangState;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** v0.18.11 Shang-Chi (user): the one colour of his rings, picked with N. Saved in {@link ShangState#ringColour}, through death and a lost power. */
public final class RingColour {
	/** The film's orange, and the film's blue. */
	public static final int ORANGE = 0xFF7A18, BLUE = 0x2E8CFF;
	/** The colour screen's ready-made ones: id (the text's key) and colour. */
	public static final String[] PRESETS = { "orange", "blue", "red", "gold", "green", "jade", "cyan", "purple", "pink", "rose", "white", "crimson" };
	public static final int[] COLOURS = { ORANGE, BLUE, 0xFF2A1C, 0xFFC21E, 0x35E04A, 0x18D6A0, 0x35E6FF, 0x9A46FF, 0xFF5CC8, 0xFF8C86, 0xF2F6FF, 0xC01040 };

	private RingColour() {
	}

	public static int of(Player p) {
		ShangState s = ShangChi.peek(p);
		return s == null ? ORANGE : s.ringColour;
	}

	/** Any colour, but never so dark that the glow is gone. */
	public static int sane(int rgb) {
		float[] h = hsv(rgb & 0xFFFFFF);
		return h[2] < 0.4f ? rgb(h[0], h[1], 0.4f) : rgb & 0xFFFFFF;
	}

	/** From his colour screen. */
	public static void pick(ServerPlayer p, int rgb) {
		int c = sane(rgb);
		if (ShangChi.hasPower(p) && of(p) != c) {
			ShangChi.edit(p, s -> s.ringColour = c);
		}
	}

	/** Hue 0..360, saturation and brightness 0..1. */
	public static float[] hsv(int rgb) {
		float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, b = (rgb & 255) / 255f;
		float max = Math.max(r, Math.max(g, b)), d = max - Math.min(r, Math.min(g, b));
		float h = d < 1.0e-5f ? 0 : max == r ? 60 * ((g - b) / d) : max == g ? 60 * ((b - r) / d + 2) : 60 * ((r - g) / d + 4);
		return new float[] { h < 0 ? h + 360 : h, max <= 0 ? 0 : d / max, max };
	}

	public static int rgb(float hue, float sat, float val) {
		return Mth.hsvToRgb(Math.min(0.99999f, Mth.positiveModulo(hue, 360f) / 360f), Mth.clamp(sat, 0, 1), Mth.clamp(val, 0, 1)) & 0xFFFFFF;
	}
}
