package com.projecthero.mod.client.stand;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.client.gui.MoveListOverlay;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.stand.StandAbilityManager;
import com.projecthero.mod.stand.StandConfig;
import com.projecthero.mod.stand.Mandom;
import com.projecthero.mod.stand.StandType;
import com.projecthero.mod.stand.Stands;
import com.projecthero.mod.stand.Tusk;
import com.projecthero.mod.stand.data.StandState;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * v0.17.2 (user: "give stand powers the new Minecraft style hud that the omnitrix has"): the Stand HUD, bottom-right, drawn from the
 * game's own pieces ({@link VanillaHud}):
 * <pre>
 *   Stamina [boss bar ========-----] 87    a purple boss bar and shadowed text
 *   +----+----+----+----+----+----+        the six keys, a short hotbar: R G Z X C V, yellow while Shift shows the Shift moves;
 *   | R  | G  | Z  | X  | C  | V  |        the shown move's cooldown as the item-cooldown sweep and a stack count, the other
 *   +----+----+----+----+----+----+        move's as a durability bar, the selection frame on a move that is running
 * </pre>
 * No H / N slots: H summons, N poses. Hold Left-Alt for the move names.
 */
public final class StandHud {
	private static final int MARGIN = 4;
	private static final int WIDTH = VanillaHud.width(6);
	private static final int STAMINA = 0x9A5CFF;

	/** Set only by the client screenshot harness: the HUD draws as if the player were sneaking. */
	public static volatile boolean forceShift;

	/** Boxes left to right: R G Z X C V (slots 1, 2, 4, 3, 6, 5). */
	private static final AbilitySlot[] SLOTS = { AbilitySlot.SLOT_1, AbilitySlot.SLOT_2, AbilitySlot.SLOT_4, AbilitySlot.SLOT_3,
			AbilitySlot.SLOT_6, AbilitySlot.SLOT_5 };

