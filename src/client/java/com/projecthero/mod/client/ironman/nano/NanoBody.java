package com.projecthero.mod.client.ironman.nano;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.ironman.nano.NanoRig.Cell;
import com.projecthero.mod.client.ironman.nano.NanoRig.Part;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * v0.18.11 Mk XII nanotech: what is kept for one player while their suit grows on or runs off: the moments of the clip as finished pieces
 * ({@link NanoMesh}), and two small pictures. The pieces are worked out on a thread of their own, a moment ahead, and only put in place by
 * the render thread: however slow the computer, the game never waits for them, it shows the moment before a little longer.
 *
 * <p>Everything here belongs to the render thread but {@link Slot#job}, {@link Slot#next} and the painter while a job runs.
 */
final class NanoBody {
	/** The lightest scale of the weave; the picture holds the weave as parts of it. */
	static final float WEAVE = 1.65f;
	/** New moments a second: of a body in the world, and of the small one in the HUD. */
	static final double RATE = 60, SMALL_RATE = 30;

	private static final NanoPainter PAINTER = new NanoPainter();
	private static final NanoPainter IDLE_PAINTER = new NanoPainter();
	private static ThreadPoolExecutor worker;
	private static boolean told;

	/** The world's view of the player and the small one in the HUD or a menu have a camera, and so pieces, of their own. */
	private static final class Slot {
		NanoMesh shown = new NanoMesh(), next = new NanoMesh();
		final NanoEye eye = new NanoEye();
		boolean has, busy;
		volatile boolean finished;
		long asked = Long.MIN_VALUE;
	}

	private Slot world = new Slot(), menu = new Slot();
	private final NanoMesh unit = new NanoMesh();
	private long unitStep = Long.MIN_VALUE;
	private boolean unitWorld;
	/** The clip the pieces belong to; the pieces of another are never shown. */
	private long clip = Long.MIN_VALUE;
	private volatile boolean failed;
	final ResourceLocation skinId, atlasId;
	private DynamicTexture skin, atlas;
	private int[] skinOf, suitOf;
	private boolean skinSlim;
	/** What the skin's holes were cut from. */
	private final long[] cut = new long[NanoRig.CELLS.size() + 63 >> 6];

	NanoBody(int player) {
		skinId = ProjectHeroMod.id("nano/skin_" + player);
		atlasId = ProjectHeroMod.id("nano/suit_" + player);
	}

	// ---------------------------------------------------------------- the moments

	/** Is there something to show for this clip? */
	boolean ready(long of) {
		return clip == of && !failed && (take(world) | take(menu));
	}

	/** Could the clip not be drawn (the plain suit shows instead)? */
	boolean failed(long of) {
		return clip == of && failed;
	}

	/** Puts the last finished moment up; false while there is none. */
	private static boolean take(Slot s) {
		if (s.busy && s.finished) {
			NanoMesh was = s.shown;
			s.shown = s.next;
			s.next = was;
			s.busy = false;
			s.has = true;
		}
		return s.has;
	}

	/** The moment to draw now, and the order for the one after it. Null: nothing yet. */
	@Nullable NanoMesh now(long of, NanoEye eye, double t, double end, boolean down, boolean slim, boolean far, boolean lens, int[] suit, int[] glow, int @Nullable [] own, boolean[] shown) {
		if (clip != of) {
			clip = of;
			failed = false;
			world = new Slot(); // the old ones may still be written to
			menu = new Slot();
		}
		if (failed) {
			return null;
		}
		Slot s = eye.world ? world : menu, other = eye.world ? menu : world;
		take(s);
		double rate = eye.world ? RATE : SMALL_RATE;
		long step = (long) (t * rate) + 1;
		if (!s.busy && step != s.asked) {
			s.asked = step;
			s.busy = true;
			s.finished = false;
			s.eye.copy(eye);
			NanoMesh to = s.next;
			double at = Math.min(step / rate, end);
			worker().execute(() -> {
				try {
					NanoPainter p = PAINTER;
					p.suit = suit;
					p.glow = glow;
					p.skin = own;
					p.shown = shown;
					p.begin(to, s.eye, slim, at, down, far, lens);
					p.draw();
					p.unit(0, false);
				} catch (Throwable e) { // out of memory, or a bug: the suit still goes on, without the show
					failed = true;
					tell(e);
				}
				s.finished = true;
			});
		}
		return s.has ? s.shown : take(other) ? other.shown : null;
	}

	private static synchronized void tell(Throwable e) {
		if (!told) {
			told = true;
			ProjectHeroMod.LOGGER.error("The Mk XII nanotech could not be drawn; the suit goes on and off without it", e);
		}
	}

	private static ThreadPoolExecutor worker() {
		if (worker == null) {
			worker = new ThreadPoolExecutor(1, 1, 10, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> {
				Thread t = new Thread(r, "Project Hero nanotech");
				t.setDaemon(true);
				t.setPriority(Thread.NORM_PRIORITY - 1);
				return t;
			});
			worker.allowCoreThreadTimeOut(true); // gone ten seconds after the last clip
		}
		return worker;
	}

	/** The unit that only waits on the chest: a handful of pieces, worked out ten times a second for its slow pulse. */
	NanoMesh unit(NanoEye eye, double t, double clear, boolean slim) {
		long step = (long) (t * 10);
		if (step != unitStep || eye.world != unitWorld) {
			unitStep = step;
			unitWorld = eye.world;
			IDLE_PAINTER.begin(unit, eye, slim, t, false, false, false);
			IDLE_PAINTER.unit(clear, true);
		}
		return unit;
	}

	// ---------------------------------------------------------------- the pictures

	/**
	 * 256 x 128 ABGR: on the left the finished mesh's weave, a pixel a scale, laid out like a skin of twice the size; from 128 on the suit's
	 * own texels, each spot's outer layer over its inner one; white everywhere else, for the pieces that bring their own colour.
	 */
	static int[] picture(int[] suit) {
		int[] to = new int[256 * 128];
		Arrays.fill(to, -1);
		for (Cell c : NanoRig.CELLS) {
			Part p = NanoRig.PARTS[c.part];
			int k = Math.min(255, (int) (255 * Math.pow(NanoUndersuit.weave(c) / WEAVE, 1 / 2.2) + .5));
			to[(p.texV(c.f, false) * 2 + c.iv) * 256 + p.texU(c.f, false) * 2 + c.iu] = 0xFF000000 | k << 16 | k << 8 | k;
			int i = c.iu >> 1, j = c.iv >> 1, argb = suit[(p.texV(c.f, true) + j) * 64 + p.texU(c.f, true) + i];
			if (argb >>> 24 <= 128) {
				argb = suit[(p.texV(c.f, false) + j) * 64 + p.texU(c.f, false) + i];
			}
			to[(p.texV(c.f, false) + j) * 256 + 128 + p.texU(c.f, false) + i] = 0xFF000000 | abgr(argb);
		}
		return to;
	}

	ResourceLocation atlas(int[] suit) {
		if (atlas == null) {
			atlas = new DynamicTexture(256, 128, false);
			Minecraft.getInstance().getTextureManager().register(atlasId, atlas);
			suitOf = null;
		}
		if (suitOf != suit) {
			suitOf = suit;
			int[] from = picture(suit);
			NativeImage image = atlas.getPixels();
			for (int i = 0; i < from.length; i++) {
				image.setPixelRGBA(i & 255, i >> 8, from[i]);
			}
			atlas.upload();
		}
		return atlasId;
	}

	/** The scale over each pixel of a 128 x 128 skin, or -1; for wide and for slim arms. */
	private static final int[][] OVER = new int[2][];

	private static int[] over(boolean slim) {
		int[] to = OVER[slim ? 1 : 0];
		if (to != null) {
			return to;
		}
		to = new int[128 * 128];
		Arrays.fill(to, -1);
		for (Part p : NanoRig.PARTS) {
			boolean arm = slim && (p.id() == NanoRig.RARM || p.id() == NanoRig.LARM);
			for (int f = 0; f < 6; f++) {
				boolean squeeze = arm && f != NanoRig.R && f != NanoRig.L;
				int off = !arm ? p.texU(f, false) - p.bu() : f == NanoRig.R ? 0 : f == NanoRig.B ? 11 : f == NanoRig.L || f == NanoRig.D ? 7 : 4;
				int w = (squeeze ? 3 : p.fw(f)) * 2, h = p.fh(f) * 2, v = p.texV(f, false) * 2, vo = p.texV(f, true) * 2;
				int[][] cells = NanoRig.AT[p.id()][f];
				for (int i = 0; i < w; i++) {
					for (int j = 0; j < h; j++) {
						int c = cells[squeeze ? i * 4 / 3 : i][j];
						to[(v + j) * 128 + (p.bu() + off) * 2 + i] = c;
						to[(vo + j) * 128 + (p.ou() + off) * 2 + i] = c;
					}
				}
			}
		}
		return OVER[slim ? 1 : 0] = to;
	}

	/**
	 * The wearer's skin for the game to draw as ever, lit and shadowed like any player's, with holes where the nanotech covers it (the
	 * under-armour is drawn tighter than the body, which would show through it). Twice the resolution: a scale is half a pixel wide.
	 */
	ResourceLocation skin(int[] own, boolean slim) {
		boolean all = skinOf != own || skinSlim != slim;
		if (skin == null) {
			skin = new DynamicTexture(128, 128, true);
			Minecraft.getInstance().getTextureManager().register(skinId, skin);
			all = true;
		}
		skinOf = own;
		skinSlim = slim;
		take(world);
		long[] covered = (world.has && world.asked / RATE > menu.asked / SMALL_RATE - .2 ? world : menu).shown.covered;
		if (!all && Arrays.equals(cut, covered)) {
			return skinId;
		}
		int[] over = over(slim);
		NativeImage image = skin.getPixels();
		for (int i = 0; i < over.length; i++) {
			int c = over[i];
			boolean hole = c >= 0 && (covered[c >> 6] >>> c & 1) != 0;
			if (all || c >= 0 && hole != ((cut[c >> 6] >>> c & 1) != 0)) {
				image.setPixelRGBA(i & 127, i >> 7, hole ? 0 : abgr(own[(i >> 8) * 64 + ((i & 127) >> 1)]));
			}
		}
		System.arraycopy(covered, 0, cut, 0, cut.length);
		skin.upload();
		return skinId;
	}

	private static int abgr(int c) {
		return c & 0xFF00FF00 | (c & 0xFF) << 16 | c >> 16 & 0xFF;
	}

	/** The clip is over: nothing of it is kept. */
	void rest() {
		if (skin != null) {
			Minecraft.getInstance().getTextureManager().release(skinId);
			skin = null;
		}
		if (atlas != null) {
			Minecraft.getInstance().getTextureManager().release(atlasId);
			atlas = null;
		}
		skinOf = suitOf = null;
		if (clip != Long.MIN_VALUE) {
			clip = Long.MIN_VALUE;
			world = new Slot();
			menu = new Slot();
		}
	}
}
