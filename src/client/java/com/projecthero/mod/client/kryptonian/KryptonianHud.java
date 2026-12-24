package com.projecthero.mod.client.kryptonian;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.gui.MoveListOverlay;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.visual.MutationMeters;
import com.projecthero.mod.kryptonian.Kryptonian;
import com.projecthero.mod.kryptonian.KryptonianAbilityManager;
import com.projecthero.mod.kryptonian.KryptonianConfig;
import com.projecthero.mod.kryptonian.data.KryptonianState;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * v0.17.3: the Kryptonian HUD on the Minecraft-style look of the newest powers ({@link VanillaHud.Stack}, bottom-right):
 * <pre>
 *   KRYPTONIAN                               the title (green while weakened by Kryptonite, grey while burnt out)
 *   Burnout [Meter    =====---]  12s         only while the Solar Flare burn-out runs
 *   Flare   [Meter    =======-]  70%         only while the Solar Flare charges
 *   Solar   [Meter    ========]  84          Solar Energy (out of 100); v0.18.11 (user): every bar is the Meter style
 *   +----+----+----+----+----+----+          R G Z X C V: the shown move's cooldown (sweep + seconds), the Shift move's as the
 *   | R  | G  | Z  | X  | C  | V  |          durability bar; lit while Heat Vision / Freeze Breath (or the Flare charge) / X-Ray
 *   +----+----+----+----+----+----+          is on; greyed while weakened or burnt out; yellow while Shift shows the Shift moves
 * </pre>
 * No H / N boxes: H is the power wheel and N does nothing for him. Hold Left-Alt for the move names.
 */
public final class KryptonianHud {
	private static final int SOLAR = 0xFFFFC83C;
	private static final int SOLAR_KRYPTONITE = 0xFF5CFF4A;
	private static final int SOLAR_POWERED = 0xFFFFE58A;
	private static final int FLARE = 0xFFFFF2C0;
	private static final int BURNT_OUT = 0xFF7A7A7A;
	private static final int NAME = 0xFFE2E2E2;
	private static final int SPEED = 0xFF7FD4FF;

