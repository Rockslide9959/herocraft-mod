package com.projecthero.mod.client.greenlantern;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import org.joml.Vector3f;

import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.render.ArmorSweepReveal;
import com.projecthero.mod.greenlantern.GreenLanternLook;
import com.projecthero.mod.greenlantern.GreenLanternSuitClock;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.11, explicit user request ("make the ring glow first and then the suit spreads out onto the player starting from the
 * ring"): the Green Lantern suit poured out of the Power Ring as liquid light. Replaces the v0.15.18 wave, whose thin edge crossed
 * the whole body at one even speed and read as a fade.
 *
 * <p>Every point of the suit has an <em>arrival</em>: the tick of {@link GreenLanternSuitClock} the light gets there, measured
 * along the body -- fingers, fist, forearm, shoulder, then the chest, and from there down both legs, across to the other arm; the
 * mask last. Slow noise in it makes the front bulge and lag like a liquid. Two pictures are drawn from it:
 * <ul>
 *   <li>{@link #suit}: the suit's own texture as it stands now -- nothing (or the suit being replaced) ahead of the front, glowing
 *   green just behind it, settling into the real cloth. One small texture per Lantern who is changing, repainted when the clock
 *   moves and freed soon after;</li>
 *   <li>{@link #light}: the light itself at {@link #FINE} times the detail -- the thick bright edge, the thin branching veins racing
 *   ahead of it, the glow on the ring arm, the chest symbol lighting up and the last pulse. It depends only on the clock, never on
 *   the suit, so its frames are painted once and shared by every Lantern; {@link GreenLanternSuitLight} lays them just above the
 *   suit.</li>
 * </ul>
 * A suit-down plays the same clock backwards.
 */
public final class GreenLanternSuitBuild {
	private static final ResourceLocation GEOMETRY = ProjectHeroMod.id("geo/green_lantern_slim.geo.json");
	private static final int SIZE = GreenLanternSuitTextures.SIZE;
	/** Light texels per skin pixel. */
	private static final int FINE = 4;
	private static final int FINE_SIZE = SIZE * FINE;
	/** Light frames a tick. */
	private static final int LIGHT_RATE = 2;
	/** Suit repaints a tick. */
	private static final int SUIT_RATE = 3;
	/** Ticks a texel glows before it is cloth. */
	private static final float SETTLE = 7f;
	/** How far (ticks) the veins can run ahead of the front. */
	private static final float LEAD = 7f;
	private static final long LIGHT_KEEP_MS = 30_000L;
	private static final long SUIT_KEEP_MS = 1_500L;

	// the body in the geometry's own units (y up, right arm on -x; the ring sits at the front outer corner of the right knuckles)
	private static final Vector3f RING = new Vector3f(-6.5f, 13.0f, -2.0f);
	private static final Vector3f R_SHOULDER = new Vector3f(-4.0f, 23.0f, 0.0f);
	private static final Vector3f L_SHOULDER = new Vector3f(4.0f, 23.0f, 0.0f);
	private static final Vector3f R_HIP = new Vector3f(-2.0f, 12.0f, 0.0f);
	private static final Vector3f L_HIP = new Vector3f(2.0f, 12.0f, 0.0f);
	/** Where the raised fist holds the ring while it charges. */
	private static final Vector3f RAISED_RING = new Vector3f(-1.0f, 21.0f, -9.0f);
	private static final float CHEST_Y = 20.6f;

	/** The suit half: arrival per skin texel, NaN off the model. */
	private static float[] arrival;
	/** The light half, one entry per light texel that can be seen (outer layer, no head). */
	private static int[] fineIndex;
	private static float[] fineArrival;
	/** 0..1 how much of a vein runs here, and how far ahead of the front it may show (ticks). */
	private static float[] fineVein;
	private static float[] fineLead;
	/** px from the ring for the ring arm, else huge; 0..1 emblem shape on the chest. */
	private static float[] fineRing;
	private static float[] fineSymbol;
	/** 0..1 how much of the raised ring's light falls here (what faces it: the face, the chest, the thighs). */
	private static float[] fineLit;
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

	/** The light on the mask (its edges as it forms, its eyes flashing), or null when there is none right now. */
	static ResourceLocation maskLight(UUID wearer, GreenLanternLook look, GreenLanternLook before, float t) {
		if (!look.maskOn() || t < GreenLanternSuitClock.MASK - 0.5f || t > GreenLanternSuitClock.PULSE_END + 1f) {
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
		for (int i = 0; i < arrival.length; i++) {
			int x = i % SIZE, y = i / SIZE;
			boolean head = y < GreenLanternSuitTextures.HEAD_ROWS;
			float age = Float.isNaN(arrival[i]) ? -1f : t - arrival[i];
			int px = age < 0f ? prev == null ? 0 : prev[i] : next[i];
			if (age >= 0f && age < SETTLE && (px >>> 24) != 0) {
				float u = age / SETTLE;
				px = px & 0xFF000000 | (u < 0.3f ? mix(0xD8FFE4, 0x38E874, u / 0.3f) : mix(0x38E874, px, (u - 0.3f) / 0.7f));
			}
			suit.setPixelRGBA(x, y, GreenLanternSuitTextures.abgr(px));
			if (head) {
				int light = 0;
				if ((next[i] >>> 24) != 0 && age >= 0f) {
					float a = Math.max(0f, 1f - age / 4f);
					if (lens(next[i])) {
						a = Math.max(a, Mth.clamp(1f - Math.abs(t - GreenLanternSuitClock.EYES - 1f) / 3f, 0f, 1f) * 1.2f);
					}
					a = Math.max(a, 0.5f * bump(t - pulseAt(GreenLanternSuitClock.BODY_DONE), 1.6f));
					light = Math.min(255, Math.round(a * 235f)) << 24 | (lens(next[i]) ? 0xF6FFF8 : 0x8CFFB0);
				}
				mask.setPixelRGBA(x, y, GreenLanternSuitTextures.abgr(light));
			}
		}
		w.suit.upload();
		w.mask.upload();
	}

	/** A mask's white (or very pale) eyes. */
	private static boolean lens(int argb) {
		return Math.min((argb >> 8) & 0xFF, Math.max((argb >> 16) & 0xFF, argb & 0xFF)) > 130;
	}

	// ---------------------------------------------------------------- the light

	/** The light over the body at clock {@code t}, or null if there is none. */
	static ResourceLocation light(float t) {
		if (t <= 0.5f || t >= GreenLanternSuitClock.PULSE_END + 2f || !ensure()) {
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
		float t = step / (float) LIGHT_RATE;
		NativeImage img = new NativeImage(FINE_SIZE, FINE_SIZE, true);
		boolean pouring = t >= GreenLanternSuitClock.CHARGE - LEAD && t < GreenLanternSuitClock.BODY_DONE + 8f;
		float ring = GreenLanternSuitClock.ring(t);
		float armGlow = t < GreenLanternSuitClock.CHARGE ? ring : Math.max(0f, 1f - (t - GreenLanternSuitClock.CHARGE) / 8f);
		// the ring's light on the wearer: grows with the ring, jumps with the flash, gone before the mask forms
		float lit = ring * Mth.clamp((GreenLanternSuitClock.MASK - 1f - t) / 14f, 0f, 1f) + 1.2f * GreenLanternSuitClock.flash(t);
		for (int k = 0; k < fineIndex.length; k++) {
			float a = 0f, hot = 0f;
			float age = t - fineArrival[k];
			if (pouring && t >= GreenLanternSuitClock.CHARGE - 0.5f) {
				if (age >= 0f && age < 6f) {
					// the liquid edge: white-hot at the lip, thick green behind it
					a = age < 1.6f ? 1f : 1f - (age - 1.6f) / 4.4f;
					hot = Math.max(0f, 1f - age / 1.9f);
				} else if (age < 0f && fineVein[k] > 0f && -age < fineLead[k]) {
					float tip = 1f + age / fineLead[k];
					a = fineVein[k] * Math.min(1f, tip * 2.2f);
					hot = 0.55f * tip;
				} else if (age >= 6f && fineVein[k] > 0.5f && age < 13f) {
					a = 0.35f * fineVein[k] * (1f - (age - 6f) / 7f); // the veins glow on in the cloth for a moment
				}
				if (age < 0f && age > -2f) {
					a = Math.max(a, 0.28f * (1f + age / 2f)); // light thrown ahead of the lip
				}
			}
			if (armGlow > 0f && fineRing[k] < 14f) {
				a = Math.max(a, 0.75f * armGlow * (float) Math.exp(-fineRing[k] / (2.2f + 3.2f * armGlow)));
			}
			if (fineSymbol[k] > 0f && age >= 0f) {
				float s = fineSymbol[k] * Mth.clamp(1f - (age - 4f) / 12f, 0f, 1f);
				if (s > a) {
					a = s;
				}
				hot = Math.max(hot, 0.9f * s);
			}
			a = Math.max(a, Math.min(0.8f, lit * fineLit[k]));
			float p = bump(t - pulseAt(fineArrival[k]), 1.5f);
			if (p > 0f) {
				a = Math.max(a, 0.62f * p);
				hot = Math.max(hot, 0.3f * p);
			}
			if (a > 0.01f) {
				int c = Math.min(255, Math.round(a * 255f)) << 24 | mix(0x3CF57C, 0xF2FFF5, Math.min(1f, hot));
				img.setPixelRGBA(fineIndex[k] % FINE_SIZE, fineIndex[k] / FINE_SIZE, GreenLanternSuitTextures.abgr(c));
			}
		}
		ResourceLocation id = ProjectHeroMod.id("dynamic/gl_suit_light/" + step);
		DynamicTexture tex = new DynamicTexture(img);
		Minecraft.getInstance().getTextureManager().register(id, tex);
		tex.setPixels(null); // uploaded: the copy in memory is not needed again (closes it)
		return id;
	}

	private static float bump(float d, float width) {
		return Math.max(0f, 1f - Math.abs(d) / width);
	}

	/** When the last pulse passes a point the pour reached at {@code arrival}. */
	private static float pulseAt(float arrival) {
		return GreenLanternSuitClock.PULSE + (arrival - GreenLanternSuitClock.CHARGE)
				/ (GreenLanternSuitClock.BODY_DONE - GreenLanternSuitClock.CHARGE) * (GreenLanternSuitClock.PULSE_END - GreenLanternSuitClock.PULSE - 1f);
	}

	// ---------------------------------------------------------------- where the light goes, and when

	/** The clock tick the pour reaches {@code p} on the bone {@code rootBone}. */
	static float arrivalAt(String rootBone, Vector3f p) {
		float t;
		switch (rootBone) {
			case "armorRightArm" -> t = 23f + 11f * (float) Math.pow(Math.min(1f, p.distance(RING) / 11.5f), 0.85);
			case "armorRightLeg", "armorRightBoot" -> t = 42.5f + 0.88f * Math.max(0f, p.distance(R_HIP) - 1f);
			case "armorLeftLeg", "armorLeftBoot" -> t = 43.3f + 0.85f * Math.max(0f, p.distance(L_HIP) - 1f);
			case "armorLeftArm" -> t = 40.5f + 1.02f * Math.max(0f, p.distance(L_SHOULDER) - 1f);
			case "armorHead" -> {
				return GreenLanternSuitClock.MASK + 0.7f * Math.abs(p.x) + 0.35f * Math.max(0f, p.z + 4f); // from the nose round to the sides
			}
			default -> t = 32.5f + 0.85f * p.distance(R_SHOULDER);
		}
		// slow noise: the front bulges and lags like a liquid
		t += 1.5f * noise(p.x * 0.42f, p.y * 0.42f, p.z * 0.42f) + 0.5f * noise(p.x * 1.1f + 31f, p.y * 1.1f, p.z * 1.1f);
		return Mth.clamp(t, GreenLanternSuitClock.CHARGE, GreenLanternSuitClock.BODY_DONE);
	}

	private static boolean ensure() {
		if (arrival != null) {
			return true;
		}
		if (failed) {
			return false;
		}
		float[] arr = new float[SIZE * SIZE];
		java.util.Arrays.fill(arr, Float.NaN);
		boolean ok = ArmorSweepReveal.forEachTexel(GEOMETRY, SIZE, SIZE, (i, bone, p) -> {
			float a = arrivalAt(bone, p);
			if (Float.isNaN(arr[i]) || a < arr[i]) {
				arr[i] = a;
			}
		});
		float[][] fine = new float[FINE_SIZE * FINE_SIZE][];
		ok &= ArmorSweepReveal.forEachTexel(GEOMETRY, FINE_SIZE, FINE_SIZE, (i, bone, p) -> {
			if (fine[i] != null || !outer(i % FINE_SIZE / FINE, i / FINE_SIZE / FINE)) {
				return;
			}
			boolean head = "armorHead".equals(bone);
			float lit = p.z <= (head ? -4f : -2f) && !"armorRightArm".equals(bone) ? 0.9f * 26f / (26f + 1.3f * p.distanceSquared(RAISED_RING)) : 0f;
			if (head) {
				if (lit > 0f) {
					fine[i] = new float[] { 1000f, 0f, 1f, 1000f, 0f, lit }; // the light falls on it, the pour never comes (that is the mask's own picture)
				}
				return;
			}
			boolean ringArm = "armorRightArm".equals(bone);
			// thin lines where two slow noises cross zero: a branching net, stretched along the limbs it runs down
			float n1 = Math.abs(noise(p.x * 0.5f + 7f, p.y * 0.26f, p.z * 0.5f)), n2 = Math.abs(noise(p.x * 0.85f, p.y * 0.5f + 19f, p.z * 0.85f));
			float vein = Math.max(Mth.clamp(1.5f - n1 / 0.05f, 0f, 1f), 0.8f * Mth.clamp(1.4f - n2 / 0.045f, 0f, 1f));
			float lead = LEAD * Mth.clamp(0.62f + 0.75f * noise(p.x * 0.3f, p.y * 0.3f + 50f, p.z * 0.3f), 0.15f, 1f);
			fine[i] = new float[] { arrivalAt(bone, p), vein, lead, ringArm ? p.distance(RING) : 1000f, "armorBody".equals(bone) ? symbol(p) : 0f, lit };
		});
		if (!ok) {
			failed = true;
			return false;
		}
		int n = 0;
		for (float[] f : fine) {
			n += f == null ? 0 : 1;
		}
		fineIndex = new int[n];
		fineArrival = new float[n];
		fineVein = new float[n];
		fineLead = new float[n];
		fineRing = new float[n];
		fineSymbol = new float[n];
		fineLit = new float[n];
		for (int i = 0, k = 0; i < fine.length; i++) {
			if (fine[i] != null) {
				fineIndex[k] = i;
				fineArrival[k] = fine[i][0];
				fineVein[k] = fine[i][1];
				fineLead[k] = fine[i][2];
				fineRing[k] = fine[i][3];
				fineSymbol[k] = fine[i][4];
				fineLit[k++] = fine[i][5];
			}
		}
		arrival = arr;
		return true;
	}

	/** Is this skin texel on the outer layer (hat, jacket, sleeves, trouser legs)? The light lies on that one only. */
	private static boolean outer(int x, int y) {
		return y < 16 && x >= 32 || y >= 32 && y < 48 || y >= 48 && (x < 16 || x >= 48);
	}

	/** The Lantern emblem on the chest (a ring between two bars), 0..1 with a soft rim. */
	private static float symbol(Vector3f p) {
		if (p.z > -2f) {
			return 0f;
		}
		float dy = p.y - CHEST_Y, d = (float) Math.sqrt(p.x * p.x + dy * dy);
		float ring = 1f - Math.abs(d - 1.55f) / 0.55f;
		float bars = Math.min(1f - (Math.abs(Math.abs(dy) - 2.35f) - 0.2f) / 0.35f, 1f - (Math.abs(p.x) - 1.5f) / 0.3f);
		return Math.max(Mth.clamp(Math.max(ring, bars) * 1.6f, 0f, 1f), 0.35f * Mth.clamp(1.6f - d / 2.6f, 0f, 1f));
	}

	/** Smooth value noise, -1..1. */
	private static float noise(float x, float y, float z) {
		int xi = Mth.floor(x), yi = Mth.floor(y), zi = Mth.floor(z);
		float fx = smooth(x - xi), fy = smooth(y - yi), fz = smooth(z - zi);
		return Mth.lerp(fz, Mth.lerp(fy, Mth.lerp(fx, hash(xi, yi, zi), hash(xi + 1, yi, zi)), Mth.lerp(fx, hash(xi, yi + 1, zi), hash(xi + 1, yi + 1, zi))),
				Mth.lerp(fy, Mth.lerp(fx, hash(xi, yi, zi + 1), hash(xi + 1, yi, zi + 1)), Mth.lerp(fx, hash(xi, yi + 1, zi + 1), hash(xi + 1, yi + 1, zi + 1))));
	}

	private static float smooth(float f) {
		return f * f * (3f - 2f * f);
	}

	private static float hash(int x, int y, int z) {
		int h = x * 0x9E3779B1 ^ y * 0x85EBCA6B ^ z * 0xC2B2AE35;
		h ^= h >>> 15;
		h *= 0x2C1B3C6D;
		h ^= h >>> 12;
		h *= 0x297A2D39;
		h ^= h >>> 15;
		return (h & 0xFFFF) / 32767.5f - 1f;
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
