package com.projecthero.mod.client.gui;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.client.ironman.HulkbusterVeronicaClient;
import com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterSwapView;
import com.projecthero.mod.ironman.HulkbusterCore;
import com.projecthero.mod.ironman.HulkbusterHealth;
import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.HulkbusterPlateSchedule;
import com.projecthero.mod.ironman.entity.HulkbusterPodEntity;
import com.projecthero.mod.item.ModDataComponents;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11 (user: "each part of the armour have a health bar"): a small Hulkbuster with a bar for each of its six parts, seen from the
 * front, and the countdown of a critical reactor under the crosshair. The panel is the pilot's (both suits), and also a parked suit's and a
 * racked one's. A part goes from blue to yellow to orange, dark red with a cross when it is broken; it flashes white when it is hit, and
 * fills up in light blue while Veronica's new one is on its way.
 */
public final class HulkbusterHealthHud {
	public static final int W = 116, H = 50;
	private static final int BAR = 32, FLASH = 7;
	private static final int WELL = 0xFF3FA9FF, WORN = 0xFFE8C040, BAD = 0xFFF08030, BROKEN = 0xFFE03030, NEW = 0xFF7FE9FF, TEXT = 0xFFDCE6F5, RED = 0xFFFF5555;
	/** head, chest, left / right arm, left / right leg: {x, y, w, h}; its left is on the right, as it faces you. */
	private static final int[][] BOX = { { 11, 0, 8, 8 }, { 7, 9, 16, 14 }, { 24, 8, 7, 18 }, { -1, 8, 7, 18 }, { 16, 24, 7, 16 }, { 7, 24, 7, 16 } };
	private static final int[][] SIDES = { { HulkbusterHealth.HEAD, HulkbusterHealth.RARM, HulkbusterHealth.RLEG },
			{ HulkbusterHealth.TORSO, HulkbusterHealth.LARM, HulkbusterHealth.LLEG } };

