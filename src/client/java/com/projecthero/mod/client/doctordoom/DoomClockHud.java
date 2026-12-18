package com.projecthero.mod.client.doctordoom;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.doctordoom.DoomClockPayload;
import com.projecthero.mod.doctordoom.DoomTuning;

import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.8: the Doomsday Clock HUD ({@code docs/DOCTOR_DOOM_DESIGN.md} 1.1) -- top right, under the effect icons: a clock face whose
 * hand creeps to midnight, the time shown as "minutes to midnight" plus the real time left, then the objectives right now with a
 * compass arrow and distance each (nearest anchor, the Embassy, an open Incursion, the Great Rift / the arena). Wrapped to the panel
 * width; hidden with F1 and while a cutscene has the camera.
 */
public final class DoomClockHud {
	private static final int WIDTH = 150;
	private static final String[] ARROWS = { "\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196" };
	private static volatile DoomClockPayload state;
	/** When the clock face's last change came in (for the hand to ease) and the shown fraction. */
	private static float shownFraction = -1f;

	private DoomClockHud() {
	}

	public static void accept(DoomClockPayload p) {
		state = p.active() ? p : null;
		if (state == null) {
			shownFraction = -1f;
		}
	}

	public static void reset() {
		state = null;
		shownFraction = -1f;
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		DoomClockPayload s = state;
		if (s == null || mc.player == null || mc.options.hideGui || CinematicClient.mine() != null) {
			return;
		}
		if (shownFraction < 0f) {
			shownFraction = s.fraction();
		}
		shownFraction += (s.fraction() - shownFraction) * 0.1f;
		long time = mc.level == null ? 0 : mc.level.getGameTime();
		boolean here = mc.level != null && mc.level.dimension() == Level.OVERWORLD;
		Vec3 me = mc.player.position();
		float yaw = mc.player.getYRot();

		List<Line> lines = new ArrayList<>();
		// the time: "11:42 PM -- 18 minutes to midnight" (the clock's 12 hours to midnight) and the real time left
		boolean finale = s.stage() >= 3;
		if (!finale) {
			int minsToMidnight = Math.round(shownFraction * 12 * 60);
			int clockMin = 24 * 60 - minsToMidnight;
			int hh = clockMin / 60 % 12, mm = clockMin % 60;
			String face = String.format("%d:%02d", hh == 0 ? 12 : hh, mm);
			double realTicks = s.fraction() * DoomTuning.CLOCK_TICKS / Math.max(0.05, s.rate());
			lines.add(new Line(Component.translatable("hud.projecthero.doom_clock.time", face, real(realTicks)).withStyle(ChatFormatting.WHITE), 0));
			if (Math.abs(s.rate() - 1f) > 0.01f) {
				lines.add(new Line(Component.translatable("hud.projecthero.doom_clock.rate", Math.round(s.rate() * 100))
						.withStyle(s.rate() < 1f ? ChatFormatting.AQUA : ChatFormatting.RED), 0));
			}
			float next = nextStrike(s.fraction());
			if (next > 0f) {
				double toStrike = (s.fraction() - next) * DoomTuning.CLOCK_TICKS / Math.max(0.05, s.rate());
				lines.add(new Line(Component.translatable("hud.projecthero.doom_clock.next_strike", real(toStrike)).withStyle(ChatFormatting.GRAY), 0));
			}
		} else {
			lines.add(new Line(Component.translatable(s.stage() == 4 ? "hud.projecthero.doom_clock.god" : "hud.projecthero.doom_clock.midnight")
					.withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), 0));
		}
		lines.add(Line.GAP);

