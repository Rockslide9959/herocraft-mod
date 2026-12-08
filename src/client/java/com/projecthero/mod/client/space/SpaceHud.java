package com.projecthero.mod.client.space;

import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.space.SpaceBodies;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceMath;
import com.projecthero.mod.space.oxygen.SpaceLifeSupport;
import com.projecthero.mod.space.oxygen.SpaceOxygen;
import com.projecthero.mod.space.suit.SpaceSuit;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 space travel: the compact space HUD.
 *
 * <pre>
 *   top left (space, and the overworld above Y 1200), never wider than {@link #MAX_W}:
 *     Alt 10,420 m
 *     Moon 1.2 km  (the nearest body, in its colour)
 *   markers: a small diamond and letter on screen where each body is (pinned to the screen edge when it is behind you)
 *   above the hotbar, right: O2 [Meter bar] value -- 14s / Tank 3:20 / Suit 0:45 / Sealed / No air!
 * </pre>
 */
public final class SpaceHud {
	public static final int MAX_W = 140;
	private static final int OXY_W = 120;

	private SpaceHud() {
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.options.hideGui || com.projecthero.mod.client.space.rocket.RocketCamera.scene()) {
			return;
		}
		var dim = mc.level.dimension();
		boolean space = SpaceDimensions.isSpace(dim), ow = dim == Level.OVERWORLD;
		if (space || ow && p.getY() > 1200) {
			nav(g, mc, p, space, delta.getGameTimeDeltaPartialTick(false));
		}
		oxygen(g, mc, p);
		jets(g, mc, p);
	}

	/** v0.18.2: the Space Suit's jet fuel, a notched Gauge over the O2 bar, wherever the jets work. */
	private static void jets(GuiGraphics g, Minecraft mc, LocalPlayer p) {
		if (!SpaceSuit.jetsReady(p)) {
			return;
		}
		float fuel = SpaceSuit.state(p).fuel();
		VanillaHud.meter(g, g.guiWidth() / 2 + 91 - OXY_W, g.guiHeight() - 71, OXY_W, Component.translatable("hud.projecthero.space.jets"), fuel,
				fuel < 0.25f ? 0xFF5555 : 0xFFAA00, Math.round(fuel * 100) + "%", fuel < 0.25f ? VanillaHud.RED : VanillaHud.WHITE,
				com.projecthero.mod.hero.visual.MutationMeters.Style.GAUGE);
	}

	static String distance(double blocks) {
		if (blocks < 1000) {
			return Math.round(blocks) + " m";
		}
		return String.format("%.1f km", blocks / 1000.0);
	}

	private static void nav(GuiGraphics g, Minecraft mc, LocalPlayer p, boolean space, float pt) {
		Font font = mc.font;
		double alt = SpaceMath.earthAltitude(!space, space, p.getY());
		String altText = Component.translatable("hud.projecthero.space.altitude", String.format("%,d m", Math.round(alt))).getString();
		g.drawString(font, fit(font, altText), 4, 4, 0xFFBFD8FF, true);
		if (!space) {
			return;
		}
		long t = mc.level.getGameTime();
		Vec3 pos = p.getEyePosition(pt);
		SpaceBodies.Body near = SpaceBodies.nearest(pos, t);
		if (near != null) {
			double d = SpaceBodies.cubeDistance(near, pos, t, near.atmosphere()); // to its landing (or storm) cube
			String s = Component.translatable("hud.projecthero.space.nearest", Component.translatable(near.langKey()), distance(d)).getString();
			g.drawString(font, fit(font, s), 4, 15, 0xFF000000 | near.colour(), true);
		}
		// the markers
		int w = g.guiWidth(), h = g.guiHeight();
		double fov = Math.toRadians(mc.options.fov().get());
		double f = (h / 2.0) / Math.tan(fov / 2);
		for (SpaceBodies.Body b : SpaceBodies.ALL) {
			Vec3 c = b.centre(t);
			double bearing = Math.toRadians(SpaceMath.relativeBearing(pos, c, p.getViewYRot(pt)));
			double elev = Math.toRadians(SpaceMath.elevation(pos, c)) + Math.toRadians(p.getViewXRot(pt));
			boolean behind = Math.abs(bearing) > Math.PI / 2;
			double sx = behind ? Math.signum(bearing) * 1e6 : Math.tan(bearing) * f;
			double sy = Math.abs(elev) >= Math.PI / 2 ? Math.signum(elev) * 1e6 : Math.tan(elev) * f;
			int x = Mth.clamp((int) (w / 2.0 + sx), 8, w - 8);
			int y = Mth.clamp((int) (h / 2.0 - sy), 30, h - 40);
			int col = 0xFF000000 | b.colour();
			diamond(g, x, y, col);
			String letter = Component.translatable(b.langKey()).getString().substring(0, 1);
			g.drawString(font, letter, x - font.width(letter) / 2, y + 5, col, true);
		}
	}

	private static void diamond(GuiGraphics g, int x, int y, int col) {
		for (int i = 0; i <= 3; i++) {
			g.fill(x - (3 - i), y - i, x + (3 - i) + 1, y - i + 1, col);
			g.fill(x - (3 - i), y + i, x + (3 - i) + 1, y + i + 1, col);
		}
	}

	private static String fit(Font font, String s) {
		return font.width(s) <= MAX_W ? s : font.plainSubstrByWidth(s, MAX_W - font.width(".")) + ".";
	}

	private static void oxygen(GuiGraphics g, Minecraft mc, LocalPlayer p) {
		if (p.isCreative() || p.isSpectator()) {
			return;
		}
		SpaceOxygen.Air a = SpaceOxygen.get(p);
		SpaceOxygen.Supply s = a.supplyKind();
		if (s == SpaceOxygen.Supply.AIR && a.lungs() >= 1f) {
			return;
		}
		float frac;
		String value;
		int colour;
		switch (s) {
			case SEALED -> {
				frac = 1f;
				value = Component.translatable("hud.projecthero.space.sealed").getString();
				colour = 0x55FFFF;
			}
			case SHELTER -> {
				frac = a.lungs();
				value = Component.translatable("hud.projecthero.space.fresh_air").getString();
				colour = 0x7CF0C0;
			}
			case SUIT_RESERVE -> {
				frac = a.reserve() / SpaceLifeSupport.ERA_ONE_RESERVE;
				value = Component.translatable("hud.projecthero.space.suit", clock(Math.round(a.reserve() / 20f))).getString();
				colour = 0xFFAA00;
			}
			case SPACE_SUIT -> {
				frac = Math.max(0, a.tank()) / (float) Math.max(1, a.tankMax());
				value = clock(Math.max(0, a.tank()) / 20);
				colour = a.tank() < 20 * 60 ? 0xFF5555 : 0x55AAFF;
			}
			case TANK -> {
				frac = Math.max(0, a.tank()) / (float) com.projecthero.mod.space.item.OxygenTankItem.CAPACITY;
				value = Component.translatable("hud.projecthero.space.tank", clock(Math.max(0, a.tank()) / 20)).getString();
				colour = 0x55AAFF;
			}
			default -> {
				frac = a.lungs();
				if (a.lungs() <= 0f) {
					value = Component.translatable("hud.projecthero.space.no_air").getString();
				} else {
					value = SpaceOxygen.secondsLeft(a.lungs(), Math.max(a.thin(), 0.0001f)) + "s";
					if (s == SpaceOxygen.Supply.AIR) {
						value = Math.round(a.lungs() * 100) + "%";
					}
				}
				colour = a.lungs() < 0.3f ? 0xFF5555 : 0xFFFFFF;
			}
		}
		int x0 = g.guiWidth() / 2 + 91 - OXY_W;
		int by = g.guiHeight() - 60;
		Font font = mc.font;
		if (font.width(value) > 60) {
			value = font.plainSubstrByWidth(value, 60);
		}
		VanillaHud.meter(g, x0, by, OXY_W, Component.translatable("hud.projecthero.space.oxygen"), frac, colour, value,
				s == SpaceOxygen.Supply.LUNGS && a.lungs() < 0.3f ? VanillaHud.RED : VanillaHud.WHITE);
	}

	private static String clock(int seconds) {
		return String.format("%d:%02d", seconds / 60, seconds % 60);
	}
}
