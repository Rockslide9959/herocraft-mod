package com.projecthero.mod.client.gui;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.client.ironman.HulkbusterVeronicaClient;
import com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterSwapView;
import com.projecthero.mod.ironman.HulkbusterHealth;
import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.HulkbusterPlateSchedule;
import com.projecthero.mod.ironman.entity.HulkbusterPodEntity;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11: which parts of a Hulkbuster work, on the little body of {@link BodyFigure}: the pilot's, a parked suit's and a racked one's. Blue
 * works; dark red with a cross is broken; it flashes white when it breaks, and fills up in light blue inside running dashes while Veronica's
 * new one is on its way. No bars and no numbers: the suit has one integrity ({@link HulkbusterHealth}), and that has its bar above.
 */
public final class HulkbusterHealthHud {
	/** The figure with its line and a pixel of air. */
	public static final int W = BodyFigure.W + 4, H = BodyFigure.H + 4;
	private static final int FLINCH = 7, FLASH = 12;
	private static final int WORKS = 0xFF3FA9FF, BROKEN = 0xFF6A1616, CROSS = 0xFFFF5555, NEW = 0xFF7FE9FF, WAITS = 0xFF0B2A38;
	/** head, chest, left / right arm, left / right leg on the figure: {x, y, w, h}; its left is on the right, as it faces you. */
	private static final int[][] BOX = { { 4, 0, 8, 8 }, { 4, 8, 8, 12 }, { 12, 8, 4, 12 }, { 0, 8, 4, 12 }, { 8, 20, 4, 12 }, { 4, 20, 4, 12 } };

	/** What somebody's suit was like last tick, when it was last hit and when each part broke (game time). */
	private static final class Seen {
		float integrity;
		int broken;
		long hit = Long.MIN_VALUE / 2;
		final long[] broke = new long[HulkbusterHealth.COUNT];
		long tick;
	}

	private static final Map<UUID, Seen> SEEN = new HashMap<>();

