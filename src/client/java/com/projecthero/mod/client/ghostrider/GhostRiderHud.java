package com.projecthero.mod.client.ghostrider;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.gui.MoveListOverlay;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.ghostrider.GhostRider;
import com.projecthero.mod.ghostrider.GhostRiderAbilities;
import com.projecthero.mod.ghostrider.GhostRiderAbilityManager;
import com.projecthero.mod.ghostrider.GhostRiderChainWear;
import com.projecthero.mod.ghostrider.GhostRiderConfig;
import com.projecthero.mod.ghostrider.data.GhostRiderState;
import com.projecthero.mod.ghostrider.entity.HellCycleEntity;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.visual.MutationMeters;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * v0.17.3: the Ghost Rider HUD on the Minecraft-style look of the newest powers ({@link VanillaHud.Stack}, bottom-right):
 * <pre>
 *   Half Spirit  Day: mortal                  v0.18.7: the form, and whether a killing blow kills him right now
 *   GHOST RIDER                               (Night: immortal / Reforming 2s / H: full Spirit at night in the Half Spirit)
 *   Vengeance [Meter ====---]  40             Vengeance (red; blue while his fire is)
 *   Hellfire  [Meter ======-]  84             Hellfire (orange); both in the Meter style (v0.18.11, user)
 *   +----+----+----+----+----+----+           R G Z X C V: shown move's cooldown (sweep + seconds), the Shift move's as the
 *   | R  | G  | Z  | X  | C  | V  |           durability bar; lit while that key's move runs (breath, hook, cyclone, bike,
 *   +----+----+----+----+----+----+           stare, rush, guard); yellow while Shift shows the Shift moves
 * </pre>
 * No H / N boxes: H is the change. Shown whenever you have the power, transformed or not (the human moves still use the keys; the chain's are greyed
 * out until he has the chain, and his R is the held breath).
 * Hold Left-Alt for the move names.
 */
public final class GhostRiderHud {
	private static final int NAME = 0xFFE2E2E2;
	private static final int HELLFIRE = 0xFFFF7A1A;
	private static final int VENGEANCE = 0xFFC81E1E;
	private static final int VENGEANCE_TEXT = 0xFFFF5050;
	private static final int BLUE = 0xFF45CCFF;

	private GhostRiderHud() {
	}

	private static final int FORM_FULL = 0xFFFF7A1A;
	private static final int FORM_HALF = 0xFFFFC040;
	private static final int FORM_HUMAN = 0xFFB0B0B0;
	private static final int IMMORTAL = 0xFFFF5050;
	private static final int MORTAL = 0xFFE2E2E2;

