package com.projecthero.mod.client.adamwarlock;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.adamwarlock.AdamWarlock;
import com.projecthero.mod.adamwarlock.AdamWarlockAbilityManager;
import com.projecthero.mod.adamwarlock.AdamWarlockConfig;
import com.projecthero.mod.adamwarlock.data.AdamWarlockState;
import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.client.gui.MoveListOverlay;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.visual.MutationMeters;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * v0.18.2 Adam Warlock HUD, bottom-right, built from the game's own pieces like Vision's:
 * <pre>
 *   Flying  Aware  Suit +30%  Portal  Cocoon ready   status tags (wrap onto more lines when they don't fit)
 *   ADAM WARLOCK
 *   Cosmic [Meter =========-]   64          Cosmic Energy, yellow
 *   Soul   [Gauge ====------]   38          Soul Strain: green, yellow at 50 (Strained), red at 85 (the Magus), purple when locked
 *   +----+----+----+----+----+----+         R G Z X C V: cooldowns; a move he can't pay for, a locked Soul Gem move or anything
 *   | R  | G  | Z  | X  | C  | V  |         in the cocoon is greyed; the beam and the Judgement light up; yellow while Shift
 *   +----+----+----+----+----+----+
 * </pre>
 * While sealed in the cocoon the screen glows gold (first person); while the Magus stirs, its edges pulse violet. Hold Left-Alt for the
 * move list.
 */
public final class AdamWarlockHud {
	private static final int MARGIN = 4;
	private static final int WIDTH = VanillaHud.width(6);
	private static final AbilitySlot[] SLOTS = { AbilitySlot.SLOT_1, AbilitySlot.SLOT_2, AbilitySlot.SLOT_4, AbilitySlot.SLOT_3,
			AbilitySlot.SLOT_6, AbilitySlot.SLOT_5 };
	private static final int GOLD_TEXT = 0xFFFFC93A;
	private static final int SOUL_TEXT = 0xFF5CF08A;
	private static final int MAGUS_TEXT = 0xFFC08CFF;

	/** Set only by the client screenshot harness: the HUD draws as if the player were sneaking. */
	public static volatile boolean forceShift;

	private AdamWarlockHud() {
	}

	private record Tag(String text, int colour) {
	}

	/** A soft glow in from the screen edges ({@code argbAtEdge}'s alpha fades inward). */
	private static void edges(GuiGraphics g, int rgb, int maxAlpha, float pulse) {
		int w = g.guiWidth();
		int h = g.guiHeight();
		int band = Math.max(8, Math.min(w, h) / 6);
		int steps = 12;
		for (int i = 0; i < steps; i++) {
			float k = 1f - i / (float) steps;
			int a = Math.round(maxAlpha * pulse * k * k);
			if (a <= 0) {
				continue;
			}
			int c = (a << 24) | rgb;
			int t0 = band * i / steps;
			int t1 = band * (i + 1) / steps;
			g.fill(0, t0, w, t1, c);
			g.fill(0, h - t1, w, h - t0, c);
			g.fill(t0, t1, t1, h - t1, c);
			g.fill(w - t1, t1, w - t0, h - t1, c);
		}
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		if (VanillaHud.secondaryOwnsHud()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null) {
			return;
		}
		AdamWarlockState s = AdamWarlock.peek(p);
		if (s == null || !s.hasPower) {
			return;
		}
		boolean firstPerson = mc.options.getCameraType().isFirstPerson();
		if (AdamWarlock.cocooned(p) && firstPerson) {
			g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0x40C88A1E);
			edges(g, 0xFFC93A, 150, 0.8f + 0.2f * Mth.sin(p.tickCount * 0.3f));
		} else if (AdamWarlock.magus(p)) {
			edges(g, 0x8A3CD8, 90, 0.7f + 0.3f * Mth.sin(p.tickCount * 0.2f));
		}
		if (mc.options.hideGui) {
			return;
		}
		var exp = p.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.EXPERIMENTAL_STATE, null);
		if (exp != null && !exp.activePower.isEmpty()) {
			return;
		}
		Font font = mc.font;
		int x0 = g.guiWidth() - MARGIN - WIDTH;
		int bottom = g.guiHeight() - MARGIN;
		if (x0 < g.guiWidth() / 2 + 91 + 2) {
			bottom = g.guiHeight() - 41; // a narrow window: clear of the hotbar and food bar
		}
		int y0 = bottom - VanillaHud.HEIGHT;
		keys(g, p, s, x0, y0);
		// Soul Strain (Gauge), then Cosmic Energy (Meter) above it
		int sy = y0 - 8;
		boolean locked = AdamWarlock.soulLocked(p);
		float strainFrac = Mth.clamp(s.strain / AdamWarlockConfig.STRAIN_MAX, 0f, 1f);
		int strainColour = locked ? 0x8A3CD8 : s.strain >= AdamWarlockConfig.MAGUS_AT ? 0xE02020 : s.strain >= AdamWarlockConfig.STRAINED_AT ? 0xFFD020 : 0x3CE36A;
		int strainText = locked ? MAGUS_TEXT : s.strain >= AdamWarlockConfig.MAGUS_AT ? 0xFFFF5555 : s.strain >= AdamWarlockConfig.STRAINED_AT ? 0xFFFFD050 : SOUL_TEXT;
		VanillaHud.meter(g, x0, sy, WIDTH, Component.translatable("hud.projecthero.adam_warlock.strain"), strainFrac, strainColour,
				locked ? VanillaHud.seconds(Math.max(0, (int) (s.soulLockUntil - p.level().getGameTime()))) + "s" : String.valueOf(Math.round(s.strain)),
				strainText, MutationMeters.Style.GAUGE);
		int by = sy - 11;
		float frac = Mth.clamp(s.energy / AdamWarlockConfig.ENERGY_MAX, 0f, 1f);
		VanillaHud.meter(g, x0, by, WIDTH, Component.translatable("hud.projecthero.adam_warlock.energy"), frac, 0xFFC93A,
				String.valueOf(Math.round(s.energy)), GOLD_TEXT);
		int ty = by - 14;
		String title = Component.translatable("hud.projecthero.adam_warlock.title").getString();
		g.drawString(font, font.plainSubstrByWidth(title, WIDTH), x0, ty, GOLD_TEXT, true);
		List<Tag> tags = new ArrayList<>();
		if (AdamWarlock.isFlying(p)) {
			tags.add(new Tag(Component.translatable("hud.projecthero.adam_warlock.flying").getString(), VanillaHud.WHITE));
		}
		if (AdamWarlock.aware(p)) {
			tags.add(new Tag(Component.translatable("hud.projecthero.adam_warlock.aware").getString(), 0xFFFFE9A0));
		}
		if (com.projecthero.mod.adamwarlock.item.AdamWarlockSuitItem.fullSet(p)) { // v0.18.7: the full armour, energy x1.3
			tags.add(new Tag(Component.translatable("hud.projecthero.adam_warlock.suit").getString(), GOLD_TEXT));
		}
		if (AdamWarlock.portalOpen(p)) {
			tags.add(new Tag(Component.translatable("hud.projecthero.adam_warlock.portal").getString(), 0xFFFFD27A));
		}
		if (AdamWarlock.magus(p)) {
			tags.add(new Tag(Component.translatable("hud.projecthero.adam_warlock.magus").getString(), MAGUS_TEXT));
		} else if (AdamWarlock.strained(p)) {
			tags.add(new Tag(Component.translatable("hud.projecthero.adam_warlock.strained").getString(), 0xFFFFD050));
		}
		int rebirth = AdamWarlock.rebirthRemaining(p);
		tags.add(rebirth <= 0
				? new Tag(Component.translatable("hud.projecthero.adam_warlock.cocoon_ready").getString(), GOLD_TEXT)
				: new Tag(Component.translatable("hud.projecthero.adam_warlock.cocoon_wait", mmss(rebirth)).getString(), VanillaHud.GREY));
		int top = ty;
		List<List<Tag>> lines = new ArrayList<>();
		List<Tag> line = new ArrayList<>();
		int w = 0;
		for (Tag t : tags) {
			String text = font.plainSubstrByWidth(t.text, WIDTH);
			int tw = font.width(text);
			if (!line.isEmpty() && w + 6 + tw > WIDTH) {
				lines.add(line);
				line = new ArrayList<>();
				w = 0;
			}
			line.add(new Tag(text, t.colour));
			w += (line.size() > 1 ? 6 : 0) + tw;
		}
		lines.add(line);
		for (List<Tag> l : lines) {
			top -= 10;
			int x = x0;
			for (Tag t : l) {
				g.drawString(font, t.text, x, top, t.colour, true);
				x += font.width(t.text) + 6;
			}
		}
		if (MoveListOverlay.held()) {
			List<MoveListOverlay.Row> rows = new ArrayList<>();
			for (AbilitySlot slot : SLOTS) {
				String[] ids = AdamWarlockAbilityManager.idsOf(slot);
				if (ids.length == 0) {
					continue;
				}
				rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(slot), Component.translatable("projecthero.adam_warlock.ability." + ids[0]),
						ids.length > 1 ? Component.translatable("projecthero.adam_warlock.ability." + ids[1]) : null));
			}
			MoveListOverlay.draw(g, x0 + WIDTH, top - 4, rows);
		}
	}

	static String mmss(int ticks) {
		int secs = (ticks + 19) / 20;
		return secs / 60 + ":" + String.format("%02d", secs % 60);
	}

	private static void keys(GuiGraphics g, LocalPlayer p, AdamWarlockState s, int x0, int y0) {
		boolean shift = forceShift || p.isShiftKeyDown();
		VanillaHud.strip(g, x0, y0, SLOTS.length);
		for (int i = 0; i < SLOTS.length; i++) {
			AbilitySlot slot = SLOTS[i];
			String[] ids = AdamWarlockAbilityManager.idsOf(slot);
			if (ids.length == 0) {
				continue;
			}
			String shown = ids[shift && ids.length > 1 ? 1 : 0];
			String other = ids.length > 1 ? ids[shift ? 0 : 1] : null;
			int cd = AdamWarlockAbilityManager.cooldownRemaining(p, shown);
			float frac = Math.min(1f, cd / (float) Math.max(1, AdamWarlockAbilityManager.maxCooldown(shown)));
			float otherFrac = other == null ? 0f
					: Math.min(1f, AdamWarlockAbilityManager.cooldownRemaining(p, other) / (float) Math.max(1, AdamWarlockAbilityManager.maxCooldown(other)));
			boolean usable = AdamWarlockAbilityManager.allowed(p, shown)
					&& (p.getAbilities().instabuild || s.energy + 1.0e-3f >= AdamWarlockAbilityManager.cost(shown));
			boolean active = (AdamWarlockAbilityManager.BEAM.equals(shown) && AdamWarlock.beaming(p))
					|| (AdamWarlockAbilityManager.JUDGE.equals(shown) && AdamWarlock.judging(p))
					|| (AdamWarlockAbilityManager.AWARE.equals(shown) && AdamWarlock.aware(p))
					|| (AdamWarlockAbilityManager.PORTAL.equals(shown) && AdamWarlock.portalOpen(p))
					|| (AdamWarlockAbilityManager.COCOON.equals(shown) && AdamWarlock.cocooned(p));
			VanillaHud.slot(g, x0, y0, i, keyLabel(slot), usable || active, shift, frac, cd > 0 ? (cd + 19) / 20 : 0, otherFrac, active);
		}
	}

	private static String keyLabel(AbilitySlot slot) {
		String text = ModKeyBindings.ABILITY_SLOTS[slot.ordinal()].getTranslatedKeyMessage().getString();
		return text.length() > 2 ? text.substring(0, 2) : text;
	}
}
