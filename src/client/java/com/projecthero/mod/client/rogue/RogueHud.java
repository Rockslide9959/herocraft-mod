package com.projecthero.mod.client.rogue;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.gui.MoveListOverlay;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.rogue.Rogue;
import com.projecthero.mod.rogue.RogueConfig;
import com.projecthero.mod.rogue.RogueMod;
import com.projecthero.mod.rogue.RogueMoves;
import com.projecthero.mod.rogue.RogueState;
import com.projecthero.mod.rogue.RogueSteal;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * v0.18.2 Rogue's HUD, bottom-right:
 * <pre>
 *   Gloves off  Flying  Gambit +10%
 *   ROGUE
 *   Kinds [Meter ====------] 4/10      until she is Awakened; at 10/10 a line says to drain a weak boss
 *   Kamehameha                         what she holds, in its colour
 *   Stolen [Meter ======---] 0:42      and how long
 *   R G Z X C V
 * </pre>
 */
public final class RogueHud {
	private RogueHud() {
	}

	static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (VanillaHud.secondaryOwnsHud() || p == null || mc.level == null || mc.options.hideGui || !Rogue.hasPower(p)) {
			return;
		}
		var exp = p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		if (exp != null && !exp.activePower.isEmpty()) {
			return;
		}
		RogueState s = Rogue.peek(p);
		String held = Rogue.held(p);
		RogueSteal.Stolen stolen = RogueSteal.byId(held);
		VanillaHud.Stack hud = VanillaHud.Stack.bottomRight(g, 6).keys(6);
		for (int i = 0; i < VanillaHud.ORDER.length; i++) {
			AbilitySlot slot = VanillaHud.ORDER[i];
			String id = RogueMod.moveFor(slot);
			if (id == null) {
				continue;
			}
			int cd = Rogue.cooldown(p, id);
			boolean active = id.equals(RogueMoves.GLOVES) && Rogue.bare(p);
			hud.slot(i, VanillaHud.keyLabel(slot), !id.equals(RogueMoves.STOLEN) || RogueSteal.usable(p), false,
					Math.min(1f, cd / (float) Math.max(1, RogueMod.maxCooldown(id, held))), cd > 0 ? (cd + 19) / 20 : 0, 0f, active);
		}
		if (stolen != null) {
			int left = (int) (s.heldUntil - mc.level.getGameTime()), secs = (left + 19) / 20;
			hud.meter(Component.translatable("hud.projecthero.rogue.stolen"), left / (float) RogueConfig.HOLD_TICKS, stolen.colour(),
					secs / 60 + ":" + String.format("%02d", secs % 60), VanillaHud.WHITE);
			hud.wrapped(RogueSteal.name(held), 0xFF000000 | stolen.colour());
		}
		if (!s.awakened) {
			int kinds = s.kinds.size();
			if (kinds >= RogueConfig.KINDS_NEEDED) {
				hud.wrapped(Component.translatable("hud.projecthero.rogue.boss", Math.round(RogueConfig.BOSS_HEALTH_SHARE * 100)), VanillaHud.GOLD);
			} else {
				hud.meter(Component.translatable("hud.projecthero.rogue.kinds"), kinds / (float) RogueConfig.KINDS_NEEDED, 0x3FD060,
						kinds + "/" + RogueConfig.KINDS_NEEDED, VanillaHud.WHITE);
			}
		}
		hud.title(Component.translatable("hud.projecthero.rogue.title"), 0xFF8FE070);
		List<VanillaHud.Tag> tags = new ArrayList<>();
		if (Rogue.bare(p)) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.rogue.bare").getString(), 0xFFFF8080));
		}
		if (Rogue.isFlying(p)) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.rogue.flying").getString(), VanillaHud.WHITE));
		}
		if (com.projecthero.mod.gambit.GambitDuo.active(p)) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.rogue.duo").getString(), 0xFFFF8FD8));
		}
		hud.tags(tags);
		if (MoveListOverlay.held()) {
			List<MoveListOverlay.Row> rows = new ArrayList<>();
			for (AbilitySlot slot : VanillaHud.ORDER) {
				String id = RogueMod.moveFor(slot);
				if (id != null) {
					rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(slot), Component.translatable("projecthero.rogue.ability." + id), null));
				}
			}
			MoveListOverlay.draw(g, hud.x0 + hud.width, hud.top() - 4, rows);
		}
	}
}
