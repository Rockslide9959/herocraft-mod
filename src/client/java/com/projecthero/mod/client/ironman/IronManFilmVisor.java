package com.projecthero.mod.client.ironman;

import com.projecthero.mod.client.gui.HudFlyIn;
import com.projecthero.mod.ironman.suit.AttacheFilm;
import com.projecthero.mod.ironman.suit.IronManSuitFx;
import com.projecthero.mod.ironman.suit.PortableForm;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/**
 * v0.18.11: a suit-up seen from inside the helmet. The helmet's sides close in at the edges of the view, the faceplate comes
 * down over it, it is dark for a moment, and the suit's display wakes up line by line. Also how far the eyes lean with the body
 * ({@link #lean}, {@code mixin.IronManFilmCameraMixin}): bending to the attache takes the view down with him.
 */
public final class IronManFilmVisor {
	private IronManFilmVisor() {
	}

	/**
	 * What the helmet is doing round the eyes.
	 *
	 * @param sides how far its sides have closed in (0..1)
	 * @param plate how far down the faceplate is (0..1)
	 * @param wake  ticks since the faceplate shut, or a negative number
	 */
	public record Helmet(float sides, float plate, float wake) {
	}

	public static void initialize() {
		HudRenderCallback.EVENT.register(IronManFilmVisor::render);
	}

	private static Helmet helmet(LocalPlayer p, float partial) {
		Helmet g = IronManGantryPlates.helmet(p, partial);
		if (g == null) {
			g = IronManWalkOff.helmet(p, partial);
		}
		if (g != null) {
			return g;
		}
		PortableForm form = IronManSuitFx.of(p).portable() ? IronManPortableClient.form(p) : null;
		float frame = IronManPortableClient.frame(p, partial);
		if (form == null || !AttachePlates.film(form) || Float.isNaN(frame)) {
			return null;
		}
		boolean up = AttachePlates.up(form);
		float age = AttachePlates.age(form, frame);
		if (up) {
			return new Helmet(AttacheFilm.smooth((age - AttacheFilm.UP_HELMET - 2) / 7f), AttacheFilm.face(true, age), age - AttacheFilm.UP_SEAL);
		}
		return new Helmet(1f - AttacheFilm.smooth((age - AttacheFilm.DOWN_HELMET) / 7f), AttacheFilm.face(false, age), -1f);
	}

	/** {forward (blocks), down (blocks), pitch down (degrees)} the eyes move with the body right now, or null. */
	public static float[] lean(LocalPlayer p, float partial) {
		if (!IronManSuitFx.of(p).portable()) {
			return null;
		}
		PortableForm form = IronManPortableClient.form(p);
		// NaN on the clock's very last frame (a NaN camera hangs the game in the frustum setup)
		float frame = IronManPortableClient.frame(p, partial);
		if (form == null || !AttachePlates.film(form) || Float.isNaN(frame)) {
			return null;
		}
		boolean up = AttachePlates.up(form);
		float age = AttachePlates.age(form, frame);
		float b = AttacheFilm.bend(up, age);
		float px = 0.9375f / 16f;
		// where he looks: at the case on the floor, then up again as the suit closes
		float look = up ? 34f * AttacheFilm.smooth(age / 6f) * (1f - AttacheFilm.smooth((age - AttacheFilm.UP_CLAMP - 2) / 10f))
				: 34f * AttacheFilm.smooth((age - AttacheFilm.DOWN_PULL) / 6f) * (1f - AttacheFilm.smooth((age - AttacheFilm.DOWN_PICK) / 8f));
		look += 26f * armsUp(up, age);
		return new float[] { 12f * Mth.sin(b) * px, 12f * (1f - Mth.cos(b)) * px, look };
	}

	/** First person only: how far (0..1) he holds his arms up in front of him to watch the plates run down (or off) them. */
	static float armsUp(boolean up, float age) {
		return up ? AttacheFilm.smooth((age - AttacheFilm.UP_CLAMP - 1) / 5f) * (1f - AttacheFilm.smooth((age - AttacheFilm.UP_HELMET - 1) / 5f))
				: AttacheFilm.smooth((age - AttacheFilm.DOWN_PLATES + 3) / 5f) * (1f - AttacheFilm.smooth((age - AttacheFilm.DOWN_SHOULDERS - 3) / 4f));
	}

	private static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || !mc.options.getCameraType().isFirstPerson() || mc.getCameraEntity() != p) {
			return;
		}
		Helmet h = helmet(p, delta.getGameTimeDeltaPartialTick(false));
		if (h == null) {
			return;
		}
		int w = g.guiWidth(), ht = g.guiHeight();
		// the sides: dark cheek plates sliding in, gone once the display is on
		float shown = h.wake() > 2f ? Math.max(0f, 1f - (h.wake() - 2f) / 3f) : 1f;
		if (h.sides() > 0.01f && shown > 0.01f) {
			int in = Math.round(w * 0.13f * h.sides() * shown);
			for (int i = 0; i < 4; i++) {
				int x = in - i * in / 4, a = 0x60 + i * 0x28;
				g.fill(0, 0, x, ht, a << 24 | 0x0B0D11);
				g.fill(w - x, 0, w, ht, a << 24 | 0x0B0D11);
			}
			g.fill(in - 1, 0, in, ht, 0xFF5A606C);
			g.fill(w - in, 0, w - in + 1, ht, 0xFF5A606C);
		}
		// the faceplate comes down over the eyes, and stays black until the HUD's own start-up (HudFlyIn) opens the view
		boolean held = h.wake() >= 2f && h.wake() < 9f && HudFlyIn.waiting(p);
		if (h.plate() > 0.01f && (h.wake() < 2f || held)) {
			int y = Math.round((ht + 6) * h.plate());
			g.fill(0, 0, w, y, 0xFF07080B);
			g.fill(0, y - 5, w, y - 2, 0xFF30343D);
			g.fill(0, y - 2, w, y, 0xFF6E7582);
			// light through the eye slits until it is dark behind them
			int sy = y - ht / 2 - 6, sw = w / 5;
			for (int s = -1; s <= 1; s += 2) {
				int cx = w / 2 + s * w / 5;
				g.fill(cx - sw / 2, sy, cx + sw / 2, sy + 10, 0x5059CDEB);
			}
		} else if (h.wake() >= 2f && h.wake() < 9f && !HudFlyIn.covers()) {
			// the display wakes: a bright line opens out from the middle, then the lines fade
			float t = (h.wake() - 2f) / 7f;
			int half = Math.round(ht * 0.5f * Mth.clamp(t * 2.2f, 0f, 1f));
			int mid = ht / 2, dark = (int) (255 * Mth.clamp(1f - t * 1.6f, 0f, 1f));
			g.fill(0, 0, w, mid - half, 0xFF07080B);
			g.fill(0, mid + half, w, ht, 0xFF07080B);
			if (dark > 0) {
				g.fill(0, mid - half, w, mid + half, (dark / 2) << 24 | 0x0E3A4A);
			}
			int a = (int) (170 * (1f - t));
			if (a > 4) {
				for (int y = mid - half; y < mid + half; y += 6) {
					g.fill(0, y, w, y + 1, a / 3 << 24 | 0x7FE4FF);
				}
				g.fill(0, mid - half, w, mid - half + 1, a << 24 | 0xBFF4FF);
				g.fill(0, mid + half - 1, w, mid + half, a << 24 | 0xBFF4FF);
			}
		}
	}
}
