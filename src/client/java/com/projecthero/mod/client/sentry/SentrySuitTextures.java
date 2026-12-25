package com.projecthero.mod.client.sentry;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * v0.17.5 rework: every texture the Sentry's look needs, and the per-pixel <b>dissolve</b> between two of them.
 *
 * <h2>The looks</h2>
 * <ul>
 *   <li>{@link Look#SUIT}: the comics Sentry suit -- the user's PlanetMinecraft skin ({@code sentry_comics_wide/_slim.png}, made by
 *   {@code scratchpad/sentry/make_suit_textures.js}: face, hair and bare skin cleared so the wearer's own show) when the file is
 *   there, else the mod's own original {@code sentry_suit.png} (whose head was always empty).</li>
 *   <li>{@link Look#VOID_SUIT}: the Sentry merged with the Void, the same way ({@code sentry_void_wide/_slim.png}), else the original
 *   {@code void_form.png} with its head and hat cleared here.</li>
 *   <li>{@link Look#VOID_BODY}: merged with the Void without the suit -- the original Void Form body (head included).</li>
 *   <li>{@link Look#BLACK}: the takeover -- all black, two white pixel eyes ({@code void_body.png}, original).</li>
 * </ul>
 * <b>Held back:</b> the two borrowed skins are not in git ({@code .gitignore}; the comics skin's page says "ask me before using it in a
 * heropack or addon"), so a public build has no {@code sentry_comics_*} / {@code sentry_void_*} files and falls back to the originals
 * on its own (same mechanism as the Gyro suit in v0.17.4: a missing file just isn't used). Each look has an emissive twin
 * ({@code *_glow}); a missing glow draws none.
 *
 * <h2>The dissolve</h2>
 * {@link #step}: 16 in-between textures from look A to look B. Each texel flips at its own threshold -- 75% how far it sits on the body
 * from the chest (the core: the change spreads out from the heart to the hands, feet and head), 25% noise -- so the Void seeps outward
 * over the suit. The texels flipping in a step also get a violet-white fringe in the glow texture (the burning edge). Built lazily, 64x64,
 * released on every resource reload.
 */
public final class SentrySuitTextures {
	public static final int STEPS = 16;

	public enum Look {
		SUIT, VOID_SUIT, VOID_BODY, BLACK
	}

	/** One loaded look: its base and glow images (null: none) for the arm width. */
	private record Pair(@Nullable NativeImage base, @Nullable NativeImage glow, @Nullable ResourceLocation baseId, @Nullable ResourceLocation glowId) {
	}

	private static final Map<String, Optional<Pair>> LOOKS = new HashMap<>();
	private static final Map<String, ResourceLocation[]> STEP_CACHE = new HashMap<>();
	private static final List<ResourceLocation> DYNAMIC = new ArrayList<>();
	private static final List<NativeImage> IMAGES = new ArrayList<>();
	private static float[] order;
	private static float[] formOrder;
	/** v0.18.11: how many steps the suit of light forms in (one a tick). */
	public static final int FORM_STEPS = com.projecthero.mod.sentry.SentryConfig.SUIT_FORM_TICKS;

	private SentrySuitTextures() {
	}

	static void initialize() {
		ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public ResourceLocation getFabricId() {
				return ProjectHeroMod.id("sentry_suit_textures");
			}

			@Override
			public void onResourceManagerReload(ResourceManager manager) {
				clear();
			}
		});
	}

	static void clear() {
		LOOKS.clear();
		STEP_CACHE.clear();
		for (ResourceLocation id : DYNAMIC) {
			Minecraft.getInstance().getTextureManager().release(id);
		}
		DYNAMIC.clear();
		for (NativeImage img : IMAGES) {
			img.close();
		}
		IMAGES.clear();
	}

	static ResourceLocation tex(String name) {
		return ProjectHeroMod.id("textures/entity/sentry/" + name + ".png");
	}

	/** Whether the borrowed (held-back) comics / void skins are in this build. */
	public static boolean borrowedPresent() {
		return exists(tex("sentry_comics_wide")) && exists(tex("sentry_void_wide"));
	}

	private static boolean exists(ResourceLocation id) {
		return Minecraft.getInstance().getResourceManager().getResource(id).isPresent();
	}

	private static @Nullable NativeImage read(ResourceLocation id) {
		Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(id);
		if (res.isEmpty()) {
			return null;
		}
		try (InputStream in = res.get().open()) {
			NativeImage img = NativeImage.read(in);
			if (img.getWidth() != 64 || img.getHeight() != 64) {
				ProjectHeroMod.LOGGER.warn("Sentry texture {} is not 64x64", id);
				img.close();
				return null;
			}
			IMAGES.add(img);
			return img;
		} catch (Exception e) {
			ProjectHeroMod.LOGGER.warn("Sentry texture {} unreadable: {}", id, e.toString());
			return null;
		}
	}

	private static ResourceLocation register(String name, NativeImage img) {
		NativeImage copy = new NativeImage(64, 64, true);
		copy.copyFrom(img);
		ResourceLocation id = Minecraft.getInstance().getTextureManager().register("projecthero_sentry_" + name, new DynamicTexture(copy));
		DYNAMIC.add(id);
		return id;
	}

	private static @Nullable Pair look(Look look, boolean slim) {
		String key = look + (slim ? "_slim" : "_wide");
		Optional<Pair> p = LOOKS.get(key);
		if (p == null) {
			p = Optional.ofNullable(load(look, slim));
			LOOKS.put(key, p);
		}
		return p.orElse(null);
	}

	private static @Nullable Pair load(Look look, boolean slim) {
		String w = slim ? "_slim" : "_wide";
		String old = slim ? "_slim" : "";
		switch (look) {
			case SUIT -> {
				if (exists(tex("sentry_comics" + w))) {
					return pair(tex("sentry_comics" + w), tex("sentry_comics_glow" + w), false);
				}
				return pair(tex("sentry_suit" + old), tex("sentry_glow" + old), false);
			}
			case VOID_SUIT -> {
				if (exists(tex("sentry_void" + w))) {
					return pair(tex("sentry_void" + w), tex("sentry_void_glow" + w), false);
				}
				return pair(tex("void_form" + old), tex("void_glow" + old), true);
			}
			case VOID_BODY -> {
				return pair(tex("void_form" + old), tex("void_glow" + old), false);
			}
			default -> {
				return pair(tex("void_body"), tex("void_body_glow"), false);
			}
		}
	}

	private static @Nullable Pair pair(ResourceLocation baseId, ResourceLocation glowId, boolean headless) {
		NativeImage base = read(baseId);
		if (base == null) {
			return null;
		}
		NativeImage glow = read(glowId);
		if (!headless) {
			return new Pair(base, glow, baseId, glow == null ? null : glowId);
		}
		clearHead(base);
		if (glow != null) {
			clearHead(glow);
		}
		String n = baseId.getPath().replace('/', '_').replace(".png", "");
		return new Pair(base, glow, register(n + "_headless", base), glow == null ? null : register(n + "_glow_headless", glow));
	}

	/** Clears the head and hat regions (the top 16 rows): the wearer's own face and hair show. */
	private static void clearHead(NativeImage img) {
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 64; x++) {
				img.setPixelRGBA(x, y, 0);
			}
		}
	}

	/** The base texture of a look (null: missing). */
	public static @Nullable ResourceLocation base(Look look, boolean slim) {
		Pair p = look(look, slim);
		return p == null ? null : p.baseId;
	}

	public static @Nullable ResourceLocation glow(Look look, boolean slim) {
		Pair p = look(look, slim);
		return p == null ? null : p.glowId;
	}

	/**
	 * Step {@code k} (0..{@link #STEPS}) of the dissolve from {@code from} (null: nothing, the bare wearer) to {@code to}: {base, glow}
	 * (either may be null). Step 0 is {@code from}, the last step is {@code to}.
	 */
	public static ResourceLocation[] step(@Nullable Look from, Look to, boolean slim, int k) {
		k = Math.max(0, Math.min(STEPS, k));
		if (k == STEPS) {
			return new ResourceLocation[] { base(to, slim), glow(to, slim) };
		}
		if (k == 0) {
			return from == null ? new ResourceLocation[2] : new ResourceLocation[] { base(from, slim), glow(from, slim) };
		}
		String key = from + ">" + to + (slim ? "_slim_" : "_wide_") + k;
		ResourceLocation[] cached = STEP_CACHE.get(key);
		if (cached != null) {
			return cached;
		}
		Pair a = from == null ? null : look(from, slim);
		Pair b = look(to, slim);
		ResourceLocation[] out = new ResourceLocation[2];
		if (b != null && b.base != null) {
			float t = k / (float) STEPS;
			float edge = 1f / STEPS;
			float[] ord = order();
			NativeImage base = new NativeImage(64, 64, true);
			NativeImage glow = new NativeImage(64, 64, true);
			for (int y = 0; y < 64; y++) {
				for (int x = 0; x < 64; x++) {
					float o = ord[y * 64 + x];
					boolean flipped = o < t;
					NativeImage src = flipped ? b.base : (a == null ? null : a.base);
					NativeImage gsrc = flipped ? b.glow : (a == null ? null : a.glow);
					int px = src == null ? 0 : src.getPixelRGBA(x, y);
					base.setPixelRGBA(x, y, px);
					int g = gsrc == null ? 0 : gsrc.getPixelRGBA(x, y);
					if (flipped && o >= t - edge && ((px >>> 24) & 0xFF) != 0) {
						g = 0xFFFF9AC8; // the burning edge: a violet-white fringe (ABGR)
					}
					glow.setPixelRGBA(x, y, g);
				}
			}
			String n = (from == null ? "none" : from.name().toLowerCase()) + "_" + to.name().toLowerCase() + (slim ? "_slim_" : "_wide_") + k;
			out[0] = register("fade_" + n, base);
			out[1] = register("fade_glow_" + n, glow);
			base.close();
			glow.close();
		}
		STEP_CACHE.put(key, out);
		return out;
	}

	/**
	 * The order texels flip in (0..1): mostly how far the texel is from the chest on the model, a little noise. Computed once from the
	 * player-skin unwrap (base layer boxes; each overlay box copies its base box).
	 */
	private static float[] order() {
		if (order != null) {
			return order;
		}
		float[] o = new float[64 * 64];
		java.util.Arrays.fill(o, 0.999f);
		float[] dist = new float[64 * 64];
		java.util.Arrays.fill(dist, -1f);
		float[] top = { 0f };
		texels((part, tx, ty, ox, oy, px, py, pz) -> {
			// the heart: the front of the chest, a little left of centre
			float dx = px - 0.5f, dy = py - 4f, dz = pz + 2f;
			float dd = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
			dist[ty * 64 + tx] = dd;
			dist[oy * 64 + ox] = dd + 0.6f; // the outer layer a breath after the base under it
			top[0] = Math.max(top[0], dd + 0.6f);
		});
		float max = top[0];
		for (int k = 0; k < o.length; k++) {
			if (dist[k] >= 0f) {
				o[k] = Math.min(0.999f, 0.75f * dist[k] / max + 0.25f * noise(k));
			}
		}
		order = o;
		return o;
	}

	private static float noise(int k) {
		int x = k % 64, y = k / 64;
		int hsh = (x * 374761393 + y * 668265263);
		hsh = (hsh ^ (hsh >>> 13)) * 1274126177;
		return ((hsh ^ (hsh >>> 16)) & 0xFFFF) / 65535f;
	}

	/**
	 * v0.18.11: when the suit of light forms at a point of the body, 0..1: boots, legs, belt, chest, arms, collar, one after the other with a
	 * little overlap; each piece has its own way of closing (up the leg, round the waist from the buckle, down the arm to the glove).
	 * {@code part}: {@link SentrySuitUp#BOXES}; x y z in model pixels, body frame.
	 */
	static float formAt(int part, float x, float y, float z) {
		return switch (part) {
			case 0 -> {
				if (y < 1.2f) {
					yield 0.9f + 0.08f * Math.min(1f, Math.abs(x) / 4f);
				}
				if (y > 8.6f) {
					yield 0.34f + 0.1f * (Math.min(1f, Math.abs(x) / 4f) * 0.5f + Math.min(1f, Math.max(0f, z + 2f) / 4f) * 0.5f);
				}
				yield 0.43f + 0.24f * (1f - (y - 1.2f) / 7.4f);
			}
			case 1, 2 -> 0.6f + 0.3f * Math.max(0f, Math.min(1f, y / 12f));
			case 3, 4 -> y > 18.5f ? 0.16f * (1f - Math.min(1f, (y - 18.5f) / 5.5f)) : 0.14f + 0.22f * (1f - Math.max(0f, y - 12f) / 6.5f);
			default -> 2f;
		};
	}

	private static float[] formOrder() {
		if (formOrder != null) {
			return formOrder;
		}
		float[] o = new float[64 * 64];
		java.util.Arrays.fill(o, 0.99f);
		texels((part, tx, ty, ox, oy, px, py, pz) -> {
			if (part >= 0) {
				float at = formAt(part, px, py, pz);
				o[ty * 64 + tx] = Math.min(0.985f, at + 0.03f * noise(ty * 64 + tx));
				o[oy * 64 + ox] = Math.min(0.99f, at + 0.015f + 0.03f * noise(oy * 64 + ox));
			}
		});
		formOrder = o;
		return o;
	}

	/**
	 * v0.18.11: the suit {@code k} of {@link #FORM_STEPS} steps into being made of light ({@code to}: which suit), {base, glow}. The base has only
	 * the texels already there; the glow has a white-hot front that cools through gold (the Void: red) behind it, and a faint light on the bare
	 * skin just ahead of it. Same cache as {@link #step}.
	 */
	static ResourceLocation[] form(Look to, boolean slim, int k) {
		k = Math.max(0, Math.min(FORM_STEPS, k));
		if (k == 0) {
			return new ResourceLocation[2];
		}
		String key = "form>" + to + (slim ? "_slim_" : "_wide_") + k;
		ResourceLocation[] cached = STEP_CACHE.get(key);
		if (cached != null) {
			return cached;
		}
		Pair b = look(to, slim);
		ResourceLocation[] out = new ResourceLocation[2];
		if (b != null && b.base != null) {
			boolean dark = to != Look.SUIT;
			float t = k / (float) FORM_STEPS;
			float[] ord = formOrder();
			NativeImage base = new NativeImage(64, 64, true);
			NativeImage glow = new NativeImage(64, 64, true);
			for (int y = 0; y < 64; y++) {
				for (int x = 0; x < 64; x++) {
					int px = b.base.getPixelRGBA(x, y);
					if (((px >>> 24) & 0xFF) == 0) {
						continue;
					}
					float since = t - ord[y * 64 + x];
					if (since < 0f) {
						float near = Math.max(0f, 1f + since * 22f); // about to form: the light gathers there first
						glow.setPixelRGBA(x, y, heat(dark, 0.35f * near * near, 0));
						continue;
					}
					base.setPixelRGBA(x, y, px);
					int own = b.glow == null ? 0 : b.glow.getPixelRGBA(x, y);
					glow.setPixelRGBA(x, y, heat(dark, Math.max(0f, 1f - since / 0.2f), own));
				}
			}
			String n = to.name().toLowerCase() + (slim ? "_slim_" : "_wide_") + k;
			out[0] = register("form_" + n, base);
			out[1] = register("form_glow_" + n, glow);
			base.close();
			glow.close();
		}
		STEP_CACHE.put(key, out);
		return out;
	}

	/** The glow texel (ABGR) {@code h} hot over the suit's own glow {@code own}: white, then gold or red, then nothing. */
	private static int heat(boolean dark, float h, int own) {
		float r = h * h * (3f - 2f * h), w = h * h * h;
		int or = own & 0xFF, og = (own >>> 8) & 0xFF, ob = (own >>> 16) & 0xFF;
		int cr = Math.max(or, Math.round(255 * r));
		int cg = Math.max(og, Math.round(255 * (dark ? 0.1f * r + 0.6f * w : 0.6f * r + 0.38f * w)));
		int cb = Math.max(ob, Math.round(255 * (dark ? 0.08f * r + 0.5f * w : 0.12f * r + 0.75f * w)));
		return cr + cg + cb == 0 ? 0 : 0xFF000000 | (cb << 16) | (cg << 8) | cr;
	}

	/** Every texel of the player-skin unwrap with its place on the model. {@code part}: {@link SentrySuitUp#BOXES}, -1 the head. */
	private interface Texel {
		void at(int part, int tx, int ty, int ox, int oy, float px, float py, float pz);
	}

	private static void texels(Texel visit) {
		// {u, v, w, h, d, x0, y0, z0} in model pixels (y down, z toward the back), the wide layout (slim arms are inside these)
		int[][] boxes = { { 0, 0, 8, 8, 8, -4, -8, -4 }, { 16, 16, 8, 12, 4, -4, 0, -2 }, { 40, 16, 4, 12, 4, -8, 0, -2 },
				{ 32, 48, 4, 12, 4, 4, 0, -2 }, { 0, 16, 4, 12, 4, -4, 12, -2 }, { 16, 48, 4, 12, 4, 0, 12, -2 } };
		int[][] overlays = { { 32, 0 }, { 16, 32 }, { 40, 32 }, { 48, 48 }, { 0, 32 }, { 0, 48 } };
		int[] part = { -1, 0, 1, 2, 3, 4 };
		for (int bi = 0; bi < boxes.length; bi++) {
			int[] b = boxes[bi];
			int u = b[0], v = b[1], w = b[2], h = b[3], d = b[4];
			float x0 = b[5], y0 = b[6], z0 = b[7];
			for (int f = 0; f < 6; f++) {
				int fu, fv, fw, fh;
				switch (f) {
					case 0 -> { fu = u + d; fv = v; fw = w; fh = d; } // top
					case 1 -> { fu = u + d + w; fv = v; fw = w; fh = d; } // bottom
					case 2 -> { fu = u; fv = v + d; fw = d; fh = h; } // right side
					case 3 -> { fu = u + d; fv = v + d; fw = w; fh = h; } // front
					case 4 -> { fu = u + d + w; fv = v + d; fw = d; fh = h; } // left side
					default -> { fu = u + d + w + d; fv = v + d; fw = w; fh = h; } // back
				}
				for (int j = 0; j < fh; j++) {
					for (int i = 0; i < fw; i++) {
						float px, py, pz;
						switch (f) {
							case 0 -> { px = x0 + i + 0.5f; py = y0; pz = z0 + j + 0.5f; }
							case 1 -> { px = x0 + i + 0.5f; py = y0 + h; pz = z0 + j + 0.5f; }
							case 2 -> { px = x0; py = y0 + j + 0.5f; pz = z0 + d - i - 0.5f; }
							case 3 -> { px = x0 + i + 0.5f; py = y0 + j + 0.5f; pz = z0; }
							case 4 -> { px = x0 + w; py = y0 + j + 0.5f; pz = z0 + i + 0.5f; }
							default -> { px = x0 + w - i - 0.5f; py = y0 + j + 0.5f; pz = z0 + d; }
						}
						int tx = fu + i, ty = fv + j;
						visit.at(part[bi], tx, ty, overlays[bi][0] + (tx - u), overlays[bi][1] + (ty - v), px, py, pz);
					}
				}
			}
		}
	}

	/** The steps the cape cools in. */
	private static final int COOL = 20;

	/** v0.18.11: the light added on the cape while it is still made of light: strongest along the line where it is turning to cloth. */
	static @Nullable ResourceLocation capeGlow(float heat, boolean dark) {
		return cooling(heat, dark, true);
	}

	/**
	 * v0.18.11: the cape while it is still made of light ({@code heat} 1 all gold .. 0 cloth; {@code dark}: the black one, red-hot). It turns to
	 * cloth from the collar down, thread by thread -- never as a blend of the two (gold into blue goes through grey).
	 */
	static @Nullable ResourceLocation capeHot(float heat, boolean dark) {
		return cooling(heat, dark, false);
	}

	private static @Nullable ResourceLocation cooling(float heat, boolean dark, boolean glow) {
		int k = Math.max(glow ? 1 : 0, Math.round(Math.max(0f, Math.min(1f, heat)) * COOL));
		ResourceLocation plain = cape(dark ? 1f : 0f, false);
		if (k == 0 || plain == null) {
			return plain;
		}
		String key = (glow ? "cape_glow_" : "cape_hot_") + dark + k;
		ResourceLocation[] cached = STEP_CACHE.get(key);
		if (cached != null) {
			return cached[0];
		}
		ResourceLocation id = plain;
		NativeImage a = readCape(tex(dark ? "sentry_cape_black" : "sentry_cape_blue"));
		if (a != null) {
			int w = a.getWidth(), h = a.getHeight();
			NativeImage out = new NativeImage(w, h, true);
			float front = 1.12f * (1f - k / (float) COOL) - 0.06f;
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					int p = a.getPixelRGBA(x, y);
					int hash = (x * 73856093) ^ (y * 19349663);
					float below = y / (float) h + 0.09f * (((hash ^ hash >>> 13) & 0xFF) / 255f - 0.5f) - front; // > 0: still light
					float edge = Math.max(0f, 1f - Math.abs(below) * 9f);
					int r, g, b;
					if (glow) {
						float s = below > 0f ? 0.3f + 0.7f * edge : 0.45f * edge * edge;
						r = Math.round(255 * s);
						g = Math.round((dark ? 45 : 165) * s);
						b = Math.round((dark ? 30 : 45) * s);
					} else if (below > 0f) {
						float shade = 0.82f + 0.18f * (Math.max(p & 0xFF, Math.max((p >>> 8) & 0xFF, (p >>> 16) & 0xFF)) / 255f);
						r = Math.round(255 * shade);
						g = Math.round((dark ? 52 : 184) * shade);
						b = Math.round((dark ? 38 : 56) * shade);
					} else {
						r = p & 0xFF;
						g = (p >>> 8) & 0xFF;
						b = (p >>> 16) & 0xFF;
					}
					out.setPixelRGBA(x, y, (p & 0xFF000000) | (b << 16) | (g << 8) | r);
				}
			}
			a.close();
			id = Minecraft.getInstance().getTextureManager().register("projecthero_sentry_" + key.toLowerCase(), new DynamicTexture(out));
			DYNAMIC.add(id);
		}
		STEP_CACHE.put(key, new ResourceLocation[] { id });
		return id;
	}

	/**
	 * The cape's two colours and their blend ({@code t} 0 = blue, 1 = black; {@code black}: the takeover's flat black). Built from the
	 * blue and black cape textures, 9 steps.
	 */
	public static @Nullable ResourceLocation cape(float t, boolean takeover) {
		if (takeover) {
			return capeStep(-1);
		}
		int k = Math.round(Math.max(0f, Math.min(1f, t)) * 8f);
		return capeStep(k);
	}

	private static @Nullable ResourceLocation capeStep(int k) {
		ResourceLocation blue = tex("sentry_cape_blue");
		ResourceLocation black = tex("sentry_cape_black");
		if (k == 0) {
			return exists(blue) ? blue : null;
		}
		if (k == 8) {
			return exists(black) ? black : null;
		}
		String key = "cape_" + k;
		ResourceLocation[] cached = STEP_CACHE.get(key);
		if (cached != null) {
			return cached[0];
		}
		NativeImage a = readCape(blue);
		NativeImage b = readCape(black);
		ResourceLocation id = null;
		if (a != null && b != null && a.getWidth() == b.getWidth() && a.getHeight() == b.getHeight()) {
			NativeImage out = new NativeImage(a.getWidth(), a.getHeight(), true);
			float t = k < 0 ? 1f : k / 8f;
			for (int y = 0; y < a.getHeight(); y++) {
				for (int x = 0; x < a.getWidth(); x++) {
					int pa = a.getPixelRGBA(x, y), pb = b.getPixelRGBA(x, y);
					int c;
					if (k < 0) {
						c = (pa & 0xFF000000) | 0x00030203; // the takeover: flat black, the cloth's shape only
					} else {
						c = 0;
						for (int sh = 0; sh < 32; sh += 8) {
							int ca = (pa >>> sh) & 0xFF, cb = (pb >>> sh) & 0xFF;
							c |= (Math.round(ca + (cb - ca) * t) & 0xFF) << sh;
						}
					}
					out.setPixelRGBA(x, y, c);
				}
			}
			id = Minecraft.getInstance().getTextureManager().register("projecthero_sentry_" + key.replace('-', 'm'), new DynamicTexture(out));
			DYNAMIC.add(id);
		}
		if (a != null) {
			a.close();
		}
		if (b != null) {
			b.close();
		}
		STEP_CACHE.put(key, new ResourceLocation[] { id });
		return id;
	}

	private static @Nullable NativeImage readCape(ResourceLocation id) {
		Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(id);
		if (res.isEmpty()) {
			return null;
		}
		try (InputStream in = res.get().open()) {
			return NativeImage.read(in);
		} catch (Exception e) {
			return null;
		}
	}
}
