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
 *   SHANG-CHI            Stilts   what V makes (lit, with its time, while it is out)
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
		if (!ShangChi.ringed(p) || !mc.options.getCameraType().isFirstPerson() || p.onGround() && p.getXRot() > -12 && !com.projecthero.mod.client.ModKeyBindings.ABILITY_SLOTS[2].isDown() || com.projecthero.mod.hero.PowerSuppression.isSuppressed(p) || rings.onArms() < com.projecthero.mod.shangchi.ShangTable.CHAIN_NEED || rings.shape(RingShape.SWING) != null || rings.shape(RingShape.PULL) != null) {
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
			if (slot == AbilitySlot.SLOT_1 && RingConstructs.stomps(p)) {
				shown = ShangAbilityManager.STOMP;
			}
			String ck = ShangAbilityManager.cooldownOf(shown), ok = ShangAbilityManager.cooldownOf(other);
			int cd = ck.equals(ShangAbilityManager.COMBO) ? 0 : ShangChi.cooldown(p, ck), oc = ok.equals(ShangAbilityManager.COMBO) ? 0 : ShangChi.cooldown(p, ok);
			boolean on = !shift && slot == AbilitySlot.SLOT_6 && rings.shape(RingShape.SHIELD) != null || !shift && slot == AbilitySlot.SLOT_4 && ShangChi.charging(p)
					|| shift && slot == AbilitySlot.SLOT_4 && rings.shape(RingShape.BEAMS) != null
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
			ring(g, x + k * step + (k >= 5 ? 4 : 0), y, r.home() ? ink.solid(-0.45f) : r.mode() == Ring.BACK || r.mode() == Ring.GONE || r.mode() == Ring.PILE ? ink.solid(-0.78f) : ink.solid(0.12f),
					r.home() ? ink.solid(-0.25f) : r.mode() == Ring.PILE ? ink.solid(-0.3f) : r.mode() == Ring.BACK || r.mode() == Ring.GONE ? ink.solid(-0.6f) : ink.solid(0.7f));
		}
		int ty = y - 11;
		com.projecthero.mod.shangchi.data.ShangState st0 = ShangChi.peek(p);
		String now = "";
		if (has && c != null && name(c.kind()) != null) {
			now = Component.translatable("projecthero.shang_chi.construct." + name(c.kind())).getString()
					+ (c.until() > 0 ? " " + VanillaHud.seconds((int) Math.max(0, Math.min(c.until() - p.level().getGameTime(), 100000))) : "");
		} else if (ringed) {
			now = Component.translatable("projecthero.shang_chi.construct." + RingConstructs.IDS[RingConstructs.index(st0.chosen)]).getString();
		} else if (has && !st0.sealed) {
			now = Component.translatable(st0.pileIn.isEmpty() ? "projecthero.shang_chi.rings.off" : "projecthero.shang_chi.rings.heap").getString();
		}
		now = font.plainSubstrByWidth(now, st.width);
		String title = Component.translatable("projecthero.hero_name.shang_chi").getString();
		if (font.width(title) + font.width(now) + 5 > st.width) {
			title = ""; // both don't fit: what V makes matters more
		}
		g.drawString(font, title, st.x0, ty, ink.solid(0.35f), true);
		g.drawString(font, now, st.x0 + st.width - font.width(now), ty, c != null ? ink.solid(0.6f) : 0xFFE6E2DC, true);
		int top = ty;
		if (MoveListOverlay.held()) {
			List<MoveListOverlay.Row> rows = new ArrayList<>();
			for (AbilitySlot slot : VanillaHud.ORDER) {
				String[] ids = ShangAbilityManager.idsOf(slot, ringed);
				rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(slot), move(ids[0]), ids[1].isEmpty() ? null : move(ids[1]), hold(ids)));
			}
			if (has) {
				rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(6), move(ShangAbilityManager.RINGS), null, Component.translatable("projecthero.shang_chi.hold_shift", move(ShangAbilityManager.HEAP))));
				rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(7), move(ShangAbilityManager.COLOUR), null));
				if (ringed) {
					rows.add(MoveListOverlay.Row.of(Component.translatable("projecthero.shang_chi.right_click").getString(), move(ShangAbilityManager.FETCH), null,
							com.projecthero.mod.incursion.hold.HoldRules.overhead(com.projecthero.mod.client.incursion.IncursionClient.remaining(), com.projecthero.mod.client.incursion.IncursionClient.total())
									? Component.translatable("projecthero.shang_chi.look_up", move(ShangAbilityManager.SKY)) : null));
				}
			}
			MoveListOverlay.draw(g, st.x0 - 2, st.x0 + st.width, top - 4, rows);
		}
	}

	private static Component move(String id) {
		return Component.translatable("projecthero.shang_chi.ability." + id);
	}

	/** "Hold: this, Shift + hold: that", or null. */
	private static Component hold(String[] ids) {
		Component a = ids[2].isEmpty() ? null : Component.translatable("projecthero.shang_chi.hold", move(ids[2])), b = ids[3].isEmpty() ? null : Component.translatable("projecthero.shang_chi.hold_shift", move(ids[3]));
		return a == null ? b : b == null ? a : Component.empty().append(a).append(", ").append(b);
	}

	private static String name(int kind) {
		if (kind == RingShape.LADDER) {
			return "ladder";
		}
		for (int i = 0; i < RingWheelScreen.KIND.length; i++) {
			if (RingWheelScreen.KIND[i] == kind) {
				return RingConstructs.IDS[i];
			}
		}
		return null;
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