	private StandHud() {
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		// v0.17.5 (user): a Secondary power with the keys (Power Armour, Falcon gear, the Symbiote suit over a Primary) owns the HUD
		if (com.projecthero.mod.client.gui.VanillaHud.secondaryOwnsHud()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.options.hideGui || !Stands.hasPower(p) || TuskAwakening.active()) {
			return;
		}
		StandState s = Stands.peek(p);
		if (s == null) {
			return;
		}
		var exp = p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		if (exp != null && !exp.activePower.isEmpty()) {
			return;
		}
		long now = mc.level.getGameTime();
		int x0 = g.guiWidth() - MARGIN - WIDTH;
		int bottom = g.guiHeight() - MARGIN;
		// on a narrow window it would sit on the right end of the hotbar (and the food bar above it): lift it clear
		if (x0 < g.guiWidth() / 2 + 91 + 2) {
			bottom = g.guiHeight() - 41;
		}
		int y0 = bottom - VanillaHud.HEIGHT;
		StandType type = Stands.type(p);
		StandType view = type == null ? null : type.shown(s); // Tusk: only the current Act's moves
		keys(g, p, s, type, view, now, x0, y0);
		int by = y0 - 8;
		VanillaHud.meter(g, x0, by, WIDTH, Component.translatable("hud.projecthero.stand.stamina"), s.stamina / StandConfig.STAMINA_MAX,
				type == null ? STAMINA : type.colour(), String.valueOf(Math.round(s.stamina)), VanillaHud.WHITE);
		// v0.18.2: Tusk's Act and XP and its nails; Mandom's cylinder
		if (type == StandType.TUSK) {
			int act = s.tuskAct;
			int next = act >= 4 ? 0 : Tusk.xpFor(act + 1);
			float frac = act >= 4 ? 1f : Math.clamp((s.tuskXp - Tusk.xpFor(act)) / (float) Math.max(1, next - Tusk.xpFor(act)), 0f, 1f);
			by -= 12;
			VanillaHud.meter(g, x0, by, WIDTH, Component.translatable("hud.projecthero.tusk.act", act), frac, 0xF2C230,
					act >= 4 ? Component.translatable("hud.projecthero.tusk.max").getString() : s.tuskXp + "/" + next, VanillaHud.WHITE);
			by -= 12;
			float tea = Tusk.teaAge(p, 0f);
			if (Tusk.freeNails(s, now)) { // Herbal Tea: the free-nails window runs down in gold
				float left = s.freeNailsUntil - now;
				VanillaHud.meter(g, x0, by, WIDTH, Component.translatable("hud.projecthero.tusk.nails_free"), left / Tusk.TEA_FREE_NAILS, 0xF2C230,
						String.format(java.util.Locale.ROOT, "%.1fs", left / 20f), VanillaHud.WHITE);
			} else if (tea >= 0f) {
				VanillaHud.meter(g, x0, by, WIDTH, Component.translatable("hud.projecthero.tusk.tea"), tea / Tusk.TEA_DRINK, 0x9CCB5A,
						String.format(java.util.Locale.ROOT, "%.1fs", (Tusk.TEA_DRINK - tea) / 20f), VanillaHud.WHITE);
			} else {
				VanillaHud.meter(g, x0, by, WIDTH, Component.translatable("hud.projecthero.tusk.nails"), s.nails / (float) Tusk.NAILS, 0xFF7FC8,
						String.valueOf(s.nails), VanillaHud.WHITE);
			}
		} else if (type == StandType.MANDOM) {
			boolean reloading = s.reloadUntil > now;
			by -= 12;
			VanillaHud.meter(g, x0, by, WIDTH, Component.translatable("hud.projecthero.mandom.rounds"), s.rounds / (float) Mandom.ROUNDS, 0xC8B08A,
					reloading ? Component.translatable("hud.projecthero.mandom.reloading").getString() : s.rounds + "/" + Mandom.ROUNDS,
					reloading ? VanillaHud.GREY : VanillaHud.WHITE);
		}
		int top = by - 4;
		if (MoveListOverlay.held()) {
			List<MoveListOverlay.Row> rows = new ArrayList<>();
			for (AbilitySlot slot : SLOTS) {
				String[] ids = StandAbilityManager.idsOf(view, slot);
				if (ids.length > 0 && !(ids[0].isEmpty() && ids[1].isEmpty())) {
					// v0.17.3: R carries two moves: "Platinum Smash / hold: ORA Barrage"
					String hold = StandAbilityManager.holdIdOf(view, slot);
					Component plain = ids[0].isEmpty() ? Component.literal("-")
							: hold != null
									? Component.translatable("hud.projecthero.stand.tap_hold", Component.translatable(StandAbilityManager.nameKey(view, ids[0])),
											Component.translatable(StandAbilityManager.nameKey(view, hold)))
									: Component.translatable(StandAbilityManager.nameKey(view, ids[0]));
					rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(slot), plain,
							ids.length > 1 && !ids[1].isEmpty() ? Component.translatable(StandAbilityManager.nameKey(view, ids[1])) : null));
				}
			}
			MoveListOverlay.draw(g, x0 + WIDTH, top, rows);
		}
	}

	private static void keys(GuiGraphics g, LocalPlayer p, StandState s, StandType type, StandType view, long now, int x0, int y0) {
		boolean shift = forceShift || p.isShiftKeyDown();
		VanillaHud.strip(g, x0, y0, SLOTS.length);
		for (int i = 0; i < SLOTS.length; i++) {
			AbilitySlot slot = SLOTS[i];
			String[] ids = StandAbilityManager.idsOf(view, slot);
			// v0.17.5 split cooldowns: the plain view shows the tap's cooldown, or the hold's (R: the barrage) when only it is cooling
			String hold = StandAbilityManager.holdIdOf(view, slot);
			String plain = hold != null && Stands.cooldownRemaining(p, ids[0]) <= 0 && Stands.cooldownRemaining(p, hold) > 0 ? hold : ids[0];
			String shown = shift ? ids[1] : plain, other = shift ? plain : ids[1];
			int cd = Stands.cooldownRemaining(p, shown);
			float frac = shown.isEmpty() ? 0f : Math.min(1f, cd / (float) Math.max(1, StandAbilityManager.maxCooldown(view, shown)));
			float otherFrac = other.isEmpty() ? 0f
					: Math.min(1f, Stands.cooldownRemaining(p, other) / (float) Math.max(1, StandAbilityManager.maxCooldown(view, other)));
			boolean usable = !shown.isEmpty() && (type != StandType.TUSK || tuskUsable(p, shown));
			boolean humanoid = type == null || type.humanoid();
			boolean active = !humanoid ? (type == StandType.MANDOM && slot == AbilitySlot.SLOT_1 && s.fanLeft > 0)
					|| (type == StandType.TUSK && (slot == AbilitySlot.SLOT_5 && Tusk.teaAge(p, 0f) >= 0f || slot == AbilitySlot.SLOT_1 && s.rushing
							|| slot == AbilitySlot.SLOT_3 && (Tusk.look(p).gliding() || Tusk.look(p).travelAt() != 0L) || slot == AbilitySlot.SLOT_6 && Tusk.look(p).sunkAt() != 0L
							|| slot == AbilitySlot.SLOT_4 && Tusk.look(p).beat() >= 0))
					: (slot == AbilitySlot.SLOT_1 && (s.rushing || s.smashStep > 0))
					|| (slot == AbilitySlot.SLOT_2 && s.chaseStart != 0L)
					|| (slot == AbilitySlot.SLOT_3 && (s.leapRebounds >= 0 || s.dashUntil > now))
					|| (slot == AbilitySlot.SLOT_4 && (s.chargeStart != 0L || com.projecthero.mod.client.stand.TimeStopClient.casterIsLocal()))
					|| (slot == AbilitySlot.SLOT_5 && (s.guarding || s.grabbedEntity != -1))
					|| (slot == AbilitySlot.SLOT_6 && s.inhaleUntil > now);
			VanillaHud.slot(g, x0, y0, i, keyLabel(slot), usable, shift, frac, cd > 0 ? (cd + 19) / 20 : 0, otherFrac, active);
		}
	}

	/** Tusk: Golden Spin draws greyed off horseback. */
	private static boolean tuskUsable(LocalPlayer p, String id) {
		return !com.projecthero.mod.stand.StandMove.TUSK_GOLDEN_SPIN.equals(id)
				|| p.getVehicle() instanceof net.minecraft.world.entity.animal.horse.AbstractHorse;
	}

	private static String keyLabel(AbilitySlot slot) {
		String text = ModKeyBindings.ABILITY_SLOTS[slot.ordinal()].getTranslatedKeyMessage().getString();
		return text.length() > 2 ? text.substring(0, 2) : text;
	}
}
