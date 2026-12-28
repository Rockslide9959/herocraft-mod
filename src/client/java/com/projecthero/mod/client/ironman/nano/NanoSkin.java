package com.projecthero.mod.client.ironman.nano;

import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.ironman.nano.NanoRig.Cell;
import com.projecthero.mod.client.ironman.nano.NanoRig.Part;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

/**
 * v0.18.11 Mk XII nanotech: the under-armour, nothing but pixels on the wearer's skin (user, 2026-12-27: "just pixels like a skin instead of
 * the underarmour model so that it loads better"). The game draws the body as ever, with a copy of the skin into which the under-armour is
 * painted: {@code textures/entity/nano/underarmour.png}, laid out like a skin of 128 x 128, two pixels to a skin pixel (and one for slim
 * arms). Its second layer's place holds what comes first, the bare dark mesh; clear pixels stay the wearer's own (the eyes).
 *
 * <p>When each pixel changes is worked out once per game, as one list in the order of time ({@link Script}): out from the skeleton's lines,
 * and back into them. A moment of the clip only runs on down that list, so it costs as much as pixels change in it, whatever the computer.
 */
final class NanoSkin {
	/** The picture changes at most this often a second. */
	private static final double RATE = 30;
	private static final int OWN = 0, FRESH = 1, MESH = 2, GLINT = 3, DONE = 4, CLEAR = 5;
	/** A pixel in its first moment, and a panel's as it locks (ABGR). */
	private static final int FRESH_COLOUR = 0xFF968E86, GLINT_COLOUR = 0xFFB8AFA7;
	/** How long a pixel stays fresh, how far the panels are behind the mesh, and how long they glint (s). */
	private static final float SHORT = .07f, PANELS = .20f, SHINE = .06f;

	/** Pixels ({@code y * 128 + x}, and from bit 14 on what they turn into), and when, in order. */
	private record Script(float[] at, int[] what) {
	}

	/** For every pixel of the first layer, the one at the same spot of the second. */
	private static final int[] SECOND = new int[128 * 128];
	/** For every pixel of either layer, the part of the body it is on. */
	private static final byte[] PART = new byte[128 * 128];
	private static final Script[][] SCRIPTS = new Script[2][];
	/** The two pictures (ABGR), wide and slim arms; null until they are read. */
	private static final int[][] PAINT = new int[2][];

	private final ResourceLocation id;
	private DynamicTexture texture;
	/** The texture's pixels (the rehearsal has only these). */
	private NativeImage to;
	private NanoView.Picture own;
	private boolean slim;
	private long clip;
	private int parts = NanoShow.ALL, next, step;
	/** Texture pixels to a pixel of the paint, and the part of the picture that has changed. */
	private int size, x0, y0, x1, y1;

	NanoSkin(ResourceLocation id) {
		this.id = id;
	}

	// ---------------------------------------------------------------- once per game

	/** Off the render thread when the game starts. */
	static void load() {
		for (int slim = 0; slim < 2; slim++) {
			SCRIPTS[slim] = new Script[] { script(slim == 1, false), script(slim == 1, true) };
		}
	}

