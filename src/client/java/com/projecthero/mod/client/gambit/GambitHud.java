package com.projecthero.mod.client.gambit;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.client.gui.MoveListOverlay;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.gambit.Gambit;
import com.projecthero.mod.gambit.GambitAbilityManager;
import com.projecthero.mod.gambit.GambitConfig;
import com.projecthero.mod.gambit.GambitDuo;
import com.projecthero.mod.gambit.GambitRoyalFlush;
import com.projecthero.mod.gambit.data.GambitState;
import com.projecthero.mod.hero.AbilitySlot;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * v0.18.2 Gambit's HUD, bottom-right: "Ace in 4" and the +10% with Rogue, his name, the Kinetic Charge bar (Meter style) and the six keys.
 * Royal Flush stays grey until it is unlocked. Left-Alt lists the moves.
 */
final class GambitHud {
	private static final int PINK_TEXT = 0xFFFF8AE0;

	private GambitHud() {
	}

	static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.options.hideGui || VanillaHud.secondaryOwnsHud()) {
			return;
		}
		GambitState s = Gambit.peek(p);
		var exp = p.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.EXPERIMENTAL_STATE, null);
		if (s == null || !s.hasPower || exp != null && !exp.activePower.isEmpty()) {
			return;
		}
		boolean royal = GambitRoyalFlush.unlocked(p);
		VanillaHud.Stack st = VanillaHud.Stack.bottomRight(g, 6).keys(6);
		List<MoveListOverlay.Row> rows = new ArrayList<>();
		for (int i = 0; i < VanillaHud.ORDER.length; i++) {
			AbilitySlot slot = VanillaHud.ORDER[i];
			String id = GambitAbilityManager.moveFor(slot);
			int cd = Gambit.cooldownRemaining(p, id);
			boolean usable = (royal || !GambitAbilityManager.ROYAL.equals(id)) && (p.getAbilities().instabuild || s.charge + 1.0e-3f >= GambitAbilityManager.cost(id));
			// a short cooldown doesn't need a number on it
			st.slot(i, VanillaHud.keyLabel(slot), usable, false, Math.min(1f, cd / (float) GambitAbilityManager.maxCooldown(id)), cd > 20 ? VanillaHud.seconds(cd) : 0,
					0f, GambitAbilityManager.playing(p, id));
			if (GambitAbilityManager.CARDS.equals(id) && s.holdStart > 0L) {
				st.hold(i, Mth.clamp((mc.level.getGameTime() - s.holdStart) / (float) GambitConfig.FAN_HOLD, 0f, 1f));
			}
			Component name = Component.translatable("projecthero.gambit.ability." + id);
			rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(slot), royal || !GambitAbilityManager.ROYAL.equals(id) ? name
					: Component.translatable("hud.projecthero.gambit.locked", name), null));
		}
		st.meter(Component.translatable("hud.projecthero.gambit.charge"), Mth.clamp(s.charge / GambitConfig.CHARGE_MAX, 0f, 1f), Gambit.PINK,
				String.valueOf(Math.round(s.charge)), PINK_TEXT);
		st.title(Component.translatable("hud.projecthero.gambit.title"), PINK_TEXT);
		List<VanillaHud.Tag> tags = new ArrayList<>();
		int left = GambitConfig.ACE_EVERY - s.cards;
		tags.add(left <= 1 ? new VanillaHud.Tag(Component.translatable("hud.projecthero.gambit.ace_next").getString(), VanillaHud.GOLD)
				: new VanillaHud.Tag(Component.translatable("hud.projecthero.gambit.ace_in", left).getString(), VanillaHud.GREY));
		if (GambitDuo.active(p)) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.gambit.duo").getString(), 0xFF7CF08A));
		}
		st.tags(tags);
		st.moveList(rows);
	}
}
