package com.projecthero.mod.client.symbiote.suitup;

import static com.projecthero.mod.client.symbiote.suitup.Goo.cl;
import static com.projecthero.mod.client.symbiote.suitup.Goo.lp;
import static com.projecthero.mod.client.symbiote.suitup.Goo.sm;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.symbiote.SymbioteSuitTint;
import com.projecthero.mod.spider.item.SymbioteArmorItem;
import com.projecthero.mod.symbiote.SymbioteHostType;
import com.projecthero.mod.symbiote.SymbioteState;
import com.projecthero.mod.symbiote.SymbioteSuitUps;
import com.projecthero.mod.symbiote.SymbioteTransform;
import com.projecthero.mod.symbiote.item.AgentVenomArmorItem;
import com.projecthero.mod.symbiote.item.SymbioteHostArmorItem;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/**
 * v0.18.12: one wearer's Symbiote suit-up or suit-down as it looks right now: how high the goo stands on every square of the body, its
 * colours, and the suit texture with only what the goo has already let go of. Three films ({@link CrawlFilm}, {@link SwallowFilm},
 * {@link InsideFilm}), one of them picked by the server ({@link SymbioteSuitUps}), each a plain function of its time, so the suit-down is
 * the same film backwards and every viewer sees the same thing.
 *
 * <p><b>How it is drawn.</b> The goo is a mesh of flat coloured squares on the wearer's own body ({@link SuitUpLayer}). As it settles it
 * sinks onto the suit's base layer; the suit's raised (hollow) outer layer comes out of it texel by texel in {@link #texture}, in the same
 * colours; a square that has become the suit leaves the mesh and is the real suit from then on.
 *
 * <p>Views are kept by entity id (no entity references), worked out at most once a frame, and dropped after 3 s unused, on a resource
 * reload and on leaving a world.
 */
public final class SymbioteSuitUpView {
	private static final int VEIN = 0xFF22102C;
	private static final Int2ObjectMap<SymbioteSuitUpView> VIEWS = new Int2ObjectOpenHashMap<>();
	private static final Map<ResourceLocation, SuitSkin> SKINS = new HashMap<>();
	private static int serial;

	final GooCells c = GooCells.get();
	SuitUpFilm film;
	SuitSkin skin;
	/** Film time, seconds. */
	float t = Float.NaN;
	/** Per square: how high the goo stands on the body (0 = none), how far it is the suit, how dark the bare skin is, its colour. */
	final float[] h = new float[c.n], s = new float[c.n], v = new float[c.n];
	final int[] colour = new int[c.n];
	/** The square is the suit itself now: not in the mesh any more. */
	final boolean[] worn = new boolean[c.n];
	final GooRig rig = new GooRig();
	private long step = Long.MIN_VALUE;
	/** Squares twice the size: this wearer is far enough off. */
	boolean coarse;
	private int[] nb;
	/** Does any of the suit itself show yet? */
	private boolean any;
	/** Has {@link #rig} been taken in the world yet? */
	boolean posed;
	private final float[] was = new float[c.n];
	private final SuitUpFilm.Out out = new SuitUpFilm.Out();
	private DynamicTexture canvas, hand;
	private ResourceLocation canvasId, handId;
	private float handT = Float.NaN;
	private long used;
	// sounds and drops
	long start = Long.MIN_VALUE;
	int dir;
	float heard;

	private SymbioteSuitUpView() {
	}

	// ------------------------------------------------------------------ who and when

	private static SymbioteState state(Player p) {
		return p.getAttachedOrElse(ModAttachments.SYMBIOTE_STATE, null);
	}

	/** Is a Symbiote suit coming on or going off {@code p} right now? */
	public static boolean running(Player p) {
		SymbioteState s = state(p);
		return s != null && SymbioteTransform.isAnimating(s);
	}

	/** Where {@code p}'s film is (seconds: 0 bare). */
	public static float time(Player p, float partialTick) {
		SymbioteState s = state(p);
		return s == null ? 0f : SymbioteSuitUps.filmTime(s, SymbioteSuitUps.look(p), p.level().getGameTime() + (double) partialTick);
	}

	public static int style(Player p) {
		return SymbioteSuitUps.look(p).style();
	}

	/** How far the white eyes have opened (0..1): 1 whenever nothing is playing. */
	public static float eyesOpen(Player p, float partialTick) {
		return running(p) ? sm((time(p, partialTick) - SymbioteSuitUps.eyesAt(style(p)) - .1f) / .4f) : 1f;
	}