	private static Script script(boolean slim, boolean down) {
		long[] all = new long[NanoRig.CELLS.size() * 5];
		int n = 0;
		for (Part p : NanoRig.PARTS) {
			boolean arm = slim && (p.id() == NanoRig.RARM || p.id() == NanoRig.LARM);
			for (int f = 0; f < 6; f++) {
				boolean squeeze = arm && f != NanoRig.R && f != NanoRig.L;
				int off = !arm ? p.texU(f, false) - p.bu() : f == NanoRig.R ? 0 : f == NanoRig.B ? 11 : f == NanoRig.L || f == NanoRig.D ? 7 : 4;
				int w = (squeeze ? 3 : p.fw(f)) * 2, h = p.fh(f) * 2;
				int[][] cells = NanoRig.AT[p.id()][f];
				for (int i = 0; i < w; i++) {
					for (int j = 0; j < h; j++) {
						Cell c = NanoRig.CELLS.get(cells[squeeze ? (int) ((i + .5) * 4 / 3) : i][j]);
						if (NanoRig.eye(c)) {
							continue;
						}
						int base = (p.texV(f, false) * 2 + j) * 128 + (p.bu() + off) * 2 + i, outer = (p.texV(f, true) * 2 + j) * 128 + (p.ou() + off) * 2 + i;
						SECOND[base] = outer;
						PART[base] = PART[outer] = (byte) p.id();
						if (down) {
							all[n++] = event(Math.max(NanoRig.D_UNDER, c.tBack - PANELS), base, MESH);
							all[n++] = event(c.tBack, base, FRESH);
							all[n++] = event(c.tBack + SHORT, base, OWN);
							all[n++] = event(c.tBack + SHORT, outer, OWN);
						} else {
							all[n++] = event(c.tUnder, base, FRESH);
							all[n++] = event(c.tUnder, outer, CLEAR);
							all[n++] = event(c.tUnder + SHORT, base, MESH);
							all[n++] = event(c.tUnder + PANELS, base, GLINT);
							all[n++] = event(c.tUnder + PANELS + SHINE, base, DONE);
						}
					}
				}
			}
		}
		Arrays.sort(all, 0, n); // by time, then by what they turn into
		float[] at = new float[n];
		int[] what = new int[n];
		for (int i = 0; i < n; i++) {
			at[i] = (all[i] >>> 32) / 10000f;
			what[i] = (int) all[i];
		}
		return new Script(at, what);
	}

	private static long event(double at, int pixel, int kind) {
		return Math.round(at * 10000) << 32 | (long) kind << 14 | pixel;
	}

	/** The painted under-armour, read from the resource pack the first time it is asked for; null if there is none. */
	static int @Nullable [] paint(boolean slim) {
		int k = slim ? 1 : 0;
		if (PAINT[k] == null) {
			PAINT[k] = new int[0];
			ResourceLocation from = ProjectHeroMod.id("textures/entity/nano/underarmour" + (slim ? "_slim" : "") + ".png");
			try (InputStream in = Minecraft.getInstance().getResourceManager().open(from); NativeImage image = NativeImage.read(in)) {
				int[] to = new int[128 * 128];
				for (int i = 0; i < to.length; i++) {
					to[i] = image.getPixelRGBA((i & 127) * image.getWidth() / 128, (i >> 7) * image.getHeight() / 128);
				}
				PAINT[k] = to;
			} catch (IOException e) {
				ProjectHeroMod.LOGGER.error("The Mk XII's under-armour picture is missing: {}", from, e);
			}
		}
		return PAINT[k].length == 0 ? null : PAINT[k];
	}

	/** The resource packs have changed. */
	static void forget() {
		PAINT[0] = PAINT[1] = null;
	}

	// ---------------------------------------------------------------- one wearer

	/** The wearer's skin at this moment of the clip {@code of}; null if it cannot be made (then their own is drawn). */
	@Nullable ResourceLocation at(long of, int built, double t, boolean down, NanoView.Picture skin, boolean slimArms) {
		int[] paint = paint(slimArms);
		if (paint == null || SCRIPTS[1] == null) {
			return null;
		}
		int now = (int) (t * RATE);
		boolean fresh = texture == null || own != skin || slim != slimArms || clip != of || parts != built || now < step - 10;
		if (!fresh && now <= step) { // the world's clock may be set back a little: wait for it
			return id;
		}
		if (texture != null && own.width() != skin.width()) {
			release();
		}
		if (texture == null) {
			int w = Math.max(128, skin.width());
			texture = new DynamicTexture(w, w, false);
			Minecraft.getInstance().getTextureManager().register(id, texture);
			to = texture.getPixels();
		}
		run(of, built, t, now, down, skin, slimArms, paint, fresh);
		if (x1 > x0) {
			texture.bind();
			to.upload(0, x0, y0, x0, y0, x1 - x0, y1 - y0, false, false); // only what has changed
		}
		return id;
	}

	/**
	 * Runs through the under-armour's pixels, back and forth, into a picture nobody sees: the code is compiled then, and the first real clip
	 * doesn't have to wait for it. Off the render thread; {@code go} says when to leave off.
	 */
	static void rehearse(NanoView.Picture skin, boolean slim, java.util.function.BooleanSupplier go) {
		int[] paint = PAINT[slim ? 1 : 0];
		if (paint == null || paint.length == 0 || SCRIPTS[1] == null) {
			return;
		}
		int w = Math.max(128, skin.width());
		NanoSkin s = new NanoSkin(null);
		try (NativeImage nowhere = new NativeImage(w, w, false)) {
			s.to = nowhere;
			for (int n = 0; n < 6 && go.getAsBoolean(); n++) {
				for (int i = 0; i <= 120; i++) {
					s.run(n, NanoShow.ALL, i / RATE, i, n % 2 == 0, skin, slim, paint, i == 0);
				}
			}
		}
	}

