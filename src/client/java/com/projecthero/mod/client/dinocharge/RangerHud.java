package com.projecthero.mod.client.dinocharge;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.client.gui.MoveListOverlay;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.dinocharge.DinoCharge;
import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.dinocharge.RangerKitApi;
import com.projecthero.mod.dinocharge.RangerKits;
import com.projecthero.mod.dinocharge.RangerPhrases;
import com.projecthero.mod.dinocharge.Rangers;
import com.projecthero.mod.dinocharge.data.RangerState;
import com.projecthero.mod.dinocharge.kit.RangerKit;
import com.projecthero.mod.dinocharge.zord.Zords;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.visual.MutationMeters;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * v0.18.7: the Dino Charge HUD (bottom-right, its own now -- it used to be the Miraculous HUD):
 * <pre>
 *   Say "Dino Charger, ready! Energize!"        (not morphed; wrapped)
 *   [Zord: out] [Super: 2:14] [Bond +10%]       status tags
 *   Super  [Meter =========-]  31               Super Charge's time left (while it is on)
 *   Zord   [Meter =====-----] 180               riding: the Zord's / the Megazord's health
 *   Red Ranger                                  the Ranger, in the Energem colour (grey while not morphed)
 *   +--+--+--+--+--+--+
 *   |R |G |Z |X |C |V |                         the kit's keys, or the Zord's while riding; Z fills while Shift + Z is held
 *   +--+--+--+--+--+--+
 * </pre>
 * No H / N boxes. Hold Left-Alt for the move names. Also the morph flash and the Shift+N take-off bar.
 */
public final class RangerHud {
	private static final AbilitySlot[] SLOTS = VanillaHud.ORDER;
	/** The Z box (Shift + hold Z fills it) and the V box (hold V: Megazord Formation). */
	static final int Z_BOX = 2, V_BOX = 5;

	public static volatile boolean forceShift;

	private RangerHud() {
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		if (VanillaHud.secondaryOwnsHud()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || mc.options.hideGui) {
			return;
		}
		RangerState s = Rangers.peek(mc.player);
		Energem e = Rangers.energem(mc.player);
		if (s == null || e == null) {
			return;
		}
		float partial = delta.getGameTimeDeltaPartialTick(false);
		float takeOff = com.projecthero.mod.client.miraculous.MiraculousHud.takeOffProgress;
		if (takeOff > 0f) {
			takeOffBar(g, mc, e, takeOff);
		}
		flash(g, mc, s, e, partial);
		var exp = mc.player.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.EXPERIMENTAL_STATE, null);
		if (exp != null && !exp.activePower.isEmpty()) {
			return;
		}
		long now = mc.level.getGameTime();
		boolean on = s.transformed;
		boolean shift = forceShift || mc.player.isShiftKeyDown();
		VanillaHud.Stack stack = VanillaHud.Stack.bottomRight(g, SLOTS.length);
		stack.keys(SLOTS.length);
		boolean riding = on && ZordHud.keys(stack, mc.player, shift);
		RangerKitApi kit = RangerKits.of(e);
		if (!riding) {
			for (int i = 0; i < SLOTS.length; i++) {
				AbilitySlot slot = SLOTS[i];
				String[] ids = kit.idsOf(slot);
				if (ids.length == 0) {
					continue;
				}
				boolean showShift = shift && ids.length > 1;
				String shown = ids[showShift ? 1 : 0];
				String other = ids.length > 1 ? ids[showShift ? 0 : 1] : null;
				int cd = Rangers.cooldownRemaining(mc.player, shown);
				float frac = Math.min(1f, cd / (float) Math.max(1, kit.maxCooldown(shown)));
				float otherFrac = other == null ? 0f
						: Math.min(1f, Rangers.cooldownRemaining(mc.player, other) / (float) Math.max(1, kit.maxCooldown(other)));
				boolean active = on && (kit.active(mc.player, slot) || (shown.equals(RangerKit.SUPER) && DinoCharge.superCharged(mc.player)));
				stack.slot(i, VanillaHud.keyLabel(slot), on, showShift, frac, VanillaHud.seconds(cd), otherFrac, active);
			}
		}
		// Shift + hold Z: the summon / dismiss fill on the Z box; hold V: the Megazord call on the V box
		stack.hold(Z_BOX, Zords.holdProgress(mc.player));
		stack.hold(V_BOX, Zords.formationHoldProgress(mc.player));