		// objectives
		if (s.incursion() != DoomClockPayload.NONE) {
			boolean blink = time / 10 % 2 == 0;
			lines.add(new Line(Component.translatable("hud.projecthero.doom_clock.incursion", real(s.incursionLeft()))
					.append(where(here, me, yaw, s.incursion())).withStyle(blink ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.DARK_PURPLE), 0));
		}
		if (!finale) {
			if (s.anchorsTotal() > 0) {
				MutableComponent a = Component.translatable("hud.projecthero.doom_clock.anchors", s.anchorsDown(), s.anchorsTotal());
				long near = nearest(me, s.anchors());
				if (near != DoomClockPayload.NONE) {
					a.append(where(here, me, yaw, near));
				}
				lines.add(new Line(a.withStyle(s.anchorsDown() >= s.anchorsTotal() ? ChatFormatting.DARK_GREEN : ChatFormatting.GREEN), 0));
			}
			switch (s.embassyState()) {
				case 0 -> lines.add(new Line(Component.translatable("hud.projecthero.doom_clock.embassy_hidden").withStyle(ChatFormatting.GRAY), 0));
				case 1 -> lines.add(new Line(Component.translatable("hud.projecthero.doom_clock.embassy_rough").append(where(here, me, yaw, s.embassy()))
						.withStyle(ChatFormatting.GOLD), 0));
				default -> lines.add(new Line(Component.translatable(s.vaultOpen() ? "hud.projecthero.doom_clock.embassy_open" : "hud.projecthero.doom_clock.embassy")
						.append(where(here, me, yaw, s.embassy())).withStyle(ChatFormatting.GOLD), 0));
			}
			if (s.platformCold() > 0) {
				lines.add(new Line(Component.translatable("hud.projecthero.doom_clock.platform_cold", real(s.platformCold())).withStyle(ChatFormatting.AQUA), 0));
			}
			if (s.stage() == 2) {
				lines.add(new Line(Component.translatable("hud.projecthero.doom_clock.early", Math.round(s.earlyScale() * 100)).withStyle(ChatFormatting.YELLOW), 0));
			} else if (s.earlyScale() > 0f) {
				lines.add(new Line(Component.translatable("hud.projecthero.doom_clock.early_now", Math.round(s.earlyScale() * 100)).withStyle(ChatFormatting.GRAY), 0));
			}
		} else {
			if (s.greatRift() != DoomClockPayload.NONE) {
				lines.add(new Line(Component.translatable("hud.projecthero.doom_clock.rift").append(where(here, me, yaw, s.greatRift())).withStyle(ChatFormatting.LIGHT_PURPLE), 0));
			}
			if (s.arena() != DoomClockPayload.NONE) {
				BlockPos c = BlockPos.of(s.arena());
				double d = Math.sqrt(Math.pow(me.x - c.getX() - 0.5, 2) + Math.pow(me.z - c.getZ() - 0.5, 2));
				ChatFormatting col = d > DoomTuning.OBELISK_RADIUS ? ChatFormatting.RED : ChatFormatting.GRAY;
				lines.add(new Line(Component.translatable("hud.projecthero.doom_clock.arena").append(where(here, me, yaw, s.arena())).withStyle(col), 0));
			}
		}

		// lay it out: wrap every line to the panel
		List<FormattedCharSequence> rows = new ArrayList<>();
		List<Integer> gaps = new ArrayList<>();
		for (Line l : lines) {
			if (l == Line.GAP) {
				gaps.add(rows.size());
				continue;
			}
			rows.addAll(mc.font.split(l.text, WIDTH - 8));
		}
		int w = g.guiWidth();
		int x0 = w - WIDTH - 4, y0 = 52;
		int faceH = 34;
		int h = faceH + rows.size() * 10 + gaps.size() * 3 + 8;
		g.fill(x0, y0, x0 + WIDTH, y0 + h, 0x90000000);
		int edge = finale ? 0xFFB01010 : s.incursion() != DoomClockPayload.NONE && time / 10 % 2 == 0 ? 0xFFB070FF : 0xFF1EC83A;
		g.fill(x0, y0, x0 + WIDTH, y0 + 1, edge);
		g.fill(x0, y0 + h - 1, x0 + WIDTH, y0 + h, edge);

