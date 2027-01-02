package com.projecthero.mod.client.gui;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.ironman.IronManAssemblyClient;
import com.projecthero.mod.client.ironman.IronManFoldingHelmetClient;
import com.projecthero.mod.client.ironman.IronManSentryClient;
import com.projecthero.mod.client.ironman.MicroRepeaterClient;
import com.projecthero.mod.client.ironman.extremis.ExtremisSuitUp;
import com.projecthero.mod.client.ironman.hulkbuster1.WorkshopView;
import com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterBuildView;
import com.projecthero.mod.client.ironman.nanite.NaniteView;
import com.projecthero.mod.client.ironman.nano.NanoView;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManFaceplate;
import com.projecthero.mod.ironman.gantry.StarkGantryFloorBlockEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManSuitFx;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

import org.joml.Matrix4f;

/**
 * The helmet's display starting up, once, when a suit-up ends and the helmet lights up. v0.18.11: it flew in as tilted, blown-up pictures of its
 * own parts; remade in v0.18.12 after the Mark II test flight in the first film (user: "watch this video and remake the iron man hud flying in
 * please, i dont like the way it looks right now").
 *
 * <p>The film's order: dark helmet; a goggle-shaped line draws itself over the eyes, grows past the face and the view opens inside it
 * ({@link #lids}); rings come from close to the eye and settle round the middle, turning ({@link #rings}), while scales tick out at the sides
 * ({@link #scales}); empty frames swing in from near the face to their places ({@link #panel}) and only then fill with what belongs in them
 * ({@link #piece}); the rings fold down into the small reticle. Rings, scales and frames exist only here: what is left is the HUD itself, which
 * is always drawn by its own code in its own place. Nothing waits for it: all keys work from the first moment.
 *
 * <p>When: {@link #sense} arms it while no helmet is on (or a suit-up still has it dark, or another Mark's comes on), {@link #tick} starts it
 * when the helmet is shut and lit. A relog, a respawn and a change of dimension never do. The same suit on again within a minute runs it at
 * {@link #QUICK} times the speed, and so does a helmet that was only off, folded away, open or broken for a while (v0.18.12, user: "you should
 * lose your iron man hud and entity glow when not wearing a helmet": {@link #up} is the one answer to that, for everything a helmet draws).
 */
public final class HudFlyIn {
	private enum Way {
		/** Out of large, turning. */ TURN,
		/** Uncovered from the middle to both sides, coming down a little. */ SPREAD,
		/** The frame fades in, what is in it builds up from the floor ({@link HudFlyIn#rising}). */ RISE,
		/** Uncovered from left to right, bars filling and numbers counting up. */ WIPE,
		/** Up from below in a ring that draws itself, a little too large, then settles. */ POP,
		/** In from the right. */ SLIDE
	}

	/** The parts, in the order they come: when (s), how long, how much later each next one of its kind, and how. */
	public enum Piece {
		COMPASS(1.35f, 0.55f, 0f, Way.SPREAD),
		DOLL(1.9f, 0.5f, 0f, Way.RISE),
		ROW(2.1f, 0.45f, 0.12f, Way.WIPE),
		KEY(2.2f, 0.4f, 0.08f, Way.POP),
		PARTS(2.35f, 0.4f, 0f, Way.WIPE),
		NOTES(2.4f, 0.35f, 0f, Way.WIPE),
		SPOT(2.2f, 0.45f, 0.12f, Way.WIPE),
		RETICLE(2.4f, 0.45f, 0f, Way.TURN),
		PILL(2.45f, 0.3f, 0.06f, Way.WIPE),
		SIDE(2.5f, 0.4f, 0f, Way.SLIDE),
		METER(2.6f, 0.4f, 0f, Way.SLIDE),
		CARD(2.6f, 0.4f, 0f, Way.SLIDE);

		final float start, lasts, next;
		final Way way;

		Piece(float start, float lasts, float next, Way way) {
			this.start = start;
			this.lasts = lasts;
			this.next = next;
			this.way = way;
		}
	}

