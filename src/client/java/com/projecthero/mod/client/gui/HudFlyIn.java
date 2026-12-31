package com.projecthero.mod.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.ironman.IronManAssemblyClient;
import com.projecthero.mod.client.ironman.IronManFoldingHelmetClient;
import com.projecthero.mod.client.ironman.IronManSentryClient;
import com.projecthero.mod.client.ironman.MicroRepeaterClient;
import com.projecthero.mod.client.ironman.extremis.ExtremisSuitUp;
import com.projecthero.mod.client.ironman.hulkbuster1.WorkshopView;
import com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterBuildView;
import com.projecthero.mod.client.ironman.nano.NanoView;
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

/**
 * v0.18.11 (user: "when suiting up into an iron man suit can you make the HUD fly onto the screen like piece by piece or menu by menu like
 * in the reference video"): the helmet's display starting up, once, when a suit-up ends and the helmet lights up.
 *
 * <p>The eyes light and the view opens ({@link #lids}), curved lines slide in from both sides ({@link #lines}), the visor's rim grows out
 * ({@link #rim}), then every part of the HUD flies from near the wearer's face to its place, one after another. It is one wrapper round the
 * HUD's own drawing: {@link #piece} moves, turns, shrinks and fades whatever its runnable draws, and just runs it at any other time. Nothing
 * waits for it: all keys work from the first moment.
 *
 * <p>When: {@link #sense} arms it while no helmet is on (or a suit-up still has it dark, or another Mark's comes on), {@link #tick} starts it
 * when the helmet is shut and lit. H, a relog, a respawn and a change of dimension never do.
 */
public final class HudFlyIn {
	/** The parts, in the order they come: when (s), how long, from where (off the middle of the screen), how large, how far turned (degrees). */
	public enum Piece {
		RETICLE(1.0f, 0.7f, 0, 0, 8f, 150f, true),
		COMPASS(1.45f, 0.55f, 0, -20, 5f, 0f, true),
		DOLL(1.75f, 0.6f, -70, 0, 5f, -14f, true),
		ROW(2.0f, 0.5f, -20, -10, 4.5f, 7f, true),
		PARTS(2.25f, 0.5f, -30, 30, 4.5f, -6f, true),
		NOTES(2.3f, 0.5f, -10, 40, 4.5f, 5f, true),
		PILL(2.4f, 0.45f, -30, 45, 4.5f, -6f, true),
		SIDE(2.4f, 0.5f, 60, -30, 4.5f, 7f, false),
		KEY(2.45f, 0.5f, 30, 60, 5f, 12f, true),
		METER(2.7f, 0.5f, 50, 40, 4.5f, -6f, false),
		CARD(2.6f, 0.5f, 40, 0, 4f, 6f, false);

		final float start, lasts, fromX, fromY, size, turn;
		final boolean trail;

		Piece(float start, float lasts, float fromX, float fromY, float size, float turn, boolean trail) {
			this.start = start;
			this.lasts = lasts;
			this.fromX = fromX;
			this.fromY = fromY;
			this.size = size;
			this.turn = turn;
			this.trail = trail;
		}
	}

	private static final float OPENS = 0.45f, OPEN_FOR = 0.5f, EYES_FOR = 0.3f, RIM = 0.75f, RIM_FOR = 0.6f, LINES = 0.7f, LINES_FOR = 0.45f, END = 3.55f;
	private static final int COPIES = 5;
	/** A new body in the world (login, respawn, another dimension): what it wears by then was on already. */
	private static final int SETTLE = 40;
	/** At most this long the HUD waits for a helmet to shut. */
	private static final int WAIT = 80;
	/** This long after a Hulkbuster came off, the suit under it is no new one. */
	private static final int UNDER = 60;

	private static LocalPlayer who;
	private static String suit;
	private static boolean armed, film;
	private static int settle, waited, under;
	/** Ticks since it started, or -1. */
	private static int age = -1;
	private static float from;