		// the Zord's / Megazord's health while riding (Meter)
		ZordHud.health(stack, mc.player);
		// Super Charge (Meter) while it is on
		int superLeft = DinoCharge.superTicksLeft(mc.player);
		if (superLeft > 0) {
			stack.meter(Component.translatable("hud.projecthero.dinocharge.super_meter"), Mth.clamp(superLeft / (float) DinoCharge.SUPER_TICKS, 0f, 1f),
					0xFFD040, String.valueOf((superLeft + 19) / 20), VanillaHud.GOLD, MutationMeters.Style.METER);
		}
		stack.title(Rangers.rangerName(e), on ? (e.glow() | 0xFF000000) : VanillaHud.GREY);

		// status tags (wrapped to the column)
		List<VanillaHud.Tag> tags = new ArrayList<>();
		tags.add(new VanillaHud.Tag(Zords.statusLine(mc.player).getString(), Zords.statusColour(mc.player)));
		if (superLeft <= 0) {
			int scd = DinoCharge.superCooldownLeft(mc.player);
			tags.add(scd > 0
					? new VanillaHud.Tag(Component.translatable("hud.projecthero.dinocharge.super_cd", clock(scd)).getString(), VanillaHud.GREY)
					: new VanillaHud.Tag(Component.translatable("hud.projecthero.dinocharge.super_ready").getString(), VanillaHud.GOLD));
		}
		int bond = DinoCharge.bond(mc.player);
		if (on && bond > 0) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.dinocharge.bond", bond,
					Math.round(bond * DinoCharge.BOND_STEP * 100)).getString(), VanillaHud.GREEN));
		}
		stack.tags(tags);
		if (!on) {
			stack.wrapped(Component.translatable("hud.projecthero.dinocharge.say", RangerPhrases.MORPH), VanillaHud.GREY);
		}

		if (MoveListOverlay.held()) {
			List<MoveListOverlay.Row> rows = ZordHud.moveList(mc.player);
			if (rows == null) {
				rows = new ArrayList<>();
				for (AbilitySlot slot : SLOTS) {
					String[] ids = kit.idsOf(slot);
					if (ids.length == 0) {
						continue;
					}
					rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(slot), Component.translatable("projecthero.miraculous.ability." + ids[0]),
							ids.length > 1 ? Component.translatable("projecthero.miraculous.ability." + ids[1]) : null));
				}
			}
			stack.moveList(rows);
		}
	}

	static String clock(int ticks) {
		int sec = (ticks + 19) / 20;
		return sec >= 60 ? String.format("%d:%02d", sec / 60, sec % 60) : sec + "s";
	}

	private static void takeOffBar(GuiGraphics g, Minecraft mc, Energem e, float progress) {
		int w = 100;
		int x = (g.guiWidth() - w) / 2;
		int y = g.guiHeight() - 62;
		Component label = Component.translatable("message.projecthero.dinocharge.take_off_bar");
		g.drawString(mc.font, label, (g.guiWidth() - mc.font.width(label)) / 2, y - 11, VanillaHud.WHITE, true);
		VanillaHud.bar(g, x, y, w, Math.min(1f, progress), e.glow());
	}

	/** The holder's own screen flash at the morph's flash and on powering down. */
	private static void flash(GuiGraphics g, Minecraft mc, RangerState s, Energem e, float partial) {
		float age = (float) (mc.level.getGameTime() - s.formChangeAt) + partial;
		float a;
		if (s.transformed && s.animId == RangerState.ANIM_TRANSFORM) {
			a = 1f - Math.abs(age - Rangers.FLASH_TICK - 1f) / 4f;
		} else if (!s.transformed && s.animId == RangerState.ANIM_DETRANSFORM) {
			a = 1f - age / 6f;
		} else {
			return;
		}
		if (a <= 0f || s.formChangeAt <= 0L) {
			return;
		}
		int alpha = (int) (Math.min(1f, a) * 150f);
		int rgb = (e.glow() & 0xFFFFFF);
		int r = 255 - ((255 - ((rgb >> 16) & 0xFF)) / 3);
		int gg = 255 - ((255 - ((rgb >> 8) & 0xFF)) / 3);
		int b = 255 - ((255 - (rgb & 0xFF)) / 3);
		g.fill(0, 0, g.guiWidth(), g.guiHeight(), (alpha << 24) | (r << 16) | (gg << 8) | b);
	}
}
