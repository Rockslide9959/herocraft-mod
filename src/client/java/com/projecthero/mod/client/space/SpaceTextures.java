package com.projecthero.mod.client.space;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.17.7 space travel: the sky's planet textures, generated from noise once at first use (no image assets to keep in step, the
 * same approach as the Galactus orbit sky).
 *
 * <p>v0.17.7 cubes: the bodies are cubes, so each body texture is a 3 x 2 atlas of its six faces ({@link #FACES} order, row by
 * row), made by projecting the old equirectangular map onto the cube and drawn with nearest filtering, Minecraft-block style.
 * {@link #CLOUDS} is a small tiling cloud texture scrolled across the Earth's faces; {@link #FRAME} is the atmosphere shell's
 * glowing-edge face.
 */
public final class SpaceTextures {
	public static ResourceLocation EARTH, EARTH_NIGHT, CLOUDS, MOON, MARS, GIANT, ICY, RING, GLOW, MILKY_WAY, FRAME, VILTRUM;
	private static boolean made;

	/**
	 * The cube's six faces in atlas order (column = index % 3, row = index / 3): the outward normal, then the face's right (atlas
	 * +u) and up (atlas -v) axes, all in the cube's own frame. {@link SpaceSky} draws with the same table.
	 */
	public static final int[][] FACES = {
			{ 1, 0, 0, 0, 0, -1, 0, 1, 0 }, // +X
			{ -1, 0, 0, 0, 0, 1, 0, 1, 0 }, // -X
			{ 0, 1, 0, 1, 0, 0, 0, 0, -1 }, // +Y (top)
			{ 0, -1, 0, 1, 0, 0, 0, 0, 1 }, // -Y
			{ 0, 0, 1, 1, 0, 0, 0, 1, 0 }, // +Z
			{ 0, 0, -1, -1, 0, 0, 0, 1, 0 }, // -Z
	};

	private SpaceTextures() {
	}

	public static void ensure() {
		if (made) {
			return;
		}
		made = true;
		Minecraft mc = Minecraft.getInstance();
		// the Earth's equator is turned to face up, so the top face you look down on is lands and seas, not the ice cap
		EARTH = regPixel(mc, "earth", cubeAtlas(earth(1024, 512, false), 128, true));
		EARTH_NIGHT = regPixel(mc, "earth_night", cubeAtlas(earth(1024, 512, true), 128, true));
		CLOUDS = regPixel(mc, "clouds", clouds(64));
		MOON = regPixel(mc, "moon", cubeAtlas(moon(256, 128), 32, false));
		MARS = regPixel(mc, "mars", cubeAtlas(mars(256, 128), 32, false));
		GIANT = regPixel(mc, "giant", cubeAtlas(giant(256, 128), 64, false));
		ICY = regPixel(mc, "icy", cubeAtlas(icy(256, 128), 32, false));
		VILTRUM = regPixel(mc, "viltrum", cubeAtlas(viltrum(256, 128), 32, false)); // v0.18.7
		FRAME = reg(mc, "frame", frame(64));
		RING = reg(mc, "ring", ring(256, 8));
		GLOW = reg(mc, "glow", glow(128));
		MILKY_WAY = reg(mc, "milky_way", milkyWay(512, 64));
		DISC = reg(mc, "disc", disc(64));
	}

	public static ResourceLocation DISC;

	/** A hard-edged white disc (the sun as seen without air) with a one-pixel soft rim. */
	private static NativeImage disc(int size) {
		NativeImage img = new NativeImage(size, size, true);
		double c = (size - 1) / 2.0, r = size / 2.0 - 1;
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				double d = Math.sqrt((x - c) * (x - c) + (y - c) * (y - c));
				double a = Mth.clamp(r - d, 0, 1);
				img.setPixelRGBA(x, y, abgr(255, 255, 255, (int) (a * 255)));
			}
		}
		return img;
	}

	private static ResourceLocation reg(Minecraft mc, String name, NativeImage img) {
		DynamicTexture t = new DynamicTexture(img);
		t.setFilter(true, false);
		return mc.getTextureManager().register("projecthero_space_" + name, t);
	}

	/** Nearest filtering: crisp texels, like a block. */
	private static ResourceLocation regPixel(Minecraft mc, String name, NativeImage img) {
		DynamicTexture t = new DynamicTexture(img);
		t.setFilter(false, false);
		return mc.getTextureManager().register("projecthero_space_" + name, t);
	}

	/**
	 * Projects an equirectangular map onto a cube: a 3n x 2n atlas of n x n faces in {@link #FACES} order. {@code equatorUp}
	 * turns the map so its equator runs over the top face (the map's poles land on the +-Z faces). Closes {@code map}.
	 */
	public static NativeImage cubeAtlas(NativeImage map, int n, boolean equatorUp) {
		int w = map.getWidth(), h = map.getHeight();
		NativeImage img = new NativeImage(n * 3, n * 2, true);
		for (int f = 0; f < 6; f++) {
			int[] F = FACES[f];
			int ox = f % 3 * n, oy = f / 3 * n;
			for (int j = 0; j < n; j++) {
				double t = 1 - (j + 0.5) / n * 2;
				for (int i = 0; i < n; i++) {
					double s = (i + 0.5) / n * 2 - 1;
					double x = F[0] + s * F[3] + t * F[6], y = F[1] + s * F[4] + t * F[7], z = F[2] + s * F[5] + t * F[8];
					double l = Math.sqrt(x * x + y * y + z * z);
					x /= l;
					y /= l;
					z /= l;
					if (equatorUp) {
						double oy2 = y;
						y = z;
						z = -oy2;
					}
					double u = Math.atan2(z, x) / (Math.PI * 2) + 0.5, v = Math.acos(Mth.clamp(y, -1, 1)) / Math.PI;
					int px = Math.floorMod((int) Math.floor(u * w), w), py = Mth.clamp((int) Math.floor(v * h), 0, h - 1);
					img.setPixelRGBA(ox + i, oy + j, map.getPixelRGBA(px, py));
				}
			}
		}
		map.close();
		return img;
	}

	/** The atmosphere shell's face: brightest at the planet's edge (|s| = 1 / 1.15), fading inward and out to the shell's rim. */
	private static NativeImage frame(int size) {
		NativeImage img = new NativeImage(size, size, true);
		double edge = 1 / 1.15;
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				double s = Math.abs((x + 0.5) / size * 2 - 1), t = Math.abs((y + 0.5) / size * 2 - 1);
				double m = Math.max(s, t);
				double a = m < edge ? Math.pow(Mth.clamp((m - 0.55) / (edge - 0.55), 0, 1), 2) : Mth.clamp(1 - (m - edge) / (1 - edge), 0, 1);
				img.setPixelRGBA(x, y, abgr(255, 255, 255, (int) (a * 255)));
			}
		}
		return img;
	}

	// ---------------------------------------------------------------- noise

	private static int abgr(int r, int g, int b, int a) {
		return (a & 255) << 24 | (Mth.clamp(b, 0, 255)) << 16 | (Mth.clamp(g, 0, 255)) << 8 | Mth.clamp(r, 0, 255);
	}

	private static double hash(int x, int y, int s) {
		long h = x * 374761393L + y * 668265263L + s * 2147483647L;
		h = (h ^ (h >>> 13)) * 1274126177L;
		h ^= h >>> 16;
		return (h & 0xFFFFFF) / (double) 0xFFFFFF;
	}

	private static double noise(double x, double y, int px, int py, int seed) {
		int x0 = Mth.floor(x), y0 = Mth.floor(y);
		double fx = x - x0, fy = y - y0;
		fx = fx * fx * (3 - 2 * fx);
		fy = fy * fy * (3 - 2 * fy);
		double a = hash(Math.floorMod(x0, px), Math.floorMod(y0, py), seed);
		double b = hash(Math.floorMod(x0 + 1, px), Math.floorMod(y0, py), seed);
		double c = hash(Math.floorMod(x0, px), Math.floorMod(y0 + 1, py), seed);
		double d = hash(Math.floorMod(x0 + 1, px), Math.floorMod(y0 + 1, py), seed);
		return Mth.lerp(fy, Mth.lerp(fx, a, b), Mth.lerp(fx, c, d));
	}

	static double fbm(double u, double v, int base, int octaves, int seed) {
		double sum = 0, amp = 0.5, norm = 0;
		int f = base;
		for (int o = 0; o < octaves; o++) {
			sum += amp * noise(u * f, v * f, f, f, seed + o * 17);
			norm += amp;
			amp *= 0.5;
			f *= 2;
		}
		return sum / norm;
	}

	// ---------------------------------------------------------------- bodies

	/** The Earth by day, or ({@code night}) its city lights on black (drawn additively on the dark side). */
	private static NativeImage earth(int w, int h, boolean night) {
		NativeImage img = new NativeImage(w, h, true);
		for (int y = 0; y < h; y++) {
			double lat = Math.abs(y / (double) h - 0.5) * 2;
			for (int x = 0; x < w; x++) {
				double u = x / (double) w, v = y / (double) h;
				// v0.17.7: continents every ~1/16 of the way round -- the rendered Earth is huge (r 64,000), so from orbit you see a small cap of it
				double n = fbm(u, v * 0.5, 16, 5, 11);
				boolean land = n > 0.52;
				int r, g, b;
				if (night) {
					double city = land && lat < 0.8 ? Math.max(0, fbm(u, v * 0.5, 128, 2, 55) - 0.55) * 4 : 0;
					city *= hash(x, y, 9) > 0.6 ? 1 : 0.3;
					int c = (int) (Mth.clamp(city, 0, 1) * 255);
					img.setPixelRGBA(x, y, abgr(c, (int) (c * 0.8), (int) (c * 0.45), 255));
					continue;
				}
				if (lat > 0.86 || (lat > 0.78 && n > 0.47)) {
					r = 235; g = 242; b = 250;
				} else if (land) {
					double m = fbm(u, v * 0.5, 48, 3, 31);
					double t = (n - 0.52) / 0.48;
					if (lat < 0.35 && m < 0.45) {
						r = 196; g = 168; b = 112;
					} else if (t > 0.35) {
						r = 92; g = 104; b = 74;
					} else {
						r = (int) (52 + m * 40); g = (int) (112 + m * 40); b = (int) (48 + m * 20);
					}
				} else {
					double d = (0.52 - n) / 0.52;
					r = (int) (14 + 20 * (1 - d)); g = (int) (52 + 60 * (1 - d)); b = (int) (120 + 70 * (1 - d));
				}
				img.setPixelRGBA(x, y, abgr(r, g, b, 255));
			}
		}
		return img;
	}

	/** Blocky Minecraft-style clouds: a seamless square tile of hard-edged white patches (it repeats across each face). */
	private static NativeImage clouds(int size) {
		NativeImage img = new NativeImage(size, size, true);
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				double n = fbm(x / (double) size, y / (double) size, 4, 4, 101);
				img.setPixelRGBA(x, y, abgr(255, 255, 255, n > 0.56 ? 220 : 0));
			}
		}
		return img;
	}

	/** Grey highlands, dark maria and crater rings. */
	private static NativeImage moon(int w, int h) {
		NativeImage img = new NativeImage(w, h, true);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				double u = x / (double) w, v = y / (double) h;
				double base = fbm(u, v * 0.5, 4, 5, 201);
				double mare = Mth.clamp((fbm(u, v * 0.5, 3, 3, 202) - 0.55) * 5, 0, 1);
				double crater = 0;
				for (int k = 0; k < 2; k++) {
					double c = fbm(u, v * 0.5, 16 << k, 1, 210 + k);
					crater += Math.abs(c - 0.5) < 0.03 ? 0.25 : 0;
				}
				int g = (int) (150 + base * 70 - mare * 70 + crater * 60);
				img.setPixelRGBA(x, y, abgr(g, g, (int) (g * 0.98), 255));
			}
		}
		return img;
	}

	/** Rust plains, darker regions, white polar caps. */
	private static NativeImage mars(int w, int h) {
		NativeImage img = new NativeImage(w, h, true);
		for (int y = 0; y < h; y++) {
			double lat = Math.abs(y / (double) h - 0.5) * 2;
			for (int x = 0; x < w; x++) {
				double u = x / (double) w, v = y / (double) h;
				double n = fbm(u, v * 0.5, 4, 5, 301);
				double dark = Mth.clamp((fbm(u, v * 0.5, 3, 3, 302) - 0.55) * 4, 0, 1);
				int r = (int) (190 + n * 50 - dark * 80), g = (int) (90 + n * 30 - dark * 40), b = (int) (50 + n * 15 - dark * 20);
				if (lat > 0.88 - n * 0.06) {
					r = 240; g = 236; b = 232;
				}
				img.setPixelRGBA(x, y, abgr(r, g, b, 255));
			}
		}
		return img;
	}

	/** v0.18.7 Viltrum: crimson plains, dark-stone highlands, black canyon scars and a faint orange haze at the poles. */
	private static NativeImage viltrum(int w, int h) {
		NativeImage img = new NativeImage(w, h, true);
		for (int y = 0; y < h; y++) {
			double lat = Math.abs(y / (double) h - 0.5) * 2;
			for (int x = 0; x < w; x++) {
				double u = x / (double) w, v = y / (double) h;
				double n = fbm(u, v * 0.5, 4, 5, 501);
				double high = Mth.clamp((fbm(u, v * 0.5, 3, 3, 502) - 0.52) * 5, 0, 1);
				double scar = Math.abs(fbm(u, v * 0.5, 6, 3, 503) - 0.5) < 0.025 ? 1 : 0;
				int r = (int) (170 + n * 55 - high * 105), g = (int) (40 + n * 22 - high * 18), b = (int) (32 + n * 14 - high * 6);
				if (scar > 0) {
					r = 45; g = 16; b = 16;
				}
				if (lat > 0.84 - n * 0.08) {
					r = (int) Mth.lerp(0.6, r, 236); g = (int) Mth.lerp(0.6, g, 130); b = (int) Mth.lerp(0.6, b, 60);
				}
				img.setPixelRGBA(x, y, abgr(Mth.clamp(r, 0, 255), Mth.clamp(g, 0, 255), Mth.clamp(b, 0, 255), 255));
			}
		}
		return img;
	}

	/** Cream and tan bands with turbulent edges and one big storm eye. */
	private static NativeImage giant(int w, int h) {
		NativeImage img = new NativeImage(w, h, true);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				double u = x / (double) w, v = y / (double) h;
				double warp = fbm(u, v, 8, 4, 401) * 0.06;
				double band = Math.sin((v + warp) * Math.PI * 14) * 0.5 + 0.5;
				double fine = fbm(u, v, 16, 3, 402);
				int r = (int) (205 + band * 35 - fine * 30), g = (int) (175 + band * 30 - fine * 30), b = (int) (120 + band * 25 - fine * 25);
				double ex = (u - 0.3) * 4, ey = (v - 0.62) * 8;
				double eye = ex * ex + ey * ey;
				if (eye < 1) {
					r = (int) Mth.lerp(1 - eye, r, 200);
					g = (int) Mth.lerp(1 - eye, g, 110);
					b = (int) Mth.lerp(1 - eye, b, 70);
				}
				img.setPixelRGBA(x, y, abgr(r, g, b, 255));
			}
		}
		return img;
	}

	/** White-blue ice with dark crack lines. */
	private static NativeImage icy(int w, int h) {
		NativeImage img = new NativeImage(w, h, true);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				double u = x / (double) w, v = y / (double) h;
				double n = fbm(u, v * 0.5, 4, 5, 501);
				double crack = Math.abs(fbm(u, v * 0.5, 8, 3, 502) - 0.5) < 0.012 ? 1 : 0;
				int r = (int) (205 + n * 40 - crack * 90), g = (int) (225 + n * 25 - crack * 70), b = (int) (245 - crack * 40);
				img.setPixelRGBA(x, y, abgr(r, g, b, 255));
			}
		}
		return img;
	}

	/** The ring's radial profile (u = inner -> outer): bands of ice with gaps. */
	private static NativeImage ring(int w, int h) {
		NativeImage img = new NativeImage(w, h, true);
		for (int x = 0; x < w; x++) {
			double u = x / (double) w;
			double band = fbm(u, 0.5, 32, 3, 601);
			double a = Mth.clamp((band - 0.3) * 2.2, 0, 1) * Math.sin(u * Math.PI);
			if (u > 0.55 && u < 0.6) {
				a *= 0.15; // a gap
			}
			int c = (int) (200 + band * 50);
			for (int y = 0; y < h; y++) {
				img.setPixelRGBA(x, y, abgr(c, (int) (c * 0.95), (int) (c * 0.88), (int) (a * 230)));
			}
		}
		return img;
	}

	private static NativeImage glow(int size) {
		NativeImage img = new NativeImage(size, size, true);
		double c = (size - 1) / 2.0;
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				double d = Math.sqrt((x - c) * (x - c) + (y - c) * (y - c)) / c;
				double a = Mth.clamp(1 - d, 0, 1);
				a = a * a * (0.4 + 0.6 * a);
				img.setPixelRGBA(x, y, abgr(255, 255, 255, (int) (a * 255)));
			}
		}
		return img;
	}

	/** The Milky Way: a soft band, brightest along its middle, with dark dust lanes. */
	private static NativeImage milkyWay(int w, int h) {
		NativeImage img = new NativeImage(w, h, true);
		for (int y = 0; y < h; y++) {
			double across = 1 - Math.abs(y / (double) h - 0.5) * 2;
			for (int x = 0; x < w; x++) {
				double u = x / (double) w, v = y / (double) h;
				double n = fbm(u, v * 0.125, 8, 5, 701);
				double dust = Mth.clamp((fbm(u, v * 0.125, 16, 3, 702) - 0.55) * 4, 0, 1);
				double a = Mth.clamp(across * across * (0.4 + n) - dust * 0.5 * across, 0, 1);
				int r = (int) (210 + n * 40), g = (int) (205 + n * 35), b = 255;
				img.setPixelRGBA(x, y, abgr(r, g, b, (int) (a * 200)));
			}
		}
		return img;
	}
}
