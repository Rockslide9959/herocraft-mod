package com.projecthero.mod.client.ironman.extremis;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.11: the Mk XVI cut into 77 pieces ({@code extremis/pieces.json}, from the approved preview), with their meshes, built once. Axes of the
 * data: +x the wearer's right, +y up from the soles, -z ahead, in skin pixels; here already turned to the player model's (x left, y down).
 */
public final class PlatePieces {
	public static final int HEAD = 0, BODY = 1, RARM = 2, LARM = 3, RLEG = 4, LLEG = 5;
	private static final List<String> PARTS = List.of("head", "body", "right_arm", "left_arm", "right_leg", "left_leg");
	private static final List<String> FACES = List.of("right", "front", "left", "back", "top", "bottom");
	/** First and second layer in the skin, and the size, of each part. */
	private static final int[][] SKIN = { { 0, 0, 32, 0, 8, 8, 8 }, { 16, 16, 16, 32, 8, 12, 4 }, { 40, 16, 40, 32, 4, 12, 4 }, { 32, 48, 48, 48, 4, 12, 4 }, { 0, 16, 0, 32, 4, 12, 4 },
			{ 16, 48, 0, 48, 4, 12, 4 } };
	/** Where each part's own pivot is, in the model. */
	public static final float[][] PIVOT = { { 0, 0, 0 }, { 0, 0, 0 }, { -5, 2, 0 }, { 5, 2, 0 }, { -1.9f, 12, 0 }, { 1.9f, 12, 0 } };
	/** The spots of {@link #texture} with the colours of the inside, the edges and the faceplate's edges (a corner no skin uses). */
	private static final int[] DARK = { 0x3F1414, 0x7A2020, 0xB58F4C };

	public static final class Piece {
		public int part;
		int jolt;
		float start, join, land, spin, turn, angle0, radius, height, side, lift, deep;
		/** Its middle from its part's pivot; where it hangs before it shuts; its axis: all in the model's axes. */
		public float[] at, hover, axis;
		/** Its middle from the feet, unturned, and which way it faces, for the push it gives. */
		float mx, nx, ny, nz;
		int id;
		/** {@link #QUAD} numbers for a quad. {@code faces}: how many of them come before the edges. */
		public float[] mesh;
		public int faces, quads;
		/** Pixels of the armour's skin it covers. */
		int[] covers;
		/** The same plate once it has shut: its share of the worn armour itself, both layers of it ({@link #whole}). */
		public float[] shut;
		public int shutQuads;
	}

	/** Numbers of one quad in a mesh: four corners (12), a normal (3), u0 v0 u1 v1 (4). */
	public static final int QUAD = 19;
	/** By the time they land. */
	public static List<Piece> all = List.of();
	private static boolean tried;

	/** One suit's colours on the plates: every suit made the same way (the Mk I to V, the Mk XVI) comes apart along the same lines. */
	public static final class Paint {
		/** The armour's skin and which of its pixels are lights. */
		final int[] suit = new int[4096];
		final boolean[] lamp = new boolean[4096];
		/** The plates with their lights out. */
		public ResourceLocation texture;
		/** For {@link Piece#shut}, laid out as the armour's own skin: the armour with its lights out, and nothing but the lights. */
		public ResourceLocation whole, wholeLights;
		/** Does it have lights that go out and come on? */
		public boolean lit;
		/** The Mk IV: a glass dome over the helmet, which goes with {@link #crown}. */
		public boolean dome;
	}

	private static final java.util.Map<String, Paint> PAINTS = new java.util.HashMap<>();
	/** The top of the helmet, and the glass dome as it sits on that piece. */
	public static int crown;
	public static float[] glass = new float[0];
	public static final int GLASS = 5;

	private PlatePieces() {
	}

	/** False when the data can't be read: the armour is then simply there. */
	public static boolean ready() {
		if (!tried) {
			tried = true;
			try {
				read();
			} catch (Exception e) {
				all = List.of();
				ProjectHeroMod.LOGGER.warn("[ProjectHero] no pieces of the Mk XVI: {}", e.toString());
			}
		}
		return !all.isEmpty();
	}

