package com.projecthero.mod.client.ironman.extremis;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.extremis.Undersheath;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.11: the inner suit's 48 pictures (128 x 128, laid out like a skin; 0 = nothing, 47 = the finished suit), in any colour, for wide and slim
 * arms. A colour's pictures are made once, one a tick as soon as somebody with that colour is around, so nothing is worked out while they play.
 */
public final class SheathPictures {
	public static final int FRAMES = 48;
	static final int N = 128;
	/** The gold the pictures are painted in, dark to light. */
	private static final int[] RAMP = { 0x35240F, 0x5E421F, 0x80602F, 0x9E7A42, 0xB69255, 0xCAA969, 0xDEC388, 0xF4E4B8 };
	private static final int KEPT = 6;
	private static final long OLD = 5 * 60 * 1000L;

	private record Key(int colour, boolean slim) {
	}

	private static final class Pictures {
		final ResourceLocation[] at = new ResourceLocation[FRAMES];
		int[] table;
		long used;
	}

	private static final Map<Key, Pictures> MADE = new HashMap<>();
	/** [slim][picture] pixels, as {@link NativeImage} has them (ABGR). */
	private static final int[][][] SOURCE = new int[2][][];

	private SheathPictures() {
	}

	/** Picture {@code frame} in {@code colour}, or null when the art can't be read. */
	public static ResourceLocation get(int colour, boolean slim, int frame) {
		Pictures p = pictures(colour, slim);
		if (p.at[frame] == null && source(slim) != null) {
			p.at[frame] = make(p, colour, slim, frame);
		}
		return p.at[frame];
	}

	/** One picture for the colour page, painted over whenever the colour changes: a dragged bar would leave hundreds behind. */
	private static DynamicTexture tried;
	private static ResourceLocation triedId;
	private static int triedColour;
	private static boolean triedSlim;

	static ResourceLocation preview(int colour, boolean slim) {
		if (colour == Undersheath.GOLD) {
			return get(colour, slim, FRAMES - 1);
		}
		if (source(slim) == null) {
			return null;
		}
		if (tried == null) {
			tried = new DynamicTexture(new NativeImage(N, N, true));
			triedId = ProjectHeroMod.id("dynamic/extremis_sheath/preview");
			Minecraft.getInstance().getTextureManager().register(triedId, tried);
		} else if (triedColour == colour && triedSlim == slim) {
			return triedId;
		}
		triedColour = colour;
		triedSlim = slim;
		paint(tried.getPixels(), source(slim)[FRAMES - 1], table(colour));
		tried.upload();
		return triedId;
	}

	private static void paint(NativeImage out, int[] from, int[] table) {
		for (int i = 0; i < from.length; i++) {
			int c = from[i];
			out.setPixelRGBA(i % N, i / N, table == null || c >>> 24 == 0 ? c : c & 0xFF000000 | table[light(c & 255, c >> 8 & 255, c >> 16 & 255)]);
		}
	}

	private static Pictures pictures(int colour, boolean slim) {
		Pictures p = MADE.computeIfAbsent(new Key(colour, slim), k -> new Pictures());
		p.used = net.minecraft.Util.getMillis();
		return p;
	}

	/** One more picture of this colour, if one is missing. True when it had to make one. */
	static boolean warm(int colour, boolean slim) {
		Pictures p = pictures(colour, slim);
		for (int i = FRAMES - 1; i >= 0; i--) {
			if (p.at[i] == null) {
				return get(colour, slim, i) != null;
			}
		}
		return false;
	}

	/** Colours nobody has worn for a while go. */
	static void tidy() {
		if (MADE.size() <= KEPT) {
			return;
		}
		long now = net.minecraft.Util.getMillis();
		MADE.values().removeIf(p -> {
			if (now - p.used < OLD) {
				return false;
			}
			release(p);
			return true;
		});
	}

	static void clear() {
		MADE.values().forEach(SheathPictures::release);
		if (triedId != null) {
			Minecraft.getInstance().getTextureManager().release(triedId);
			tried = null;
			triedId = null;
		}
		MADE.clear();
	}

	private static void release(Pictures p) {
		for (ResourceLocation id : p.at) {
			if (id != null) {
				Minecraft.getInstance().getTextureManager().release(id);
			}
		}
	}

