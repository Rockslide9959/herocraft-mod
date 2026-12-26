package com.projecthero.mod.client.shangchi;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.client.gui.MoveListOverlay;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.shangchi.RingConstructs;
import com.projecthero.mod.shangchi.ShangAbilityManager;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.rings.Ring;
import com.projecthero.mod.shangchi.rings.RingShape;
import com.projecthero.mod.shangchi.rings.Rings;
import com.projecthero.mod.shangchi.rings.RingsState;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * v0.18.11 Shang-Chi's HUD, bottom-right like the others:
 * <pre>
 *   Stilts                        what the rings make now
 *   SHANG-CHI          Iron Fist  the style
 *   o o o o o   o o o o o         the Ten Rings, left arm and right: dim in his colour on the arm, glowing while out
 *   | R | G | Z | X | C | V |
 * </pre>
 */
public final class ShangHud {
	public static volatile boolean forceShift;

	private ShangHud() {
	}

	private static long hookAt = -1;
	private static com.projecthero.mod.shangchi.rings.RingHook.Hook hook;

	/** By the crosshair: a little ring while holding X would swing him from something, with a bright middle where it would pull him instead. */
	private static void hookHint(GuiGraphics g, LocalPlayer p, RingsState rings, Minecraft mc) {
		if (!ShangChi.ringed(p) || !mc.options.getCameraType().isFirstPerson() || p.onGround() && p.getXRot() > -12 || com.projecthero.mod.hero.PowerSuppression.isSuppressed(p) || rings.onArms() < com.projecthero.mod.shangchi.ShangTable.CHAIN_NEED || rings.shape(RingShape.SWING) != null || rings.shape(RingShape.PULL) != null) {
			hookAt = -1;
			return;
		}
		long t = p.level().getGameTime() / 3; // (some thirty looks round, so not every frame)
		if (t != hookAt) {
			hookAt = t;
			hook = com.projecthero.mod.shangchi.rings.RingHook.find(p);
		}
		if (hook != null) {
			int x = g.guiWidth() / 2 + 7, y = g.guiHeight() / 2 + 5;
			RingInk ink = RingInk.of(p);
			ring(g, x, y, ink.at(0.5f, 0.75f), ink.at(0.8f, 0.75f));
			if (hook.pull()) {
				g.fill(x + 3, y + 3, x + 6, y + 5, ink.at(0.95f, 0.94f));
			}
		}
	}

