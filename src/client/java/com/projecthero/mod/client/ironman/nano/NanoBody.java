package com.projecthero.mod.client.ironman.nano;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.ironman.nano.NanoRig.Cell;
import com.projecthero.mod.client.ironman.nano.NanoRig.Part;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * v0.18.11 Mk XII nanotech: what is kept for one player while their suit grows on or runs off: the moments of the clip as finished pieces
 * ({@link NanoMesh}), their skin with the under-armour on it ({@link NanoSkin}) and a small picture of the suit. The pieces are worked out on a thread of their own, a moment ahead, and only put in place by
 * the render thread: however slow the computer, the game never waits for them, it shows the moment before a little longer.
 *
 * <p>Everything here belongs to the render thread but {@link Slot#job}, {@link Slot#next} and the painter while a job runs.
 */
final class NanoBody {
	/** New moments a second: of a body in the world, and of the small one in the HUD. */
	static final double RATE = 60, SMALL_RATE = 30;

	private static final NanoPainter PAINTER = new NanoPainter();
	private static final EraPainter ERA_PAINTER = new EraPainter();
	private static final NanoPainter IDLE_PAINTER = new NanoPainter();
	private static ThreadPoolExecutor worker;
	private static boolean told;

	/** The world's view of the player and the small one in the HUD or a menu have a camera, and so pieces, of their own. */
	private static final class Slot {
		NanoMesh shown, next;
		/** Era IV: the pictures of the moments (null: a clip of the Mk XII's). */
		final EraMesh.Pictures era;

		Slot(@Nullable ResourceLocation era) {
			this.era = era == null ? null : new EraMesh.Pictures(era);
			shown = era == null ? new NanoMesh() : new EraMesh();
			next = era == null ? new NanoMesh() : new EraMesh();
		}

		final NanoEye eye = new NanoEye();
		boolean has, busy;
		volatile boolean finished;
		long asked = Long.MIN_VALUE;
		/** The picture of the moment shown, and which of the two pictures it is on: the graphics card may still be drawing with the other. */
		final DynamicTexture[] flow = new DynamicTexture[2];
		boolean uploaded;
		int turn;
	}

	private Slot world = new Slot(null), menu = new Slot(null);
	private final NanoMesh unit = new NanoMesh();
	private long unitStep = Long.MIN_VALUE;
	private boolean unitWorld;
	/** The clip the pieces belong to; the pieces of another are never shown. */
	private long clip = Long.MIN_VALUE;
	private volatile boolean failed;
	/** Mk XVIII: this clip's own spreading, sent once with its start; and what was worked out from it (the worker's). */
	volatile com.projecthero.mod.ironman.endosym.EndoSymClip endo = com.projecthero.mod.ironman.endosym.EndoSymClip.IDLE;
	private EndoFlow path;
	final NanoSkin skin;
	private final ResourceLocation atlasId;
	private DynamicTexture atlas;
	private int[] suitOf;
	NanoBody(int player) {
		skin = new NanoSkin(ProjectHeroMod.id("nano/skin_" + player));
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

	private void fresh(boolean era) {
		for (Slot s : new Slot[] { world, menu }) {
			if (s.era != null) {
				s.era.release();
			}
			for (int i = 0; i < 2; i++) {
				if (s.flow[i] != null) {
					Minecraft.getInstance().getTextureManager().release(flowId(s, i));
					s.flow[i] = null;
				}
			}
		}
		world = new Slot(era ? atlasId.withSuffix("_era_world") : null);
		menu = new Slot(era ? atlasId.withSuffix("_era_small") : null);
	}

	private ResourceLocation flowId(Slot s, int i) {
		return atlasId.withSuffix((s == world ? "_flow" : "_small") + i);
	}

	/** Puts the last finished moment up; false while there is none. */
	private static boolean take(Slot s) {
		if (s.busy && s.finished) {
			NanoMesh was = s.shown;
			s.shown = s.next;
			s.next = was;
			s.busy = false;
			s.has = true;
			s.uploaded = false;
		}
		return s.has;
	}

	/** The moment to draw now, and the order for the one after it. Null: nothing yet. */
	@Nullable NanoMesh now(long of, NanoLook look, int parts, NanoEye eye, double t, double end, boolean down, boolean slim, boolean far, boolean lens, int[] suit, int[] glow, int @Nullable [] own, boolean[] shown) {
		if (clip != of) {
			clip = of;
			failed = false;
			fresh(EraPainter.draws(look)); // the old ones may still be written to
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
			boolean picture = s == world || world.era == null || !world.has || world.asked < (long) (t * RATE) - 12; // the small figure borrows the large one's
			worker().execute(new Job(this, look, parts, s, s.next, picture, Math.min(step / rate, end), down, slim, far, lens, suit, glow, own, shown));
		}
		return s.has ? s.shown : take(other) ? other.shown : null;
	}

	/** One moment to work out. (A class with a name, not a lambda: it is loaded when the game starts, not in the first frame of a clip.) */
	private record Job(NanoBody of, NanoLook look, int parts, Slot s, NanoMesh to, boolean picture, double at, boolean down, boolean slim, boolean far, boolean lens, int[] suit, int[] glow, int @Nullable [] own, boolean[] shown)
			implements Runnable {
		@Override
		public void run() {
			try {
				boolean era = to instanceof EraMesh;
				NanoPainter p = era ? ERA_PAINTER : PAINTER;
				p.look = look;
				p.built = parts;
				p.suit = suit;
				p.glow = glow;
				p.skin = own;
				p.shown = shown;
				p.begin(to, s.eye, slim, at, down, far, lens);
				if (era) {
					ERA_PAINTER.path = look.mark == 18 ? of.path() : null;
					ERA_PAINTER.virus = look.mark == 18 && of.endo != null && of.endo.virus();
					ERA_PAINTER.draw(picture);
				} else {
					p.draw();
				}
				p.unit(0, false);
			} catch (Throwable e) { // out of memory, or a bug: the suit still goes on, without the show
				of.failed = true;
				tell(e);
			}
			s.finished = true;
		}
	}

	/** The Mk XVIII: is there metal all round both arms, {@code s} of its seconds in? */
	boolean armsUnder(double s) {
		EndoFlow p = path;
		return p != null && s * p.pace > p.arms;
	}

	private EndoFlow path() {
		var c = endo;
		if (path == null || !path.fits(c.touch(), c.seed())) {
			path = new EndoFlow(c.touch(), c.seed(), EraPainter.length(18));
		}
		return path;
	}

	/** Off the render thread when the game starts. */
	static void load() {
		new Job(new NanoBody(-1), NanoLook.WRAITH, NanoShow.ALL, new Slot(null), new NanoMesh(), false, 0, false, false, false, false, new int[0], new int[0], null, new boolean[6]);
		worker();
	}

	/**
	 * Once a game, when the first nanotech suit is worn (Era IV: once for each, they are drawn in ways of their own): a whole clip each way is worked out and drawn into memory that is thrown away, on the
	 * same thread. Java runs code it does not know yet many times slower, and that used to be the first suit-down.
	 */
	static void rehearse(NanoLook look, int[] suit, int[] glow, NanoView.@Nullable Picture own, boolean slim) {
		worker().execute(() -> {
			EraPainter era = EraPainter.draws(look) ? new EraPainter() : null;
			NanoPainter p = era == null ? new NanoPainter() : era;
			NanoMesh to = era == null ? new NanoMesh() : new EraMesh();
			if (look.mark == 18) {
				era.path = new EndoFlow(com.projecthero.mod.ironman.endosym.EndoSymClip.BACK, 0, EraPainter.length(18));
			}
			if (own != null && era == null) { // (the Era IV suits put nothing on the skin)
				NanoSkin.rehearse(own, slim, () -> worker().getQueue().isEmpty());
			}
			NanoEye eye = new NanoEye();
			eye.world = true;
			eye.size = 1f;
			for (int i = 0; i < 6; i++) {
				eye.at[i].set(.4f, .3f, -3f);
			}
			p.look = look;
			p.suit = suit;
			p.glow = glow;
			try (ByteBufferBuilder memory = new ByteBufferBuilder(1 << 20); NativeImage nowhere = new NativeImage(128, 128, false)) {
				for (int i = 0; i < 240 && worker().getQueue().isEmpty(); i++) { // (a real clip goes first)
					p.begin(to, eye, false, i % 120 / 30.0, i < 120, false, i % 2 == 0);
					if (era != null) {
						era.draw(true);
					} else {
						p.draw();
					}
					p.unit(0, false);
					if (era == null && to.painted) {
						copy(to.pixels, nowhere);
					}
					for (int n = 0; n < 4; n++) {
						BufferBuilder b = new BufferBuilder(memory, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
						to.draw(b, eye.pose, 0xF000F0, OverlayTexture.NO_OVERLAY, false);
						to.halos(b, eye.pose, false);
						if (era != null) {
							to.drawLight(b, eye.pose, false);
						}
						MeshData done = b.build();
						if (done != null) {
							done.close();
						}
					}
				}
			} catch (RuntimeException e) {
				ProjectHeroMod.LOGGER.debug("The nanotech could not be rehearsed", e);
			}
		});
	}

	private static synchronized void tell(Throwable e) {
		if (!told) {
			told = true;
			ProjectHeroMod.LOGGER.error("The nanotech could not be drawn; the suit goes on and off without it", e);
		}
	}

	private static synchronized ThreadPoolExecutor worker() {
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
	NanoMesh unit(NanoLook look, NanoEye eye, double t, double clear, boolean slim) {
		long step = (long) (t * 10);
		if (step != unitStep || eye.world != unitWorld) {
			unitStep = step;
			unitWorld = eye.world;
			IDLE_PAINTER.look = look;
			IDLE_PAINTER.begin(unit, eye, slim, t, false, false, false);
			IDLE_PAINTER.unit(clear, true);
		}
		return unit;
	}

	// ---------------------------------------------------------------- the pictures

	/** 128 x 64 ABGR: on the left the suit's own texels, each spot's outer layer over its inner one; white on the right, for the pieces that bring their own colour. */
	private static int[] picture(int[] suit) {
		int[] to = new int[128 * 64];
		Arrays.fill(to, -1);
		for (Cell c : NanoRig.CELLS) {
			Part p = NanoRig.PARTS[c.part];
			int i = c.iu >> 1, j = c.iv >> 1, argb = suit[(p.texV(c.f, true) + j) * 64 + p.texU(c.f, true) + i];
			if (argb >>> 24 <= 128) {
				argb = suit[(p.texV(c.f, false) + j) * 64 + p.texU(c.f, false) + i];
			}
			to[(p.texV(c.f, false) + j) * 128 + p.texU(c.f, false) + i] = 0xFF000000 | abgr(argb);
		}
		return to;
	}

	/** The picture this moment's pieces are cut from: its own while the armour breaks up, else the suit's. */
	private static void copy(int[] from, NativeImage to) {
		for (int i = 0; i < from.length; i++) {
			to.setPixelRGBA(i & 127, i >> 7, from[i]);
		}
	}

	@Nullable ResourceLocation picture(NanoMesh of, int[] suit) {
		Slot s = of == world.shown ? world : menu;
		if (s.era != null) {
			if (((EraMesh) of).suit == null) { // painted without a picture: it borrows the large figure's
				return world.era.filled() ? world.era.id() : s.era.filled() ? s.era.id() : null;
			}
			boolean first = !s.uploaded;
			s.uploaded = true;
			return s.era.show((EraMesh) of, first);
		}
		if (!of.painted) {
			return atlas(suit);
		}
		if (!s.uploaded) {
			s.uploaded = true;
			s.turn ^= 1;
			if (s.flow[s.turn] == null) {
				s.flow[s.turn] = new DynamicTexture(128, 128, false);
				Minecraft.getInstance().getTextureManager().register(flowId(s, s.turn), s.flow[s.turn]);
			}
			copy(of.pixels, s.flow[s.turn].getPixels());
			s.flow[s.turn].upload();
		}
		return flowId(s, s.turn);
	}

	private ResourceLocation atlas(int[] suit) {
		if (atlas == null) {
			atlas = new DynamicTexture(128, 64, false);
			Minecraft.getInstance().getTextureManager().register(atlasId, atlas);
			suitOf = null;
		}
		if (suitOf != suit) {
			suitOf = suit;
			int[] from = picture(suit);
			NativeImage image = atlas.getPixels();
			for (int i = 0; i < from.length; i++) {
				image.setPixelRGBA(i & 127, i >> 7, from[i]);
			}
			atlas.upload();
		}
		return atlasId;
	}

	static int abgr(int c) {
		return c & 0xFF00FF00 | (c & 0xFF) << 16 | c >> 16 & 0xFF;
	}

	/** The clip is over: nothing of it is kept. */
	void rest() {
		skin.release();
		if (atlas != null) {
			Minecraft.getInstance().getTextureManager().release(atlasId);
			atlas = null;
		}
		suitOf = null;
		path = null;
		if (clip != Long.MIN_VALUE) {
			clip = Long.MIN_VALUE;
			fresh(false);
		}
	}
}