	private static NativeImage image(String path) throws java.io.IOException {
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(ProjectHeroMod.id(path))) {
			return NativeImage.read(in);
		}
	}

	/** {@code suitId}'s colours, made once; null when its skin can't be read. */
	public static Paint of(String suitId) {
		if (suitId == null || !ready()) {
			return null;
		}
		if (!PAINTS.containsKey(suitId)) {
			Paint p = null;
			try {
				p = paint(suitId);
			} catch (Exception e) {
				ProjectHeroMod.LOGGER.warn("[ProjectHero] no plates for {}: {}", suitId, e.toString());
			}
			PAINTS.put(suitId, p);
		}
		return PAINTS.get(suitId);
	}

	/** The middle colour of a stretch of the skin, made darker: what the edges and the insides of its plates look like. */
	private static int shade(int[] suit, int x0, int y0, int x1, int y1, float by) {
		int r = 0, g = 0, b = 0, n = 1;
		for (int y = y0; y < y1; y++) {
			for (int x = x0; x < x1; x++) {
				int c = suit[y * 64 + x];
				if (c >>> 24 >= 128) {
					r += c & 255;
					g += c >> 8 & 255;
					b += c >> 16 & 255;
					n++;
				}
			}
		}
		return Math.round(r * by / n) << 16 | Math.round(g * by / n) << 8 | Math.round(b * by / n);
	}

	private static ResourceLocation keep(String name, NativeImage image) {
		ResourceLocation id = ProjectHeroMod.id("dynamic/plates/" + name);
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
		return id;
	}

	private static Paint paint(String suitId) throws java.io.IOException {
		Paint paint = new Paint();
		int[] suit = paint.suit;
		boolean[] lamp = paint.lamp;
		paint.lit = com.projecthero.mod.ironman.suit.EraFour.is(suitId); // (the lights of the older marks are part of the picture)
		paint.dome = com.projecthero.mod.ironman.ability.era1.EraOneEject.domed(suitId);
		try (NativeImage s = image("textures/armor/" + suitId + ".png")) {
			for (int i = 0; i < 4096; i++) {
				suit[i] = s.getPixelRGBA(i % 64, i / 64);
			}
		}
		if (paint.lit) {
			try (NativeImage g = image("textures/armor/" + suitId + "_glowmask.png")) {
				for (int i = 0; i < 4096; i++) {
					lamp[i] = g.getPixelRGBA(i % 64, i / 64) >>> 24 >= 100;
				}
			}
		}
		int[] dark = com.projecthero.mod.ironman.extremis.Extremis.SUIT.equals(suitId) ? DARK
				: new int[] { shade(suit, 16, 16, 40, 32, .35f), shade(suit, 16, 16, 40, 32, .62f), shade(suit, 8, 8, 16, 16, .7f) };
		NativeImage both = new NativeImage(64, 64, true), worn = new NativeImage(64, 64, true), shine = new NativeImage(64, 64, true);
		for (int i = 0; i < 4096; i++) {
			worn.setPixelRGBA(i % 64, i / 64, suit[i] >>> 24 != 0 && lamp[i] ? dim(suit[i]) : suit[i]);
			if (lamp[i]) {
				shine.setPixelRGBA(i % 64, i / 64, suit[i] | 0xFF000000);
			}
		}
		paint.whole = keep(suitId + "_whole", worn);
		paint.wholeLights = keep(suitId + "_lights", shine);
		for (int[] p : SKIN) {
			int w = 2 * (p[4] + p[6]), h = p[5] + p[6];
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					int a = (p[1] + y) * 64 + p[0] + x, b = (p[3] + y) * 64 + p[2] + x, c = suit[b] >>> 24 >= 128 ? b : a;
					if (suit[c] >>> 24 >= 128) {
						both.setPixelRGBA(p[0] + x, p[1] + y, lamp[c] ? dim(suit[c]) : suit[c] | 0xFF000000);
					}
				}
			}
		}
		for (int k = 0; k < dark.length; k++) {
			int c = dark[k];
			for (int i = 0; i < 4; i++) {
				both.setPixelRGBA(k * 2 + i % 2, i / 2, 0xFF000000 | (c & 255) << 16 | c & 0xFF00 | c >> 16);
			}
		}
		paint.texture = keep(suitId, both);
		return paint;
	}

	private static void read() throws java.io.IOException {
		List<Piece> out = new ArrayList<>();
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(ProjectHeroMod.id("extremis/pieces.json"))) {
			for (JsonElement e : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray()) {
				out.add(piece(e.getAsJsonObject()));
			}
		}
		out.sort(Comparator.comparingDouble(p -> p.land));
		all = List.copyOf(out);
		for (int k = 0; k < all.size(); k++) {
			Piece p = all.get(k), best = all.get(crown);
			if (p.part == HEAD && (best.part != HEAD || p.at[1] < best.at[1])) {
				crown = k;
			}
		}
		glass = new float[GLASS * QUAD];
		for (int f = 0; f < GLASS; f++) {
			glass(all.get(crown), f);
		}
	}

	/** One side of the Mk IV's dome (the {@code glass_dome} of {@code mark_4.geo.json}), or its top. */
	private static void glass(Piece p, int face) {
		float[] lo = { -5, -9, -5 }, size = { 10, 9.6f, 10 };
		float[][] c = new float[4][], out = { { 1, 0, 0 }, { 0, 0, -1 }, { -1, 0, 0 }, { 0, 0, 1 }, { 0, 1, 0 } };
		for (int i = 0; i < 4; i++) {
			float u = i == 1 || i == 2 ? 1 : 0, v = i >= 2 ? 1 : 0;
			float x = switch (face) { case 0 -> 0; case 2 -> 1; case 3 -> 1 - u; default -> u; }, y = face == 4 ? 0 : v, z = switch (face) { case 0 -> 1 - u; case 1 -> 0; case 2 -> u; case 3 -> 1; default -> 1 - v; };
			c[i] = new float[] { -(lo[0] + x * size[0] - p.at[0]), -(lo[1] + y * size[1] - p.at[1]), lo[2] + z * size[2] - p.at[2] };
		}
		float v0 = face == 4 ? 24 : 16;
		quad(glass, face, c, out[face], 56 / 64f, v0 / 64f, 1f, (v0 + 8) / 64f);
	}

	/** A light that is still out. */
	static int dim(int abgr) {
		return 0xFF000000 | (abgr >> 16 & 255) / 2 << 16 | (abgr >> 8 & 255) / 2 << 8 | (abgr & 255) / 2;
	}

	private static float[] floats(JsonElement e) {
		JsonArray a = e.getAsJsonArray();
		float[] f = new float[a.size()];
		for (int i = 0; i < f.length; i++) {
			f[i] = a.get(i).getAsFloat();
		}
		return f;
	}

	private static float[][] corners(JsonElement e) {
		JsonArray a = e.getAsJsonArray();
		float[][] f = new float[4][];
		for (int i = 0; i < 4; i++) {
			f[i] = floats(a.get(i));
		}
		return f;
	}

	private static Piece piece(JsonObject o) {
		Piece p = new Piece();
		p.id = o.get("id").getAsInt();
		p.part = PARTS.indexOf(o.get("part").getAsString());
		p.jolt = o.get("jolt").getAsInt();
		p.start = o.get("start").getAsFloat();
		p.join = o.get("join").getAsFloat();
		p.land = o.get("land").getAsFloat();
		p.spin = o.get("spin").getAsFloat();
		p.turn = o.get("turn").getAsFloat();
		p.angle0 = o.get("angle0").getAsFloat();
		p.radius = o.get("radius").getAsFloat();
		p.height = o.get("height").getAsFloat();
		p.side = o.get("side").getAsFloat();
		p.lift = o.get("lift").getAsFloat();
		p.deep = o.get("deep").getAsFloat();
		float[] m = floats(o.get("middle")), h = floats(o.get("hover")), pivot = PIVOT[p.part];
		p.at = new float[] { -m[0] - pivot[0], 24 - m[1] - pivot[1], m[2] - pivot[2] };
		p.hover = new float[] { -h[0], -h[1], h[2] };
		p.axis = floats(o.get("axis"));
		p.mx = m[0];
		float cx = switch (p.part) { case RARM -> 6; case LARM -> -6; case RLEG -> 2; case LLEG -> -2; default -> 0; }, l = (float) Math.hypot(m[0] - cx, m[2]);
		if (l < .3f) {
			p.ny = 1;
		} else {
			p.nx = (m[0] - cx) / l;
			p.nz = m[2] / l;
		}
		mesh(p, o);
		int[] at = new int[4096];
		int n = 0;
		p.shutQuads = o.getAsJsonArray("covers").size() * 2;
		p.shut = new float[p.shutQuads * QUAD];
		int q = 0;
		for (JsonElement e : o.getAsJsonArray("covers")) {
			JsonObject c = e.getAsJsonObject();
			int f = FACES.indexOf(c.get("face").getAsString());
			for (int layer = 0; layer < 2; layer++) {
				shut(p, q++, f, layer, c.get("u0").getAsInt(), c.get("v0").getAsInt(), c.get("u1").getAsInt(), c.get("v1").getAsInt());
			}
			int[] s = SKIN[p.part];
			int fu = switch (f) { case 0 -> 0; case 1, 4 -> s[6]; case 2, 5 -> s[6] + s[4]; default -> 2 * s[6] + s[4]; }, fv = f >= 4 ? 0 : s[6];
			for (int v = c.get("v0").getAsInt(); v < c.get("v1").getAsInt(); v++) {
				for (int u = c.get("u0").getAsInt(); u < c.get("u1").getAsInt(); u++) {
					at[n++] = (s[1] + fv + v) * 64 + s[0] + fu + u;
					at[n++] = (s[3] + fv + v) * 64 + s[2] + fu + u;
				}
			}
		}
		p.covers = Arrays.copyOf(at, n);
		return p;
	}

	/** One stretch of a face of the worn armour, first or second layer: exactly where {@code mark_2.geo.json} has it. */
	private static void shut(Piece p, int q, int face, int layer, int u0, int v0, int u1, int v1) {
		int[] s = SKIN[p.part];
		int w = s[4], h = s[5], d = s[6], sx = s[layer * 2], sy = s[layer * 2 + 1];
		float big = layer == 0 ? .05f : p.part == HEAD ? .5f : .25f;
		// the box, from the limb's own pivot
		float x0 = switch (p.part) { case RARM -> -3; case LARM -> -1; case RLEG -> -2.1f; case LLEG -> -1.9f; default -> -w / 2f; }, y0 = switch (p.part) { case HEAD -> -8; case RARM, LARM -> -2; default -> 0; };
		float[] lo = { x0 - big, y0 - big, -d / 2f - big }, size = { w + 2 * big, h + 2 * big, d + 2 * big };
		float[][] c = new float[4][];
		for (int i = 0; i < 4; i++) {
			float u = i == 1 || i == 2 ? u1 : u0, v = i >= 2 ? v1 : v0;
			float x = switch (face) { case 0 -> 0; case 2 -> 1; case 3 -> 1 - u / w; default -> u / w; };
			float y = face == 4 ? 0 : face == 5 ? 1 : v / h;
			float z = switch (face) { case 0 -> 1 - u / d; case 1 -> 0; case 2 -> u / d; case 3 -> 1; default -> 1 - v / d; };
			c[i] = new float[] { -(lo[0] + x * size[0] - p.at[0]), -(lo[1] + y * size[1] - p.at[1]), lo[2] + z * size[2] - p.at[2] };
		}
		float[] out = switch (face) { case 0 -> new float[] { 1, 0, 0 }; case 1 -> new float[] { 0, 0, -1 }; case 2 -> new float[] { -1, 0, 0 }; case 3 -> new float[] { 0, 0, 1 };
			case 4 -> new float[] { 0, 1, 0 }; default -> new float[] { 0, -1, 0 }; };
		int fu = sx + switch (face) { case 0 -> 0; case 1, 4 -> d; case 2, 5 -> d + w; default -> 2 * d + w; }, fv = sy + (face >= 4 ? 0 : d);
		quad(p.shut, q, c, out, (fu + u0) / 64f, (fv + v0) / 64f, (fu + u1) / 64f, (fv + v1) / 64f);
	}

	private static void mesh(Piece p, JsonObject o) {
		JsonArray faces = o.getAsJsonArray("faces"), rims = o.getAsJsonArray("rims");
		p.faces = faces.size() * 2;
		p.quads = p.faces + rims.size();
		p.mesh = new float[p.quads * QUAD];
		int q = 0;
		boolean gold = "faceplate".equals(o.get("name").getAsString());
		for (JsonElement e : faces) {
			JsonObject f = e.getAsJsonObject();
			float[] uv = floats(f.get("uv"));
			float[][] a = corners(f.get("outside")), b = corners(f.get("inside"));
			float[] out = new float[3];
			for (int i = 0; i < 4; i++) {
				for (int k = 0; k < 3; k++) {
					out[k] += a[i][k] - b[i][k];
				}
			}
			quad(p.mesh, q++, a, out, uv[0] / 64, uv[1] / 64, uv[2] / 64, uv[3] / 64);
			quad(p.mesh, q++, b, new float[] { -out[0], -out[1], -out[2] }, 1 / 64f, 1 / 64f, 1 / 64f, 1 / 64f);
		}
		for (JsonElement e : rims) {
			float[][] a = corners(e);
			float[] out = new float[3];
			for (float[] c : a) {
				for (int k = 0; k < 3; k++) {
					out[k] += c[k];
				}
			}
			float u = (gold ? 5 : 3) / 64f;
			quad(p.mesh, q++, a, out, u, 1 / 64f, u, 1 / 64f);
		}
	}

	private static void quad(float[] mesh, int q, float[][] c, float[] out, float u0, float v0, float u1, float v1) {
		int o = q * QUAD;
		float[] a = new float[3], b = new float[3];
		for (int k = 0; k < 3; k++) {
			a[k] = c[2][k] - c[0][k];
			b[k] = c[3][k] - c[1][k];
			for (int i = 0; i < 4; i++) {
				mesh[o + i * 3 + k] = c[i][k];
			}
		}
		float x = a[1] * b[2] - a[2] * b[1], y = a[2] * b[0] - a[0] * b[2], z = a[0] * b[1] - a[1] * b[0], l = (float) Math.sqrt(x * x + y * y + z * z);
		l = l < 1e-6f ? 1f : x * out[0] + y * out[1] + z * out[2] < 0 ? -l : l;
		mesh[o + 12] = x / l;
		mesh[o + 13] = y / l;
		mesh[o + 14] = z / l;
		mesh[o + 15] = u0;
		mesh[o + 16] = v0;
		mesh[o + 17] = u1;
		mesh[o + 18] = v1;
	}
}
