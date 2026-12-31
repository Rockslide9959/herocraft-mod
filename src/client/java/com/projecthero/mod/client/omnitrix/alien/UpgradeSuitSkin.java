package com.projecthero.mod.client.omnitrix.alien;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.symbiote.SymbioteSpread;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.11 (user: "Let upgrade upgrade the Iron Man armour please"): any Iron Man suit's own texture made over as Ben 10's Upgrade wears it:
 * its shading kept, but black, his circuit lines run over it in glowing green, its lamps turned green and his green ring round its arc
 * reactor. Built from the suit's texture the first time it is seen, so every Mark has one and a new Mark needs nothing.
 *
 * <p>Two sorts of texture come through here: the suits (and the first Hulkbuster's body), which lie as a player skin does, and the pets'
 * plates, which are boxes on a sheet of their own. The suits also have {@link #STEPS} half-way ones, spreading out from the chest.
 */
public final class UpgradeSuitSkin {
	public static final int STEPS = 24;
	private static final ResourceLocation LINES = ProjectHeroMod.id("textures/entity/omnitrix/upgrade_glow.png");
	private static final ResourceLocation TILE = ProjectHeroMod.id("textures/entity/omnitrix/upgrade_techno_glow.png");
	private static final int GREEN = 0x72D12E, PALE = 0xBCED9B;

	/** {the suit, its lights}. */
	public record Look(ResourceLocation body, ResourceLocation glow) {
	}

	private static final Map<ResourceLocation, Look[]> LOOKS = new HashMap<>();

	private UpgradeSuitSkin() {
	}

	/** After a resource reload the made textures are gone with the rest. */
	public static void forget() {
		for (Look[] all : LOOKS.values()) {
			for (Look l : all) {
				Minecraft.getInstance().getTextureManager().release(l.body());
				Minecraft.getInstance().getTextureManager().release(l.glow());
			}
		}
		LOOKS.clear();
	}

	/** The suit {@code progress} (0..1) of the way over, or null (nothing of it yet, or no such texture). */
	@Nullable
	public static Look suit(ResourceLocation base, ResourceLocation lamps, float progress) {
		Look[] all = LOOKS.computeIfAbsent(base, b -> build(b, lamps, true));
		int i = Mth.floor(Mth.clamp(progress, 0f, 1f) * STEPS + 1e-3f) - 1;
		return i < 0 || all.length == 0 ? null : all[Math.min(i, all.length - 1)];
	}

	/** A pet's plates, all the way over. */
	@Nullable
	public static Look plates(ResourceLocation base, ResourceLocation lamps) {
		Look[] all = LOOKS.computeIfAbsent(base, b -> build(b, lamps, false));
		return all.length == 0 ? null : all[0];
	}

	@Nullable
	private static NativeImage read(ResourceLocation id) {
		var res = Minecraft.getInstance().getResourceManager().getResource(id);
		if (res.isEmpty()) {
			return null;
		}
		try (InputStream in = res.get().open()) {
			return NativeImage.read(in);
		} catch (Exception e) {
			ProjectHeroMod.LOGGER.warn("[ProjectHero] no Upgrade look from {}: {}", id, e.toString());
			return null;
		}
	}

	private static Look[] build(ResourceLocation base, ResourceLocation lamps, boolean skin) {
		try (NativeImage suit = read(base); NativeImage lamp = read(lamps); NativeImage lines = read(skin ? LINES : TILE)) {
			if (suit == null || lines == null) {
				return new Look[0];
			}
			int w = suit.getWidth(), h = suit.getHeight();
			int[] body = new int[w * h], glow = new int[w * h];
			paint(suit, lamp, lines, skin, body, glow);
			String tag = base.getPath().replaceAll("[^a-z0-9_]", "_");
			if (!skin) {
				return new Look[] { new Look(register(tag, body, w, h), register(tag + "_glow", glow, w, h)) };
			}
			float[] key = SymbioteSpread.keys(w, h, base.hashCode());
			Look[] out = new Look[STEPS];
			for (int k = 0; k < STEPS; k++) {
				float shown = (k + 1) / (float) STEPS;
				int[] b = body.clone(), g = glow.clone();
				for (int i = 0; i < b.length && k < STEPS - 1; i++) {
					if (Float.isNaN(key[i]) || key[i] >= shown) {
						b[i] = 0;
						g[i] = 0;
					} else if (key[i] >= shown - 0.05f && b[i] != 0) {
						b[i] = 0xFF000000 | GREEN; // the liquid's leading edge
						g[i] = 0xFF000000 | GREEN;
					}
				}
				out[k] = new Look(register(tag + "_" + k, b, w, h), register(tag + "_glow_" + k, g, w, h));
			}
			return out;
		}
	}

	private static ResourceLocation register(String tag, int[] argb, int w, int h) {
		NativeImage img = new NativeImage(w, h, true);
		for (int i = 0; i < argb.length; i++) {
			int c = argb[i];
			img.setPixelRGBA(i % w, i / w, c & 0xFF00FF00 | (c & 0xFF) << 16 | c >> 16 & 0xFF);
		}
		ResourceLocation id = ProjectHeroMod.id("dynamic/upgrade_suit/" + tag);
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(img));
		return id;
	}

	private static float light(int abgr) {
		return ((abgr & 0xFF) * 0.3f + (abgr >> 8 & 0xFF) * 0.59f + (abgr >> 16 & 0xFF) * 0.11f) / 255f;
	}

	private static int mix(int a, int b, float t) {
		int r = Math.round(Mth.lerp(t, a >> 16 & 0xFF, b >> 16 & 0xFF)), g = Math.round(Mth.lerp(t, a >> 8 & 0xFF, b >> 8 & 0xFF)), bl = Math.round(Mth.lerp(t, a & 0xFF, b & 0xFF));
		return 0xFF000000 | r << 16 | g << 8 | bl;
	}

	/** Is this texel (64 wide) of the skin's second layer? Then the first layer's own spot, else itself. */
	private static int[] under(int u, int v) {
		if (v < 16 && u >= 32) {
			return new int[] { u - 32, v }; // hat
		}
		if (v >= 32 && v < 48) {
			return new int[] { u, v - 16 }; // jacket, right sleeve, right trouser leg
		}
		if (v >= 48 && u < 16) {
			return new int[] { u + 16, v }; // left trouser leg
		}
		if (v >= 48 && u >= 48) {
			return new int[] { u - 16, v }; // left sleeve
		}
		return new int[] { u, v };
	}

	private static void paint(NativeImage suit, @Nullable NativeImage lamp, NativeImage lines, boolean skin, int[] body, int[] glow) {
		int w = suit.getWidth(), h = suit.getHeight();
		float lo = 1f, hi = 0f;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int c = suit.getPixelRGBA(x, y);
				if ((c >>> 24) > 100) {
					lo = Math.min(lo, light(c));
					hi = Math.max(hi, light(c));
				}
			}
		}
		float[] ring = skin && lamp != null ? reactor(lamp) : null;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int c = suit.getPixelRGBA(x, y), i = y * w + x;
				if ((c >>> 24) < 100) {
					continue;
				}
				float l = (light(c) - lo) / Math.max(0.05f, hi - lo);
				body[i] = mix(0x090B0D, 0x434B52, l * l * 0.75f + l * 0.25f);
				int u = x * 64 / w, v = y * 64 / h;
				if (skin) {
					int[] at = under(u, v);
					u = at[0];
					v = at[1];
				}
				boolean face = skin && u >= 8 && u < 16 && v >= 8 && v < 16; // the suit's own faceplate and eyes, not his eye
				int line = face ? 0 : lines.getPixelRGBA((skin ? u : x) * (skin ? lines.getWidth() / 64 : 1) % lines.getWidth(), (skin ? v : y) * (skin ? lines.getHeight() / 64 : 1) % lines.getHeight());
				float lit = (line >>> 24) / 255f * light(line);
				if (lit > 0.15f) {
					body[i] = mix(body[i], GREEN, 0.9f);
					glow[i] = mix(0, GREEN, Math.min(1f, 0.35f + lit));
				}
				boolean chest = skin && u >= 20 && u < 28 && v >= 20 && v < 32;
				if (chest && ring != null) {
					float d = Math.max(Math.abs(u + 0.5f - ring[0]), Math.abs(v + 0.5f - ring[1]));
					if (d < ring[2] + 1.05f) { // dark round it, then the ring
						boolean on = d >= ring[2] + 0.05f;
						body[i] = on ? 0xFF000000 | GREEN : mix(0x0A0D0B, PALE, 0.15f);
						glow[i] = on ? 0xFF000000 | GREEN : 0;
					}
				}
				if (lamp != null && x < lamp.getWidth() && y < lamp.getHeight()) {
					int g = lamp.getPixelRGBA(x, y);
					float b = (g >>> 24) / 255f * light(g);
					if (b > 0.12f) {
						int col = mix(GREEN, PALE, Math.min(1f, b));
						body[i] = col;
						glow[i] = mix(0, col, Math.min(1f, 0.5f + b));
					}
				}
			}
		}
	}

	/** Where the reactor sits on the chest's front: {u, v, half its width} in 64ths; the middle of the chest where a suit shows none. */
	private static float[] reactor(NativeImage lamp) {
		float s = lamp.getWidth() / 64f, u = 0, v = 0, n = 0, half = 1f;
		for (int pass = 0; pass < 2; pass++) {
			for (int y = (int) (20 * s); y < 27 * s; y++) {
				for (int x = (int) (20 * s); x < 28 * s; x++) {
					int c = lamp.getPixelRGBA(x, y);
					if ((c >>> 24) / 255f * light(c) < 0.35f) {
						continue;
					}
					float cu = (x + 0.5f) / s, cv = (y + 0.5f) / s;
					if (pass == 0) {
						u += cu;
						v += cv;
						n++;
					} else {
						half = Math.max(half, Math.min(2f, Math.max(Math.abs(cu - u), Math.abs(cv - v)) + 0.5f / s));
					}
				}
			}
			if (pass == 0) {
				if (n == 0) {
					return new float[] { 24f, 23f, 1f };
				}
				u /= n;
				v /= n;
			}
		}
		return new float[] { u, v, half };
	}
}
