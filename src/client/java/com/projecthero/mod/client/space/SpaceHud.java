package com.projecthero.mod.client.space;

import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.space.SpaceBodies;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceMath;
import com.projecthero.mod.space.oxygen.SpaceLifeSupport;
import com.projecthero.mod.space.oxygen.SpaceOxygen;
import com.projecthero.mod.space.suit.SpaceSuit;

import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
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
 *   left of the hotbar (v0.18.2, user), O2 at the bottom and the suit's jets over it:
 *     Jets [orange Meter bar] 88%
 *     O2 [Meter bar] value -- 14s / Tank 3:20 / Suit 0:45 / Sealed / No air!
 * </pre>
 */
public final class SpaceHud {
	public static final int MAX_W = 140;
	/** A bar row's width, and the room under which a row becomes two lines (text over the bar). */
	private static final int ROW_W = 110, ROW_MIN = 88;
	/** The corner the bars took this frame, for whatever else sits bottom left (the rocket's marker). */
	private static int barsLeft = Integer.MAX_VALUE, barsTop;

	private SpaceHud() {
	}

	/** Where a bottom-left readout reaching to {@code right} ends, moved up from {@code wanted} if it would touch the air and jet bars. */
	public static int bottomFor(int right, int wanted) {
		if (right + 4 <= barsLeft) {
			return wanted;
		}
		var window = Minecraft.getInstance().getWindow();
		int y = Math.min(wanted, barsTop - 3);
		return right > window.getGuiScaledWidth() / 2 - 93 ? Math.min(y, window.getGuiScaledHeight() - 52) : y; // the narrowest windows: over the armour icons
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		barsLeft = Integer.MAX_VALUE;
		barsTop = g.guiHeight();
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.options.hideGui || com.projecthero.mod.client.space.rocket.RocketCamera.scene()
				|| com.projecthero.mod.client.space.mars.trials.TrialsScene.holdsCamera()) {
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

	/** v0.18.2: the Space Suit's jet fuel, an orange Meter over the O2 bar, wherever the jets work. */
	private static void jets(GuiGraphics g, Minecraft mc, LocalPlayer p) {
		if (!SpaceSuit.jetsReady(p)) {
			return;
		}
		float fuel = SpaceSuit.state(p).fuel();
		row(g, mc, p, ROW_W, Component.translatable("hud.projecthero.space.jets"), fuel, ORANGE, Math.round(fuel * 100) + "%", "", fuel < 0.25f ? VanillaHud.RED : VanillaHud.WHITE);
	}

	/** Not a boss-bar colour: the white bar, tinted. */
	private static final int ORANGE = -1;

	/**
	 * One bar, right up against the hotbar's left end (or the off-hand slot, or a left-handed player's attack indicator) and on top
	 * of the bar before it. {@code tight}: the value when there is no room for {@code value}.
	 */
	private static void row(GuiGraphics g, Minecraft mc, LocalPlayer p, int width, Component label, float frac, int colour, String value, String tight, int valueColour) {
		Font font = mc.font;
		boolean left = p.getMainArm() == HumanoidArm.LEFT;
		int right = g.guiWidth() / 2 - 91 - 4;
		if (!left && !p.getOffhandItem().isEmpty()) {
			right -= 29;
		} else if (left && mc.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR) {
			right -= 22;
		}
		int room = right - 4, lw = font.width(label);
		boolean two = room < ROW_MIN;
		int w = Math.min(two ? 64 : width, room), x = right - w, barX = x, barW = w;
		int bottom = barsTop == g.guiHeight() ? barsTop - 3 : barsTop - 2, y = bottom - 8; // the text line
		if (two) {
			y -= 6;
			if (lw + 3 + font.width(value) > w) {
				value = tight;
			}
			if (lw + 3 + font.width(value) > w) {
				label = Component.empty();
			}
		} else {
			barX = x + lw + 4;
			barW = right - Math.max(font.width("0:00"), font.width(value)) - 3 - barX;
		}
		int barY = two ? bottom - 5 : y + 1;
		g.drawString(font, label, x, y, VanillaHud.WHITE, true);
		g.drawString(font, value, right - font.width(value), y, valueColour, true);
		if (colour == ORANGE) {
			g.setColor(1f, 0.55f, 0.12f, 1f);
			VanillaHud.bar(g, barX, barY, barW, frac, 0xFFFFFF);
			g.setColor(1f, 1f, 1f, 1f);
		} else {
			VanillaHud.bar(g, barX, barY, barW, frac, colour);
		}
		barsTop = y;
		barsLeft = Math.min(barsLeft, x);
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
		for (SpaceBodies.Body b : SpaceBodies.present()) { // v0.18.7 ReleaseGate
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
		if (s == SpaceOxygen.Supply.AIR && a.lungs() >= 1f
				|| s == SpaceOxygen.Supply.SEALED && p.getVehicle() instanceof com.projecthero.mod.greenlantern.entity.HardLightVehicleEntity) { // its controls are there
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
			case ABSORBED -> { // v0.18.8: Rogue on a stolen vacuum-proof power
				frac = 1f;
				value = Component.translatable("hud.projecthero.space.absorbed").getString();
				colour = 0xFFE14A;
			}
			case ZORD_CABIN -> { // v0.18.8: a Zord's or the Megazord's cockpit
				frac = 1f;
				value = Component.translatable("hud.projecthero.space.zord_cabin").getString();
				colour = 0x7CF0C0;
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
		String tight = switch (s) {
			case SHELTER -> Component.translatable("hud.projecthero.space.fresh_air_short").getString();
			case ZORD_CABIN -> Component.translatable("hud.projecthero.space.zord_cabin_short").getString();
			case SUIT_RESERVE -> clock(Math.round(a.reserve() / 20f));
			case TANK -> clock(Math.max(0, a.tank()) / 20);
			default -> value;
		};
		// "Sealed" needs less, which keeps it off Iron Man's key column in a short window
		row(g, mc, p, s == SpaceOxygen.Supply.SEALED || s == SpaceOxygen.Supply.ABSORBED ? 80 : ROW_W, Component.translatable("hud.projecthero.space.oxygen"), frac, colour, value, tight,
				s == SpaceOxygen.Supply.LUNGS && a.lungs() < 0.3f ? VanillaHud.RED : VanillaHud.WHITE);
	}

	private static String clock(int seconds) {
		return String.format("%d:%02d", seconds / 60, seconds % 60);
	}
}
