package com.projecthero.mod.client.cyborg;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.gui.MoveListOverlay;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.cyborg.Cyborg;
import com.projecthero.mod.cyborg.CyborgAbilities;
import com.projecthero.mod.cyborg.CyborgAbilityManager;
import com.projecthero.mod.cyborg.CyborgConfig;
import com.projecthero.mod.cyborg.data.CyborgState;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.visual.MutationMeters;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * v0.17.3: the Cyborg HUD on the Minecraft-style look of the newest powers ({@link VanillaHud.Stack}, bottom-right):
 * <pre>
 *   CYBORG
 *   Matrix [Hairline =====---]  40      the Defense Matrix's pool, only while it is up
 *   Cannon [Hairline =======-]  70%     the Sonic Cannon charge, only while it charges
 *   Core   [Hairline ========]  84      the Power Core (blue), in the Hairline style it always had
 *   +----+----+----+----+----+----+     R G Z X C V: shown move's cooldown (sweep + seconds), the Shift move's as the durability
 *   | R  | G  | Z  | X  | C  | V  |     bar; lit while the cannon charges / the saw spins / the jet dash / the scan / the
 *   +----+----+----+----+----+----+     matrix runs; yellow while Shift shows the Shift moves
 * </pre>
 * While the Scan runs, the creature under the crosshair gets a readout under the crosshair (unchanged): name, health, armour.
 * Shown only in combat form. Hold Left-Alt for the move names.
 */
public final class CyborgHud {
	private static final int NAME = 0xFFE2E2E2;
	private static final int CORE = 0xFF4FB8FF;
	private static final int CHARGE = 0xFFE8F8FF;
	private static final int MATRIX = 0xFF8FD8FF;
	private static final int SCAN = 0xFF5CC8FF;
	private static final int ARSENAL = 0xFFFFC040;

	private CyborgHud() {
	}