	private KryptonianHud() {
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		// v0.17.5 (user): a Secondary power with the keys (Power Armour, Falcon gear, the Symbiote suit over a Primary) owns the HUD
		if (com.projecthero.mod.client.gui.VanillaHud.secondaryOwnsHud()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.options.hideGui || !Kryptonian.hasPower(p)) {
			return;
		}
		KryptonianState s = p.getAttachedOrElse(ModAttachments.KRYPTONIAN_STATE, null);
		if (s == null) {
			return;
		}
		// a selected mutation owns the slots (and draws its own HUD) -- nothing to show for the Kryptonian keys then
		var exp = p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		if (exp != null && !exp.activePower.isEmpty()) {
			return;
		}
		long now = mc.level.getGameTime();
		boolean weak = s.weakened;
		boolean burnt = s.depoweredUntil > now;
		boolean shift = p.isShiftKeyDown();
		VanillaHud.Stack st = VanillaHud.Stack.bottomRight(g, VanillaHud.ORDER.length).keys(VanillaHud.ORDER.length);
		for (int i = 0; i < VanillaHud.ORDER.length; i++) {
			AbilitySlot slot = VanillaHud.ORDER[i];
			String[] ids = KryptonianAbilityManager.idsFor(p, slot); // v0.18.11: what the key does right now (flying, hands full)
			if (ids.length == 0) {
				continue;
			}
			String shown = ids[shift && ids.length > 1 ? 1 : 0];
			String other = ids.length > 1 ? ids[shift ? 0 : 1] : null;
			int cd = Kryptonian.cooldownRemaining(p, shown);
			float frac = cd / (float) Math.max(1, KryptonianAbilityManager.maxCooldown(shown));
			float otherFrac = other == null ? 0f
					: Kryptonian.cooldownRemaining(p, other) / (float) Math.max(1, KryptonianAbilityManager.maxCooldown(other));
			// v0.18.11: the move on the key's hold shares the small bar
			String hold = KryptonianAbilityManager.holdId(p, slot);
			if (hold != null) {
				otherFrac = Math.max(otherFrac, Kryptonian.cooldownRemaining(p, hold) / (float) Math.max(1, KryptonianAbilityManager.maxCooldown(hold)));
			}
			String shiftHold = KryptonianAbilityManager.shiftHoldId(slot);
			if (shiftHold != null) {
				otherFrac = Math.max(otherFrac, Kryptonian.cooldownRemaining(p, shiftHold) / (float) Math.max(1, KryptonianAbilityManager.maxCooldown(shiftHold)));
			}
			boolean active = slot == AbilitySlot.SLOT_5 && s.superSpeedEnds > now || (slot == AbilitySlot.SLOT_2 && s.heatVision)
					|| (slot == AbilitySlot.SLOT_4 && (s.breathing || s.flareChargeStart > 0L))
					|| (slot == AbilitySlot.SLOT_5 && s.xray);
			st.slot(i, VanillaHud.keyLabel(slot), !(weak || burnt), shift, Math.min(1f, frac), VanillaHud.seconds(cd), Math.min(1f, otherFrac), active);
			if (slot == AbilitySlot.SLOT_1 && s.chargeKind == KryptonianState.CHARGE_PUNCH) {
				st.hold(i, Mth.clamp((now - s.chargeStart) / (float) KryptonianConfig.CHARGE_FULL_TICKS, 0f, 1f));
			} else if (slot == AbilitySlot.SLOT_5 && s.chargeKind == KryptonianState.CHARGE_SUPER_SPEED) {
				st.hold(i, Mth.clamp((now - s.chargeStart) / (float) KryptonianConfig.SUPER_SPEED_HOLD_TICKS, 0f, 1f));
			} else if (slot == AbilitySlot.SLOT_3 && s.chargeKind == KryptonianState.CHARGE_MOON) {
				st.hold(i, Mth.clamp((now - s.chargeStart) / (float) KryptonianConfig.MOON_CHARGE_TICKS, 0f, 1f));
			}
		}

		// Meter-style bars above the keys, bottom-up: Solar, then the Flare charge and the burn-out while they run
		int solarColour = weak ? SOLAR_KRYPTONITE : Kryptonian.sunPowered(p) ? SOLAR_POWERED : SOLAR; // v0.18.11: brighter while the sun powers him
		st.meter(Component.translatable("hud.projecthero.kryptonian.solar"), s.solar / KryptonianConfig.SOLAR_MAX, solarColour,
				String.valueOf(Math.round(s.solar)), solarColour, MutationMeters.Style.METER);
		if (s.flareChargeStart > 0L) {
			float f = Mth.clamp((now - s.flareChargeStart) / (float) KryptonianConfig.FLARE_CHARGE_TICKS, 0f, 1f);
			st.meter(Component.translatable("hud.projecthero.kryptonian.flare"), f, FLARE, Math.round(f * 100) + "%", FLARE,
					MutationMeters.Style.METER);
		}
		if (s.chargeKind == KryptonianState.CHARGE_MOON) {
			float f = Mth.clamp((now - s.chargeStart) / (float) KryptonianConfig.MOON_CHARGE_TICKS, 0f, 1f);
			st.meter(Component.translatable("hud.projecthero.kryptonian.moonshot"), f, FLARE, Math.round(f * 100) + "%", FLARE,
					MutationMeters.Style.METER);
		}
		if (s.superSpeedEnds > now) {
			int left = (int) (s.superSpeedEnds - now);
			st.meter(Component.translatable("hud.projecthero.kryptonian.super_speed"), left / (float) KryptonianConfig.SUPER_SPEED_TICKS, SPEED,
					VanillaHud.seconds(left) + "s", SPEED, MutationMeters.Style.METER);
		}
		if (s.heldId >= 0 && s.grabEnds > now) {
			int left = (int) (s.grabEnds - now);
			st.meter(Component.translatable("hud.projecthero.kryptonian.hold"), left / (float) KryptonianConfig.GRAB_FIGHT_TICKS, NAME,
					VanillaHud.seconds(left) + "s", NAME, MutationMeters.Style.METER);
		}
		if (burnt) {
			long left = s.depoweredUntil - now;
			st.meter(Component.translatable("hud.projecthero.kryptonian.burnout"), left / (float) KryptonianConfig.FLARE_DEPOWER_TICKS, BURNT_OUT,
					VanillaHud.seconds((int) left) + "s", VanillaHud.GREY, MutationMeters.Style.METER);
		}
		st.title(Component.translatable("hud.projecthero.kryptonian.title"), weak ? SOLAR_KRYPTONITE : burnt ? BURNT_OUT : NAME);

		if (MoveListOverlay.held()) {
			List<MoveListOverlay.Row> rows = new ArrayList<>();
			for (AbilitySlot slot : VanillaHud.ORDER) {
				String[] ids = KryptonianAbilityManager.idsFor(p, slot);
				if (ids.length > 0) {
					String hold = KryptonianAbilityManager.holdId(p, slot);
					String shiftHold = KryptonianAbilityManager.shiftHoldId(slot);
					rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(slot), Component.translatable("projecthero.kryptonian.ability." + ids[0]),
							ids.length > 1 ? Component.translatable("projecthero.kryptonian.ability." + ids[1]) : null,
							shiftHold != null ? Component.translatable("hud.projecthero.kryptonian.shift_hold_move",
									Component.translatable("projecthero.kryptonian.ability." + shiftHold))
									: hold == null ? null : Component.translatable("hud.projecthero.kryptonian.hold_move",
									Component.translatable("projecthero.kryptonian.ability." + hold))));
				}
			}
			st.moveList(rows);
		}
	}
}
