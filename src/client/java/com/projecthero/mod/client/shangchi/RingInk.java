package com.projecthero.mod.client.shangchi;

import java.util.HashMap;
import java.util.Map;

import com.projecthero.mod.shangchi.RingColour;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11 Shang-Chi: one ring colour as light: everything about the rings (engraving, glow, trails, strands, sparks, HUD, wheel, dragon) asks
 * this for its colour, so nothing keeps one of its own. Warm colours burn like molten metal, cool ones and white crackle like lightning.
 */
final class RingInk {
	private static final Map<Integer, RingInk> ALL = new HashMap<>();
	/** The colour screen's pick, before he keeps it: his own rings show it at once, on this client only. -1 = none. */
	static int preview = -1;

	/** The colour as he picked it (0xRRGGBB). */
	final int rgb;
	/** Lightning instead of embers. */
	final boolean cool;
	/** The light: dark edge, the colour itself, nearly white, white-hot. */
	private final int low, mid, hot, core;

	private RingInk(int colour) {
		rgb = colour & 0xFFFFFF;
		float[] h = RingColour.hsv(rgb);
		boolean pale = h[1] < 0.18f;
		cool = pale || h[0] > 72 && h[0] < 345;
		float v = Math.max(h[2], 0.92f);
		mid = RingColour.rgb(h[0], h[1], v);
		// the edge of a flame is redder, the edge of a spark bluer
		float edge = cool ? (h[0] > 90 && h[0] < 230 ? h[0] + 10 : h[0]) : h[0] > 180 ? h[0] : Math.max(0, h[0] - 15);
		low = pale ? 0x8FA2C4 : RingColour.rgb(edge, Math.min(1, h[1] * 1.12f), v * 0.92f);
		// molten metal gets yellower before it gets white; lightning only paler
		float warm = h[0] >= 345 ? h[0] - 360 : h[0], gold = Math.max(warm, Math.min(46, warm + 17));
		hot = cool ? mix(mid, 0xFFFFFF, 0.45f) : RingColour.rgb((gold + 360) % 360, h[1] * 0.72f, 1);
		core = cool ? mix(mid, 0xFFFFFF, 0.86f) : RingColour.rgb((Math.max(gold, Math.min(50, warm + 26)) + 360) % 360, h[1] * 0.24f, 1);
	}

	static RingInk of(int colour) {
		if (ALL.size() > 200) {
			ALL.clear(); // (dragging the colour bars makes many)
		}
		return ALL.computeIfAbsent(colour & 0xFFFFFF, RingInk::new);
	}

	static RingInk of(Player p) {
		return of(preview >= 0 && p == Minecraft.getInstance().player ? preview : RingColour.of(p));
	}

	/** From white-hot (1) through the colour (0.5) to its dark edge (0). */
	int at(float heat, float alpha) {
		heat = Mth.clamp(heat, 0, 1);
		int c = heat < 0.5f ? mix(low, mid, heat * 2) : heat < 0.8f ? mix(mid, hot, (heat - 0.5f) / 0.3f) : mix(hot, core, (heat - 0.8f) / 0.2f);
		return Math.round(255 * Mth.clamp(alpha, 0, 1)) << 24 | c;
	}

	/** For the HUD and the menus: the colour, lighter ({@code k} > 0) or darker (< 0), solid. */
	int solid(float k) {
		return 0xFF000000 | (k >= 0 ? mix(mid, 0xFFFFFF, k) : mix(mid, 0x08080A, -k));
	}

	/** White with this much of the colour in it. */
	int tint(float k) {
		return mix(0xFFFFFF, mid, k);
	}

	/** {@link #tint} times {@code v} (0..1), solid: for textures that are added on top. */
	int glow(float heat, float v) {
		int c = at(heat, 1);
		v = Mth.clamp(v, 0, 1);
		return 0xFF000000 | Math.round((c >> 16 & 255) * v) << 16 | Math.round((c >> 8 & 255) * v) << 8 | Math.round((c & 255) * v);
	}

	static int mix(int a, int b, float t) {
		int r = Math.round(Mth.lerp(t, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(t, a >> 8 & 255, b >> 8 & 255)), l = Math.round(Mth.lerp(t, a & 255, b & 255));
		return r << 16 | g << 8 | l;
	}
}