	/**
	 * v0.17.7 revamp (user: "replace the hunger bar display with the Power Core"): the core where the food bar was -- 81 x 9, ten
	 * cells filling blue from the right like the food icons, a bright top edge, a pulsing gold rim once it is full (Full Arsenal
	 * ready). False (vanilla draws its food bar) for anyone not Cyborg.
	 */
	public static boolean renderCoreBar(GuiGraphics g, net.minecraft.world.entity.player.Player player, int y, int right) {
		if (!Cyborg.neverEats(player)) {
			return false;
		}
		CyborgState s = player.getAttachedOrElse(ModAttachments.CYBORG_STATE, null);
		float frac = s == null ? 0f : Mth.clamp(s.core / CyborgConfig.CORE_MAX, 0f, 1f);
		int x0 = right - 81, x1 = right, y0 = y, y1 = y + 9;
		boolean full = frac >= 0.999f;
		long now = player.level().getGameTime();
		g.fill(x0, y0, x1, y1, 0xFF0A0F16);
		int rim = full ? ((now / 6) % 2 == 0 ? 0xFFFFC040 : 0xFFB07A10) : 0xFF2A3A4A;
		g.renderOutline(x0, y0, 81, 9, rim);
		// ten cells, filling from the right (where the food bar's first icon sits)
		int filled = Math.round(frac * 79);
		for (int i = 0; i < 10; i++) {
			int cx1 = x1 - 1 - i * 8, cx0 = Math.max(x0 + 1, cx1 - 7);

			int cellStart = x1 - 1 - Math.min(filled, 79);
			int fx0 = Math.max(cx0, cellStart);
			if (fx0 < cx1) {
				g.fill(fx0, y0 + 1, cx1, y1 - 1, CORE);
				g.fill(fx0, y0 + 1, cx1, y0 + 2, 0xFFB8E8FF);
			}
			if (i > 0) {
				g.fill(cx1, y0 + 1, cx1 + 1, y1 - 1, 0xFF0A0F16);
			}
		}
		return true;
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		// v0.17.5 (user): a Secondary power with the keys (Power Armour, Falcon gear, the Symbiote suit over a Primary) owns the HUD
		if (com.projecthero.mod.client.gui.VanillaHud.secondaryOwnsHud()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.options.hideGui || !Cyborg.combat(p)) {
			return;
		}
		CyborgState s = p.getAttachedOrElse(ModAttachments.CYBORG_STATE, null);
		if (s == null) {
			return;
		}
		var exp = p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		if (exp != null && !exp.activePower.isEmpty()) {
			return;
		}
		long now = mc.level.getGameTime();
		boolean shift = p.isShiftKeyDown();
		VanillaHud.Stack st = VanillaHud.Stack.bottomRight(g, VanillaHud.ORDER.length).keys(VanillaHud.ORDER.length);
		for (int i = 0; i < VanillaHud.ORDER.length; i++) {
			AbilitySlot slot = VanillaHud.ORDER[i];
			String[] ids = CyborgAbilityManager.idsOf(p, slot);
			if (ids.length == 0) {
				continue;
			}
			String shown = ids[shift && ids.length > 1 ? 1 : 0];
			String other = ids.length > 1 ? ids[shift ? 0 : 1] : null;
			int cd = Cyborg.cooldownRemaining(p, shown);
			float frac = cd / (float) Math.max(1, CyborgAbilityManager.maxCooldown(shown));
			float otherFrac = other == null ? 0f : Cyborg.cooldownRemaining(p, other) / (float) Math.max(1, CyborgAbilityManager.maxCooldown(other));
			// v0.17.7 revamp: lit while the cannon charges / the jet dash / the laser burns / a tool is out (or the scan runs) / the
			// matrix or Full Arsenal runs
			boolean active = (slot == AbilitySlot.SLOT_1 && s.chargeStart != 0L)
					|| (slot == AbilitySlot.SLOT_2 && now - s.animStart < 12 && s.animId == CyborgState.ANIM_SLAM)
					|| (slot == AbilitySlot.SLOT_3 && s.fx.jetDashUntil > now)
					|| (slot == AbilitySlot.SLOT_4 && s.kit.laserUntil > now)
					|| (slot == AbilitySlot.SLOT_5 && (s.kit.toolOut || s.scanUntil > now))
					|| (slot == AbilitySlot.SLOT_6 && ((s.shieldUntil > now && s.shieldHp > 0f) || s.kit.arsenalUntil > now));
			if (slot == AbilitySlot.SLOT_6 && !shift && s.core >= CyborgConfig.CORE_MAX - 0.01f && Cyborg.cooldownRemaining(p, CyborgAbilities.ARSENAL) <= 0) {
				active = active || (now / 10) % 2 == 0; // the ultimate is ready: C blinks
			}
			st.slot(i, VanillaHud.keyLabel(slot), true, shift, Math.min(1f, frac), VanillaHud.seconds(cd), Math.min(1f, otherFrac), active);
		}

		// v0.17.7 revamp: the Power Core is drawn in place of the food bar (CyborgCoreBar); here, the equipped tool and Full Arsenal
		int tool = com.projecthero.mod.cyborg.CyborgTools.tool(p);
		st.line(Component.translatable(s.kit.toolOut ? "hud.projecthero.cyborg.tool_out" : "hud.projecthero.cyborg.tool",
				Component.translatable("projecthero.cyborg.ability." + com.projecthero.mod.cyborg.CyborgTools.IDS[tool])), s.kit.toolOut ? CORE : NAME);
		if (s.kit.arsenalUntil > now) {
			float left = Mth.clamp((s.kit.arsenalUntil - now) / (float) CyborgConfig.ARSENAL_TICKS, 0f, 1f);
			st.meter(Component.translatable("hud.projecthero.cyborg.arsenal"), left, ARSENAL,
					String.format(java.util.Locale.ROOT, "%.1fs", (s.kit.arsenalUntil - now) / 20f), ARSENAL, MutationMeters.Style.GAUGE);
		}
		if (s.chargeStart != 0L) {
			float f = Mth.clamp((now - s.chargeStart) / (float) CyborgConfig.CANNON_CHARGE_TICKS, 0f, 1f);
			st.meter(Component.translatable("hud.projecthero.cyborg.charge"), f, CHARGE, Math.round(f * 100) + "%", CHARGE, MutationMeters.Style.HAIRLINE);
		}
		if (s.shieldUntil > now && s.shieldHp > 0f) {
			st.meter(Component.translatable("hud.projecthero.cyborg.matrix"), s.shieldHp / CyborgConfig.MATRIX_HP, MATRIX,
					String.valueOf(Math.round(s.shieldHp)), MATRIX, MutationMeters.Style.HAIRLINE);
		}
		st.title(Component.translatable("hud.projecthero.cyborg.title"), NAME);

		if (MoveListOverlay.held()) {
			List<MoveListOverlay.Row> rows = new ArrayList<>();
			for (AbilitySlot slot : VanillaHud.ORDER) {
				String[] ids = CyborgAbilityManager.idsOf(p, slot);
				if (ids.length > 0) {
					rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(slot), Component.translatable("projecthero.cyborg.ability." + ids[0]),
							ids.length > 1 ? Component.translatable("projecthero.cyborg.ability." + ids[1]) : null));
				}
			}
			st.moveList(rows);
		}

		// the Scan readout under the crosshair (kept as it was)
		if (s.scanUntil > now && mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.ENTITY
				&& ((EntityHitResult) mc.hitResult).getEntity() instanceof LivingEntity t) {
			int cx = g.guiWidth() / 2;
			int cy = g.guiHeight() / 2 + 12;
			Component name = t.getDisplayName();
			String stats = String.format(java.util.Locale.ROOT, "%.0f / %.0f HP   %d armour", t.getHealth(), t.getMaxHealth(), t.getArmorValue());
			int w = Math.max(mc.font.width(name), mc.font.width(stats)) + 8;
			g.fill(cx - w / 2, cy, cx + w / 2, cy + 22, 0xA0060A10);
			g.renderOutline(cx - w / 2, cy, w, 22, SCAN);
			g.drawCenteredString(mc.font, name, cx, cy + 2, SCAN);
			g.drawCenteredString(mc.font, stats, cx, cy + 12, 0xFFE2E2E2);
		}
	}
}