	/** Set only while {@code IronManHud} draws. */
	private static boolean drawing;
	private static float now = END;
	private static float alpha = 1f;
	private static boolean copy;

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
		}
		if (p == null) {
			return;
		}
		String id = helmet(p);
		if (id == null) {
			armed = settle <= 0;
			film = false;
			age = -1;
		} else if (dark(p)) {
			armed = true;
			film = StarkGantryFloorBlockEntity.visorDark(p);
			age = -1;
		} else if (!id.equals(suit) && settle <= 0) {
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
		if (age >= 0 && (++age) / 20f + from > END) {
			age = -1;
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
		if (!armed || suit == null || dark(p)) {
			waited = 0;
			return;
		}
		if (mc.screen instanceof AbstractContainerScreen<?>) {
			return; // put on by hand: once the inventory is shut
		}
		boolean open = p.getAttachedOrElse(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		boolean shut = !open && IronManFoldingHelmetClient.sealed(p) && IronManAssemblyClient.lift(p, 1f) <= 0.02f && !MicroRepeaterClient.calling(p)
				&& IronManSentryClient.stepping(p) == null && !IronManSuitFx.of(p).building(0, p.level().getGameTime());
		if (shut || ++waited > WAIT) {
			armed = false;
			waited = 0;
			if (!open) {
				age = 0;
				from = film ? EYES_FOR : 0f; // the film's own faceplate has shut over the eyes already
			}
			film = false;
		}
	}

	/** The helmet is on but has not lit up yet: no HUD. */
	public static boolean waiting(LocalPlayer p) {
		sense(p);
		return armed && suit != null;
	}

	/** Off at once (a suit with nothing left, a stripped display). */
	public static void stop() {
		age = -1;
	}

	/** Seconds since the eyes lit, or a large number while nothing plays. */
	public static float time() {
		return age < 0 ? Float.MAX_VALUE : from + (age + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)) / 20f;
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
		alpha = 1f;
		copy = false;
	}

	/** Is it playing, in the HUD being drawn right now? */
	public static boolean on() {
		return drawing;
	}

	/** How strongly the part being drawn shows (1 at any other time): for whoever sets the draw colour. */
	public static float alpha() {
		return drawing ? alpha : 1f;
	}

	/** Pictures that can't be see-through (items, the figure) are left out of the trail and of a part that hardly shows. */
	public static boolean skipsSolid() {
		return drawing && (copy || alpha < 0.3f);
	}

	/** Before a sprite: most of what is drawn between two of them leaves see-through drawing switched off. */
	static void blend() {
		if (drawing) {
			RenderSystem.enableBlend();
		}
	}

	private static float ease(float t) {
		return 1f - (float) Math.pow(1f - Mth.clamp(t, 0f, 1f), 3.2);
	}

	/** How far the visor's rim has grown out from the middle, 0..1. */
	public static float rim() {
		return drawing ? ease((now - RIM) / RIM_FOR) : 1f;
	}

	/** Draws {@code draw}, whose place is the box, as part {@code i} of its kind. {@code atOnce}: a warning, never held back. */
	public static void piece(GuiGraphics g, Piece kind, int i, float x, float y, float w, float h, boolean atOnce, Runnable draw) {
		if (!drawing || atOnce) {
			draw.run();
			return;
		}
		float u = (now - kind.start - Math.min(i, 5) * (kind == Piece.ROW ? 0.12f : kind == Piece.KEY ? 0.1f : 0.06f)) / kind.lasts;
		if (u >= 1f) {
			draw.run();
			return;
		}
		if (u <= 0f) {
			show(g, 0f, draw); // unseen, but it still takes its place in the layout
			return;
		}
		boolean odd = i % 2 != 0;
		float hx = x + w / 2f, hy = y + h / 2f;
		float fx = g.guiWidth() / 2f + kind.fromX + (kind == Piece.KEY ? i * 10 : odd ? -kind.fromX * 1.5f : 0), fy = g.guiHeight() / 2f + kind.fromY + (odd && kind == Piece.ROW ? 20 : 0);
		for (int q = kind.trail ? COPIES - 1 : 0; q >= 0; q--) {
			float e = ease(u - q * 0.055f);
			if (q > 0 && e <= 0f) {
				continue;
			}
			float k = 1f - e, size = (float) Math.pow(kind.size, k);
			g.pose().pushPose();
			g.pose().translate(hx + (fx - hx) * k, hy + (fy - hy) * k + Mth.sin(e * Mth.PI) * 14f * k, 0f);
			g.pose().mulPose(Axis.ZP.rotationDegrees((odd ? -kind.turn : kind.turn) * k));
			g.pose().scale(size, size, 1f);
			g.pose().translate(-hx, -hy, 0f);
			copy = q > 0;
			show(g, (q == 0 ? 1f : 0.2f * (1f - q / 6f)) * Math.min(1f, 0.15f + e * 1.1f), draw);
			copy = false;
			g.pose().popPose();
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

	/** From inside: black, the two eyes light, then the view opens out of them. */
	static void lids(GuiGraphics g, int light) {
		if (!drawing || now >= OPENS + OPEN_FOR || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
			return;
		}
		int sw = g.guiWidth(), sh = g.guiHeight();
		float k = sw / 427f, cx = sw / 2f, cy = sh / 2f, open = ease((now - OPENS) / OPEN_FOR), lit = Mth.clamp(now / EYES_FOR, 0f, 1f);
		int black = (int) (255 * Mth.clamp(now / 0.08f, 0f, 1f)) << 24 | 0x030509;
		int hh = Math.max(3, Math.round(4.4f * k + open * (cy + 4)));
		int half = Math.round((34 * k + open * sw) * lit), off = Math.round(58 * k * (1f - open));
		int top = Math.max(0, Math.round(cy) - hh), bottom = Math.min(sh, Math.round(cy) + hh), mid = Math.round(cx);
		g.fill(0, 0, sw, top, black);
		g.fill(0, bottom, sw, sh, black);
		int l0 = Math.max(0, mid - off - half), l1 = mid - off + half, r0 = mid + off - half, r1 = Math.min(sw, mid + off + half);
		g.fill(0, top, l0, bottom, black);
		if (l1 < r0) {
			g.fill(l1, top, r0, bottom, black);
		}
		g.fill(r1, top, sw, bottom, black);
		if (open <= 0.3f) {
			int c = IronManGui.alpha(light, 0.55f * (1f - open / 0.3f));
			g.fill(l0, top, Math.min(l1, mid), bottom, c);
			g.fill(Math.max(r0, mid), top, r1, bottom, c);
		}
	}

	/** Three curved lines sliding over the eyes from both sides. */
	static void lines(GuiGraphics g, int light) {
		float w = (now - LINES) / LINES_FOR;
		if (!drawing || w <= 0f || w >= 1f) {
			return;
		}
		float cx = g.guiWidth() / 2f, cy = g.guiHeight() / 2f;
		for (int i = 0; i < 3; i++) {
			for (int x = 0; x < g.guiWidth(); x += 2) {
				float d = Math.abs(x + 1 - cx) / cx, a = 0.5f * (1f - Math.abs(d - (1f - w)) * 3.2f);
				if (a > 0.02f) {
					int y = Math.round(cy - 10 + i * 9 + 14 * d * d * (i - 1));
					g.fill(x, y, x + 2, y + 1, IronManGui.alpha(light, a));
				}
			}
		}
	}
}