	/** What somebody's parts looked like last tick and when each was last hit (game time). */
	private static final class Seen {
		List<Float> parts;
		final long[] hit = new long[HulkbusterHealth.COUNT];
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
			if (HulkbusterHealth.worn(p) == null) {
				continue;
			}
			Seen s = SEEN.get(p.getUUID());
			List<Float> parts = p.getItemBySlot(EquipmentSlot.CHEST).getOrDefault(ModDataComponents.HULKBUSTER_PARTS, List.of());
			if (s == null) {
				SEEN.put(p.getUUID(), s = new Seen());
				java.util.Arrays.fill(s.hit, Long.MIN_VALUE / 2);
			} else if (!parts.equals(s.parts)) {
				for (int i = 0; i < HulkbusterHealth.COUNT; i++) {
					if (at(parts, i) > at(s.parts, i) + 0.05f) {
						s.hit[i] = now;
					}
				}
			}
			s.parts = parts;
			s.tick = now;
		}
		SEEN.values().removeIf(s -> now - s.tick > 40 || now < s.tick);
	}

	private static float at(List<Float> parts, int i) {
		return parts != null && i < parts.size() ? parts.get(i) : 0f;
	}

	/** How freshly {@code part} was hit, 1 .. 0 (-1 = any part). Also what makes the Hulkbuster I flinch. */
	public static float hit(Player p, int part, float partial) {
		Seen s = SEEN.get(p.getUUID());
		if (s == null) {
			return 0f;
		}
		long last = Long.MIN_VALUE / 2;
		for (int i = 0; i < s.hit.length; i++) {
			last = part < 0 || part == i ? Math.max(last, s.hit[i]) : last;
		}
		return Mth.clamp(1f - (p.level().getGameTime() - last + partial) / FLASH, 0f, 1f);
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

	private static int colour(HulkbusterHealth.State s, int part) {
		float h = s.health(part);
		return s.gone(part) ? BROKEN : h > 0.6f ? WELL : h > 0.3f ? WORN : BAD;
	}

	/** The pilot's own panel. */
	public static void worn(GuiGraphics g, Font font, Player p, int x, int y) {
		HulkbusterHealth.State s = HulkbusterHealth.of(p);
		if (s == null) {
			return;
		}
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		float[] hits = new float[HulkbusterHealth.COUNT];
		for (int i = 0; i < hits.length; i++) {
			hits[i] = hit(p, i, partial);
		}
		panel(g, font, s, hits, coming(p, partial), x, y, p.level().getGameTime());
	}

	/** A parked or racked suit's: {@code chest} is its chestplate. */
	public static void loose(GuiGraphics g, Font font, ItemStack chest, float integrity, int x, int y, long now) {
		String suit = HulkbusterHealth.suitOf(chest);
		if (suit != null) {
			panel(g, font, HulkbusterHealth.read(suit, chest, integrity), new float[HulkbusterHealth.COUNT], null, x, y, now);
		}
	}

	private static void panel(GuiGraphics g, Font font, HulkbusterHealth.State s, float[] hits, float[] coming, int x, int y, long now) {
		g.fill(x, y, x + W, y + H, 0x70020A12);
		for (int side = 0; side < 2; side++) {
			for (int row = 0; row < 3; row++) {
				int part = SIDES[side][row];
				bar(g, font, s, part, hits[part], coming != null && (int) coming[0] == part ? coming[1] : -1f, side == 1, x + (side == 0 ? 4 : 80), y + 2 + row * 16);
			}
		}
		for (int i = 0; i < BOX.length; i++) {
			box(g, s, i, hits[i], coming != null && (int) coming[0] == i ? coming[1] : -1f, x + 43 + BOX[i][0], y + 5 + BOX[i][1], BOX[i][2], BOX[i][3], now);
		}
	}

	private static void bar(GuiGraphics g, Font font, HulkbusterHealth.State s, int part, float hit, float coming, boolean right, int x, int y) {
		boolean gone = s.gone(part);
		String name = IronManGui.fit(font, Component.translatable("hud.projecthero.ironman.hb_bar." + HulkbusterParts.NAMES[part]).getString(), BAR + 4);
		g.drawString(font, name, right ? x : x + BAR + 1 - font.width(name), y, coming >= 0f ? NEW : gone ? RED : TEXT, true);
		g.fill(x - 1, y + 9, x + BAR + 1, y + 14, 0xFF060A10);
		int n = Math.round(BAR * (coming >= 0f ? coming : s.health(part)));
		if (n == 0 && !gone && s.left(part) > 0f) {
			n = 1;
		}
		if (hit > 0f && coming < 0f) { // what it has just lost, going out
			int more = Math.min(BAR, n + Math.round(6 * hit));
			g.fill(right ? x : x + BAR - more, y + 10, right ? x + more : x + BAR, y + 13, 0xFFFFFFFF);
		}
		int c = coming >= 0f ? NEW : hit > 0.4f ? 0xFFFFFFFF : colour(s, part);
		g.fill(right ? x : x + BAR - n, y + 10, right ? x + n : x + BAR, y + 13, c);
		g.fill(right ? x : x + BAR - n, y + 10, right ? x + n : x + BAR, y + 11, 0x40FFFFFF);
	}

	private static void box(GuiGraphics g, HulkbusterHealth.State s, int part, float hit, float coming, int x, int y, int w, int h, long now) {
		if (coming >= 0f) {
			g.fill(x, y, x + w, y + h, 0xFF0B2A38);
			int n = Math.round((h - 2) * coming);
			g.fill(x + 1, y + h - 1 - n, x + w - 1, y + h - 1, 0xB07FE9FF);
			int run = (int) (now / 3 % 3); // the dashes run round it
			for (int i = 0; i < w; i++) {
				if ((i + run) % 3 != 0) {
					g.fill(x + i, y, x + i + 1, y + 1, NEW);
					g.fill(x + i, y + h - 1, x + i + 1, y + h, NEW);
				}
			}
			for (int i = 0; i < h; i++) {
				if ((i + run) % 3 != 0) {
					g.fill(x, y + i, x + 1, y + i + 1, NEW);
					g.fill(x + w - 1, y + i, x + w, y + i + 1, NEW);
				}
			}
			return;
		}
		g.fill(x, y, x + w, y + h, 0xFF101418);
		g.fill(x, y, x + w - 1, y + h - 1, hit > 0.4f ? 0xFFFFFFFF : colour(s, part));
		g.fill(x, y, x + w - 1, y + 1, 0x50FFFFFF);
		if (s.gone(part)) {
			g.fill(x + 1, y + 1, x + w - 2, y + h - 2, 0xFF4A0F0F);
			int cx = x + w / 2 - 3, cy = y + h / 2 - 2;
			for (int k = 0; k < 4; k++) {
				g.fill(cx + k, cy + k, cx + k + 1, cy + k + 1, RED);
				g.fill(cx + 3 - k, cy + k, cx + 4 - k, cy + k + 1, RED);
			}
		} else if (part == HulkbusterHealth.TORSO) {
			g.fill(x + 6, y + 4, x + 9, y + 7, 0xFFDFF8FF);
		} else if (part == HulkbusterHealth.HEAD) {
			g.fill(x + 1, y + 4, x + 3, y + 5, 0xFFDFF8FF);
			g.fill(x + 4, y + 4, x + 6, y + 5, 0xFFDFF8FF);
		}
	}

	// ------------------------------------------------------------------ the countdown

	/** "REACTOR CRITICAL 12" under the crosshair, and what saves the suit. Shown whatever state the rest of the HUD is in. */
	public static void core(GuiGraphics g, float partial) {
		Minecraft mc = Minecraft.getInstance();
		Player p = mc.player;
		int left = p == null || mc.options.hideGui ? -1 : HulkbusterCore.left(p);
		if (left < 0) {
			return;
		}
		Font font = mc.font;
		boolean held = HulkbusterCore.held(p);
		boolean blink = held || p.level().getGameTime() % (left < 100 ? 6 : 12) < (left < 100 ? 4 : 9);
		int cx = g.guiWidth() / 2, y = g.guiHeight() / 2 + 11;
		IronManHud.TopEdge block = IronManHud.topEdge(); // boss bars push the parts' block down: then it makes room beside it
		if (block != null && block.blockBottom() > y && block.blockRight() + 4 > cx - 70) {
			cx = block.blockRight() + 74;
		}
		int c = held ? NEW : blink ? RED : 0xFFB02020;
		if (!held) { // a red breath round the edge of the view
			int a = Math.round((left < 100 ? 70 : 40) * (0.6f + 0.4f * Mth.sin((p.level().getGameTime() + partial) * (left < 100 ? 0.7f : 0.35f)))) << 24;
			g.fillGradient(0, 0, g.guiWidth(), g.guiHeight() / 5, a | 0xE02020, 0x00E02020);
			g.fillGradient(0, g.guiHeight() * 4 / 5, g.guiWidth(), g.guiHeight(), 0x00E02020, a | 0xE02020);
		}
		// "REACTOR CRITICAL 14" on one line, the bar, the key: all of it between the crosshair and vanilla's action-bar line
		String what = Component.translatable("hud.projecthero.ironman.hb_core." + (held ? "held" : "critical")).getString(), secs = String.valueOf((left + 19) / 20);
		int x = cx - (font.width(what) + 6 + font.width(secs) * 2) / 2;
		g.drawString(font, what, x, y + 4, c, true);
		g.pose().pushPose();
		g.pose().translate(x + font.width(what) + 6, y, 0);
		g.pose().scale(2f, 2f, 1f);
		g.drawString(font, secs, 0, 0, c, true);
		g.pose().popPose();
		int w = 140, n = Math.round((w - 2) * Mth.clamp((left - (held ? 0f : partial)) / HulkbusterCore.TICKS, 0f, 1f));
		g.fill(cx - w / 2, y + 18, cx + w / 2, y + 23, 0xFF060A10);
		g.fill(cx - w / 2 + 1, y + 19, cx - w / 2 + 1 + n, y + 22, c);
		if (!held) {
			centred(g, font, help(p).getString(), cx, y + 26, 0xFFFFC24A);
		}
	}

	private static Component help(Player p) {
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		long now = p.level().getGameTime();
		if (HulkbusterParts.podCharges(chest, now) <= 0) {
			return Component.translatable("hud.projecthero.ironman.hb_core.no_pods", (HulkbusterParts.nextChargeIn(chest, now) + 19) / 20);
		}
		Component v = ModKeyBindings.ABILITY_SLOTS[4].getTranslatedKeyMessage();
		return Component.translatable("hud.projecthero.ironman.hb_core.call." + (HulkbusterParts.wearing(p) ? "v" : "shift_v"), v);
	}

	private static void centred(GuiGraphics g, Font font, String s, int cx, int y, int colour) {
		String t = IronManGui.fit(font, s, Math.min(220, g.guiWidth() - 16));
		g.drawString(font, t, cx - font.width(t) / 2, y, colour, true);
	}
}
