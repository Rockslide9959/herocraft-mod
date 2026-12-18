package com.projecthero.mod.client.arthur;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.arthur.Arthur;
import com.projecthero.mod.arthur.ArthurAbilityManager;
import com.projecthero.mod.arthur.ArthurConfig;
import com.projecthero.mod.arthur.ArthurMoves;
import com.projecthero.mod.arthur.ArthurSeals;
import com.projecthero.mod.arthur.data.ArthurState;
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
 * v0.18.2 Arthur Pendragon HUD, bottom-right, built from the game's own pieces like the other recent powers':
 * <pre>
 *   Big Fight  Invisible Air  Mana Burst        status tags (wrap onto more lines when they don't fit)
 *   ARTHUR PENDRAGON
 *   Seals  <> <> <> <> <> <> <> . . . . . .  VII  the 13 Seals: gold when open (a white flash as one breaks), dark when shut;
 *   [Hairline ------------------------]          Resolve toward the next seal (the user's "Hairline" style), only in a big fight
 *   Mana [Meter =========-]   64                 mana (the user's "Meter" style), blue
 *   +----+----+----+----+----+----+              R G Z X C V: cooldowns; a move he can't pay for (or Excalibur under 7 seals) greyed;
 *   | R  | G  | Z  | X  | C  | V  |              a running move lit; yellow while Shift shows the Shift moves
 *   +----+----+----+----+----+----+
 * </pre>
 * Instinct's warning flashes a thin gold-red frame round the screen. Hold Left-Alt for the move list.
 */
public final class ArthurHud {
	private static final int MARGIN = 4;
	private static final int WIDTH = VanillaHud.width(6);
	private static final AbilitySlot[] SLOTS = { AbilitySlot.SLOT_1, AbilitySlot.SLOT_2, AbilitySlot.SLOT_4, AbilitySlot.SLOT_3,
			AbilitySlot.SLOT_6, AbilitySlot.SLOT_5 };
	private static final int GOLD_TEXT = 0xFFFFD45A;
	private static final int BLUE_TEXT = 0xFF8CB8FF;
	private static final int SEAL_OPEN = 0xFFFFC83C;
	private static final int SEAL_OPEN_EDGE = 0xFFFFF2C0;
	private static final int SEAL_SHUT = 0xFF3A2E2A;
	private static final int SEAL_SHUT_EDGE = 0xFF6A5A50;
	private static final int SEAL_GOAL = 0xFF9A7A3A;

	/** Set only by the client screenshot harness: the HUD draws as if the player were sneaking. */
	public static volatile boolean forceShift;

	private ArthurHud() {
	}

	private record Tag(String text, int colour) {
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		if (VanillaHud.secondaryOwnsHud()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.options.hideGui) {
			return;
		}
		ArthurState s = Arthur.peek(p);
		if (s == null || !s.hasPower || !s.form) { // v0.18.5: only in the form
			return;
		}
		var exp = p.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.EXPERIMENTAL_STATE, null);
		if (exp != null && !exp.activePower.isEmpty()) {
			return;
		}
		long now = mc.level.getGameTime();
		instinctFrame(g, s, now);
		Font font = mc.font;
		int x0 = g.guiWidth() - MARGIN - WIDTH;
		int bottom = g.guiHeight() - MARGIN;
		if (x0 < g.guiWidth() / 2 + 91 + 2) {
			bottom = g.guiHeight() - 41; // a narrow window: clear of the hotbar and food bar
		}
		int y0 = bottom - VanillaHud.HEIGHT;
		keys(g, p, s, x0, y0);
		int by = y0 - 8;
		// mana (Meter)
		VanillaHud.meter(g, x0, by, WIDTH, Component.translatable("hud.projecthero.arthur.mana"), Mth.clamp(s.mana / ArthurConfig.MANA_MAX, 0f, 1f),
				0x3A78FF, String.valueOf(Math.round(s.mana)), BLUE_TEXT);
		// the 13 Seals and Resolve (Hairline)
		int sy = by - 12;
		boolean fight = s.fightUntil > now;
		if (fight && s.seals < ArthurConfig.SEALS) {
			VanillaHud.bar(g, x0, sy + 8, WIDTH, Mth.clamp(s.resolve / ArthurConfig.SEAL_RESOLVE, 0f, 1f), 0xFFC83C, MutationMeters.Style.HAIRLINE);
		}
		seals(g, font, s, x0, sy - 2, now);
		// the title
		int ty = sy - 13;
		String title = Component.translatable("hud.projecthero.arthur.title").getString();
		g.drawString(font, font.plainSubstrByWidth(title, WIDTH), x0, ty, GOLD_TEXT, true);
		// status tags, wrapped to the HUD's width (bottom line first, upward)
		List<Tag> tags = new ArrayList<>();
		if (fight) {
			tags.add(new Tag(Component.translatable("hud.projecthero.arthur.big_fight").getString(), 0xFFFF7A50));
		}
		if (s.air) {
			tags.add(new Tag(Component.translatable("hud.projecthero.arthur.air").getString(), 0xFFDDEFFF));
		} else if (s.airReleasedUntil > now) {
			tags.add(new Tag(Component.translatable("hud.projecthero.arthur.air_released", (s.airReleasedUntil - now + 19) / 20).getString(),
					VanillaHud.GREY));
		}
		if (s.burstUntil > now) {
			tags.add(new Tag(Component.translatable("hud.projecthero.arthur.burst").getString(), GOLD_TEXT));
		}
		if (s.counterUntil > now) {
			tags.add(new Tag(Component.translatable("hud.projecthero.arthur.counter").getString(), VanillaHud.WHITE));
		} else if (Arthur.guarding(p)) {
			int left = Math.max(0, Math.round(ArthurConfig.GUARD_BREAK - s.guardDamage));
			tags.add(new Tag(Component.translatable("hud.projecthero.arthur.guard", left).getString(), 0xFFB8D4FF));
		} else if (s.guardBrokenUntil > now) {
			tags.add(new Tag(Component.translatable("hud.projecthero.arthur.guard_broken", (s.guardBrokenUntil - now + 19) / 20).getString(), 0xFFFF7A50));
		}
		// v0.18.7: N switched the uniform off (the form's armour and shrug stay; real armour can be worn)
		if (!Arthur.uniformOn(p)) {
			tags.add(new Tag(Component.translatable("hud.projecthero.arthur.uniform_off").getString(), VanillaHud.GREY));
		}
		// v0.18.5 Shift+R: the Wind Blade charges
		tags.add(new Tag(Component.translatable("hud.projecthero.arthur.wind_charges", s.windCharges, Arthur.windChargesMax(p)).getString(),
				s.windCharges > 0 ? 0xFFDDEFFF : VanillaHud.GREY));
		if (Arthur.fullRelease(s.seals)) {
			tags.add(new Tag(Component.translatable("hud.projecthero.arthur.full_release").getString(), 0xFFFFF2C0));
		}
		// v0.18.7 the sword stage: Caliburn (the limited kit) / broken (find a lake) / Avalon (ready, or how long until it is)
		if (s.swordStage == ArthurState.CALIBURN) {
			tags.add(new Tag(Component.translatable("hud.projecthero.arthur.caliburn").getString(), 0xFFFFE08A));
		} else if (s.swordStage == ArthurState.BROKEN) {
			tags.add(new Tag(Component.translatable("hud.projecthero.arthur.caliburn_broken").getString(), 0xFFFF9A60));
		} else if (s.swordStage == ArthurState.AVALON) {
			if (s.untouchableUntil > now) {
				tags.add(new Tag(Component.translatable("hud.projecthero.arthur.untouchable", (s.untouchableUntil - now + 19) / 20).getString(), 0xFFFFFFFF));
			} else if (s.avalonReadyAt > now) {
				long secs = (s.avalonReadyAt - now + 19) / 20;
				tags.add(new Tag(Component.translatable("hud.projecthero.arthur.avalon_wait", secs / 60 + ":" + String.format("%02d", secs % 60)).getString(),
						VanillaHud.GREY));
			} else {
				tags.add(new Tag(Component.translatable("hud.projecthero.arthur.avalon_ready").getString(), 0xFFA8E0FF));
			}
		}
		int top = ty;
		if (!tags.isEmpty()) {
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
			for (int i = lines.size() - 1; i >= 0; i--) {
				top -= 10;
				int x = x0;
				for (Tag t : lines.get(i)) {
					g.drawString(font, t.text, x, top, t.colour, true);
					x += font.width(t.text) + 6;
				}
			}
		}
		if (MoveListOverlay.held()) {
			List<MoveListOverlay.Row> rows = new ArrayList<>();
			// v0.18.5: the sword's own buttons
			rows.add(MoveListOverlay.Row.of(Component.translatable("hud.projecthero.arthur.key_lmb").getString(),
					Component.translatable("projecthero.arthur.ability." + ArthurAbilityManager.SLASH), null));
			rows.add(MoveListOverlay.Row.of(Component.translatable("hud.projecthero.arthur.key_rmb").getString(),
					Component.translatable("projecthero.arthur.ability.guard"), null));
			// v0.18.7 (the user's keys): H the form, N the uniform
			rows.add(MoveListOverlay.Row.of("H", Component.translatable("hud.projecthero.arthur.key_form"), null));
			rows.add(MoveListOverlay.Row.of("N", Component.translatable(Arthur.uniformOn(p) ? "hud.projecthero.arthur.key_uniform_on"
					: "hud.projecthero.arthur.key_uniform_off"), null));
			for (AbilitySlot slot : SLOTS) {
				String[] ids = ArthurAbilityManager.idsOf(slot);
				if (ids.length == 0) {
					continue;
				}
				rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(slot), Component.translatable("projecthero.arthur.ability." + ids[0]),
						ids.length > 1 ? Component.translatable("projecthero.arthur.ability." + ids[1]) : null));
			}
			// v0.18.7: beside the HUD when it doesn't fit above (small windows), never over the tags
			MoveListOverlay.draw(g, x0 - 2, x0 + WIDTH, top - 4, rows);
		}
	}

	/** The 13 Seals: "Seals", 13 small diamonds (gold open, dark shut, the 7th marked as Excalibur's line), and the count. */
	static void seals(GuiGraphics g, Font font, ArthurState s, int x0, int y, long now) {
		String label = Component.translatable("hud.projecthero.arthur.seals").getString();
		String count = s.seals == 0 ? "-" : ArthurSeals.roman(s.seals);
		int labelW = font.width(label);
		int countW = font.width("XIII");
		g.drawString(font, label, x0, y, VanillaHud.WHITE, true);
		int room = WIDTH - labelW - 4 - countW - 4;
		int step = Math.max(5, Math.min(8, room / ArthurConfig.SEALS));
		int px = x0 + labelW + 4 + (room - step * ArthurConfig.SEALS) / 2;
		long since = now - s.sealChangeAt;
		for (int i = 0; i < ArthurConfig.SEALS; i++) {
			boolean open = i < s.seals;
			boolean fresh = open && i == s.seals - 1 && since >= 0 && since < 10;
			int cx = px + i * step + step / 2;
			int cy = y + 4;
			int fill = fresh ? 0xFFFFFFFF : open ? SEAL_OPEN : SEAL_SHUT;
			int edge = open ? SEAL_OPEN_EDGE : (i == ArthurConfig.EXCALIBUR_SEALS - 1 ? SEAL_GOAL : SEAL_SHUT_EDGE);
			diamond(g, cx, cy, 3, edge);
			diamond(g, cx, cy, 2, fill);
		}
		int cc = Arthur.fullRelease(s.seals) ? 0xFFFFF2C0 : s.seals >= ArthurConfig.EXCALIBUR_SEALS ? GOLD_TEXT : VanillaHud.GREY;
		g.drawString(font, count, x0 + WIDTH - font.width(count), y, cc, true);
	}

	private static void diamond(GuiGraphics g, int cx, int cy, int r, int colour) {
		for (int dy = -r; dy <= r; dy++) {
			int half = r - Math.abs(dy);
			g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, colour);
		}
	}

	/** Instinct: a projectile is coming -- a thin gold-red frame round the screen, fading over a second. */
	private static void instinctFrame(GuiGraphics g, ArthurState s, long now) {
		long age = now - s.warnAt;
		if (s.warnAt <= 0L || age < 0 || age > 20) {
			return;
		}
		int a = Math.round(140 * (1f - age / 20f));
		int c = (a << 24) | 0xFF6A30;
		int w = g.guiWidth();
		int h = g.guiHeight();
		int t = 3;
		g.fill(0, 0, w, t, c);
		g.fill(0, h - t, w, h, c);
		g.fill(0, t, t, h - t, c);
		g.fill(w - t, t, w, h - t, c);
	}

	private static void keys(GuiGraphics g, LocalPlayer p, ArthurState s, int x0, int y0) {
		boolean shift = forceShift || p.isShiftKeyDown();
		VanillaHud.strip(g, x0, y0, SLOTS.length);
		long now = p.level().getGameTime();
		for (int i = 0; i < SLOTS.length; i++) {
			AbilitySlot slot = SLOTS[i];
			String[] ids = ArthurAbilityManager.idsOf(slot);
			if (ids.length == 0) {
				continue;
			}
			String shown = ids[shift && ids.length > 1 ? 1 : 0];
			String other = ids.length > 1 ? ids[shift ? 0 : 1] : null;
			int cd = ArthurAbilityManager.cooldownRemaining(p, shown);
			float frac = Math.min(1f, cd / (float) Math.max(1, ArthurAbilityManager.maxCooldown(shown)));
			float otherFrac = other == null ? 0f
					: Math.min(1f, ArthurAbilityManager.cooldownRemaining(p, other) / (float) Math.max(1, ArthurAbilityManager.maxCooldown(other)));
			boolean usable = ArthurAbilityManager.allowed(p, shown) && !ArthurMoves.busy(p)
					&& (p.getAbilities().instabuild || s.mana + 1.0e-3f >= ArthurAbilityManager.cost(shown));
			boolean active = (ArthurAbilityManager.AIR.equals(shown) && s.air)
					|| (ArthurAbilityManager.LANCE.equals(shown) && (s.lanceStart > 0L || s.lanceFireStart > 0L))
					|| (ArthurAbilityManager.EXCALIBUR.equals(shown) && (s.excaliburStart > 0L || s.excaliburFireStart > 0L))
					|| (ArthurAbilityManager.DRAGON.equals(shown) && s.dragonStart > 0L)
					|| (ArthurAbilityManager.BURST.equals(shown) && s.burstUntil > now)
					|| (ArthurAbilityManager.GIANT_SLAYER.equals(shown) && s.giantStart > 0L)
					|| (ArthurAbilityManager.JOURNEY.equals(shown) && s.journeyUntil > now);
			VanillaHud.slot(g, x0, y0, i, VanillaHud.keyLabel(slot), usable || active, shift, frac, cd > 0 ? (cd + 19) / 20 : 0, otherFrac, active);
		}
	}
}
