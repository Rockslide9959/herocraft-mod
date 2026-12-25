package com.projecthero.mod.client.moonknight;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.moonknight.MoonKnightAlter;
import com.projecthero.mod.moonknight.MoonKnightConfig;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;

/**
 * v0.18.11: Moon Knight's suit as far as it has formed: the base layer where a strip has passed, the outer layer plate by plate after it,
 * each with a moonlit edge that cools, the gold catching the light as it settles ({@link MoonKnightWeave} says when). One texture per
 * tick of the scene, made the first time it is wanted and kept: 61 of 16 KB for each alter, and for each change from one to another.
 */
public final class MoonKnightSuitForm {
	private static final int FRAMES = MoonKnightConfig.TRANSFORM_TICKS;
	private static final Map<String, ResourceLocation[]> CACHE = new HashMap<>();
	private static final Map<MoonKnightAlter, List<Texel>> TEXELS = new HashMap<>();

	/** One texel of the outer layer on him: its part, corners (px, the part's own space, on the box itself), normal, colour (ABGR) and when it is in place. */
	record Texel(int part, float[] corners, float nx, float ny, float nz, int colour, float formed) {
	}

	private MoonKnightSuitForm() {
	}

	private static ResourceLocation of(MoonKnightAlter a) {
		return ProjectHeroMod.id(a.suitTexture());
	}

	/** The suit at {@code scene}, over nothing or over the suit of {@code from}. */
	public static ResourceLocation texture(MoonKnightAlter from, MoonKnightAlter to, float scene) {
		int k = Mth.clamp((int) scene, 0, FRAMES);
		if (k >= FRAMES) {
			return of(to);
		}
		ResourceLocation[] frames = CACHE.computeIfAbsent((from == null ? "" : from.id() + "_") + to.id(), key -> new ResourceLocation[FRAMES]);
		if (frames[k] == null) {
			frames[k] = make(from, to, k);
		}
		return frames[k];
	}

	private static NativeImage read(ResourceLocation id) {
		Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(id);
		if (res.isPresent()) {
			try (InputStream in = res.get().open()) {
				return NativeImage.read(in);
			} catch (Exception e) {
				ProjectHeroMod.LOGGER.warn("[ProjectHero] could not read {} for Moon Knight's suit-up: {}", id, e.toString());
			}
		}
		return null;
	}

	/** Where each box of the player skin starts on the texture: base u, v, outer u, v. */
	private static final int[][] UV = { { 0, 0, 32, 0 }, { 16, 16, 16, 32 }, { 40, 16, 40, 32 }, { 32, 48, 48, 48 }, { 0, 16, 0, 32 }, { 16, 48, 0, 48 } };

	private interface Spot {
		/** {@code face}: 0 top, 1 bottom, 2 right, 3 front, 4 left, 5 back; {@code c}, {@code r} the texel on it. */
		void at(int x, int y, int part, int face, int c, int r);
	}

	private static void each(boolean outer, Spot spot) {
		for (int part = 0; part < 6; part++) {
			float[] b = MoonKnightWeave.BOX[part];
			int w = (int) (b[3] - b[0]), h = (int) (b[4] - b[1]), d = (int) (b[5] - b[2]), u = UV[part][outer ? 2 : 0], v = UV[part][outer ? 3 : 1];
			int[][] faces = { { u + d, v, w, d }, { u + d + w, v, w, d }, { u, v + d, d, h }, { u + d, v + d, w, h }, { u + d + w, v + d, d, h }, { u + 2 * d + w, v + d, w, h } };
			for (int f = 0; f < 6; f++) {
				for (int r = 0; r < faces[f][3]; r++) {
					for (int c = 0; c < faces[f][2]; c++) {
						spot.at(faces[f][0] + c, faces[f][1] + r, part, f, c, r);
					}
				}
			}
		}
	}

	/** A point of a face (texel units) on the part's box, px. */
	private static void place(int part, int face, float c, float r, float[] out, int o) {
		float[] b = MoonKnightWeave.BOX[part];
		out[o] = switch (face) {
			case 2 -> b[0];
			case 4 -> b[3];
			case 5 -> b[3] - c;
			default -> b[0] + c;
		};
		out[o + 1] = face == 0 ? b[1] : face == 1 ? b[4] : b[1] + r;
		out[o + 2] = switch (face) {
			case 0, 1 -> b[5] - r;
			case 2 -> b[5] - c;
			case 3 -> b[2];
			case 4 -> b[2] + c;
			default -> b[5];
		};
	}

	/** How far round a part a point is, 0 the middle of the back .. 1 the middle of the front. */
	private static float round(int part, float x, float z) {
		float[] b = MoonKnightWeave.BOX[part];
		float hw = (b[3] - b[0]) / 2f, d = b[5] - b[2], cx = Math.abs(x - (b[0] + b[3]) / 2f), way;
		if (cx >= hw - 0.01f) {
			way = hw + b[5] - z;
		} else {
			way = z > (b[2] + b[5]) / 2f ? cx : hw + d + hw - cx;
		}
		return Mth.clamp(way / (2f * hw + d), 0f, 1f);
	}