	private static final float DARK = 0.08f, OUTLINE_FOR = 0.26f, OPENS = 0.32f, OPEN_FOR = 0.43f, RINGS = 0.72f, FOLD = 2.3f, FOLD_FOR = 0.45f, RIM = 0.95f,
			RIM_FOR = 0.6f, SCALES = 1.05f, SCALES_OFF = 2.65f, PANELS = 1.3f, PANEL_FOR = 0.6f, PANEL_NEXT = 0.2f, END = 3.3f;
	/**
	 * How strongly the frames' lines stay round the figure, the bars and the keys once the start-up is over, of what they were (user: "i kinda
	 * like the blue outline on the hud [...] everything has nice borders before disappearing"). 0: no borders.
	 */
	public static final float BORDERS = 0.75f;
	/** The same suit on again within this many ticks: the whole thing this much faster. */
	private static final int AGAIN = 1200;
	private static final float QUICK = 2.6f;
	/** Dark for no longer than this (the faceplate flicked open and shut): it is simply there again, nothing plays. */
	private static final int FLICK = 40;
	/** A new body in the world (login, respawn, another dimension): what it wears by then was on already. */
	private static final int SETTLE = 40;
	/** At most this long the HUD waits for a helmet to shut. */
	private static final int WAIT = 80;
	/** This long after a Hulkbuster came off, the suit under it is no new one. */
	private static final int UNDER = 60;

	/** When (in {@link #ticks}) each suit's display was last on. */
	private static final Map<String, Integer> LIT = new HashMap<>();
	private static int ticks;
	private static LocalPlayer who;
	private static String suit;
	/** The suit whose display went off while the rest of it stayed on: coming back is always the quick one. */
	private static String back;
	private static boolean armed, film;
	private static int settle, waited, under;
	/** Ticks since it started, or -1. */
	private static int age = -1;
	private static float from, rate = 1f;

	/** Set only while {@code IronManHud} draws. */
	private static boolean drawing;
	private static float now = END;
	private static float alpha = 1f;
	/** How far the bars and numbers of the part being drawn have come, and its figure has built up (1 at any other time). */
	private static float fill = 1f, rise = 1f;
	private static int tint = IronManGui.CYAN;

