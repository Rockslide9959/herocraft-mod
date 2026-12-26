package com.projecthero.mod.client.cyborg;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.client.gui.IronManGui;
import com.projecthero.mod.client.gui.IronManVisorHud;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.cyborg.Cyborg;
import com.projecthero.mod.cyborg.CyborgAbilities;
import com.projecthero.mod.cyborg.CyborgConfig;
import com.projecthero.mod.cyborg.CyborgTools;
import com.projecthero.mod.cyborg.data.CyborgState;
import com.projecthero.mod.ironman.ui.IronManUiLayout;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * v0.17.7 (user: "give cyborg the mark 2 style heads up display and make the left side of the players screen kinda red since they have
 * a red eye"): Cyborg sees through the Iron Man Mk II's concept-A visor HUD ({@link IronManVisorHud}, reused as it is): the curved visor
 * edges, the telemetry strip, the reticle, and the top-left block -- his paper doll and Meter rows ("[bar] Power Core (84)", "[bar]
 * Health (20)", and while they run the cannon charge, the Defense Matrix and Full Arsenal), the equipped tool as a note, and status
 * pills (BOOST, FULL ARSENAL READY, SCAN). His key boxes stay bottom-right ({@link CyborgHud}). Over the LEFT side of the screen a soft
 * red tint, the red eye's side, with a faint scan line drifting down it -- light enough never to hide the game. Hidden with F1
 * ({@link CyborgHud} returns first).
 */
public final class CyborgVisorHud {
	private static final int CORE = 0xFF4FB8FF;
	private static final int HEALTH = 0xFFE05050;
	private static final int CHARGE = 0xFFE8F8FF;
	private static final int MATRIX = 0xFF8FD8FF;
	private static final int ARSENAL = 0xFFFFC040;
	private static final int TEXT = 0xFFE2E2E2;

	private CyborgVisorHud() {
	}

	static void render(GuiGraphics g, Minecraft mc, LocalPlayer p, CyborgState s, long now, float partial) {
		Font font = mc.font;
		redEye(g, now, partial);
		IronManVisorHud.visorArcs(g, false, now);
		IronManVisorHud.reticle(g, false, now);

		List<IronManVisorHud.Row> rows = new ArrayList<>();
		float core = Mth.clamp(s.core / CyborgConfig.CORE_MAX, 0f, 1f);
		boolean full = core >= 0.999f;
		rows.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.cyborg.core_row"), String.valueOf(Math.round(s.core)), core,
				full ? ARSENAL : CORE, TEXT, full ? ARSENAL : CORE));
		float hp = Mth.clamp(p.getHealth() / Math.max(1f, p.getMaxHealth()), 0f, 1f);
		rows.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.cyborg.health_row"), String.valueOf(Math.round(p.getHealth())), hp,
				IronManVisorHud.integrityColour(hp, false), TEXT, TEXT));
		if (s.chargeStart != 0L) {
			float f = Mth.clamp((now - s.chargeStart) / (float) CyborgConfig.CANNON_CHARGE_TICKS, 0f, 1f);
			rows.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.cyborg.charge"), Math.round(f * 100) + "%", f, CHARGE,
					TEXT, CHARGE));
		}
		if (s.shieldUntil > now && s.shieldHp > 0f) {
			rows.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.cyborg.matrix"), String.valueOf(Math.round(s.shieldHp)),
					s.shieldHp / CyborgConfig.MATRIX_HP, MATRIX, TEXT, MATRIX));
		}
		if (s.kit.arsenalUntil > now) {
			float left = Mth.clamp((s.kit.arsenalUntil - now) / (float) CyborgConfig.ARSENAL_TICKS, 0f, 1f);
			rows.add(new IronManVisorHud.Row(Component.translatable("hud.projecthero.cyborg.arsenal"),
					String.format(java.util.Locale.ROOT, "%.1fs", (s.kit.arsenalUntil - now) / 20f), left, ARSENAL, TEXT, ARSENAL));
		}

		List<VanillaHud.Tag> notes = new ArrayList<>();
		int tool = CyborgTools.tool(p);
		notes.add(new VanillaHud.Tag(Component.translatable(s.kit.toolOut ? "hud.projecthero.cyborg.tool_out" : "hud.projecthero.cyborg.tool",
				Component.translatable("projecthero.cyborg.ability." + CyborgTools.IDS[tool])).getString(), s.kit.toolOut ? IronManGui.CYAN : TEXT));
		List<VanillaHud.Tag> pills = new ArrayList<>();
		if (Cyborg.boosting(p)) {
			pills.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.cyborg.boost").getString(), ARSENAL));
		}
		if (full && s.kit.arsenalUntil <= now && Cyborg.cooldownRemaining(p, CyborgAbilities.ARSENAL) <= 0) {
			pills.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.cyborg.arsenal_ready").getString(), ARSENAL));
		}
		if (s.scanUntil > now) {
			pills.add(new VanillaHud.Tag(Component.translatable("hud.projecthero.cyborg.scan_pill").getString(), IronManGui.CYAN));
		}

		// the Mk II's layout: the telemetry strip keeps clear of the block; with boss bars on a narrow screen the block drops under them
		int bossBars = IronManVisorHud.bossBars(mc);
		int sw = g.guiWidth();
		int infoX = IronManUiLayout.HUD_X + IronManUiLayout.VISOR_DOLL_W + IronManUiLayout.VISOR_GAP;
		int oneLine = IronManUiLayout.VISOR_BAR_MIN + 4 + IronManVisorHud.rowsTextWidth(font, rows);
		boolean moved = bossBars > 0 && sw / 2 - 95 - infoX < oneLine;
		int y0 = moved ? 19 * bossBars + 4 : IronManUiLayout.HUD_Y;
		int arcHalf = moved ? 0 : IronManVisorHud.telemetry(g, font, mc, p, bossBars, infoX + oneLine + 6);
		IronManVisorHud.topLeft(g, font, p, false, false, null, null, rows, false, notes, pills, moved ? 0 : bossBars, arcHalf, y0, now);
	}

	/**
	 * The red eye's side: a soft red wash over the left of the screen, strongest at the edge and gone by about 40% across, breathing
	 * slowly, with a thin scan line drifting down it. Low alpha so it never hides the game.
	 */
	static void redEye(GuiGraphics g, long now, float partial) {
		int sw = g.guiWidth(), sh = g.guiHeight();
		int w = Math.max(40, Math.round(sw * 0.4f));
		float breathe = 0.85f + 0.15f * Mth.sin((now + partial) * 0.06f);
		int bands = 32;
		for (int i = 0; i < bands; i++) {
			int x0 = w * i / bands, x1 = w * (i + 1) / bands;
			float t = 1f - i / (float) bands;
			int a = Math.round(70 * t * t * breathe);
			if (a > 0) {
				g.fill(x0, 0, x1, sh, (a << 24) | 0xC0100C);
			}
		}
		// the scan line: a faint bright line sweeping down the red side every few seconds, fading toward the middle
		float period = 90f;
		int y = Math.round(((now + partial) % period) / period * sh);
		for (int i = 0; i < bands; i++) {
			int x0 = w * i / bands, x1 = w * (i + 1) / bands;
			float t = 1f - i / (float) bands;
			int a = Math.round(55 * t);
			if (a > 0) {
				g.fill(x0, y, x1, y + 1, (a << 24) | 0xFF5040);
			}
		}
	}
}
