package com.projecthero.mod.client.asta;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.asta.Asta;
import com.projecthero.mod.asta.AstaAbilityManager;
import com.projecthero.mod.asta.AstaConfig;
import com.projecthero.mod.asta.AstaForm;
import com.projecthero.mod.asta.AstaMoves;
import com.projecthero.mod.asta.AstaSword;
import com.projecthero.mod.asta.data.AstaState;
import com.projecthero.mod.client.gui.MoveListOverlay;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.hero.AbilitySlot;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * v0.18.7 Asta's HUD, bottom-right, built from the game's own pieces:
 * <pre>
 *   Demon-Slayer  Stored 24  Union 0:18      tags (wrap onto more lines when they don't fit)
 *   ASTA - Black Form
 *   Stamina [Meter =========-]  72            no mana: Stamina, the user's "Meter" style
 *   +----+----+----+----+----+----+           R G Z X C V: cooldowns; yellow while Shift shows the Shift moves
 * </pre>
 * Hold Left-Alt for the move list (with the hold-G / hold-Z moves and the current form's names).
 */
public final class AstaHud {
	private static final int MARGIN = 4;
	private static final int WIDTH = VanillaHud.width(6);
	private static final AbilitySlot[] SLOTS = VanillaHud.ORDER;
	public static volatile boolean forceShift;

	private AstaHud() {
	}

	private record Tag(String text, int colour) {
	}

	/** The name of {@code id} as Asta uses it in {@code form} (X in the full Black form / Union is flight). */
	public static Component moveName(String id, AstaForm form) {
		if (AstaAbilityManager.LEAP.equals(id) && form == AstaForm.BLACK_FULL) {
			return Component.translatable("projecthero.asta.move.leap.fly");
		}
		return Component.translatable(AstaAbilityManager.nameKey(id, form));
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
		AstaState s = Asta.peek(p);
		if (s == null || !s.hasPower) {
			return;
		}
		var exp = p.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.EXPERIMENTAL_STATE, null);
		if (exp != null && !exp.activePower.isEmpty()) {
			return;
		}
		long now = mc.level.getGameTime();
		AstaForm form = AstaForm.of(s.form);
		Font font = mc.font;
		int x0 = g.guiWidth() - MARGIN - WIDTH;
		int bottom = g.guiHeight() - MARGIN;
		if (x0 < g.guiWidth() / 2 + 91 + 2) {
			bottom = g.guiHeight() - 41;
		}
		int y0 = bottom - VanillaHud.HEIGHT;
		keys(g, p, s, form, x0, y0);
		int by = y0 - 8;
		int col = form == AstaForm.DEVIL_UNION ? 0xD01E2E : form.black() ? 0x9A90B0 : 0xE0B050;
		VanillaHud.meter(g, x0, by, WIDTH, Component.translatable("hud.projecthero.asta.stamina"), Mth.clamp(s.stamina / AstaConfig.STAMINA_MAX, 0f, 1f),
				col, String.valueOf(Math.round(s.stamina)), 0xFFF2F0E8);
		int ty = by - 13;
		String title = Component.translatable("hud.projecthero.asta.title", Component.translatable(form.nameKey() + ".short")).getString();
		g.drawString(font, font.plainSubstrByWidth(title, WIDTH), x0, ty, form == AstaForm.DEVIL_UNION ? 0xFFFF5A50 : 0xFFE8D8A8, true);
		List<Tag> tags = new ArrayList<>();
		AstaSword sw = AstaSword.of(s.sword);
		tags.add(new Tag(Component.translatable(sw.nameKey()).getString(), 0xFFCFC8D8));
		if (s.stored >= 1f) {
			tags.add(new Tag(Component.translatable("hud.projecthero.asta.stored", Math.round(s.stored)).getString(), 0xFFB070FF));
		}
		if (form == AstaForm.DEVIL_UNION) {
			// v0.18.8: Union lasts as long as his stamina: about this many seconds left at its drain
			long secs = com.projecthero.mod.asta.AstaMoves.unionLeft(p);
			tags.add(new Tag(Component.translatable("hud.projecthero.asta.union", secs / 60 + ":" + String.format("%02d", secs % 60)).getString(), 0xFFFF5A50));
		} else if (s.devilUnion && s.unionReadyAt > now) {
			long secs = (s.unionReadyAt - now + 19) / 20;
			tags.add(new Tag(Component.translatable("hud.projecthero.asta.union_wait", secs / 60 + ":" + String.format("%02d", secs % 60)).getString(), VanillaHud.GREY));
		}
		if (s.flying) {
			tags.add(new Tag(Component.translatable("hud.projecthero.asta.flying").getString(), 0xFFDDDDEE));
		}
		if (Asta.parrying(p)) {
			tags.add(new Tag(Component.translatable("hud.projecthero.asta.parry").getString(), VanillaHud.WHITE));
		}
		// v0.18.8: the next unlock and where he stands on it (the form wheel and the I menu say the same)
		Component next = com.projecthero.mod.asta.AstaUnlocks.hudLine(s, now);
		if (next != null) {
			for (net.minecraft.network.chat.FormattedText part : font.getSplitter().splitLines(next, WIDTH, net.minecraft.network.chat.Style.EMPTY)) {
				tags.add(new Tag(part.getString(), VanillaHud.GREY)); // wraps, never cut off
			}
		}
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
		for (int i = lines.size() - 1; i >= 0; i--) {
			top -= 10;
			int x = x0;
			for (Tag t : lines.get(i)) {
				g.drawString(font, t.text, x, top, t.colour, true);
				x += font.width(t.text) + 6;
			}
		}
		if (MoveListOverlay.held()) {
			List<MoveListOverlay.Row> rows = new ArrayList<>();
			for (AbilitySlot slot : SLOTS) {
				String[] ids = AstaAbilityManager.idsOf(slot);
				if (ids.length == 0) {
					continue;
				}
				rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(slot), moveName(ids[0], form), ids.length > 1 ? moveName(ids[1], form) : null));
			}
			rows.add(MoveListOverlay.Row.of(Component.translatable("hud.projecthero.asta.hold_g").getString(), moveName(AstaAbilityManager.RETURN, form), null));
			rows.add(MoveListOverlay.Row.of(Component.translatable("hud.projecthero.asta.hold_z").getString(), moveName(AstaAbilityManager.RUSH, form), null));
			MoveListOverlay.draw(g, x0 + WIDTH, top - 4, rows);
		}
	}

	private static void keys(GuiGraphics g, LocalPlayer p, AstaState s, AstaForm form, int x0, int y0) {
		boolean shift = forceShift || p.isShiftKeyDown();
		VanillaHud.strip(g, x0, y0, SLOTS.length);
		for (int i = 0; i < SLOTS.length; i++) {
			AbilitySlot slot = SLOTS[i];
			String[] ids = AstaAbilityManager.idsOf(slot);
			if (ids.length == 0) {
				continue;
			}
			String shown = ids[shift ? 1 : 0];
			String other = ids[shift ? 0 : 1];
			int cd = Asta.cooldownRemaining(p, shown);
			float frac = Math.min(1f, cd / (float) Math.max(1, AstaAbilityManager.maxCooldown(shown)));
			float otherFrac = Math.min(1f, Asta.cooldownRemaining(p, other) / (float) Math.max(1, AstaAbilityManager.maxCooldown(other)));
			boolean usable = AstaAbilityManager.allowed(p, shown) && !AstaMoves.busy(p)
					&& (p.getAbilities().instabuild || s.stamina + 1.0e-3f >= AstaAbilityManager.cost(shown));
			boolean active = (AstaAbilityManager.PARRY.equals(shown) && Asta.parrying(p)) || (AstaAbilityManager.LEAP.equals(shown) && s.flying);
			VanillaHud.slot(g, x0, y0, i, VanillaHud.keyLabel(slot), usable || active, shift, frac, cd > 0 ? (cd + 19) / 20 : 0, otherFrac, active);
		}
	}
}
