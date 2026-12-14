package com.projecthero.mod.client.luffy;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.luffy.Luffy;
import com.projecthero.mod.luffy.LuffyAbilityManager;
import com.projecthero.mod.luffy.LuffyConfig;
import com.projecthero.mod.luffy.LuffyGear;
import com.projecthero.mod.luffy.LuffyKit;
import com.projecthero.mod.luffy.LuffyMoves;
import com.projecthero.mod.luffy.data.LuffyState;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * v0.18.7 Luffy's HUD, bottom-right, from the game's own pieces like the other recent powers':
 * <pre>
 *   Armament  Observation  Absorbed 40   status tags (wrapped)
 *   GEAR 2                               the Gear, in its colour (the lockout's clock in its place while locked)
 *   Stamina [Meter =========-]   64      stamina (the user's "Meter" style)
 *   +----+----+----+----+----+----+      R G Z X C V: cooldowns; a move he can't use greyed; yellow while Shift shows the Shift moves;
 *   | R  | G  | Z  | X  | C  | V  |      G's and Z's small bar is the hold move
 *   +----+----+----+----+----+----+
 * </pre>
 */
public final class LuffyHud {
	private static final int MARGIN = 4;
	private static final AbilitySlot[] SLOTS = VanillaHud.ORDER;
	private static final int WIDTH = VanillaHud.width(SLOTS.length);

	private LuffyHud() {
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
		LuffyState s = Luffy.peek(p);
		if (s == null || !s.hasPower) {
			return;
		}
		var exp = p.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.EXPERIMENTAL_STATE, null);
		if (exp != null && !exp.activePower.isEmpty()) {
			return;
		}
		Font font = mc.font;
		LuffyGear gear = Luffy.gear(p);
		int x0 = g.guiWidth() - MARGIN - WIDTH;
		int bottom = g.guiHeight() - MARGIN;
		if (x0 < g.guiWidth() / 2 + 91 + 2) {
			bottom = g.guiHeight() - 41;
		}
		int y0 = bottom - VanillaHud.HEIGHT;
		keys(g, p, gear, Screen.hasShiftDown(), x0, y0);
		int by = y0 - 8;
		float frac = Mth.clamp(s.stamina / LuffyConfig.STAMINA_MAX, 0f, 1f);
		int colour = frac < 0.25f ? 0xE04030 : 0xF0B030;
		VanillaHud.meter(g, x0, by, WIDTH, Component.translatable("hud.projecthero.luffy.stamina"), frac, colour,
				String.valueOf(Math.round(s.stamina)), 0xFF000000 | colour);
		int ty = by - 13;
		String title;
		int titleColour = 0xFF000000 | gear.colour;
		int lock = Luffy.lockout(p);
		if (lock > 0) {
			title = Component.translatable(Luffy.shrunk(p) ? "hud.projecthero.luffy.shrunk" : "hud.projecthero.luffy.exhausted", (lock + 19) / 20).getString();
			titleColour = VanillaHud.GREY;
		} else {
			title = Component.translatable(gear.nameKey()).getString().toUpperCase(java.util.Locale.ROOT);
		}
		g.drawString(font, font.plainSubstrByWidth(title, WIDTH), x0, ty, titleColour, true);
		List<Tag> tags = new ArrayList<>();
		if (Luffy.submerged(p)) {
			tags.add(new Tag(Component.translatable("hud.projecthero.luffy.water").getString(), 0xFF5AA0FF));
		} else if (Luffy.wading(p)) {
			tags.add(new Tag(Component.translatable("hud.projecthero.luffy.wading").getString(), 0xFF8CC0FF));
		}
		if (s.armament) {
			tags.add(new Tag(Component.translatable("hud.projecthero.luffy.armament").getString(), 0xFFB0B0C0));
		}
		if (s.observation) {
			tags.add(new Tag(Component.translatable("hud.projecthero.luffy.observation").getString(), 0xFF7FE0FF));
		}
		if (gear == LuffyGear.TANKMAN || s.absorbed > 0f) {
			tags.add(new Tag(Component.translatable("hud.projecthero.luffy.absorbed", Math.round(s.absorbed)).getString(), 0xFFFFB060));
		}
		if (s.flying) {
			tags.add(new Tag(Component.translatable("hud.projecthero.luffy.flying").getString(), VanillaHud.WHITE));
		}
		if (gear == LuffyGear.GEAR5) {
			int cd = Luffy.cooldownRemaining(p, "conqueror");
			tags.add(new Tag(cd > 0 ? Component.translatable("hud.projecthero.luffy.conqueror_wait", (cd + 19) / 20).getString()
					: Component.translatable("hud.projecthero.luffy.conqueror_ready").getString(), cd > 0 ? VanillaHud.GREY : 0xFFC080FF));
		}
		drawTags(g, font, tags, x0, ty - 10);
	}

	/** Tags packed into lines no wider than the HUD, from the bottom line upward. */
	private static void drawTags(GuiGraphics g, Font font, List<Tag> tags, int x0, int y) {
		List<List<Tag>> lines = new ArrayList<>();
		List<Tag> line = new ArrayList<>();
		int w = 0;
		for (Tag t : tags) {
			int tw = font.width(t.text) + 6;
			if (!line.isEmpty() && w + tw > WIDTH) {
				lines.add(line);
				line = new ArrayList<>();
				w = 0;
			}
			line.add(t);
			w += tw;
		}
		if (!line.isEmpty()) {
			lines.add(line);
		}
		for (int i = 0; i < lines.size(); i++) {
			int x = x0;
			for (Tag t : lines.get(i)) {
				String txt = font.plainSubstrByWidth(t.text, WIDTH);
				g.drawString(font, txt, x, y - i * 10, t.colour, true);
				x += font.width(txt) + 6;
			}
		}
	}

	private static void keys(GuiGraphics g, LocalPlayer p, LuffyGear gear, boolean shift, int x0, int y0) {
		VanillaHud.strip(g, x0, y0, SLOTS.length);
		boolean dead = Luffy.submerged(p) || Luffy.shrunk(p);
		for (int i = 0; i < SLOTS.length; i++) {
			AbilitySlot slot = SLOTS[i];
			if (slot == AbilitySlot.SLOT_5) {
				LuffyState s = Luffy.peek(p);
				boolean on = shift ? s.observation : s.armament;
				VanillaHud.slot(g, x0, y0, i, VanillaHud.keyLabel(slot), !dead, shift, 0f, 0, 0f, on);
				continue;
			}
			LuffyMoves.Move shown = LuffyMoves.of(gear, LuffyAbilityManager.slotFor(slot, shift, false));
			LuffyMoves.Move held = slot == AbilitySlot.SLOT_2 || slot == AbilitySlot.SLOT_4 ? LuffyMoves.of(gear, LuffyAbilityManager.slotFor(slot, false, true))
					: LuffyMoves.of(gear, LuffyAbilityManager.slotFor(slot, !shift, false));
			int cd = shown == null ? 0 : Luffy.cooldownRemaining(p, shown.id());
			boolean usable = shown != null && !dead && LuffyKit.refusal(p, shown) == null && Luffy.stamina(p) >= shown.cost();
			VanillaHud.slot(g, x0, y0, i, VanillaHud.keyLabel(slot), usable, shift, left(p, shown), VanillaHud.seconds(cd), left(p, held),
					shown != null && Luffy.guard(p) == shown);
		}
	}

	private static float left(LocalPlayer p, LuffyMoves.Move m) {
		return m == null ? 0f : Math.min(1f, Luffy.cooldownRemaining(p, m.id()) / (float) Math.max(1, m.cooldown()));
	}
}
