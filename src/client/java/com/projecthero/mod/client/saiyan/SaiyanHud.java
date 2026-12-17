package com.projecthero.mod.client.saiyan;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.client.gui.MoveListOverlay;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanAbilityManager;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;
import com.projecthero.mod.saiyan.SaiyanMoon;
import com.projecthero.mod.saiyan.data.SaiyanState;
import com.projecthero.mod.saiyan.kit.SaiyanKit;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * The Saiyan HUD, bottom-right, drawn from the game's own pieces ({@link VanillaHud}):
 * <pre>
 *   Stronger foe  No tail                   status tags (wrap onto more lines when they don't fit)
 *   -4/s  -1.5 HP/s                         Ki (and health) a second, only while something moves it
 *   Super Saiyan Blue              80%      the form and its Power %; Exhausted or an ape: the time left
 *   Ki       [Meter =======-]      164      in the form's colour; white pulse while charging, red text when low
 *   +----+----+----+----+----+----+         R G Z X C V: the shown move's cooldown as the item sweep, the other's as a durability
 *   | R  | G  | Z  | X  | C  | V  |         bar; yellow while Shift shows the Shift moves; dark while charging; the
 *   +----+----+----+----+----+----+         frame on V while charging
 * </pre>
 * Hold Left-Alt for the move list.
 */
public final class SaiyanHud {
	private static final int MARGIN = 4;
	private static final int WIDTH = VanillaHud.width(6);
	private static final AbilitySlot[] SLOTS = { AbilitySlot.SLOT_1, AbilitySlot.SLOT_2, AbilitySlot.SLOT_4, AbilitySlot.SLOT_3,
			AbilitySlot.SLOT_6, AbilitySlot.SLOT_5 };
	private static final int BURN = 0xFFFF6060;
	private static final int GAIN = 0xFF9CF59C;
	private static final int STRONG_PURPLE = 0xFFD58CFF;

	/** Set only by the client screenshot harness: the HUD draws as if the player were sneaking. */
	public static volatile boolean forceShift;

	private SaiyanHud() {
	}

	private record Tag(String text, int colour) {
	}

	/** m:ss from ticks (rounded up). */
	static String clock(int ticks) {
		int s = (ticks + 19) / 20;
		return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
	}

	/** A number without a pointless ".0". */
	static String num(float v) {
		return v == Math.round(v) ? String.valueOf(Math.round(v)) : String.format(Locale.ROOT, Math.abs(v * 10f - Math.round(v * 10f)) < 1.0e-3f ? "%.1f" : "%.2f", v);
	}

	/** The form's colour, readable as text. */
	static int colour(SaiyanForm f) {
		return f == SaiyanForm.BASE ? VanillaHud.WHITE : 0xFF000000 | f.auraColor;
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		// v0.17.5 (user): a Secondary power with the keys (Power Armour, Falcon gear, the Symbiote suit over a Primary) owns the HUD
		if (VanillaHud.secondaryOwnsHud()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.options.hideGui) {
			return;
		}
		SaiyanState s = Saiyan.peek(p);
		if (s == null || !s.hasPower) {
			return;
		}
		var exp = p.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.EXPERIMENTAL_STATE, null);
		if (exp != null && !exp.activePower.isEmpty()) {
			return;
		}
		Font font = mc.font;
		SaiyanForm form = Saiyan.form(p);
		boolean shift = forceShift || p.isShiftKeyDown();
		int x0 = g.guiWidth() - MARGIN - WIDTH;
		int bottom = g.guiHeight() - MARGIN;
		if (x0 < g.guiWidth() / 2 + 91 + 2) {
			bottom = g.guiHeight() - 41; // a narrow window: clear of the hotbar and food bar
		}
		int y0 = bottom - VanillaHud.HEIGHT;
		keys(g, p, s, form, shift, x0, y0);

		boolean pulse = (mc.level.getGameTime() / 4) % 2 == 0;
		// v0.18.2: a Potara fusion's clock, a Meter right under the Ki bar
		int by = y0 - 8;
		float fused = com.projecthero.mod.client.saiyan.potara.PotaraClient.secondsLeft(delta.getGameTimeDeltaPartialTick(true));
		if (fused >= 0f) {
			VanillaHud.meter(g, x0, by, WIDTH, Component.translatable("hud.projecthero.potara.fusion"), fused / com.projecthero.mod.saiyan.potara.PotaraConfig.SECONDS,
					0xFFD24A, clock(Math.round(fused * 20f)), fused < 10f ? VanillaHud.RED : VanillaHud.WHITE);
			by -= 11;
		}
		// v0.18.5 (user): the Spirit Bomb's charge, a Meter over the Ki bar while it gathers. Full, he may transform with Z held: the
		// bar takes the form's colour and shows what the form multiplies the bomb by
		com.projecthero.mod.saiyan.kit.SpiritBombState bomb = com.projecthero.mod.saiyan.kit.SaiyanSpiritBomb.state(p);
		if (bomb.phase() == com.projecthero.mod.saiyan.kit.SaiyanSpiritBomb.RISE || bomb.phase() == com.projecthero.mod.saiyan.kit.SaiyanSpiritBomb.CHARGE) {
			float charge = bomb.phase() == com.projecthero.mod.saiyan.kit.SaiyanSpiritBomb.RISE ? 0f
					: Math.min(1f, (mc.level.getGameTime() - bomb.since() + delta.getGameTimeDeltaPartialTick(true)) / com.projecthero.mod.saiyan.kit.SaiyanSpiritBomb.CHARGE_TICKS);
			float boost = com.projecthero.mod.saiyan.kit.SaiyanSpiritBomb.boost(p);
			int bombColour = form == SaiyanForm.BASE ? 0x8FD8FF : form.auraColor & 0xFFFFFF;
			if (charge >= 1f && form == SaiyanForm.BASE && pulse) {
				bombColour = 0xFFFFFF; // full: ready to throw, or to transform
			}
			String mult = "x" + String.format(java.util.Locale.ROOT, "%.2f", boost);
			VanillaHud.meter(g, x0, by, WIDTH, Component.translatable("hud.projecthero.saiyan.spirit_bomb"), charge, bombColour,
					charge >= 1f ? mult : Math.round(charge * 100f) + "%", boost > 1.001f ? 0xFFE066 : VanillaHud.WHITE);
			by -= 11;
		}
		// v0.18.7: the staged recovery after a top form, a Meter: the next stage's name, its minute filling, the time to it
		int recovery = form.ape() ? 0 : SaiyanForms.recoveryTicks(p);
		if (recovery > 0) {
			int stage = SaiyanForms.recoveryStage(p), next = SaiyanForms.nextStageTicks(p);
			float fill = 1f - next / (float) com.projecthero.mod.saiyan.SaiyanConfig.RECOVERY_STAGE;
			VanillaHud.meter(g, x0, by, WIDTH, Component.translatable("hud.projecthero.saiyan.recovery_next", stageName(p, stage + 1, true)), fill,
					0xE0A040, clock(next), VanillaHud.WHITE);
			by -= 11;
		}
		// v0.18.7: Ultra Ego's Exhaustion, a Meter filling over as long as Mastered UI's full Ki bar lasts; full, he drops out
		if (form == SaiyanForm.ULTRA_EGO && !p.getAbilities().instabuild) {
			int strain = com.projecthero.mod.saiyan.SaiyanUltraEgo.strain(p), max = com.projecthero.mod.saiyan.SaiyanUltraEgo.strainMax(p);
			float fill = strain / (float) max;
			VanillaHud.meter(g, x0, by, WIDTH, Component.translatable("hud.projecthero.saiyan.ego_exhaustion"), fill,
					fill > 0.8f && pulse ? 0xFFFFFF : fill > 0.8f ? 0xFF4A3A : 0xE0783C, clock(max - strain), fill > 0.8f ? VanillaHud.RED : VanillaHud.WHITE);
			by -= 11;
		}
		// v0.18.7 Vegeta path: Ultra Ego's stacks, a Meter over the Ki bar -- every hit taken adds one, each worth +5% power
		if (form == SaiyanForm.ULTRA_EGO) {
			int stacks = com.projecthero.mod.saiyan.SaiyanUltraEgo.stacks(p);
			int pct = Math.round(stacks * com.projecthero.mod.saiyan.SaiyanUltraEgo.PER_STACK * 100f);
			VanillaHud.meter(g, x0, by, WIDTH, Component.translatable("hud.projecthero.saiyan.ego"), stacks / (float) com.projecthero.mod.saiyan.SaiyanUltraEgo.MAX,
					stacks >= com.projecthero.mod.saiyan.SaiyanUltraEgo.MAX && pulse ? 0xFFFFFF : 0xD24AE6, "+" + pct + "%", stacks > 0 ? 0xF2A8FF : VanillaHud.WHITE);
			by -= 11;
		}
		// Ki
		float ki = s.ki / Saiyan.kiMax(p);
		int kiColour = s.charging && pulse ? 0xFFFFFF : form == SaiyanForm.BASE ? 0xFFE066 : form.auraColor & 0xFFFFFF;
		VanillaHud.meter(g, x0, by, WIDTH, Component.translatable("hud.projecthero.saiyan.ki"), ki, kiColour, String.valueOf(Math.round(s.ki)),
				ki < 0.15f ? VanillaHud.RED : VanillaHud.WHITE);
		if (form.kaiokenLevel() > 0) {
			// v0.18.5 Kaioken rework: the step beside the Ki bar, pulsing faster the higher it goes
			float t = p.tickCount + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
			float beat = 0.5f + 0.5f * net.minecraft.util.Mth.sin(t * (0.12f + 0.1f * form.kaiokenLevel()));
			int r = 0x90 + Math.round(0x6F * beat), gb = Math.round(0x30 * beat);
			g.drawString(font, "x" + form.kaiokenTimes(), x0 + WIDTH + 3, by - 2, 0xFF000000 | (r << 16) | (gb << 8) | gb, true);
		}
		// the form and its Power %, or a clock
		by -= 11;
		// v0.18.5: an ape needs no Ki, so a Ki-out lockout still running under it stays off its HUD (the ape clock shows instead)
		int exhausted = form.ape() ? 0 : SaiyanForms.exhaustedTicks(p);
		int lockout = form.ape() ? 0 : SaiyanForms.lockoutTicks(p); // out of Ki in a form: no forms for 30 s (v0.18.3), 1:30 after -Sign-, 3:00 after Mastered
		int flicker = SaiyanForms.flickerTicks(p); // v0.18.5: a flicker shows its form with the time it has left
		String title = Component.translatable(lockout > 0 ? "hud.projecthero.saiyan.lockout" : exhausted > 0 ? "hud.projecthero.saiyan.exhausted" : form.nameKey()).getString();
		if (lockout <= 0 && exhausted <= 0 && recovery > 0 && form == SaiyanForm.BASE) {
			title = Component.translatable("hud.projecthero.saiyan.recovery_up_to", stageName(p, SaiyanForms.recoveryStage(p), false)).getString(); // v0.18.7
		}
		if (flicker > 0 && lockout <= 0 && exhausted <= 0) {
			title = Component.translatable("hud.projecthero.saiyan.flicker", title).getString();
		}
		String right = lockout > 0 ? clock(lockout) : exhausted > 0 ? clock(exhausted) : flicker > 0 ? clock(flicker) : form.ape() ? clock(SaiyanMoon.ticksLeft(p)) : Math.round(Saiyan.power(p) * 100f) + "%"; // v0.18.2: a Potara fusion shows its +30%
		int colour = exhausted > 0 || lockout > 0 ? VanillaHud.RED : colour(form);
		if (font.width(title) + font.width(right) + 4 > WIDTH) {
			String sh = Component.translatable(form.shortKey()).getString();
			title = flicker > 0 && lockout <= 0 && exhausted <= 0 ? Component.translatable("hud.projecthero.saiyan.flicker", sh).getString() : sh;
		}
		g.drawString(font, font.plainSubstrByWidth(title, WIDTH - font.width(right) - 4), x0, by - 2, colour, true);
		g.drawString(font, right, x0 + WIDTH - font.width(right), by - 2, colour, true);
		// what is moving the Ki and the health
		List<Tag> tags = new ArrayList<>();
		float flow = Saiyan.chargeRate(p) + (s.ki < Saiyan.kiMax(p) ? Saiyan.kiRegen(p) : 0f) - Saiyan.kiDrain(p);
		if (Math.abs(flow) > 1.0e-3f) {
			tags.add(new Tag(Component.translatable("hud.projecthero.saiyan.ki_rate", (flow > 0f ? "+" : "-") + num(Math.abs(flow))).getString(),
					flow > 0f ? GAIN : VanillaHud.WHITE));
		}
		if (form.burn > 0f && !p.getAbilities().instabuild) {
			tags.add(new Tag(Component.translatable("hud.projecthero.saiyan.hp_rate", "-" + num(form.burn)).getString(), BURN));
		}
		if (Saiyan.strongFoe(p)) {
			tags.add(new Tag(Component.translatable("hud.projecthero.saiyan.strong_foe").getString(), STRONG_PURPLE));
		}
		if (!Saiyan.hasTail(p)) {
			tags.add(new Tag(Component.translatable("hud.projecthero.saiyan.no_tail").getString(), VanillaHud.GREY));
		}
		int top = tags(g, font, tags, x0, by - 2);

		if (MoveListOverlay.held()) {
			moveList(g, p, form, x0 + WIDTH, top - 4);
		}
	}

	/**
	 * v0.18.7: a recovery stage's short name: what it opens ({@code next}) or the highest form open with it. Stage 4 is Blue (and Kaioken on
	 * Kakarot's path), stage 5 Ultra Instinct or, on the Prince's path, Ultra Ego.
	 */
	public static String stageName(net.minecraft.world.entity.player.Player p, int stage, boolean next) {
		int s = Math.max(0, Math.min(com.projecthero.mod.saiyan.SaiyanConfig.RECOVERY_STAGES, stage));
		String key = "hud.projecthero.saiyan.stage." + (next ? "opens." : "") + s;
		if (s == com.projecthero.mod.saiyan.SaiyanConfig.RECOVERY_STAGES && com.projecthero.mod.saiyan.SaiyanPath.vegeta(p)) {
			key += "_vegeta";
		}
		return Component.translatable(key).getString();
	}

	/** Wrapped to the HUD's width, the first line lowest. Returns the top. */
	private static int tags(GuiGraphics g, Font font, List<Tag> tags, int x0, int top) {
		int x = x0 + WIDTH + 1;
		for (Tag t : tags) {
			String text = font.plainSubstrByWidth(t.text, WIDTH);
			int w = font.width(text);
			if (x + w > x0 + WIDTH) {
				x = x0;
				top -= 10;
			}
			g.drawString(font, text, x, top, t.colour, true);
			x += w + 6;
		}
		return top;
	}

	private static void moveList(GuiGraphics g, LocalPlayer p, SaiyanForm form, int right, int bottom) {
		List<MoveListOverlay.Row> rows = new ArrayList<>();
		for (AbilitySlot slot : SLOTS) {
			String[] ids = ids(p, form, slot);
			if (ids[0] != null || ids[1] != null) {
				// v0.18.7: the third column is the key held (G: the form beam, Z: the area super, X: travel)
				String held = form.ape() ? null : SaiyanAbilityManager.heldOf(p, form, slot);
				rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(slot), name(ids[0]), ids[1] == null ? null : name(ids[1]),
						held == null ? null : name(held)));
			}
		}
		String h = ModKeyBindings.POWER_SELECT.getTranslatedKeyMessage().getString();
		if (!form.ape()) {
			rows.add(MoveListOverlay.Row.of(h, Component.translatable("projecthero.saiyan.ability.next_form"),
					Component.translatable("projecthero.saiyan.ability.power_down"), Component.translatable(form.line == SaiyanForm.Line.KAIOKEN
							? "projecthero.saiyan.ability.form_wheel_kaioken" : "projecthero.saiyan.ability.form_wheel"))); // v0.18.7: lower Kaioken on the wheel
		} else if (form == SaiyanForm.GOLDEN_GREAT_APE) {
			rows.add(MoveListOverlay.Row.of(h, Component.literal("-"), Component.translatable("projecthero.saiyan.ability.power_down")));
		}
		MoveListOverlay.draw(g, right, bottom, rows);
	}

	private static Component name(String id) {
		return id == null ? Component.literal("-") : Component.translatable("projecthero.saiyan.ability." + id);
	}

	/** The moves on a key in this form: plain, Shift (null: none). */
	private static String[] ids(LocalPlayer p, SaiyanForm form, AbilitySlot slot) {
		return form.ape() ? new String[] { SaiyanAbilityManager.apeMove(slot, false), SaiyanAbilityManager.apeMove(slot, true) } : SaiyanAbilityManager.idsOf(p, form, slot);
	}

	private static void keys(GuiGraphics g, LocalPlayer p, SaiyanState s, SaiyanForm form, boolean shift, int x0, int y0) {
		VanillaHud.strip(g, x0, y0, SLOTS.length);
		for (int i = 0; i < SLOTS.length; i++) {
			AbilitySlot slot = SLOTS[i];
			String[] ids = ids(p, form, slot);
			String shown = ids[shift ? 1 : 0], other = ids[shift ? 0 : 1];
			if (!shift && !form.ape() && (slot == AbilitySlot.SLOT_2 || slot == AbilitySlot.SLOT_4)) {
				other = SaiyanAbilityManager.heldOf(p, form, slot); // v0.18.7: G's / Z's small bar is the held move (form beam / area super)
			}
			int cd = shown == null ? 0 : SaiyanAbilityManager.cooldownRemaining(p, shown);
			boolean usable = shown != null && (!s.charging || slot == AbilitySlot.SLOT_5);
			VanillaHud.slot(g, x0, y0, i, keyLabel(slot), usable, shift, left(p, shown), cd <= 0 ? 0 : (cd + 19) / 20, left(p, other),
					slot == AbilitySlot.SLOT_5 && s.charging);
		}
	}

	private static float left(LocalPlayer p, String id) {
		return id == null ? 0f : Math.min(1f, SaiyanAbilityManager.cooldownRemaining(p, id) / (float) Math.max(1, SaiyanAbilityManager.maxCooldown(id)));
	}

	private static String keyLabel(AbilitySlot slot) {
		String text = ModKeyBindings.ABILITY_SLOTS[slot.ordinal()].getTranslatedKeyMessage().getString();
		return text.length() > 2 ? text.substring(0, 2) : text;
	}
}