	private HulkbusterHealthHud() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(HulkbusterHealthHud::tick);
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null) {
			SEEN.clear();
			return;
		}
		long now = mc.level.getGameTime();
		for (Player p : mc.level.players()) {
			HulkbusterHealth.State state = HulkbusterHealth.of(p);
			if (state == null) {
				continue;
			}
			Seen s = SEEN.get(p.getUUID());
			if (s == null) {
				SEEN.put(p.getUUID(), s = new Seen());
				java.util.Arrays.fill(s.broke, Long.MIN_VALUE / 2);
			} else {
				if (state.integrity() < s.integrity - 0.05f) {
					s.hit = now;
				}
				for (int i = 0; i < HulkbusterHealth.COUNT; i++) {
					if ((state.broken() & ~s.broken & 1 << i) != 0) {
						s.broke[i] = now;
					}
				}
			}
			s.integrity = state.integrity();
			s.broken = state.broken();
			s.tick = now;
		}
		SEEN.values().removeIf(s -> now - s.tick > 40 || now < s.tick);
	}

	/** How freshly {@code p}'s suit was hit, 1 .. 0: what makes the Hulkbuster I flinch. */
	public static float hit(Player p, float partial) {
		Seen s = SEEN.get(p.getUUID());
		return s == null ? 0f : Mth.clamp(1f - (p.level().getGameTime() - s.hit + partial) / FLINCH, 0f, 1f);
	}

	/** The part on its way to {@code p}'s suit and how far it is, or null. */
	private static float[] coming(Player p, float partial) {
		float[] swap = HulkbusterSwapView.coming(p, partial);
		if (swap != null) {
			return swap;
		}
		HulkbusterPodEntity pod = HulkbusterParts.wearing(p) ? HulkbusterVeronicaClient.partPod(p) : null;
		return pod == null || pod.done() ? null
				: new float[] { pod.part(), Mth.clamp(pod.age(partial) / Math.max(1f, HulkbusterPlateSchedule.partDone(pod.part())), 0f, 1f) };
	}

	/** The pilot's own, as big as the HUD's frame: its feet in the middle at ({@code x}, {@code feet}). v0.18.12: in place of the live figure. */
	static void framed(GuiGraphics g, Player p, float x, int feet) {
		double gui = Minecraft.getInstance().getWindow().getGuiScale();
		float cell = (float) (Math.max(1, Math.round(1.4 * gui)) / gui); // whole screen pixels, or it would be uneven
		g.pose().pushPose();
		g.pose().translate(x - BodyFigure.W / 2f * cell, feet - BodyFigure.H * cell, 0f);
		g.pose().scale(cell, cell, 1f);
		worn(g, p);
		g.pose().popPose();
	}

	private static void worn(GuiGraphics g, Player p) {
		HulkbusterHealth.State s = HulkbusterHealth.of(p);
		if (s == null) {
			return;
		}
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		Seen seen = SEEN.get(p.getUUID());
		float[] flash = new float[HulkbusterHealth.COUNT];
		for (int i = 0; seen != null && i < flash.length; i++) {
			flash[i] = Mth.clamp(1f - (p.level().getGameTime() - seen.broke[i] + partial) / FLASH, 0f, 1f);
		}
		panel(g, s, flash, coming(p, partial), 0, 0, p.level().getGameTime());
	}

	/** A parked or racked suit's: {@code chest} is its chestplate. */
	public static void loose(GuiGraphics g, ItemStack chest, float integrity, int x, int y, long now) {
		String suit = HulkbusterHealth.suitOf(chest);
		if (suit != null) {
			g.fill(x, y, x + W, y + H, 0x70020A12);
			panel(g, HulkbusterHealth.read(suit, chest, integrity), new float[HulkbusterHealth.COUNT], null, x + 2, y + 2, now);
		}
	}

	private static int partOf(Part p) {
		return switch (p) {
			case HELMET, FACEPLATE -> HulkbusterHealth.HEAD;
			case CHEST, BACK -> HulkbusterHealth.TORSO;
			case LEFT_SHOULDER, LEFT_GAUNTLET -> HulkbusterHealth.LARM;
			case RIGHT_SHOULDER, RIGHT_GAUNTLET -> HulkbusterHealth.RARM;
			case LEFT_HIP, LEFT_BOOT -> HulkbusterHealth.LLEG;
			case RIGHT_HIP, RIGHT_BOOT -> HulkbusterHealth.RLEG;
		};
	}

	private static void panel(GuiGraphics g, HulkbusterHealth.State s, float[] flash, float[] coming, int fx, int fy, long now) {
		int on = coming == null ? -1 : (int) coming[0];
		BodyFigure.draw(g, fx, fy, new BodyFigure.Paint() {
			@Override
			public int colour(Part part, int row) {
				int i = partOf(part);
				if (i == on) {
					return BOX[i][1] + BOX[i][3] - 1 - row < BOX[i][3] * coming[1] ? NEW : WAITS;
				}
				return s.gone(i) ? IronManGui.lerp(BROKEN, 0xFFFFFFFF, flash[i]) : WORKS;
			}

			@Override
			public boolean glows(Part part) {
				return partOf(part) != on && !s.gone(partOf(part));
			}
		}, 1f);
		for (int i = 0; i < BOX.length; i++) {
			int bx = fx + BOX[i][0], by = fy + BOX[i][1], w = BOX[i][2], h = BOX[i][3];
			if (i == on) {
				dashes(g, bx, by, w, h, (int) (now / 3 % 3));
			} else if (s.gone(i) && flash[i] < 0.5f) {
				int n = w == 4 ? 4 : 6, cx = bx + (w - n) / 2, cy = by + (i == HulkbusterHealth.TORSO ? 1 : (h - n) / 2);
				for (int k = 0; k < n; k++) {
					g.fill(cx + k, cy + k, cx + k + 1, cy + k + 1, CROSS);
					g.fill(cx + n - 1 - k, cy + k, cx + n - k, cy + k + 1, CROSS);
				}
			}
		}
	}

	/** Dashes that run round a part. */
	private static void dashes(GuiGraphics g, int x, int y, int w, int h, int run) {
		int round = 2 * (w + h) - 4;
		for (int i = 0; i < round; i++) {
			if ((i + 3 - run) % 3 == 0) {
				continue;
			}
			int cx, cy;
			if (i < w) {
				cx = i;
				cy = 0;
			} else if (i < w + h - 1) {
				cx = w - 1;
				cy = i - w + 1;
			} else if (i < 2 * w + h - 2) {
				cx = 2 * w + h - 3 - i;
				cy = h - 1;
			} else {
				cx = 0;
				cy = round - i;
			}
			g.fill(x + cx, y + cy, x + cx + 1, y + cy + 1, NEW);
		}
	}
}