	/** v0.18.7 (user): the form, and a day/night word saying whether he can die right now. */
	static List<VanillaHud.Tag> statusTags(LocalPlayer p, GhostRiderState s) {
		List<VanillaHud.Tag> tags = new ArrayList<>();
		boolean night = GhostRider.night(p);
		String form = !s.transformed ? "human" : s.half ? "half" : "full";
		tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.ghost_rider.form." + form).getString(),
				!s.transformed ? FORM_HUMAN : s.half ? FORM_HALF : FORM_FULL));
		if (s.pillarUntil > 0L) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.ghost_rider.reforming",
					VanillaHud.seconds(GhostRider.pillarTicksLeft(p))).getString(), IMMORTAL));
		} else if (GhostRider.immortalNow(p)) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.ghost_rider.night_immortal").getString(), IMMORTAL));
		} else {
			tags.add(new VanillaHud.Tag(Component.translatable(night ? "hud.projecthero.ghost_rider.night_mortal"
					: "hud.projecthero.ghost_rider.day_mortal").getString(), MORTAL));
			if (night && s.transformed && s.half) {
				tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.ghost_rider.rise_hint").getString(), FORM_FULL));
			}
		}
		return tags;
	}

	/** A move's name for the list, grey while it needs the Spirit (inside an empty text: the list colours the outer one). */
	private static Component name(String id, boolean chain) {
		var name = Component.translatable("projecthero.ghost_rider.ability." + id);
		return chain || !GhostRiderAbilityManager.chainMove(id) ? name : Component.empty().append(name.withStyle(s -> s.withColor(0x7A7A7A)));
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		// v0.17.5 (user): a Secondary power with the keys (Power Armour, Falcon gear, the Symbiote suit over a Primary) owns the HUD
		if (com.projecthero.mod.client.gui.VanillaHud.secondaryOwnsHud()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.options.hideGui || !GhostRider.hasPower(p)) {
			return;
		}
		GhostRiderState s = p.getAttachedOrElse(ModAttachments.GHOST_RIDER_STATE, null);
		if (s == null) {
			return;
		}
		var exp = p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		if (exp != null && !exp.activePower.isEmpty()) {
			return;
		}
		long now = mc.level.getGameTime();
		boolean shift = p.isShiftKeyDown();
		boolean riding = p.getVehicle() instanceof HellCycleEntity;
		boolean blue = GhostRider.blue(p);
		boolean chain = GhostRiderChainWear.ready(s, now);
		VanillaHud.Stack st = VanillaHud.Stack.bottomRight(g, VanillaHud.ORDER.length).keys(VanillaHud.ORDER.length);
		for (int i = 0; i < VanillaHud.ORDER.length; i++) {
			AbilitySlot slot = VanillaHud.ORDER[i];
			String[] ids = GhostRiderAbilityManager.idsOf(slot, riding, chain);
			if (ids.length == 0) {
				continue;
			}
			String shown = ids[shift && ids.length > 1 ? 1 : 0];
			String other = ids.length > 1 ? ids[shift ? 0 : 1] : null;
			int cd = GhostRider.cooldownRemaining(p, shown);
			float frac = cd / (float) Math.max(1, GhostRiderAbilityManager.maxCooldown(shown));
			float otherFrac = other == null ? 0f
					: GhostRider.cooldownRemaining(p, other) / (float) Math.max(1, GhostRiderAbilityManager.maxCooldown(other));
			boolean active = (slot == AbilitySlot.SLOT_1 && s.blasting)
					|| (slot == AbilitySlot.SLOT_2 && (s.spinUntil > now || s.hookTarget != -1))
					|| (slot == AbilitySlot.SLOT_3 && p.getVehicle() instanceof HellCycleEntity)
					|| (slot == AbilitySlot.SLOT_4 && (s.stareTarget != -1 || s.judgeAt != 0L))
					|| (slot == AbilitySlot.SLOT_5 && com.projecthero.mod.ghostrider.GhostRiderRide.riding(p))
					|| (slot == AbilitySlot.SLOT_6 && s.guardUntil > now);
			boolean usable = (blue || !GhostRiderAbilities.JUDGEMENT.equals(shown)) && (chain || !GhostRiderAbilityManager.chainMove(shown)); // v0.18.11: only while his fire is blue
			st.slot(i, VanillaHud.keyLabel(slot), usable, shift, Math.min(1f, frac), VanillaHud.seconds(cd), Math.min(1f, otherFrac), active);
		}

		st.meter(Component.translatable("hud.projecthero.ghost_rider.hellfire"), s.hellfire / GhostRiderConfig.HELLFIRE_MAX, HELLFIRE,
				String.valueOf(Math.round(s.hellfire)), HELLFIRE, MutationMeters.Style.METER);
		st.meter(Component.translatable("hud.projecthero.ghost_rider.vengeance"), s.vengeance / GhostRiderConfig.VENGEANCE_MAX, blue ? BLUE : VENGEANCE,
				blue ? VanillaHud.seconds((int) (s.blueUntil - now)) + "s" : String.valueOf(Math.round(s.vengeance)), blue ? BLUE : VENGEANCE_TEXT, MutationMeters.Style.METER);
		st.title(Component.translatable("hud.projecthero.ghost_rider.title"), NAME);
		st.tags(statusTags(p, s));

		if (MoveListOverlay.held()) {
			List<MoveListOverlay.Row> rows = new ArrayList<>();
			for (AbilitySlot slot : VanillaHud.ORDER) {
				String[] ids = GhostRiderAbilityManager.idsOf(slot, riding, chain);
				if (ids.length > 0) {
					rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(slot), name(ids[0], chain), ids.length > 1 ? name(ids[1], chain) : null));
				}
			}
			st.moveList(rows);
		}
	}
}