	/** Has the goo closed over all of body part {@code part} (0 head, 1 body, 2/3 right/left arm, 4/5 right/left leg)? */
	public static boolean covered(Player p, int part) {
		return running(p) && time(p, partial()) >= SuitUpFilm.get(style(p)).covered[part];
	}

	/**
	 * The suit has just been taken off server side (state settled: not active, not animating) but the stripped pieces have not reached
	 * this client yet -- draw nothing rather than flash the whole suit for a frame at the end of the take-off.
	 */
	public static boolean strippedButWorn(Player p) {
		SymbioteState s = state(p);
		if (s == null || s.active || s.transformDir != SymbioteState.DIR_IDLE) {
			return false;
		}
		Item i = p.getItemBySlot(EquipmentSlot.CHEST).getItem();
		return i instanceof SymbioteHostArmorItem || s.hasSymbiote && (i instanceof SymbioteArmorItem || i instanceof AgentVenomArmorItem);
	}

	/** Is there nothing of the suit model to draw on {@code p} at all right now? */
	public static boolean hidden(Player p) {
		if (strippedButWorn(p)) {
			return true;
		}
		SymbioteSuitUpView view = of(p);
		return view != null && !view.any;
	}

	static float partial() {
		return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
	}

	static SuitSkin.Kind kind(Player p) {
		Item i = p.getItemBySlot(EquipmentSlot.CHEST).getItem();
		if (i instanceof SymbioteHostArmorItem) {
			return SuitSkin.Kind.HOST;
		}
		if (i instanceof SymbioteArmorItem) {
			return SuitSkin.Kind.BLACK;
		}
		if (i instanceof AgentVenomArmorItem) {
			return SuitSkin.Kind.VENOM;
		}
		return switch (SymbioteHostType.of(p)) { // the suit itself has not reached this client yet
			case SPIDER_MAN -> SuitSkin.Kind.BLACK;
			case AGENT_VENOM -> SuitSkin.Kind.VENOM;
			default -> SuitSkin.Kind.HOST;
		};
	}

	private static SuitSkin skin(Player p) {
		SuitSkin.Kind kind = kind(p);
		ResourceLocation id = switch (kind) {
			case HOST -> SymbioteSuitTint.suit(p);
			case BLACK -> com.projecthero.mod.client.spider.SpiderSuitRender.TEXTURE_SYMBIOTE;
			case VENOM -> ProjectHeroMod.id("textures/armor/agent_venom.png");
		};
		if (!SKINS.containsKey(id)) {
			SKINS.put(id, SuitSkin.read(id, kind, SymbioteSuitTint.colours(p).primary()));
		}
		return SKINS.get(id);
	}

	/** {@code p}'s suit-up as it is at this frame, or null when none is running (or its suit can't be read). Render thread. */
	static SymbioteSuitUpView of(Player p) {
		if (!running(p)) {
			return null;
		}
		SuitSkin skin = skin(p);
		if (skin == null) {
			return null;
		}
		SymbioteSuitUpView view = VIEWS.computeIfAbsent(p.getId(), k -> new SymbioteSuitUpView());
		view.used = p.level().getGameTime();
		SuitUpFilm film = SuitUpFilm.get(style(p));
		// a fixed number of steps a second, not one a frame, each wearer at its own moment: several changing at once stay cheap
		int rate = p == Minecraft.getInstance().player ? 90 : VIEWS.size() > 2 ? 30 : 60;
		long step = (long) Math.floor(((p.level().getGameTime() % 72000 + (double) partial()) / 20 + p.getId() * .618) * rate);
		if (view.step != step || view.film != film || view.skin != skin) {
			view.step = step;
			double off = VIEWS.size() > 2 ? 6 : 14;
			view.coarse = p != Minecraft.getInstance().player && p.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > off * off;
			float t = time(p, partial());
			view.film = film;
			view.skin = skin;
			view.t = t;
			view.compute();
			view.compose();
		}
		return view;
	}

	// ------------------------------------------------------------------ the goo

	/** 1 while the mouth is a shut bulge of goo over the jaw, 0 once it has torn open. */
	private float shut() {
		return skin.maw ? 1 - sm((t - film.jaw) / .42f * 1.6f) : 0;
	}