	static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.options.hideGui || !ShangWheelClient.ownsKeys(p)) {
			return;
		}
		Font font = mc.font;
		VanillaHud.Stack st = VanillaHud.Stack.bottomRight(g, 6).keys(6);
		RingsState rings = Rings.peek(p);
		boolean shift = forceShift || p.isShiftKeyDown();
		hookHint(g, p, rings, mc);
		boolean ringed = ShangChi.ringed(p), has = ShangChi.hasRings(p);
		int free = rings.onArms();
		RingShape c = rings.construct();
		for (int i = 0; i < VanillaHud.ORDER.length; i++) {
			AbilitySlot slot = VanillaHud.ORDER[i];
			String[] ids = ShangAbilityManager.idsOf(slot, ringed);
			String shown = ids[shift ? 1 : 0], other = ids[shift ? 0 : 1];
			if (slot == AbilitySlot.SLOT_1 && c != null && c.kind() == RingShape.STILTS) {
				shown = ShangAbilityManager.STOMP;
			}
			String ck = ShangAbilityManager.cooldownOf(shown), ok = ShangAbilityManager.cooldownOf(other);
			int cd = ck.equals(ShangAbilityManager.COMBO) ? 0 : ShangChi.cooldown(p, ck), oc = ok.equals(ShangAbilityManager.COMBO) ? 0 : ShangChi.cooldown(p, ok);
			boolean on = shown.equals(ShangAbilityManager.SHIELD) && rings.shape(RingShape.SHIELD) != null || (shown.equals(ShangAbilityManager.PALM) || shown.equals(ShangAbilityManager.IRON)) && ShangChi.charging(p)
					|| shown.equals(ShangAbilityManager.GUARD) && ShangPose.guarding(p)
					|| shown.equals(ShangAbilityManager.STEPS) && ShangChi.stepping(p) || slot == AbilitySlot.SLOT_5 && c != null;
			st.slot(i, VanillaHud.keyLabel(slot), on || !ringed || free >= ShangAbilityManager.needs(shown), shift, Math.min(1f, cd / (float) ShangAbilityManager.maxCooldown(shown)),
					VanillaHud.seconds(cd), Math.min(1f, oc / (float) ShangAbilityManager.maxCooldown(other)), on);
		}
		RingInk ink = RingInk.of(p);
		int y = st.bottom - VanillaHud.HEIGHT - (has ? 11 : 0), step = 11, x = st.x0 + (st.width - (step * 10 + 4)) / 2;
		for (int k = 0; has && k < RingsState.COUNT; k++) {
			// left arm on the left, the hands in the middle, as he sees them
			int i = k < 5 ? 9 - k : k - 5;
			Ring r = rings.ring(i);
			ring(g, x + k * step + (k >= 5 ? 4 : 0), y, r.home() ? ink.solid(-0.45f) : r.mode() == Ring.BACK ? ink.solid(-0.7f) : ink.solid(0.12f),
					r.home() ? ink.solid(-0.25f) : r.mode() == Ring.BACK ? ink.solid(-0.6f) : ink.solid(0.7f));
		}
		int ty = y - 11;
		String style = Component.translatable("projecthero.shang_chi.style." + (ShangChi.wind(p) ? "wind" : "fist")).getString();
		String title = font.plainSubstrByWidth(Component.translatable("projecthero.hero_name.shang_chi").getString(), st.width - font.width(style) - 4);
		g.drawString(font, title, st.x0, ty, ink.solid(0.35f), true);
		g.drawString(font, style, st.x0 + st.width - font.width(style), ty, 0xFFE6E2DC, true);
		int top = ty;
		if (c != null) {
			String id = c.kind() == RingShape.LADDER ? "ladder" : c.kind() >= RingShape.STILTS && c.kind() <= RingShape.LAUNCHER ? name(c.kind()) : null;
			if (id != null) {
				top -= 10;
				String left = c.until() > 0 ? " " + VanillaHud.seconds((int) Math.max(0, Math.min(c.until() - p.level().getGameTime(), 100000))) : "";
				g.drawString(font, font.plainSubstrByWidth(Component.translatable("projecthero.shang_chi.construct." + id).getString() + left, st.width), st.x0, top, ink.solid(0.6f), true);
			}
		}
		if (MoveListOverlay.held()) {
			List<MoveListOverlay.Row> rows = new ArrayList<>();
			for (AbilitySlot slot : VanillaHud.ORDER) {
				String[] ids = ShangAbilityManager.idsOf(slot, ringed);
				rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(slot), Component.translatable("projecthero.shang_chi.ability." + (slot == AbilitySlot.SLOT_5 && !ringed ? "style.base" : ids[0])),
						slot == AbilitySlot.SLOT_5 ? null : Component.translatable("projecthero.shang_chi.ability." + ids[1])));
			}
			if (has) {
				rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(7), Component.translatable("projecthero.shang_chi.ability.colour"), null));
			}
			MoveListOverlay.draw(g, st.x0 - 2, st.x0 + st.width, top - 4, rows);
		}
	}

	private static String name(int kind) {
		return switch (kind) {
			case RingShape.STILTS -> RingConstructs.IDS[RingConstructs.STILTS];
			case RingShape.PLATFORM -> RingConstructs.IDS[RingConstructs.PLATFORM];
			case RingShape.CAGE -> RingConstructs.IDS[RingConstructs.CAGE];
			case RingShape.GIANT -> RingConstructs.IDS[RingConstructs.GIANT];
			case RingShape.SAW -> RingConstructs.IDS[RingConstructs.SAW];
			case RingShape.GAUNTLETS -> RingConstructs.IDS[RingConstructs.GAUNTLETS];
			case RingShape.BRIDGE -> RingConstructs.IDS[RingConstructs.BRIDGE];
			case RingShape.LAUNCHER -> RingConstructs.IDS[RingConstructs.LAUNCHER];
			default -> null;
		};
	}

	/** A 9x8 ring. */
	private static void ring(GuiGraphics g, int x, int y, int fill, int edge) {
		g.fill(x + 2, y, x + 7, y + 1, edge);
		g.fill(x + 1, y + 1, x + 8, y + 2, fill);
		g.fill(x, y + 2, x + 2, y + 6, fill);
		g.fill(x + 7, y + 2, x + 9, y + 6, fill);
		g.fill(x + 1, y + 6, x + 8, y + 7, fill);
		g.fill(x + 2, y + 7, x + 7, y + 8, edge);
	}
}
