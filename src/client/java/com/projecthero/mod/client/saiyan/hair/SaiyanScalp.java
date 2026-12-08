package com.projecthero.mod.client.saiyan.hair;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.lwjgl.opengl.GL11;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.2: what a transformed Saiyan's own skin needs under the model hair ({@link SaiyanHairRenderer}). Hair painted on the skin's
 * head used to show below it, so for each skin this paints a patch to draw over the head: skin tone wherever the wearer's own hair is,
 * clear everywhere else (the face, ears and beard stay). On the hat layer, which is hidden with its hair, it keeps what isn't
 * hair on the lower face: glasses, a mask, a beard.
 *
 * <p>Hair is what reaches down from the top of the head without a break and looks more like the top than like the face. A bald or
 * fully masked head has no such thing and gets no patch. Skins of any size work (read at 64x64). Render thread only.
 */
final class SaiyanScalp {
	private static final long SETTLE_MS = 600L;

	private static final class Entry {
		final long since = Util.getMillis();
		boolean done;
		ResourceLocation patch;
	}

	private static final Map<ResourceLocation, Entry> ENTRIES = new HashMap<>();
	private static int serial;

	private SaiyanScalp() {
	}

	/** The patch for this skin, laid out like a skin; null when it needs none (or isn't loaded yet). */
	static ResourceLocation patch(ResourceLocation skin) {
		Entry e = ENTRIES.computeIfAbsent(skin, s -> new Entry());
		if (!e.done && Util.getMillis() - e.since > SETTLE_MS) {
			int[] px = read(skin);
			e.done = px != null || Util.getMillis() - e.since > 20000L;
			int[] out = px == null ? null : paint(px);
			if (out != null) {
				NativeImage img = new NativeImage(64, 64, true);
				for (int i = 0; i < out.length; i++) {
					img.setPixelRGBA(i & 63, i >> 6, out[i]);
				}
				e.patch = ResourceLocation.fromNamespaceAndPath("projecthero", "saiyan_scalp/" + serial++);
				Minecraft.getInstance().getTextureManager().register(e.patch, new DynamicTexture(img));
			}
		}
		return e.patch;
	}

	static void clear() {
		for (Entry e : ENTRIES.values()) {
			if (e.patch != null) {
				Minecraft.getInstance().getTextureManager().release(e.patch);
			}
		}
		ENTRIES.clear();
	}

	/** The skin read back from the GPU at 64x64 (ABGR), or null if it isn't there yet. */
	private static int[] read(ResourceLocation skin) {
		GlStateManager._bindTexture(Minecraft.getInstance().getTextureManager().getTexture(skin).getId());
		int w = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
		int h = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
		if (w < 64 || w > 2048 || h != w && h * 2 != w) {
			return null;
		}
		int[] px = new int[64 * 64];
		boolean any = false;
		try (NativeImage img = new NativeImage(NativeImage.Format.RGBA, w, h, false)) {
			img.downloadTexture(0, false);
			int s = w / 64;
			for (int i = 0; i < px.length; i++) {
				int x = (i & 63) * s + s / 2, y = (i >> 6) * s + s / 2;
				px[i] = y < h ? img.getPixelRGBA(x, y) : 0;
				any |= px[i] != 0;
			}
		} catch (Exception ex) {
			ProjectHeroMod.LOGGER.warn("[saiyan] could not read a player's skin", ex);
			return null;
		}
		return any ? px : null;
	}