	private static final float[] MID = new float[3];

	private static ResourceLocation make(MoonKnightAlter from, MoonKnightAlter to, int k) {
		NativeImage suit = read(of(to)), old = from == null ? null : read(of(from));
		if (suit == null || suit.getWidth() != 64 || suit.getHeight() != 64) {
			return of(to);
		}
		NativeImage out = new NativeImage(64, 64, true);
		if (old != null) {
			out.copyFrom(old);
		}
		each(false, (x, y, part, face, c, r) -> {
			place(part, face, c + 0.5f, r + 0.5f, MID, 0);
			float a = round(part, MID[0], MID[2]);
			if (k >= MoonKnightWeave.covered(to, part, MID[1], a)) {
				boolean wrapped = to != MoonKnightAlter.STEVEN && k < MoonKnightWeave.sinks(to, part, a) + 1f;
				out.setPixelRGBA(x, y, wrapped ? cloth(to, x, y) : suit.getPixelRGBA(x, y));
			}
		});
		each(true, (x, y, part, face, c, r) -> {
			place(part, face, c + 0.5f, r + 0.5f, MID, 0);
			float a = round(part, MID[0], MID[2]), age = k - MoonKnightWeave.formed(to, part, MID[1], a, MID[2]);
			if (age >= 0f) {
				out.setPixelRGBA(x, y, lit(suit.getPixelRGBA(x, y), age));
			} else if (old != null && k >= MoonKnightWeave.covered(to, part, MID[1], a)) {
				out.setPixelRGBA(x, y, 0); // the old suit's outer layer is wrapped away with the rest
			}
		});
		suit.close();
		if (old != null) {
			old.close();
		}
		ResourceLocation id = ProjectHeroMod.id("dynamic/moon_knight_form/" + (from == null ? "" : from.id() + "_") + to.id() + "_" + k);
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(out));
		return id;
	}

	/** What shows between the strips while he is wrapped: more of the same cloth, in shadow. */
	private static int cloth(MoonKnightAlter alter, int x, int y) {
		int v = (alter == MoonKnightAlter.JAKE ? 50 : 168) + (x * 7 + y * 13) % 5 * 5 - (y % 3 == 0 ? 16 : 0);
		return 0xFF000000 | (int) (v * 0.9f) << 16 | (int) (v * 0.97f) << 8 | v;
	}

	static boolean gold(int abgr) {
		int r = abgr & 255, b = abgr >> 16 & 255;
		return r > 110 && r - b > 60;
	}

	/** Fresh: moonlight, cooling in three ticks. Gold catches the light once more as it settles. */
	static int lit(int abgr, float age) {
		if ((abgr >>> 24) == 0) {
			return abgr;
		}
		float glow = Math.max(0f, 1f - age / 3.2f) * 0.8f;
		if (gold(abgr)) {
			glow = Math.max(glow, 0.75f * Math.max(0f, 1f - Math.abs(age - 7f) / 3f));
		}
		int r = abgr & 255, g = abgr >> 8 & 255, b = abgr >> 16 & 255;
		return abgr & 0xFF000000 | (int) Mth.lerp(glow, b, 255f) << 16 | (int) Mth.lerp(glow, g, 246f) << 8 | (int) Mth.lerp(glow, r, 232f);
	}

	/** The outer layer texel by texel, for the plates that are still on their way ({@link MoonKnightWrap}). */
	static List<Texel> texels(MoonKnightAlter alter) {
		return TEXELS.computeIfAbsent(alter, key -> {
			List<Texel> list = new ArrayList<>();
			NativeImage suit = read(of(alter));
			if (suit != null && suit.getWidth() == 64 && suit.getHeight() == 64) {
				each(true, (x, y, part, face, c, r) -> {
					int colour = suit.getPixelRGBA(x, y);
					if ((colour >>> 24) < 128) {
						return;
					}
					place(part, face, c + 0.5f, r + 0.5f, MID, 0);
					float formed = MoonKnightWeave.formed(alter, part, MID[1], round(part, MID[0], MID[2]), MID[2]);
					float[] q = new float[12];
					place(part, face, c, r, q, 0);
					place(part, face, c, r + 1, q, 3);
					place(part, face, c + 1, r + 1, q, 6);
					place(part, face, c + 1, r, q, 9);
					list.add(new Texel(part, q, face == 2 ? -1f : face == 4 ? 1f : 0f, face == 0 ? -1f : face == 1 ? 1f : 0f, face == 3 ? -1f : face == 5 ? 1f : 0f, colour, formed));
				});
			}
			if (suit != null) {
				suit.close();
			}
			return list;
		});
	}
}