	private HudFlyIn() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(HudFlyIn::tick);
	}

	// ------------------------------------------------------------------ when

	private static String helmet(LocalPlayer p) {
		return p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof IronManArmorItem a ? a.suitId() : null;
	}

	/** Has a suit-up (or a take-off) the helmet's display dark? */
	private static boolean dark(LocalPlayer p) {
		return StarkGantryFloorBlockEntity.visorDark(p) || HulkbusterBuildView.helmetDark(p) || WorkshopView.dark(p) || ExtremisSuitUp.visorOff(p)
				|| NanoView.visorOff(p);
	}

	/** Is the helmet all there, shut and awake? */
	private static boolean lit(LocalPlayer p) {
		return IronManFaceplate.displayUp(p) && !dark(p) && !NaniteView.visorOff(p) && IronManFoldingHelmetClient.sealed(p);
	}

	/** May the helmet draw anything at all: HUD, outlines, brackets? Not without one, and not before it has shut and the view is open again. */
	public static boolean up(LocalPlayer p) {
		sense(p);
		return p != null && suit != null && !armed && lit(p) && !covers();
	}

	private static boolean hulkbuster(String id) {
		return com.projecthero.mod.ironman.HulkbusterParts.SUIT_ID.equals(id) || EraThree.HULKBUSTER.equals(id);
	}

	/** Every tick and before every frame: a helmet that has just come on must not show its HUD even once. */
	private static void sense(LocalPlayer p) {
		if (p != who) {
			who = p;
			suit = p == null ? null : helmet(p);
			settle = SETTLE;
			armed = false;
			age = -1;
			under = 0;
			back = null;
		}
		if (p == null) {
			return;
		}
		String id = helmet(p);
		if (suit != null && !armed && (id == null || !IronManFaceplate.displayUp(p))) {
			back = suit;
		}
		if (back != null && !IronManArmor.wearingAnyIronMan(p)) {
			back = null;
		}
		if (id == null) {
			armed = settle <= 0;
			film = false;
			age = -1;
		} else if (dark(p)) {
			armed = true;
			film = StarkGantryFloorBlockEntity.visorDark(p);
			age = -1;
		} else if ((!id.equals(suit) || !lit(p)) && settle <= 0) {
			armed = true;
			film = false;
			age = -1;
		}
		suit = id;
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		sense(p);
		if (p == null || mc.isPaused()) {
			return;
		}
		settle = Math.max(0, settle - 1);
		ticks++;
		if (age >= 0 && ++age / 20f * rate + from > END) {
			age = -1;
		}
		if (suit != null && !armed && age < 0) {
			LIT.put(suit, ticks);
		}
		if (hulkbuster(suit)) {
			var in = p.getAttached(ModAttachments.HULKBUSTER_INNER_SUIT);
			under = in != null && !in.isEmpty() ? UNDER : 0;
		} else if (under > 0) {
			under--;
			if (suit != null) {
				armed = false;
			}
		}
		if (!armed || suit == null || !lit(p)) {
			waited = 0;
			return;
		}
		if (mc.screen instanceof AbstractContainerScreen<?>) {
			return; // put on by hand: once the inventory is shut
		}
		boolean open = IronManFaceplate.isOpen(p);
		boolean shut = !open && IronManAssemblyClient.lift(p, 1f) <= 0.02f && !MicroRepeaterClient.calling(p)
				&& IronManSentryClient.stepping(p) == null && !IronManSuitFx.of(p).building(0, p.level().getGameTime());
		if (shut || ++waited > WAIT) {
			armed = false;
			waited = 0;
			if (!open) {
				Integer last = LIT.get(suit);
				age = suit.equals(back) && last != null && ticks - last <= FLICK ? -1 : 0;
				from = film ? DARK : 0f; // the film's own faceplate has shut over the eyes already
				rate = suit.equals(back) || last != null && ticks - last < AGAIN ? QUICK : 1f;
				back = null;
			}
			film = false;
		}
	}

	/** The helmet is on but has not lit up yet: no HUD. */
	public static boolean waiting(LocalPlayer p) {
		sense(p);
		return armed && suit != null;
	}

	/** The helmet is on and shows nothing: it has not lit up yet, or it is open, folded away or broken. */
	static boolean off(LocalPlayer p) {
		return waiting(p) || suit != null && !lit(p);
	}

	/** Off at once (a suit with nothing left, a stripped display). */
	public static void stop() {
		age = -1;
	}

	/** Seconds into the start-up (a quick one runs through them faster), or a large number while nothing plays. */
	public static float time() {
		return age < 0 ? Float.MAX_VALUE : from + (age + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)) / 20f * rate;
	}

	/** Is the black behind the eyes still (partly) over the view? */
	public static boolean covers() {
		return time() < OPENS + OPEN_FOR;
	}

	/** Has the display not got as far as marking targets yet? */
	public static boolean beforeTargets() {
		return armed && suit != null || time() < Piece.CARD.start;
	}

	// ------------------------------------------------------------------ the frame

	/** The Iron Man HUD starts drawing: from here to {@link #end} the parts fly. */
	static void begin() {
		now = time();
		drawing = now < END;
	}

	static void end() {
		drawing = false;
		alpha = fill = rise = 1f;
	}

	/** Is it playing, in the HUD being drawn right now? */
	public static boolean on() {
		return drawing;
	}

	/** How strongly the part being drawn shows (1 at any other time): for whoever sets the draw colour. */
	public static float alpha() {
		return drawing ? alpha : 1f;
	}

	/** Pictures that can't be see-through (items, the figure) are left out of a part that hardly shows. */
	public static boolean skipsSolid() {
		return drawing && alpha < 0.3f;
	}

	/** Before a sprite: most of what is drawn between two of them leaves see-through drawing switched off. */
	static void blend() {
		if (drawing) {
			RenderSystem.enableBlend();
		}
	}

	private static float clamp(float t) {
		return Mth.clamp(t, 0f, 1f);
	}

	private static float ease(float t) {
		return 1f - (float) Math.pow(1f - clamp(t), 3.2);
	}

	/** Slow at both ends. */
	private static float smooth(float t) {
		t = clamp(t);
		return t * t * (3f - 2f * t);
	}

	/** Fast in, a little past its place, and back. */
	private static float back(float t) {
		float u = clamp(t) - 1f;
		return 1f + 2.2f * u * u * u + 1.2f * u * u;
	}

	/** How far the visor's rim has grown out from the middle, 0..1. */
	public static float rim() {
		return drawing ? ease((now - RIM) / RIM_FOR) : 1f;
	}

	/** How strongly the visor's rim shows {@code t} (0..1) out from the middle: it grows with a soft end. */
	static float rimAt(float t) {
		return drawing ? clamp((rim() * 1.2f - t) / 0.2f) : 1f;
	}

	// ------------------------------------------------------------------ the HUD's own parts

	/** How full a bar of the part being drawn is, of what it will show. */
	public static float fill() {
		return drawing ? fill : 1f;
	}

	/** The numbers in {@code value} on their way up with {@link #fill}. */
	public static String count(String value) {
		if (!drawing || fill >= 1f || value == null) {
			return value;
		}
		return NUMBER.matcher(value).replaceAll(m -> m.group().length() > 9 ? m.group() : String.valueOf(Math.round(Integer.parseInt(m.group()) * fill)));
	}

	private static final java.util.regex.Pattern NUMBER = java.util.regex.Pattern.compile("\\d+");

	/** Draws {@code draw}, whose place is the box, as part {@code i} of its kind. {@code atOnce}: a warning, never held back. */
	public static void piece(GuiGraphics g, Piece kind, int i, float x, float y, float w, float h, boolean atOnce, Runnable draw) {
		if (!drawing || atOnce) {
			draw.run();
			return;
		}
		float u = (now - kind.start - Math.min(i, 5) * kind.next) / kind.lasts;
		if (u >= 1f) {
			draw.run();
			return;
		}
		if (u <= 0f) {
			show(g, 0f, draw); // unseen, but it still takes its place in the layout
			return;
		}
		float e = ease(u), hx = x + w / 2f, hy = y + h / 2f;
		g.pose().pushPose();
		try {
			switch (kind.way) {
				case TURN -> {
					about(g, hx, hy, 1f + 2.4f * (1f - e), 130f * (1f - e));
					show(g, e, draw);
				}
				case SPREAD -> {
					g.pose().translate(0f, -7f * (1f - e), 0f);
					float half = g.guiWidth() / 2f * e;
					cut(g, hx - half, 0f, hx + half, y + h + 10f, () -> show(g, Math.min(1f, u * 3f), draw));
				}
				case RISE -> {
					rise = e;
					show(g, Math.min(1f, u * 4f), draw);
				}
				case WIPE -> {
					fill = smooth((u - 0.1f) / 0.9f);
					cut(g, x - 4f, y - 4f, x - 4f + (w + 8f) * e, y + h + 3f, () -> show(g, Math.min(1f, 0.3f + u * 2f), draw));
				}
				case POP -> {
					float b = back(u);
					g.flush();
					IronManGui.sector(IronManGui.guiBuffer(g), g.pose().last().pose(), hx, hy, 12.5f, 13.5f, -Math.PI / 2, -Math.PI / 2 + Math.PI * 2 * Math.max(0.02f, clamp(u * 1.7f)),
							IronManGui.alpha(tint, 0.9f * (1f - u * u)));
					g.flush();
					g.pose().translate(0f, 15f * (1f - b), 0f);
					about(g, hx, hy, 0.25f + 0.75f * b, 0f);
					show(g, Math.min(1f, u * 3f), draw);
				}
				case SLIDE -> {
					g.pose().translate(16f * (1f - e), 0f, 0f);
					show(g, e, draw);
				}
			}
		} finally {
			g.pose().popPose();
			fill = rise = 1f;
		}
	}

	/** Inside a part that builds up from the floor: {@code draw}, as far up the box as it has come. */
	public static void rising(GuiGraphics g, int x, int y, int w, int h, Runnable draw) {
		if (!drawing || rise >= 1f) {
			draw.run();
		} else {
			cut(g, x, y + h * (1f - rise), x + w, y + h, draw);
		}
	}

	private static void about(GuiGraphics g, float x, float y, float size, float turn) {
		g.pose().translate(x, y, 0f);
		g.pose().mulPose(Axis.ZP.rotationDegrees(turn));
		g.pose().scale(size, size, 1f);
		g.pose().translate(-x, -y, 0f);
	}

	private static void cut(GuiGraphics g, float x0, float y0, float x1, float y1, Runnable draw) {
		g.flush();
		g.enableScissor(Mth.floor(x0), Mth.floor(y0), Math.max(Mth.floor(x0), Math.round(x1)), Math.max(Mth.floor(y0), Mth.ceil(y1)));
		try {
			draw.run();
			g.flush();
		} finally {
			g.disableScissor();
		}
	}

	/** A part that stays where it is and only fades in, from {@code start} over {@code lasts} seconds. */
	public static void fade(GuiGraphics g, float start, float lasts, Runnable draw) {
		if (!drawing || now >= start + lasts) {
			draw.run();
		} else if (now > start) {
			show(g, (now - start) / lasts, draw);
		}
	}

	private static void show(GuiGraphics g, float a, Runnable draw) {
		g.flush();
		alpha = a;
		RenderSystem.enableBlend();
		RenderSystem.setShaderColor(1f, 1f, 1f, a);
		try {
			draw.run();
			g.flush();
		} finally {
			RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
			alpha = 1f;
		}
	}

	// ------------------------------------------------------------------ only there while it starts: the eyes

	/**
	 * From inside: black, a line in the shape of the eye openings draws itself from the nose outwards, then grows past the face with the view
	 * inside it. The view starts a little dark, as the display's light needs it, and is clear again before the last parts are in.
	 */
	static void lids(GuiGraphics g, int light) {
		tint = light;
		if (!drawing || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
			return;
		}
		int sw = g.guiWidth(), sh = g.guiHeight();
		float dim = 0.55f * (1f - smooth((now - 1.5f) / 0.9f));
		if (dim > 0.01f) {
			g.fill(0, 0, sw, sh, (int) (255 * dim) << 24 | 0x020A18);
		}
		if (now >= OPENS + OPEN_FOR) {
			return;
		}
		g.flush();
		float p = clamp((now - OPENS) / OPEN_FOR), grow = p * p, cx = sw / 2f, cy = sh / 2f;
		float wide = sw * 0.27f * (float) Math.pow(7f, grow), high = sh * 0.085f * (float) Math.pow(24f, grow);
		float drawn = smooth((now - DARK) / OUTLINE_FOR), shown = clamp(now / DARK);
		int black = (int) (255 * shown) << 24 | 0x030509;
		int inside = (int) (255 * shown * (1f - smooth(p / 0.35f))) << 24 | 0x030509;
		int line = IronManGui.alpha(light, 0.95f * (1f - p * p * p)), glow = IronManGui.alpha(light, 0.22f * drawn * (1f - p));
		float thick = Math.max(1f, sh / 240f) * (1f + 3f * grow);
		VertexConsumer vc = IronManGui.guiBuffer(g);
		Matrix4f m = g.pose().last().pose();
		int steps = 40;
		for (int side = -1; side <= 1; side += 2) {
			float px = cx, pt = cy - lobe(0f) * high, pb = cy + lobe(0f) * high * 0.9f;
			for (int i = 1; i <= steps; i++) {
				float s = Mth.sin(i / (float) steps * Mth.HALF_PI), x = cx + side * s * wide, tilt = s * s * high * 0.45f;
				float t = cy - lobe(s) * high - tilt, b = cy + lobe(s) * high * 0.9f - tilt;
				quad(vc, m, px, -1f, x, -1f, x, Math.max(-1f, t), px, Math.max(-1f, pt), black);
				quad(vc, m, px, Math.min(sh + 1f, pb), x, Math.min(sh + 1f, b), x, sh + 1f, px, sh + 1f, black);
				if (p < 0.35f) {
					quad(vc, m, px, pt, x, t, x, b, px, pb, inside);
				}
				if (i <= steps * drawn) {
					quad(vc, m, px, pt, x, t, x, b, px, pb, glow);
					line(vc, m, px, pt, x, t, thick, line);
					line(vc, m, px, pb, x, b, thick, line);
				}
				px = x;
				pt = t;
				pb = b;
			}
			float edge = side < 0 ? 0f : sw;
			if (side < 0 ? px > 0f : px < sw) {
				quad(vc, m, px, -1f, edge, -1f, edge, sh + 1f, px, sh + 1f, black);
			}
		}
		g.flush();
	}

	/** Half the height of an eye opening, from the nose (0) to its outer end (1). */
	private static float lobe(float s) {
		float body = 0.3f + 0.7f * smooth(s / 0.5f), end = s < 0.8f ? 1f : (float) Math.sqrt(Math.max(0f, 1f - (s - 0.8f) * (s - 0.8f) / 0.04f));
		return body * end;
	}

	// ------------------------------------------------------------------ ... the rings and the scales

	/** Everything round the middle and at the sides. {@code plain}: the Mark I, rings only. */
	static void stage(GuiGraphics g, Player p, int light, boolean plain) {
		if (!drawing || now < RINGS) {
			return;
		}
		g.flush();
		rings(g, light, plain);
		if (!plain) {
			scales(g, p, light);
		}
		g.flush();
	}

	/** The dial: each ring comes from beside the eye, larger than the screen, and shrinks into its place turning; at the end all fold into the reticle. */
	private static void rings(GuiGraphics g, int light, boolean plain) {
		float fold = smooth((now - FOLD) / FOLD_FOR);
		if (fold >= 1f) {
			return;
		}
		VertexConsumer vc = IronManGui.guiBuffer(g);
		Matrix4f m = g.pose().last().pose();
		float cx = g.guiWidth() / 2f, cy = g.guiHeight() / 2f, unit = Math.min(g.guiWidth(), g.guiHeight()) / 240f * (1f - 0.68f * fold), a = 1f - fold * fold;
		float spin = now * 0.7f + fold * 2f;
		for (int q = 2; q >= 0; q--) { // (q: where it was a moment ago, fainter)
			float ghost = q == 0 ? 1f : 0.28f / q, back = q * 0.035f;
			// the inner ring with its four marks
			float t = (now - back - 0.78f) / 0.65f;
			if (t > 0f && (q == 0 || t < 1f)) {
				float e = back(t), r = unit * (float) Math.pow(7f, 1f - e), c = a * ghost * clamp(t * 5f);
				ring(vc, m, cx, cy, 17f * r, 0.9f * unit, 0f, Mth.TWO_PI, IronManGui.alpha(light, 0.8f * c));
				for (int i = 0; i < 4; i++) {
					ring(vc, m, cx, cy, 13f * r, 2.4f * unit, i * Mth.HALF_PI - 0.09f + (1f - e) * 2f, 0.18f, IronManGui.alpha(0xFFFFFFFF, 0.9f * c));
				}
			}
			// six heavy pieces, one after another, against the clock
			for (int i = 0; i < 6; i++) {
				t = (now - back - RINGS - i * 0.05f) / 0.65f;
				if (t > 0f && (q == 0 || t < 1f)) {
					float e = back(t), r = unit * (float) Math.pow(8f, 1f - e), c = a * ghost * clamp(t * 5f);
					if (i % 3 == 0 && q == 0) { // its light round it
						ring(vc, m, cx, cy, 30f * r, 11f * unit * (1f + 2f * (1f - e)), i * Mth.TWO_PI / 6f - spin - (1f - e) * 2.6f - 0.06f, 0.92f, IronManGui.alpha(light, 0.18f * c));
					}
					ring(vc, m, cx, cy, (i % 3 == 0 ? 30f : 31f) * r, (i % 3 == 0 ? 5f : 2.2f) * unit * (1f + 2f * (1f - e)), i * Mth.TWO_PI / 6f - spin - (1f - e) * 2.6f, 0.8f,
							IronManGui.alpha(light, (i % 3 == 0 ? 0.85f : 0.6f) * c));
				}
			}
			// the large arc: a heavy piece pulling a thin line round
			t = (now - back - 1.05f) / 0.8f;
			if (t > 0f && (q == 0 || t < 1f)) {
				float e = back(t), r = unit * (float) Math.pow(3f, 1f - e), at = -0.9f - (1f - e) * 4.2f + spin * 0.6f, c = a * ghost * clamp(t * 5f);
				if (q == 0) {
					ring(vc, m, cx, cy, 49f * r, 12f * unit, at - 0.04f, 1.23f, IronManGui.alpha(light, 0.18f * c));
				}
				ring(vc, m, cx, cy, 49f * r, 5f * unit, at, 1.15f, IronManGui.alpha(light, 0.8f * c));
				ring(vc, m, cx, cy, 49f * r, 1f * unit, at - 3.4f * e * (1f - fold), 3.4f * e * (1f - fold), IronManGui.alpha(light, 0.6f * c));
			}
		}
		// the fine scale between them, drawn round
		int marks = (int) (60 * smooth((now - 0.95f) / 0.55f));
		for (int i = 0; i < marks; i++) {
			boolean fifth = i % 5 == 0;
			ring(vc, m, cx, cy, 23.5f * unit, (fifth ? 4f : 2f) * unit, i * Mth.TWO_PI / 60f - Mth.HALF_PI + spin * 0.35f, 0.028f, IronManGui.alpha(light, (fifth ? 0.9f : 0.5f) * a));
		}
		// how far it is, on a line out of the dial
		float out = ease((now - 1.1f) / 0.35f);
		if (!plain && out > 0f && a > 0.15f) {
			float lx = cx + 40f * unit, ly = cy + 40f * unit, ex = lx + 10f * unit * out, ey = ly + 10f * unit * out;
			line(vc, m, lx, ly, ex, ey, Math.max(0.7f, unit * 0.7f), IronManGui.alpha(light, 0.7f * a));
			line(vc, m, ex, ey, ex + 26f * unit * out, ey, Math.max(0.7f, unit * 0.7f), IronManGui.alpha(light, 0.7f * a));
			if (out >= 1f) {
				g.drawString(Minecraft.getInstance().font, Math.round(100 * smooth((now - 1.2f) / 1.1f)) + "%", Math.round(ex + 3), Math.round(ey - 10), IronManGui.alpha(light, a), true);
			}
		}
	}

	/** Two upright scales: marks tick out from the middle up and down, a pointer runs to its place, and they go again the other way round. */
	private static void scales(GuiGraphics g, Player p, int light) {
		int sw = g.guiWidth(), sh = g.guiHeight();
		if (now < SCALES) {
			return;
		}
		float top = sh * 0.42f, step = sh * 0.38f / 20f, in = Math.max(14f, sw * 0.045f);
		VertexConsumer vc = IronManGui.guiBuffer(g);
		Matrix4f m = g.pose().last().pose();
		double gs = Minecraft.getInstance().getWindow().getGuiScale();
		float small = (float) (Math.ceil(gs / 2) / gs); // whole screen pixels, or the numbers are mush
		for (int side = -1; side <= 1; side += 2) {
			float x = side < 0 ? in : sw - in;
			for (int i = 0; i <= 20; i++) {
				int off = Math.abs(i - 10);
				float on = back((now - SCALES - off * 0.03f) / 0.22f) * (now > SCALES + off * 0.03f ? 1f : 0f), away = ease((now - SCALES_OFF - (10 - off) * 0.02f) / 0.25f);
				float len = (i % 5 == 0 ? 9f : 4.5f) * on * (1f - away), y = top + i * step;
				if (len < 0.3f) {
					continue;
				}
				int c = IronManGui.alpha(i % 5 == 0 ? 0xFFFFFFFF : light, (i % 5 == 0 ? 0.85f : 0.65f) * (1f - away));
				quad(vc, m, x, y, x - side * len, y, x - side * len, y + 1f, x, y + 1f, c);
			}
			float there = smooth((now - SCALES - 0.15f) / 0.9f), fade = clamp((now - SCALES) / 0.2f) * (1f - clamp((now - SCALES_OFF) / 0.25f));
			float y = top + step * (side < 0 ? 20f - 10f * there : 10f * there) + 0.5f, px = x + side * 3f;
			quad(vc, m, px, y, px + side * 5f, y - 3f, px + side * 5f, y + 3f, px, y, IronManGui.alpha(light, 0.9f * fade));
			if (fade > 0.15f) {
				for (int i = 0; i <= 20; i += 5) {
					if (now < SCALES + Math.abs(i - 10) * 0.03f + 0.15f || i == 10) {
						continue;
					}
					String s = String.valueOf(side < 0 ? Mth.floor(p.getY()) + (10 - i) * 5 : (10 - i) * 9);
					g.pose().pushPose();
					g.pose().translate(side < 0 ? x + 12f : x - 12f - Minecraft.getInstance().font.width(s) * small, top + i * step - 3.5f * small, 0f);
					g.pose().scale(small, small, 1f);
					g.drawString(Minecraft.getInstance().font, s, 0, 0, IronManGui.alpha(light, 0.8f * fade), true);
					g.pose().popPose();
					vc = IronManGui.guiBuffer(g);
				}
			}
		}
	}

	// ------------------------------------------------------------------ ... and the frames

	/**
	 * The empty frame of a part, number {@code i}: it swings in from close to the face to the box, seen in perspective, goes a little too far and
	 * settles, and its lines calm down to {@link #BORDERS} once the part is in it. {@code wash} is the part's own backing while it starts up.
	 */
	static void panel(GuiGraphics g, int i, int x, int y, int w, int h, int accent, int wash) {
		if (!drawing) {
			if (BORDERS > 0f) {
				g.flush();
				frame(g, IronManGui.guiBuffer(g), g.pose().last().pose(), x, y, w, h, 0f, BORDERS, accent, 0, 0f, true);
				g.flush();
			}
			return;
		}
		float u = (now - PANELS - i * PANEL_NEXT) / PANEL_FOR;
		if (u <= 0f) {
			return;
		}
		g.flush();
		float a = Mth.lerp(smooth((u - 1.6f) / 0.6f), 1f, BORDERS);
		if (u >= 1f && wash != 0) {
			g.fill(x, y, x + w, y + h, wash);
		}
		VertexConsumer vc = IronManGui.guiBuffer(g);
		Matrix4f m = g.pose().last().pose();
		for (int q = u < 1f ? 3 : 0; q >= 0 && a > 0.01f; q--) {
			float v = u - q * 0.07f;
			if (v > 0f) {
				frame(g, vc, m, x, y, w, h, 1f - back(v), (q == 0 ? 1f : 0.22f / q) * a * clamp(v * 2.5f), accent, q == 0 && u < 1f ? wash : 0, clamp((1.35f - u) / 0.3f), q == 0);
			}
		}
		g.flush();
	}

	private static void frame(GuiGraphics g, VertexConsumer vc, Matrix4f m, int x0, int y0, int w0, int h0, float k, float a, int accent, int wash, float blank, boolean whole) {
		float x = x0 + 0.5f, y = y0 + 0.5f, w = w0 - 1f, h = h0 - 1f; // the line's middle: it lies just inside the box
		float cx = g.guiWidth() / 2f, cy = g.guiHeight() / 2f, hx = x + w / 2f, hy = y + h / 2f;
		float near = (float) Math.pow(3.2f, k), out = 1f - (k < 0f ? 0.3f : 0.9f) * k, yaw = (hx < cx ? -1f : 1f) * 1.25f * k;
		float[] at = { cx + (hx - cx) * out, cy + (hy - cy) * out, near, Mth.cos(yaw), Mth.sin(yaw), g.guiWidth() * 0.7f, w / 2f, h / 2f };
		float[] c = new float[8];
		for (int i = 0; i < 4; i++) {
			spot(at, i == 0 || i == 3 ? -1f : 1f, i < 2 ? -1f : 1f, c, i * 2);
		}
		if (wash != 0) {
			quad(vc, m, c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7], IronManGui.alpha(wash, a));
		}
		float thick = Math.min(2f, 0.5f + 0.5f * near);
		for (int i = 0; i < 4; i++) {
			int n = (i + 1) % 4 * 2, o = i * 2;
			float dx = c[n] - c[o], dy = c[n + 1] - c[o + 1];
			line(vc, m, c[o], c[o + 1], c[n], c[n + 1], thick, IronManGui.alpha(accent, 0.45f * a));
			if (whole) { // heavier corners
				line(vc, m, c[o], c[o + 1], c[o] + dx * 0.16f, c[o + 1] + dy * 0.16f, thick * 1.8f, IronManGui.alpha(accent, 0.95f * a));
				line(vc, m, c[n], c[n + 1], c[n] - dx * 0.16f, c[n + 1] - dy * 0.16f, thick * 1.8f, IronManGui.alpha(accent, 0.95f * a));
			}
		}
		if (whole && blank > 0f) { // nothing in it yet: a few empty lines
			float[] l = new float[4];
			for (int i = 0; i < 4; i++) {
				float down = -0.6f + i * 0.4f;
				spot(at, -0.8f, down, l, 0);
				spot(at, i % 2 == 0 ? 0.55f : 0.1f, down, l, 2);
				line(vc, m, l[0], l[1], l[2], l[3], thick, IronManGui.alpha(accent, 0.3f * a * blank));
			}
		}
	}

	/** Where a point of a frame (-1..1 across and down) is on the screen. */
	private static void spot(float[] at, float across, float down, float[] out, int i) {
		float dx = across * at[6], s = at[2] * at[5] / Math.max(at[5] * 0.3f, at[5] - dx * at[4] * at[2]);
		out[i] = at[0] + dx * at[3] * s;
		out[i + 1] = at[1] + down * at[7] * s;
	}

	// ------------------------------------------------------------------ shapes

	/** A piece of a ring, {@code thick} wide about radius {@code r}, {@code span} radians on from {@code from}. */
	private static void ring(VertexConsumer vc, Matrix4f m, float cx, float cy, float r, float thick, float from, float span, int c) {
		if (span > 0.001f && c >>> 24 > 2) {
			IronManGui.sector(vc, m, cx, cy, Math.max(0f, r - thick / 2f), r + thick / 2f, from, from + span, c);
		}
	}

	private static void line(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float thick, int c) {
		float dx = x1 - x0, dy = y1 - y0, len = Mth.sqrt(dx * dx + dy * dy);
		if (len > 0.001f) {
			float nx = -dy / len * thick / 2f, ny = dx / len * thick / 2f;
			quad(vc, m, x0 + nx, y0 + ny, x1 + nx, y1 + ny, x1 - nx, y1 - ny, x0 - nx, y0 - ny, c);
		}
	}

	/** Four corners in order, either way round (the game leaves out the ones that face away). */
	private static void quad(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int c) {
		if (c >>> 24 <= 2) {
			return;
		}
		boolean turn = (x2 - x0) * (y3 - y1) - (x3 - x1) * (y2 - y0) > 0f;
		vc.addVertex(m, x0, y0, 0f).setColor(c);
		vc.addVertex(m, turn ? x3 : x1, turn ? y3 : y1, 0f).setColor(c);
		vc.addVertex(m, x2, y2, 0f).setColor(c);
		vc.addVertex(m, turn ? x1 : x3, turn ? y1 : y3, 0f).setColor(c);
	}
}