	private void run(long of, int built, double t, int now, boolean down, NanoView.Picture skin, boolean slimArms, int[] paint, boolean fresh) {
		x0 = y0 = Integer.MAX_VALUE;
		x1 = y1 = 0;
		own = skin;
		size = to.getWidth() / 128;
		slim = slimArms;
		parts = built;
		step = now;
		if (fresh) {
			clip = of;
			next = 0;
			for (int i = 0; i < 128 * 128; i++) {
				turn(i, OWN, paint);
			}
			if (down) { // the finished under-armour lies under the plates
				for (int what : SCRIPTS[slimArms ? 1 : 0][0].what) {
					int kind = what >> 14;
					if (kind == MESH || kind == DONE || kind == CLEAR) {
						turn(what & 0x3FFF, kind, paint);
					}
				}
			}
		}
		Script s = SCRIPTS[slimArms ? 1 : 0][down ? 1 : 0];
		while (next < s.at.length && s.at[next] <= t) {
			turn(s.what[next] & 0x3FFF, s.what[next] >> 14, paint);
			next++;
		}
	}

	/** Era IV: the wearer's skin without the clothes over it, on the parts the clip draws: it draws those itself. The same for the whole clip. */
	ResourceLocation bare(long of, int built, NanoView.Picture skin) {
		if (texture != null && own == skin && clip == of && parts == built) {
			return id;
		}
		if (texture != null && own != null && Math.max(128, own.width()) != Math.max(128, skin.width())) {
			release();
		}
		int w = Math.max(128, skin.width()), k = w / 64;
		if (texture == null) {
			texture = new DynamicTexture(w, w, false);
			Minecraft.getInstance().getTextureManager().register(id, texture);
			to = texture.getPixels(); // (at() goes on with the same texture when the Mk XII is worn next)
		}
		own = skin;
		clip = of;
		parts = built;
		size = w / 128;
		for (int y = 0; y < w; y++) {
			for (int x = 0; x < w; x++) {
				to.setPixelRGBA(x, y, skin.abgr(x * skin.width() / w, y * skin.width() / w));
			}
		}
		for (Part p : NanoRig.PARTS) {
			if ((built & 1 << p.id()) != 0) {
				to.fillRect(p.ou() * k, p.ov() * k, 2 * (p.w() + p.d()) * k, (p.h() + p.d()) * k, 0);
			}
		}
		texture.upload();
		return id;
	}

	private void turn(int pixel, int kind, int[] paint) {
		int x = pixel & 127, y = pixel >> 7, colour = 0;
		if (kind != OWN && (parts & 1 << PART[pixel]) == 0) {
			return; // no nanites for this part
		}
		if (kind != OWN && kind != CLEAR) {
			colour = paint[pixel];
			if (colour >>> 24 < 128) {
				return; // stays the wearer's own
			}
			int mesh = paint[SECOND[pixel]];
			if (kind >= GLINT && mesh == colour) {
				return; // no panel here
			}
			colour = kind == FRESH ? FRESH_COLOUR : kind == GLINT ? GLINT_COLOUR : kind == MESH ? mesh : colour;
		}
		x *= size;
		y *= size;
		for (int i = 0; i < size; i++) {
			for (int j = 0; j < size; j++) {
				to.setPixelRGBA(x + i, y + j, kind == OWN ? own.abgr((x + i) * own.width() / to.getWidth(), (y + j) * own.width() / to.getWidth()) : colour);
			}
		}
		x0 = Math.min(x0, x);
		y0 = Math.min(y0, y);
		x1 = Math.max(x1, x + size);
		y1 = Math.max(y1, y + size);
	}

	void release() {
		if (texture != null) {
			Minecraft.getInstance().getTextureManager().release(id);
			texture = null;
			to = null;
			own = null;
		}
	}
}
