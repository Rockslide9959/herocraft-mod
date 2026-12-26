package com.projecthero.mod.client.viltrumitepower;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.gui.MoveListOverlay;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.viltrumitepower.ViltrumitePower;
import com.projecthero.mod.viltrumitepower.VpKeys;
import com.projecthero.mod.viltrumitepower.VpTable;
import com.projecthero.mod.viltrumitepower.data.VpState;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** v0.18.11 the Viltrumite power's HUD, bottom-right like the others: the state, the Momentum bar and the six keys. */
public final class VpHud {
	private VpHud() {
	}

	static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.options.hideGui || p.isSpectator() || !ViltrumitePower.hasPower(p)) {
			return;
		}
		var exp = p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		if (exp != null && !exp.activePower.isEmpty()) {
			return;
		}
		VpState s = ViltrumitePower.peek(p);
		Font font = mc.font;
		VanillaHud.Stack st = VanillaHud.Stack.bottomRight(g, 6).keys(6);
		boolean shift = p.isShiftKeyDown(), carrying = s.heldId >= 0;
		for (int i = 0; i < VanillaHud.ORDER.length; i++) {
			AbilitySlot slot = VanillaHud.ORDER[i];
			String[] ids = VpKeys.idsOf(slot, carrying);
			String shown = ids[shift ? 1 : 0], other = ids[shift ? 0 : 1];
			int cd = ViltrumitePower.cooldown(p, shown), oc = ViltrumitePower.cooldown(p, other);
			boolean on = shown.equals(VpKeys.RELENTLESS) && s.relentless || shown.equals(VpKeys.CLASH) && s.braceAt > 0;
			st.slot(i, VanillaHud.keyLabel(slot), true, shift, Math.min(1f, cd / (float) VpKeys.maxCooldown(shown)), VanillaHud.seconds(cd),
					Math.min(1f, oc / (float) VpKeys.maxCooldown(other)), on);
		}
		// Meter style: a thin framed bar, white-hot when full
		int y = st.bottom - VanillaHud.HEIGHT - 8, w = Math.round((st.width - 2) * s.momentum / VpTable.MOMENTUM_MAX);
		g.fill(st.x0, y, st.x0 + st.width, y + 6, 0xC0000000);
		g.fill(st.x0 + 1, y + 1, st.x0 + 1 + w, y + 5, s.momentum >= VpTable.MOMENTUM_MAX ? 0xFFFFFFFF : 0xFFB9C4CC);
		int ty = y - 10;
		long left = s.lastStandUntil - p.level().getGameTime();
		String state = left > 0 ? Component.translatable("projecthero.viltrumite.ability.last_stand").getString() + " " + VanillaHud.seconds((int) left)
				: s.relentless ? Component.translatable("projecthero.viltrumite.ability.relentless").getString() : "";
		String title = Component.translatable(left > 0 || s.relentless ? "projecthero.viltrumite.momentum" : "projecthero.guide.viltrumite").getString();
		g.drawString(font, font.plainSubstrByWidth(title, Math.max(20, st.width - font.width(state) - 4)), st.x0, ty, 0xFFD8D2C8, true);
		g.drawString(font, state, st.x0 + st.width - font.width(state), ty, 0xFFE0483C, true);
		if (left > 0) { // the edges of the view beat red
			int a = (int) (50 + 30 * Math.sin(VpPose.now() * 0.5));
			g.fillGradient(0, 0, g.guiWidth(), g.guiHeight() / 5, a << 24 | 0x8A0000, 0x008A0000);
			g.fillGradient(0, g.guiHeight() * 4 / 5, g.guiWidth(), g.guiHeight(), 0x008A0000, a << 24 | 0x8A0000);
		}
		if (MoveListOverlay.held()) {
			List<MoveListOverlay.Row> rows = new ArrayList<>();
			for (AbilitySlot slot : VanillaHud.ORDER) {
				String[] ids = VpKeys.idsOf(slot, carrying);
				rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(slot), Component.translatable("projecthero.viltrumite.ability." + ids[0]),
						Component.translatable("projecthero.viltrumite.ability." + ids[1])));
			}
			MoveListOverlay.draw(g, st.x0 - 2, st.x0 + st.width, ty - 4, rows);
		}
	}
}