	private static ResourceLocation make(Pictures p, int colour, boolean slim, int frame) {
		int[] from = source(slim)[frame];
		if (p.table == null && colour != Undersheath.GOLD) {
			p.table = table(colour);
		}
		NativeImage out = new NativeImage(N, N, true);
		paint(out, from, p.table);
		ResourceLocation id = ProjectHeroMod.id("dynamic/extremis_sheath/" + Integer.toHexString(colour) + (slim ? "s_" : "w_") + frame);
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(out));
		return id;
	}

	private static int light(int r, int g, int b) {
		return Math.min(255, (r * 299 + g * 587 + b * 114) / 1000);
	}

	/**
	 * What every lightness of the gold becomes in {@code colour} (BGR). The middle of the gold is the colour itself; dark and light ends keep their
	 * distance from it, so seams, studs and the jagged edge stay readable in black and in white too.
	 */
	static int[] table(int colour) {
		float[] mid = { colour >> 16 & 255, colour >> 8 & 255, colour & 255 };
		float l = light((int) mid[0], (int) mid[1], (int) mid[2]) / 255f;
		float to = l < .20f ? 255f : l > .88f ? 0f : -1f, k = l < .20f ? (.20f - l) / (1 - l) : l > .88f ? (l - .88f) / l : 0f;
		for (int i = 0; i < 3 && to >= 0; i++) {
			mid[i] += (to - mid[i]) * k;
		}
		int[] steps = new int[RAMP.length], out = new int[256];
		for (int i = 0; i < steps.length; i++) {
			steps[i] = light(RAMP[i] >> 16 & 255, RAMP[i] >> 8 & 255, RAMP[i] & 255);
		}
		for (int v = 0; v < 256; v++) {
			float at = v <= steps[0] ? 0 : 7;
			for (int i = 0; i < 7; i++) {
				if (v > steps[i] && v <= steps[i + 1]) {
					at = i + (v - steps[i]) / (float) (steps[i + 1] - steps[i]);
				}
			}
			at /= 7f;
			int c = 0;
			for (int i = 0; i < 3; i++) {
				float x = at < .5f ? mid[i] * (.22f + .78f * at * 2) : mid[i] + (255 - mid[i]) * .66f * (at * 2 - 1);
				c |= Math.max(0, Math.min(255, Math.round(x))) << 8 * i;
			}
			out[v] = c;
		}
		return out;
	}

	// ------------------------------------------------------------------ the art

	private static int[][] source(boolean slim) {
		int s = slim ? 1 : 0;
		if (SOURCE[s] == null) {
			SOURCE[s] = slim ? slim(source(false)) : read();
		}
		return SOURCE[s].length == 0 ? null : SOURCE[s];
	}

	private static int[][] read() {
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(ProjectHeroMod.id("textures/entity/iron_man/extremis/frames.png"));
				NativeImage sheet = NativeImage.read(in)) {
			int[][] out = new int[FRAMES][N * N];
			for (int f = 0; f < FRAMES; f++) {
				for (int i = 0; i < N * N; i++) {
					out[f][i] = sheet.getPixelRGBA(f % 8 * N + i % N, f / 8 * N + i / N);
				}
			}
			return out;
		} catch (Exception e) {
			ProjectHeroMod.LOGGER.warn("[ProjectHero] no pictures of the Extremis inner suit: {}", e.toString());
			return new int[0][];
		}
	}

	/** The arms from four skin pixels wide to three: of every front and back the two columns go that differ least from the next one. */
	private static int[][] slim(int[][] wide) {
		if (wide == null) {
			return new int[0][];
		}
		int[][] out = new int[FRAMES][];
		for (int f = 0; f < FRAMES; f++) {
			out[f] = wide[f].clone();
		}
		for (int[] arm : new int[][] { { 80, 32 }, { 64, 96 } }) {
			int u = arm[0], v = arm[1];
			int[] front = keep(wide[FRAMES - 1], u + 8, v + 8), back = keep(wide[FRAMES - 1], u + 24, v + 8);
			for (int f = 0; f < FRAMES; f++) {
				for (int y = v; y < v + 32; y++) {
					for (int x = u; x < u + 32; x++) {
						out[f][y * N + x] = 0;
					}
					boolean caps = y < v + 8;
					for (int i = 0; i < 6; i++) {
						out[f][y * N + u + 8 + i] = wide[f][y * N + u + 8 + front[i]];
						out[f][y * N + u + (caps ? 14 : 22) + i] = wide[f][y * N + (caps ? u + 16 + front[i] : u + 24 + back[i])];
					}
					for (int i = 0; i < 8 && !caps; i++) {
						out[f][y * N + u + i] = wide[f][y * N + u + i];
						out[f][y * N + u + 14 + i] = wide[f][y * N + u + 16 + i];
					}
				}
			}
		}
		return out;
	}

	private static int[] keep(int[] px, int x, int y) {
		java.util.List<Integer> left = new java.util.ArrayList<>(java.util.List.of(0, 1, 2, 3, 4, 5, 6, 7));
		while (left.size() > 6) {
			int best = 1;
			long least = Long.MAX_VALUE;
			for (int i = 1; i < left.size() - 1; i++) { // (the edges stay: the corner is there)
				long d = 0;
				for (int j = 0; j < 24; j++) {
					int a = px[(y + j) * N + x + left.get(i)], b = px[(y + j) * N + x + left.get(i + 1)];
					for (int s = 0; s < 24; s += 8) {
						d += Math.abs((a >> s & 255) - (b >> s & 255));
					}
				}
				if (d < least) {
					least = d;
					best = i;
				}
			}
			left.remove(best);
		}
		return left.stream().mapToInt(Integer::intValue).toArray();
	}
}
