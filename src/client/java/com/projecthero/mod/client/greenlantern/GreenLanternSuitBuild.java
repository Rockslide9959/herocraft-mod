package com.projecthero.mod.client.greenlantern;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.render.ArmorSweepReveal;
import com.projecthero.mod.greenlantern.GreenLanternLook;
import com.projecthero.mod.greenlantern.GreenLanternSuitClock;
import com.projecthero.mod.greenlantern.GreenLanternSuitPath;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.11, explicit user request ("just make it the ring glow and then the suit materialized and spreads out through to the rest of
 * the body starting from the ring and there should be a green glow where the suit starts to build on"): the Green Lantern suit
 * spreading from the Power Ring. One front crosses the joined-up body at one even speed ({@link GreenLanternSuitPath},
 * {@link GreenLanternSuitClock#front}); nothing else happens. Two pictures are drawn from it:
 * <ul>
 *   <li>{@link #suit}: the suit as it stands now -- nothing (or the suit being replaced) ahead of the front, soft green right behind
 *   it, its own colours {@link GreenLanternSuitClock#SETTLE} px later. One small texture per Lantern who is changing, repainted as the
 *   front moves and freed soon after;</li>
 *   <li>{@link #light}: the soft green glow at the front, over the new suit and a little way ahead on the wearer's skin and clothes.
 *   It depends only on the clock, never on the suit, so every Lantern shares the same few frames.</li>
 * </ul>
 * A suit-down plays the same clock backwards.
 */
public final class GreenLanternSuitBuild {
	private static final ResourceLocation GEOMETRY = ProjectHeroMod.id("geo/green_lantern_slim.geo.json");
	private static final int SIZE = GreenLanternSuitTextures.SIZE;
	/** Light texels per skin pixel. */
	private static final int FINE = 2;
	private static final int FINE_SIZE = SIZE * FINE;
	/** Light frames a tick. */
	private static final int LIGHT_RATE = 2;
	/** Suit repaints a tick. */
	private static final int SUIT_RATE = 3;
	/** The glow at the front, at its strongest. */
	private static final float GLOW_ALPHA = 0.55f;
	private static final long LIGHT_KEEP_MS = 30_000L;
	private static final long SUIT_KEEP_MS = 1_500L;

	/** Pixels from the ring per skin texel, NaN off the model. */
	private static float[] distance;
	/** The same for the glow's texels: those on the outer layer, the head left out (no light over the hair). */
	private static int[] fineIndex;
	private static float[] fineDistance;
	private static boolean failed;

	private static final ResourceLocation[] LIGHT = new ResourceLocation[GreenLanternSuitClock.LENGTH * LIGHT_RATE + 1];
	private static long lightUsed;

	private static final class Worn {
		final DynamicTexture suit = new DynamicTexture(SIZE, SIZE, true);
		final DynamicTexture mask = new DynamicTexture(SIZE, SIZE, true);
		ResourceLocation suitId;
		ResourceLocation maskId;
		long key = Long.MIN_VALUE;
		int step = -1;
		long used;
	}

	private static final Map<UUID, Worn> WORN = new HashMap<>();

	private GreenLanternSuitBuild() {
	}

	// ---------------------------------------------------------------- the suit

	/** {@code wearer}'s suit texture at clock {@code t}: {@code look} coming over {@code before} (null: over nothing). */
	static ResourceLocation suit(UUID wearer, GreenLanternLook look, GreenLanternLook before, float t) {
		Worn w = worn(wearer, look, before, t);
		return w == null ? GreenLanternSuitTextures.texture(look) : w.suitId;
	}

	/** The glow on the forming mask, or null when there is none right now. */
	static ResourceLocation maskLight(UUID wearer, GreenLanternLook look, GreenLanternLook before, float t) {
		if (!look.maskOn() || t <= GreenLanternSuitClock.START) {
			return null;
		}
		Worn w = worn(wearer, look, before, t);
		return w == null ? null : w.maskId;
	}

	private static Worn worn(UUID wearer, GreenLanternLook look, GreenLanternLook before, float t) {
		if (!ensure()) {
			return null;
		}
		Worn w = WORN.computeIfAbsent(wearer, id -> {
			Worn n = new Worn();
			String tag = id.toString().replace('-', '_');
			n.suitId = ProjectHeroMod.id("dynamic/gl_suit_build/" + tag);
			n.maskId = ProjectHeroMod.id("dynamic/gl_suit_build/" + tag + "_mask");
			Minecraft.getInstance().getTextureManager().register(n.suitId, n.suit);
			Minecraft.getInstance().getTextureManager().register(n.maskId, n.mask);
			return n;
		});
		w.used = System.currentTimeMillis();
		long key = (long) look.drawKey() << 32 | (before == null ? 0xFFFFFFFFL : before.drawKey() & 0xFFFFFFFFL);
		int step = Math.round(t * SUIT_RATE);
		if (w.step != step || w.key != key) {
			w.step = step;
			w.key = key;
			paint(w, look, before, step / (float) SUIT_RATE);
		}
		return w;
	}

	private static void paint(Worn w, GreenLanternLook look, GreenLanternLook before, float t) {
		int[] next = GreenLanternSuitTextures.pixels(look);
		int[] prev = before == null ? null : GreenLanternSuitTextures.pixels(before);
		NativeImage suit = w.suit.getPixels(), mask = w.mask.getPixels();
		float front = GreenLanternSuitClock.front(t);
		for (int i = 0; i < distance.length; i++) {
			int x = i % SIZE, y = i / SIZE;
			float behind = Float.isNaN(distance[i]) ? -1f : front - distance[i];
			int px = behind < 0f ? prev == null ? 0 : prev[i] : next[i];
			float q = behind < 0f || (px >>> 24) == 0 ? 0f : settle(behind);
			if (q > 0f) {
				px = px & 0xFF000000 | mix(px, green(q), 0.93f * q);
			}
			suit.setPixelRGBA(x, y, GreenLanternSuitTextures.abgr(px));
			if (y < GreenLanternSuitTextures.HEAD_ROWS) {
				mask.setPixelRGBA(x, y, GreenLanternSuitTextures.abgr(q > 0f ? Math.round(q * GLOW_ALPHA * 255f) << 24 | green(q) : 0));
			}
		}
		w.suit.upload();
		w.mask.upload();
	}

	/** 1 at the front, 0 where the suit has settled. */
	private static float settle(float behind) {
		float e = Math.max(0f, 1f - behind / GreenLanternSuitClock.SETTLE);
		return e * e * (3f - 2f * e);
	}

	private static int green(float q) {
		return Math.round(45f + 45f * q) << 16 | Math.round(215f + 35f * q) << 8 | Math.round(95f + 45f * q);
	}

	// ---------------------------------------------------------------- the light

	/** The glow over the body at clock {@code t}, or null if there is none. */
	static ResourceLocation light(float t) {
		if (t <= GreenLanternSuitClock.START || GreenLanternSuitClock.front(t) >= GreenLanternSuitPath.LONGEST + GreenLanternSuitClock.SETTLE
				|| !ensure()) {
			return null;
		}
		lightUsed = System.currentTimeMillis();
		int step = Mth.clamp(Math.round(t * LIGHT_RATE), 0, LIGHT.length - 1);
		if (LIGHT[step] == null) {
			LIGHT[step] = paintLight(step);
		}
		return LIGHT[step];
	}

	private static ResourceLocation paintLight(int step) {
		float front = GreenLanternSuitClock.front(step / (float) LIGHT_RATE);
		NativeImage img = new NativeImage(FINE_SIZE, FINE_SIZE, true);
		for (int k = 0; k < fineIndex.length; k++) {
			float behind = front - fineDistance[k], a;
			int c;
			if (behind >= 0f) {
				float q = settle(behind);
				a = q * GLOW_ALPHA;
				c = green(q);
			} else {
				float e = Math.max(0f, 1f + behind / GreenLanternSuitClock.REACH);
				a = e * e * GLOW_ALPHA;
				c = 0x32DC64;
			}
			if (a > 0.01f) {
				img.setPixelRGBA(fineIndex[k] % FINE_SIZE, fineIndex[k] / FINE_SIZE, GreenLanternSuitTextures.abgr(Math.round(a * 255f) << 24 | c));
			}
		}
		ResourceLocation id = ProjectHeroMod.id("dynamic/gl_suit_light/" + step);
		DynamicTexture tex = new DynamicTexture(img);
		Minecraft.getInstance().getTextureManager().register(id, tex);
		tex.setPixels(null); // uploaded: the copy in memory is not needed again (closes it)
		return id;
	}

	// ---------------------------------------------------------------- how far everything is from the ring

	/** {@link ArmorSweepReveal#forEachTexel} hands out each part's texels left for right, so x is turned round inside the part again. */
	private static float distance(GreenLanternSuitPath.Part part, org.joml.Vector3f p) {
		float middle = switch (part) {
			case RIGHT_ARM -> -6f;
			case LEFT_ARM -> 6f;
			case RIGHT_LEG -> -2f;
			case LEFT_LEG -> 2f;
			case BODY, HEAD -> 0f;
		};
		return GreenLanternSuitPath.distance(part, 2f * middle - p.x, p.y, p.z);
	}

	private static GreenLanternSuitPath.Part part(String rootBone) {
		return switch (rootBone) {
			case "armorRightArm" -> GreenLanternSuitPath.Part.RIGHT_ARM;
			case "armorLeftArm" -> GreenLanternSuitPath.Part.LEFT_ARM;
			case "armorRightLeg", "armorRightBoot" -> GreenLanternSuitPath.Part.RIGHT_LEG;
			case "armorLeftLeg", "armorLeftBoot" -> GreenLanternSuitPath.Part.LEFT_LEG;
			case "armorHead" -> GreenLanternSuitPath.Part.HEAD;
			default -> GreenLanternSuitPath.Part.BODY;
		};
	}

	private static boolean ensure() {
		if (distance != null) {
			return true;
		}
		if (failed) {
			return false;
		}
		float[] skin = new float[SIZE * SIZE], fine = new float[FINE_SIZE * FINE_SIZE];
		java.util.Arrays.fill(skin, Float.NaN);
		java.util.Arrays.fill(fine, Float.NaN);
		boolean ok = ArmorSweepReveal.forEachTexel(GEOMETRY, SIZE, SIZE, (i, bone, p) -> {
			float d = distance(part(bone), p);
			skin[i] = Float.isNaN(skin[i]) ? d : Math.min(skin[i], d);
		});
		ok &= ArmorSweepReveal.forEachTexel(GEOMETRY, FINE_SIZE, FINE_SIZE, (i, bone, p) -> {
			if (outer(i % FINE_SIZE / FINE, i / FINE_SIZE / FINE)) {
				fine[i] = distance(part(bone), p);
			}
		});
		if (!ok) {
			failed = true;
			return false;
		}
		fineIndex = java.util.stream.IntStream.range(0, fine.length).filter(i -> !Float.isNaN(fine[i])).toArray();
		fineDistance = new float[fineIndex.length];
		for (int k = 0; k < fineIndex.length; k++) {
			fineDistance[k] = fine[fineIndex[k]];
		}
		distance = skin;
		return true;
	}

	/** Is this skin texel on the outer layer of the body (jacket, sleeves, trouser legs)? The glow lies on that one only. */
	private static boolean outer(int x, int y) {
		return y >= 32 && y < 48 || y >= 48 && (x < 16 || x >= 48);
	}

	private static int mix(int a, int b, float t) {
		int r = Math.round(Mth.lerp(t, (a >> 16) & 0xFF, (b >> 16) & 0xFF));
		int g = Math.round(Mth.lerp(t, (a >> 8) & 0xFF, (b >> 8) & 0xFF));
		return r << 16 | g << 8 | Math.round(Mth.lerp(t, a & 0xFF, b & 0xFF));
	}

	// ---------------------------------------------------------------- upkeep

	/** Every client tick: frees what nobody is using any more. */
	public static void tick() {
		if (WORN.isEmpty() && lightUsed == 0L) {
			return;
		}
		long now = System.currentTimeMillis();
		for (Iterator<Worn> it = WORN.values().iterator(); it.hasNext();) {
			Worn w = it.next();
			if (now - w.used > SUIT_KEEP_MS) {
				free(w);
				it.remove();
			}
		}
		if (lightUsed != 0L && now - lightUsed > LIGHT_KEEP_MS) {
			freeLight();
		}
	}

	private static void free(Worn w) {
		Minecraft.getInstance().getTextureManager().release(w.suitId);
		Minecraft.getInstance().getTextureManager().release(w.maskId);
	}

	private static void freeLight() {
		for (int i = 0; i < LIGHT.length; i++) {
			if (LIGHT[i] != null) {
				Minecraft.getInstance().getTextureManager().release(LIGHT[i]);
				LIGHT[i] = null;
			}
		}
		lightUsed = 0L;
	}

	/** Leaving a world. */
	public static void clear() {
		WORN.values().forEach(GreenLanternSuitBuild::free);
		WORN.clear();
		freeLight();
		GreenLanternSuitTextures.clear();
	}
}
