package com.projecthero.mod.client.doomarmour;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.gui.MoveListOverlay;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.doomarmour.DoomArmour;
import com.projecthero.mod.doomarmour.DoomArmourConfig;
import com.projecthero.mod.doomarmour.DoomArmourKeys;
import com.projecthero.mod.doomarmour.data.DoomArmourState;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.visual.MutationMeters;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * v0.18.11: the HUD of Doom's Armour on the shared look ({@link VanillaHud.Stack}): the mode as the title, the Reactor and Sorcery Meters (the
 * bar in use bright, a burnt-out one grey with the seconds left), the Force Field while it is up, and the six keys of the mode.
 */
public final class DoomArmourHud {
	private static final int GREEN = 0xFF3CFF6A, VIOLET = 0xFFB070FF, FIELD = 0xFFA8FFC8, OUT = 0xFF6A6A6A;

	private DoomArmourHud() {
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (VanillaHud.secondaryOwnsHud() || p == null || mc.level == null || mc.options.hideGui) {
			return;
		}
		DoomArmourState s = DoomArmour.peek(p);
		var exp = p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		if (s == null || !s.hasPower || exp != null && !exp.activePower.isEmpty()) {
			return;
		}
		boolean shift = p.isShiftKeyDown();
		VanillaHud.Stack st = VanillaHud.Stack.bottomRight(g, VanillaHud.ORDER.length).keys(VanillaHud.ORDER.length);
		for (int i = 0; i < VanillaHud.ORDER.length; i++) {
			AbilitySlot slot = VanillaHud.ORDER[i];
			if (slot == AbilitySlot.SLOT_5) {
				st.slot(i, VanillaHud.keyLabel(slot), true, shift && s.worn, 0f, 0, 0f, s.worn && s.sorcery);
				continue;
			}
			String plain = DoomArmourKeys.moveFor(slot, false, s.sorcery), other = DoomArmourKeys.moveFor(slot, true, s.sorcery);
			String shown = shift ? other : plain, hidden = shift ? plain : other;
			boolean two = plain != null && other != null && !plain.equals(other);
			if (shown == null) {
				shown = plain;
			}
			if (shown == null) {
				continue;
			}
			int cd = DoomArmour.cooldownRemaining(p, shown);
			boolean usable = s.worn && s.rank >= DoomArmourKeys.rankFor(shown) && DoomArmour.burnout(p, s.sorcery) <= 0 && affordable(s, shown);
			boolean active = shown.equals(DoomArmourKeys.FIELD) && DoomArmour.fieldUp(p) || shown.equals(DoomArmourKeys.FLIGHT) && s.flying
					|| shown.equals(DoomArmourKeys.BEAM) && s.animId == DoomArmourState.ANIM_BEAM;
			st.slot(i, VanillaHud.keyLabel(slot), usable, shift && two, frac(cd, shown), VanillaHud.seconds(cd),
					two ? frac(DoomArmour.cooldownRemaining(p, hidden), hidden) : 0f, active);
		}
		bar(st, p, s, true);
		bar(st, p, s, false);
		if (DoomArmour.fieldUp(p)) {
			st.meter(Component.translatable("projecthero.doom_armour.ability.force_field"), s.field / DoomArmourConfig.FIELD_SOAK, FIELD,
					String.valueOf(Math.round(s.field)), FIELD, MutationMeters.Style.METER);
		}
		st.title(!s.worn ? Component.translatable("projecthero.hero_tier.doctor_doom")
				: Component.translatable("message.projecthero.doom_armour." + (s.sorcery ? "mode_sorcery" : "mode_tech")),
				!s.worn ? 0xFFE2E2E2 : s.sorcery ? VIOLET : GREEN);
		if (MoveListOverlay.held()) {
			st.moveList(rows(s));
		}
	}

	private static boolean affordable(DoomArmourState s, String move) {
		float cost = DoomArmourKeys.cost(move);
		return move.equals(DoomArmourKeys.LEGION) ? Math.min(s.reactor, s.sorceryBar) >= cost : (s.sorcery ? s.sorceryBar : s.reactor) >= cost;
	}

	private static float frac(int cd, String move) {
		return Math.min(1f, cd / (float) Math.max(1, DoomArmourKeys.cooldown(move)));
	}

	private static void bar(VanillaHud.Stack st, LocalPlayer p, DoomArmourState s, boolean sorcery) {
		int out = DoomArmour.burnout(p, sorcery);
		float v = sorcery ? s.sorceryBar : s.reactor;
		int colour = out > 0 ? OUT : sorcery ? VIOLET : GREEN;
		if (out <= 0 && s.worn && s.sorcery != sorcery) {
			colour = 0xFF000000 | (colour >> 1 & 0x7F7F7F) + 0x202020; // resting
		}
		st.meter(Component.translatable("projecthero.doom_armour.bar." + (sorcery ? "sorcery" : "reactor")), out > 0 ? 1f : v / DoomArmourConfig.BAR_MAX, colour,
				out > 0 ? VanillaHud.seconds(out) + "s" : String.valueOf(Math.round(v)), colour, MutationMeters.Style.METER);
	}

	private static List<MoveListOverlay.Row> rows(DoomArmourState s) {
		List<MoveListOverlay.Row> rows = new ArrayList<>();
		for (AbilitySlot slot : VanillaHud.ORDER) {
			String a = slot == AbilitySlot.SLOT_5 ? DoomArmourKeys.MODE : DoomArmourKeys.moveFor(slot, false, s.sorcery);
			String b = slot == AbilitySlot.SLOT_5 ? DoomArmourKeys.LOOK : DoomArmourKeys.moveFor(slot, true, s.sorcery);
			if (a != null) {
				rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(slot), name(a), b == null || b.equals(a) ? null : name(b)));
			}
		}
		return rows;
	}

	private static Component name(String move) {
		return Component.translatable("projecthero.doom_armour.ability." + move);
	}
}