		// the clock face
		Component title = Component.translatable("hud.projecthero.doom_clock.title").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
		face(g, x0 + 18, y0 + 18, 14, finale ? 0f : shownFraction, edge, time);
		g.drawString(mc.font, title, x0 + 38, y0 + 8, 0xFFFFFFFF, true);
		Component stageText = Component.translatable("hud.projecthero.doom_clock.stage." + Mth.clamp(s.stage(), 0, 4)).withStyle(ChatFormatting.GRAY);
		List<FormattedCharSequence> st = mc.font.split(stageText, WIDTH - 42);
		if (!st.isEmpty()) {
			g.drawString(mc.font, st.get(0), x0 + 38, y0 + 19, 0xFFFFFFFF, true);
		}
		int y = y0 + faceH + 4;
		for (int i = 0; i < rows.size(); i++) {
			if (gaps.contains(i)) {
				y += 3;
			}
			g.drawString(mc.font, rows.get(i), x0 + 4, y, 0xFFFFFFFF, true);
			y += 10;
		}
	}

	/** A round clock face: twelve tick marks, midnight at the top in red, the hand at {@code fraction} of the 12 hours. */
	private static void face(GuiGraphics g, int cx, int cy, int r, float fraction, int rim, long time) {
		for (int i = 0; i < 12; i++) {
			double a = Math.PI * 2 * i / 12 - Math.PI / 2;
			int x = cx + (int) Math.round(Math.cos(a) * r), yy = cy + (int) Math.round(Math.sin(a) * r);
			int c = i == 0 ? 0xFFFF3020 : 0xFF9AA0A0;
			g.fill(x - 1, yy - 1, x + 1, yy + 1, c);
		}
		// the hand: midnight minus the fraction left, so it creeps clockwise to the top
		double a = -Math.PI / 2 - fraction * Math.PI * 2;
		int steps = r - 2;
		for (int k = 0; k <= steps; k++) {
			int x = cx + (int) Math.round(Math.cos(a) * k), yy = cy + (int) Math.round(Math.sin(a) * k);
			g.fill(x, yy, x + 1, yy + 1, fraction < 0.1f && time / 5 % 2 == 0 ? 0xFFFF3020 : 0xFFFFFFFF);
		}
		g.fill(cx - 1, cy - 1, cx + 1, cy + 1, rim);
	}

	/** " ↗ 120m" -- the arrow relative to where you look (nothing off the Overworld). */
	private static Component where(boolean here, Vec3 me, float yaw, long packed) {
		if (!here || packed == DoomClockPayload.NONE) {
			return Component.empty();
		}
		BlockPos p = BlockPos.of(packed);
		double dx = p.getX() + 0.5 - me.x, dz = p.getZ() + 0.5 - me.z;
		double dist = Math.sqrt(dx * dx + dz * dz);
		float to = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
		float rel = Mth.wrapDegrees(to - yaw);
		int idx = Math.floorMod(Math.round(rel / 45f), 8);
		return Component.literal(" " + ARROWS[idx] + " " + Math.round(dist) + "m");
	}

	private static long nearest(Vec3 me, List<Long> list) {
		long best = DoomClockPayload.NONE;
		double bd = Double.MAX_VALUE;
		for (long l : list) {
			BlockPos p = BlockPos.of(l);
			double d = p.distToCenterSqr(me);
			if (d < bd) {
				bd = d;
				best = l;
			}
		}
		return best;
	}

	/** The next strike's clock fraction below {@code fraction}, or 0 if none are left. */
	static float nextStrike(float fraction) {
		for (double at : DoomTuning.STRIKES_AT) {
			if (fraction > at + 1.0e-4) {
				return (float) at;
			}
		}
		return 0f;
	}

	/** Real time from ticks: "1h 04m", "12m 30s", "45s". */
	static String real(double ticks) {
		long sec = Math.max(0, Math.round(ticks / 20.0));
		if (sec >= 3600) {
			return String.format("%dh %02dm", sec / 3600, sec / 60 % 60);
		}
		if (sec >= 60) {
			return String.format("%dm %02ds", sec / 60, sec % 60);
		}
		return sec + "s";
	}

	private record Line(Component text, int indent) {
		static final Line GAP = new Line(Component.empty(), -1);
	}
}