	/** Package-visible for the offline check. Null = nothing to patch. */
	static int[] paint(int[] px) {
		// the face's own tone: the colour most of it is close to
		int tone = 0, best = -1;
		for (int y = 11; y < 16; y++) {
			for (int x = 9; x < 15; x++) {
				int n = 0;
				for (int b = 10; b < 16; b++) {
					for (int a = 8; a < 16; a++) {
						n += dist(px[y * 64 + x], px[b * 64 + a]) < 45 ? 1 : 0;
					}
				}
				if (n > best) {
					best = n;
					tone = px[y * 64 + x];
				}
			}
		}
		// how far apart hair and skin are: little on a dark skin with dark hair
		int apart = 0;
		for (int y = 0; y < 8; y++) {
			for (int x = 8; x < 16; x++) {
				apart += dist(px[y * 64 + x], tone);
			}
		}
		int like = Math.max(8, Math.min(45, apart / 64 * 45 / 100));
		List<Integer> skin = new ArrayList<>(), hair = new ArrayList<>();
		for (int y = 10; y < 16; y++) {
			for (int x = 8; x < 16; x++) {
				if (dist(px[y * 64 + x], tone) < like) {
					skin.add(px[y * 64 + x]);
				}
			}
		}
		for (int y = 0; y < 8; y++) {
			for (int x = 8; x < 16; x++) {
				if (dist(px[y * 64 + x], tone) >= like) {
					hair.add(px[y * 64 + x]);
				}
			}
		}
		int[] out = new int[64 * 64];
		boolean any = false;
		if (hair.size() >= 16) {
			boolean[] own = new boolean[32 * 8];
			int chinL = px[15 * 64 + 11], chinR = px[15 * 64 + 12];
			boolean beard = near(chinL, hair) < near(chinL, skin) && near(chinR, hair) < near(chinR, skin);
			ArrayDeque<Integer> todo = new ArrayDeque<>();
			for (int x = 0; x < 32; x++) {
				visit(px, own, todo, skin, hair, beard, x, 0);
			}
			while (!todo.isEmpty()) {
				int i = todo.poll(), x = i & 31, y = i >> 5;
				visit(px, own, todo, skin, hair, beard, x + 1 & 31, y);
				visit(px, own, todo, skin, hair, beard, x + 31 & 31, y);
				visit(px, own, todo, skin, hair, beard, x, y + 1);
				visit(px, own, todo, skin, hair, beard, x, y - 1);
			}
			for (int side = 0; side < 4; side++) {
				// each side of the head in its own skin, where enough of it shows
				int r = 0, g = 0, b = 0, n = 0;
				for (int i = 0; i < 64; i++) {
					int x = side * 8 + (i & 7), y = i >> 3, c = px[(8 + y) * 64 + x];
					if (!own[y * 32 + x] && dist(c, tone) < 60) {
						r += c & 255;
						g += c >> 8 & 255;
						b += c >> 16 & 255;
						n++;
					}
				}
				int fill = n >= 6 ? 0xFF000000 | b / n << 16 | g / n << 8 | r / n : side == 1 ? tone : shade(tone, 0.92f);
				for (int i = 0; i < 64; i++) {
					int x = side * 8 + (i & 7), y = i >> 3;
					if (own[y * 32 + x]) {
						out[(8 + y) * 64 + x] = shade(fill, 1.02f - 0.02f * ((x * 7 + y * 13) % 4));
						any = true;
					}
				}
			}
		}
		// the hat layer: hair is anything like its top, its back or the hair below
		for (int y = 0; y < 8; y++) {
			for (int x = 0; x < 8; x++) {
				addSolid(hair, px[y * 64 + 40 + x]);
				addSolid(hair, px[(8 + y) * 64 + 56 + x]);
			}
		}
		int solid = 0;
		for (int i = 0; i < 64; i++) {
			solid += px[(8 + (i >> 3)) * 64 + 40 + (i & 7)] >>> 24 > 127 ? 1 : 0;
		}
		// (a whole helmet drawn there goes whole)
		for (int y = 3; y < 8 && solid < 48; y++) {
			for (int x = 0; x < 8; x++) {
				int i = (8 + y) * 64 + 40 + x;
				if (px[i] >>> 24 > 127 && near(px[i], hair) > 60) {
					out[i] = px[i];
					any = true;
				}
			}
		}
		return any ? out : null;
	}

	private static void addSolid(List<Integer> to, int c) {
		if (c >>> 24 > 127) {
			to.add(c);
		}
	}

	/** {@code x} runs round the head: right side 0-7, face 8-15, left side 16-23, back 24-31. */
	private static void visit(int[] px, boolean[] own, ArrayDeque<Integer> todo, List<Integer> skin, List<Integer> hair, boolean beard, int x,
			int y) {
		if (y < 0 || y > 7 || own[y * 32 + x]) {
			return;
		}
		if (x >= 8 && x < 16) {
			// the face: the fringe, the sideburns and long hair down the sides, never brows, eyes or a beard
			boolean edge = beard ? x == 8 || x == 15 : x < 10 || x > 13;
			if (y > (edge ? beard ? 5 : 7 : 3) || (y == 3 || y == 4) && x > 8 && x < 15 && !(y == 3 && own[2 * 32 + x])) {
				return;
			}
		} else if (beard && (x == 6 || x == 7 || x == 16 || x == 17) && y > 4) {
			return; // its edge on the cheek
		}
		int c = px[(8 + y) * 64 + x];
		if (near(c, hair) < near(c, skin)) {
			own[y * 32 + x] = true;
			todo.add(y * 32 + x);
		}
	}

	private static int near(int c, List<Integer> to) {
		int d = 999;
		for (int t : to) {
			d = Math.min(d, dist(c, t));
		}
		return d;
	}

	private static int dist(int a, int b) {
		int r = (a & 255) - (b & 255), g = (a >> 8 & 255) - (b >> 8 & 255), l = (a >> 16 & 255) - (b >> 16 & 255);
		return (int) Math.sqrt(r * r + g * g + l * l);
	}

	private static int shade(int c, float k) {
		return 0xFF000000 | Math.min(255, (int) ((c >> 16 & 255) * k)) << 16 | Math.min(255, (int) ((c >> 8 & 255) * k)) << 8 | Math.min(255, (int) ((c & 255) * k));
	}
}