	private void compute() {
		float shut = shut();
		int[] list = coarse ? c.leads : c.all;
		nb = coarse ? c.nbLead : c.nb;
		float slope = coarse ? .375f : .75f;
		boolean tight = skin.kind == SuitSkin.Kind.BLACK;
		float[] lift = new float[6], sink = new float[6];
		for (int p = 0; p < 6; p++) {
			// the goo runs over the wearer's own hat / jacket / sleeve / trouser layer, which goes once it is all covered
			lift[p] = (p == 0 ? .52f : .27f) * (1 - sm((t - film.covered[p]) / .2f));
			sink[p] = tight ? sm((t - film.covered[p]) / .25f) : 0;
		}
		for (int k : list) {
			int p = c.part[k];
			float rest = tight ? lp(.3f, .04f, sink[p]) : skin.rest[k];
			boolean bulge = skin.mouth[k] && shut > 0;
			if (t >= film.done[k]) {
				h[k] = bulge ? lp(rest, 1.06f, shut) : rest;
				s[k] = 1;
				v[k] = 0;
				worn[k] = !bulge && (!tight || sink[p] >= 1);
				continue;
			}
			out.h = out.s = out.v = 0;
			film.field(k, t, out);
			float a = out.h, q = out.s;
			if (q > 0) {
				a = lp(a, rest, q);
			}
			if (bulge && a > .05f) {
				a = lp(a, Math.max(a, 1.06f), shut * cl(a * 1.5f));
			}
			if (q < 1 && a > .6f) {
				a = .6f + (a - .6f) * lp(c.round[k], 1, q);
			}
			h[k] = q > 0 ? Math.max(a, Math.min(rest, .05f)) : a < .05f ? 0 : a;
			s[k] = q;
			v[k] = out.v;
			worn[k] = false;
		}
		// two soft passes: goo rounds itself off, the finished suit keeps its exact height
		for (int r = 0; r < 2; r++) {
			System.arraycopy(h, 0, was, 0, c.n);
			for (int k : list) {
				if (was[k] > 0 && s[k] < 1) {
					float q = (next(was, k, 0) + next(was, k, 1) + next(was, k, 2) + next(was, k, 3)) / 4;
					h[k] = Math.max(.06f, lp(was[k], q, .5f * (1 - s[k])));
				}
			}
		}
		for (int k : list) {
			if (worn[k]) {
				colour[k] = suit(k);
			} else if (h[k] > 0) {
				int f = c.face[k];
				float gx = (next(h, k, 2) - next(h, k, 0)) * slope, gy = (next(h, k, 3) - next(h, k, 1)) * slope;
				float[] n = GooCells.NORMAL[f], a = c.along[f], d = c.down[f];
				float nx = n[0] - a[0] * gx - d[0] * gy, ny = n[1] - a[1] * gx - d[1] * gy, nz = n[2] - a[2] * gx - d[2] * gy;
				float l = Goo.len(nx, ny, nz);
				int goo = skin.tones[Goo.tone(nx / l, ny / l, nz / l)];
				float q = s[k];
				colour[k] = q <= .02f ? goo
						: Goo.mix(goo, suit(k), skin.emblem[k] ? q >= 1 ? 1 : sm((q - .3f - .55f * skin.emblemOrder[k]) / .12f) : sm(q));
			} else {
				colour[k] = VEIN;
			}
		}
		for (int k : list) {
			if (h[k] > 0) {
				h[k] += lift[c.part[k]] * (1 - s[k]);
			}
		}
		if (coarse) {
			for (int k = 0; k < c.n; k++) {
				int l = c.lead[k];
				if (l != k) {
					h[k] = h[l];
					s[k] = s[l];
					v[k] = v[l];
					worn[k] = worn[l];
					colour[k] = worn[l] ? suit(k) : colour[l];
				}
			}
		}
	}

	private float next(float[] a, int k, int e) {
		int o = nb[k * 4 + e];
		return o < 0 ? a[k] : a[o];
	}

	/** The suit's own colour on square {@code k}: the eyes are shut goo until they open, the mouth until it tears. */
	private int suit(int k) {
		if (skin.eye[k]) {
			float open = (t - film.eyes) / .2f - skin.eyeOrder[k] * .8f;
			return open > 0 ? Goo.mix(0xFFFFFFFF, skin.seen[k], cl(open * 3)) : skin.tones[1];
		}
		if (skin.mouth[k] && t <= film.jaw) {
			return skin.tones[1];
		}
		return skin.seen[k];
	}

	// ------------------------------------------------------------------ the suit texture

	private static int abgr(int argb) {
		return SuitSkin.argb(argb); // swaps red and blue, both ways
	}

