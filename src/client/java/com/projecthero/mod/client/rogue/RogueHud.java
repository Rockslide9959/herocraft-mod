package com.projecthero.mod.client.rogue;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.gui.MoveListOverlay;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.rogue.Rogue;
import com.projecthero.mod.rogue.RogueAbsorb;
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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * v0.18.2 Rogue's HUD, bottom-right (v0.18.5 moveset rework):
 * <pre>
 *   Gloves off  Flying  Ult 1:12  Gambit +10%
 *   ROGUE
 *   Kinds [Meter ====------] 4/10        until she is Awakened; at 10/10 a line says to Totally Drain a weak boss
 *   Shift+V: keep a psyche               after a Total Drain, until she picks
 *   Absorb Zombie [Meter ====--] x1      the last thing she touched bare-handed
 *   Psyches 2/4  fill 80%
 *   > Kamehameha        0:42             her borrowed moves (C plays the marked one), and her psyches
 *   R G Z X C V
 * </pre>
 * The edge of the screen glows the psyche's colour during her Total Drain flash.
 */
public final class RogueHud {
	private RogueHud() {
	}

	/** Key names that change once she is Awakened, or with the gloves on. */
	static Component name(LocalPlayer p, String id) {
		String key = "projecthero.rogue.ability." + id;
		if (Rogue.awakened(p) && (id.equals(RogueMoves.DASH) || id.equals(RogueMoves.EVADE) || id.equals(RogueMoves.ULTIMATE) || id.equals(RogueMoves.SLAM))) {
			key += ".awakened";
		} else if (!Rogue.bare(p) && id.equals(RogueMoves.DRAIN)) {
			key += ".gloves";
		}
		return Component.translatable(key);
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
		totalTint(g, mc);
		RogueState s = Rogue.peek(p);
		long now = mc.level.getGameTime();
		String held = Rogue.held(p);
		VanillaHud.Stack hud = VanillaHud.Stack.bottomRight(g, 6).keys(6);
		for (int i = 0; i < VanillaHud.ORDER.length; i++) {
			AbilitySlot slot = VanillaHud.ORDER[i];
			String id = RogueMod.moveFor(slot);
			if (id == null) {
				continue;
			}
			int cd = Rogue.cooldown(p, RogueMod.cooldownId(p, id));
			boolean active = id.equals(RogueMoves.GLOVES) && Rogue.bare(p);
			hud.slot(i, VanillaHud.keyLabel(slot), !id.equals(RogueMoves.STOLEN) || RogueSteal.usable(p), false,
					Math.min(1f, cd / (float) Math.max(1, RogueMod.maxCooldown(p, id, held))), cd > 0 ? (cd + 19) / 20 : 0, 0f, active);
		}
		// borrowed moves and psyches, the one on C marked
		for (int i = s.psyches.size() - 1; i >= 0; i--) {
			String id = s.psyches.get(i).id();
			hud.wrapped(Component.literal(id.equals(held) ? "> " : "  ").append(RogueSteal.name(id)).append(Component.literal(" *")),
					0xFF000000 | RogueSteal.colour(id));
		}
		for (int i = s.borrowed.size() - 1; i >= 0; i--) {
			RogueState.Borrowed b = s.borrowed.get(i);
			int left = (int) (b.until() - now);
			if (left <= 0) {
				continue;
			}
			Component label = Component.literal(b.id().equals(held) ? "> " : "  ").append(RogueSteal.name(b.id()));
			hud.meter(label, left / (float) RogueConfig.HOLD_TICKS, RogueSteal.colour(b.id()), RoguePsycheWheelScreen.time(left), VanillaHud.WHITE);
		}
		if (!s.psyches.isEmpty()) {
			hud.wrapped(Component.translatable("hud.projecthero.rogue.psyches", s.psyches.size(), RogueConfig.PSYCHE_SLOTS,
					Math.round(RogueAbsorb.rate(p) * 100)), 0xFFF2C230);
		}
		Entity focus = RogueFx.focus < 0 ? null : mc.level.getEntity(RogueFx.focus);
		RogueFx.Meter m = focus == null ? null : RogueFx.meterOf(RogueFx.focus);
		if (m != null) {
			boolean dry = m.fills() >= RogueConfig.FILL_DAMAGE_COUNT;
			hud.meter(Component.translatable("hud.projecthero.rogue.absorb", focus.getDisplayName()), m.value() / RogueConfig.METER_FULL, dry ? 0x9A9A9A : 0xB8F08C,
					dry ? Component.translatable("hud.projecthero.rogue.dry").getString() : m.fills() > 0 ? "x" + m.fills() : Math.round(m.value()) + "%",
					VanillaHud.WHITE);
		}
		if (!s.offer.isEmpty()) {
			hud.wrapped(Component.translatable("hud.projecthero.rogue.offer"), VanillaHud.GOLD);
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
		int ult = Rogue.cooldown(p, RogueMoves.ULTIMATE);
		tags.add(new VanillaHud.Tag(ult > 0 ? Component.translatable("hud.projecthero.rogue.ult_wait", RoguePsycheWheelScreen.time(ult)).getString()
				: Component.translatable("hud.projecthero.rogue.ult_ready").getString(), ult > 0 ? 0xFF9A9A9A : 0xFFF2C230));
		if (com.projecthero.mod.gambit.GambitDuo.active(p)) {
			tags.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.rogue.duo").getString(), 0xFFFF8FD8));
		}
		hud.tags(tags);
		if (MoveListOverlay.held()) {
			List<MoveListOverlay.Row> rows = new ArrayList<>();
			for (AbilitySlot slot : VanillaHud.ORDER) {
				String id = RogueMoves.moveFor(slot, false), shifted = RogueMoves.moveFor(slot, true);
				if (id != null) {
					rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(slot), name(p, id), shifted != null && !shifted.equals(id) ? name(p, shifted) : null));
				}
			}
			MoveListOverlay.draw(g, hud.x0 + hud.width, hud.top() - 4, rows);
		}
	}

	/** Her screen edges in the psyche's colour while a Total Drain's ghost walks into her. */
	private static void totalTint(GuiGraphics g, Minecraft mc) {
		float t = (RogueFx.now() - RogueFx.totalAt) / (float) RogueConfig.FLASH_TOTAL_TICKS;
		if (t < 0f || t >= 1f) {
			return;
		}
		float a = Mth.sin(t * (float) Math.PI) * 0.55f;
		int rgb = RogueFx.totalColour & 0xFFFFFF, edge = Math.round(a * 255) << 24 | rgb, clear = rgb;
		int w = g.guiWidth(), h = g.guiHeight(), band = Math.max(24, h / 6);
		g.fillGradient(0, 0, w, band, edge, clear);
		g.fillGradient(0, h - band, w, h, clear, edge);
	}
}
