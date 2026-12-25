package com.projecthero.mod.client.greenlantern;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.greenlantern.GreenLanternLook;
import com.projecthero.mod.greenlantern.GreenLanternShade;
import com.projecthero.mod.greenlantern.GreenLanternSuitStyle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

/**
 * v0.18.11 Customize tab: the texture of a {@link GreenLanternLook} -- one suit's body, any mask over it, each in its own green.
 * Built once per combination and shared by everyone wearing it; the ones nobody has drawn for a while are freed when there are
 * more than {@link #KEEP}. A look nobody changed is simply the suit's own file.
 */
public final class GreenLanternSuitTextures {
	static final int SIZE = 64;
	/** Rows 0..15 of a skin are the head (and hat): the mask. */
	static final int HEAD_ROWS = 16;
	private static final int KEEP = 40;
	/** Never free a texture drawn this recently (ms): it may still be waiting in this frame's buffers. */
	private static final long FRESH_MS = 3000L;

	private static final class Entry {
		int[] pixels;
		ResourceLocation id;
		boolean dynamic;
		long used;
	}

	/** drawKey -> texture, least recently used first. */
	private static final Map<Integer, Entry> CACHE = new LinkedHashMap<>(32, 0.75f, true);
	/** The suits' own files, decoded once (ARGB). */
	private static final Map<GreenLanternSuitStyle, int[]> SOURCES = new HashMap<>();

	private GreenLanternSuitTextures() {
	}

	/** The texture to draw {@code look} with. */
	public static ResourceLocation texture(GreenLanternLook look) {
		return entry(look).id;
	}

	/** The look's 64 x 64 texels (ARGB); do not write to it. */
	public static int[] pixels(GreenLanternLook look) {
		return entry(look).pixels;
	}

	/** How many combinations are held right now (tests / harnesses). */
	public static int held() {
		return CACHE.size();
	}

	private static Entry entry(GreenLanternLook look) {
		int key = look.drawKey();
		long now = System.currentTimeMillis();
		Entry e = CACHE.get(key);
		if (e == null) {
			e = new Entry();
			e.pixels = compose(look);
			if (look.isOwn()) {
				e.id = look.suitStyle().texture();
			} else {
				NativeImage img = new NativeImage(SIZE, SIZE, true);
				for (int i = 0; i < e.pixels.length; i++) {
					img.setPixelRGBA(i % SIZE, i / SIZE, abgr(e.pixels[i]));
				}
				e.id = ProjectHeroMod.id("dynamic/gl_suit/" + Integer.toHexString(key));
				e.dynamic = true;
				Minecraft.getInstance().getTextureManager().register(e.id, new DynamicTexture(img));
			}
			CACHE.put(key, e);
			trim(now);
		}
		e.used = now;
		return e;
	}

	private static void trim(long now) {
		for (Iterator<Entry> it = CACHE.values().iterator(); CACHE.size() > KEEP && it.hasNext();) {
			Entry old = it.next();
			if (old.used != 0L && now - old.used > FRESH_MS) {
				free(old);
				it.remove();
			}
		}
	}

	private static void free(Entry e) {
		if (e.dynamic) {
			Minecraft.getInstance().getTextureManager().release(e.id);
		}
	}

	/** Leaving a world / a resource reload: everything is rebuilt when next drawn. */
	public static void clear() {
		CACHE.values().forEach(GreenLanternSuitTextures::free);
		CACHE.clear();
		SOURCES.clear();
	}

	/** Puts {@code look} together texel by texel (ARGB). */
	static int[] compose(GreenLanternLook look) {
		int[] out = new int[SIZE * SIZE];
		int[] suit = source(look.suitStyle());
		System.arraycopy(suit, HEAD_ROWS * SIZE, out, HEAD_ROWS * SIZE, out.length - HEAD_ROWS * SIZE);
		recolour(out, HEAD_ROWS * SIZE, out.length, look.suitShade());
		if (look.maskOn()) {
			int[] from = source(look.maskStyle().source());
			int up = look.maskHeight();
			for (int y = 8; y < HEAD_ROWS; y++) { // the faces of the head; the mask never reaches its top or underside
				int fy = y + up;
				if (fy >= 8 && fy < HEAD_ROWS) {
					System.arraycopy(from, fy * SIZE, out, y * SIZE, SIZE);
				}
			}
			recolour(out, 0, HEAD_ROWS * SIZE, look.maskGreen());
		}
		return out;
	}

	/** Moves the greens of texels {@code from..to} to {@code shade}, keeping their shading; black, white, gloves and lenses stay. */
	private static void recolour(int[] px, int from, int to, GreenLanternShade shade) {
		if (shade == GreenLanternShade.ORIGINAL) {
			return;
		}
		float sum = 0f;
		int n = 0;
		for (int i = from; i < to; i++) {
			if ((px[i] >>> 24) >= 20) {
				float[] c = GreenLanternShade.hsl(px[i]);
				if (GreenLanternShade.isGreen(c[0], c[1], c[2])) {
					sum += c[2];
					n++;
				}
			}
		}
		if (n == 0) {
			return;
		}
		float mean = sum / n;
		for (int i = from; i < to; i++) {
			if ((px[i] >>> 24) >= 20) {
				float[] c = GreenLanternShade.hsl(px[i]);
				if (GreenLanternShade.isGreen(c[0], c[1], c[2])) {
					px[i] = px[i] & 0xFF000000 | GreenLanternShade.rgb(shade.hue, shade.saturation, shade.lightnessFor(c[2], mean));
				}
			}
		}
	}

	private static int[] source(GreenLanternSuitStyle style) {
		return SOURCES.computeIfAbsent(style, s -> {
			int[] px = new int[SIZE * SIZE];
			Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(s.texture());
			if (res.isPresent()) {
				try (InputStream in = res.get().open(); NativeImage img = NativeImage.read(in)) {
					// a resource pack may ship a bigger skin: sample it down to the skin grid
					for (int i = 0; i < px.length; i++) {
						px[i] = abgr(img.getPixelRGBA(i % SIZE * img.getWidth() / SIZE, i / SIZE * img.getHeight() / SIZE));
					}
				} catch (Exception e) {
					ProjectHeroMod.LOGGER.warn("[ProjectHero] could not read the Lantern suit {}: {}", s.texture(), e.toString());
				}
			}
			return px;
		});
	}

	/** ARGB to NativeImage's ABGR and back (the same swap). */
	static int abgr(int c) {
		return c & 0xFF00FF00 | (c >> 16) & 0xFF | (c & 0xFF) << 16;
	}
}