	private void compose() {
		if (canvas == null) {
			canvas = new DynamicTexture(128, 128, true);
			canvasId = ProjectHeroMod.id("dynamic/symbiote_suit_up/" + serial++);
			Minecraft.getInstance().getTextureManager().register(canvasId, canvas);
		}
		NativeImage img = canvas.getPixels();
		if (img == null) {
			return;
		}
		boolean rest = t >= film.covered[GooCells.BODY]; // anything a suit draws off the body layout
		for (int i = 0; i < skin.px.length; i++) {
			img.setPixelRGBA(i & 127, i >> 7, rest ? skin.px[i] : 0);
		}
		any = paint(img, false) || rest;
		canvas.upload();
	}

	private boolean paint(NativeImage img, boolean flat) {
		int seen = 0;
		float[] high = new float[6];
		for (int p = 0; p < 6; p++) {
			high[p] = skin.shellHeight(p) + .02f;
		}
		for (int k = 0; k < c.n; k++) {
			int b = c.base[k], o = c.shell[k], under = 0, over = 0;
			if (worn[k]) {
				boolean special = skin.eye[k] || skin.mouth[k];
				under = special && skin.shell[k] == 0 ? colour[k] : skin.base[k];
				over = skin.shell[k] == 0 ? 0 : special ? colour[k] : skin.shell[k];
			} else if (h[k] > 0) {
				under = flat ? colour[k] : 0;
				over = s[k] > 0 && skin.shell[k] != 0 && h[k] < high[c.part[k]] ? skin.seen[k] == skin.shell[k] ? colour[k] : skin.shell[k] : 0;
			}
			img.setPixelRGBA(b & 127, b >> 7, abgr(under));
			img.setPixelRGBA(o & 127, o >> 7, abgr(over));
			seen |= under | over;
		}
		return seen != 0;
	}

	private static ResourceLocation nothing;

	/** An empty texture: nothing of the suit is drawn. */
	private static ResourceLocation nothing() {
		if (nothing == null) {
			DynamicTexture t = new DynamicTexture(2, 2, true);
			t.upload();
			nothing = ProjectHeroMod.id("dynamic/symbiote_suit_up/nothing");
			Minecraft.getInstance().getTextureManager().register(nothing, t);
		}
		return nothing;
	}

	/** The suit texture to draw on {@code p} this frame: {@code base}, or while the suit is changing only what has come out of the goo. */
	public static ResourceLocation texture(Player p, ResourceLocation base) {
		SymbioteSuitUpView view = of(p);
		return view == null ? strippedButWorn(p) ? nothing() : base : view.canvasId;
	}

	/** The same for the sleeve on the plain first-person hand, where no goo mesh is drawn: the goo painted flat on it. */
	public static ResourceLocation handTexture(Player p, ResourceLocation base) {
		SymbioteSuitUpView view = of(p);
		if (view == null) {
			return strippedButWorn(p) ? nothing() : base;
		}
		if (view.hand == null) {
			view.hand = new DynamicTexture(128, 128, true);
			view.handId = ProjectHeroMod.id("dynamic/symbiote_suit_up/" + serial++);
			Minecraft.getInstance().getTextureManager().register(view.handId, view.hand);
		}
		NativeImage img = view.hand.getPixels();
		if (img != null && view.handT != view.t) {
			view.handT = view.t;
			view.paint(img, true);
			view.hand.upload();
		}
		return view.handId;
	}

	// ------------------------------------------------------------------ housekeeping

	static SymbioteSuitUpView peek(Player p) {
		return VIEWS.get(p.getId());
	}

	static void sweep(long now) {
		Iterator<SymbioteSuitUpView> it = VIEWS.values().iterator();
		while (it.hasNext()) {
			SymbioteSuitUpView view = it.next();
			if (now - view.used > 60 || now < view.used) {
				view.release();
				it.remove();
			}
		}
	}

	private void release() {
		var textures = Minecraft.getInstance().getTextureManager();
		if (canvas != null) {
			textures.release(canvasId);
		}
		if (hand != null) {
			textures.release(handId);
		}
	}

	/** Drops everything (resource reload / leaving a world). Render thread. */
	public static void clear() {
		VIEWS.values().forEach(SymbioteSuitUpView::release);
		VIEWS.clear();
		SKINS.clear();
		SuitUpLayer.clear();
	}

	/** A baked suit texture was released ({@link SymbioteSuitTint}): forget its pixels. */
	public static void forget(ResourceLocation base) {
		SKINS.remove(base);
	}
}
