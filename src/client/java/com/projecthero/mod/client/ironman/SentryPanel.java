package com.projecthero.mod.client.ironman;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.client.gui.HulkbusterHealthHud;
import com.projecthero.mod.client.gui.HulkbusterUplinkHud;
import com.projecthero.mod.client.gui.IronManGui;
import com.projecthero.mod.client.gui.IronManVisorHud;
import com.projecthero.mod.client.gui.SquadLocatorBarHud;
import com.projecthero.mod.ironman.HulkbusterHealth;
import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryFall;
import com.projecthero.mod.ironman.ui.IronManUiLayout;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * v0.18.11 (user, about the old bars and boxes: "this entire menu needs to be changed to look better and a bit cleaner and maybe even a bit
 * smaller", and out of three designs "One line"): the standing suit at the top right while its owner wears no helmet. Drawn by
 * {@code IronManHud}.
 * <pre>
 *   [face] DEF  I 100%  P 100%  H      the suit, its mode (or who wears it), integrity, power, and the key while it does something
 *   ----------------------------      a line in the colour of its state
 *                  OUT OF POWER      only while there is something to say
 * </pre>
 * As wide as what is in it. A parked Hulkbuster adds its little body while a part is broken. With no suit standing but one that H can bring:
 * its face and the key.
 */
public final class SentryPanel {
	private static final int H = 13, PLATE = 0xC4050C14, WITH = 0xFF7CF08A, CLOAK = 0xFFC9B4FF;

	private SentryPanel() {
	}

	/** One word of the line, and the gap before it. */
	private record Bit(String text, int colour, int gap) {
	}

	/** Draws what there is to show; returns the y under it. */
	public static int render(GuiGraphics g, Font font, LocalPlayer p) {
		int sw = g.guiWidth(), right = sw - IronManUiLayout.HUD_X, room = Math.min(150, sw / 2 - 34);
		IronManSentryEntity s = IronManSentryClient.mine();
		boolean lent = !IronManArmor.wearingAnyIronMan(p) && IronManHClient.lentOut(p), calls = IronManHClient.wouldCall(p);
		String face = "";
		int colour = IronManGui.CYAN;
		List<Bit> bits = new ArrayList<>();
		List<Component> below = new ArrayList<>();
		Component hKey = ModKeyBindings.POWER_SELECT.getTranslatedKeyMessage();
		if (s != null) {
			IronManSentryClient.onPanel(s);
			face = s.suitId();
			colour = colour(s);
			numbers(bits, s);
			String state = state(s);
			if (state != null) {
				below.add(tinted(state, colour));
			}
			if (s.canCloak() && s.powered() && wearer(s) == null && !s.isOpen() && !s.busy()) { // (user) the standing Mk XII's cloak, and X for it
				below.add(tinted(Component.translatable("hud.projecthero.ironman.sentry_cloak." + (s.cloakOn() ? "on" : "off") + (IronManSentryClient.xIsFree() ? "" : ".look"),
						ModKeyBindings.ABILITY_3.getTranslatedKeyMessage()).getString(), s.cloakOn() ? CLOAK : IronManGui.TEXT_DIM));
			}
		} else if (calls) {
			face = p.getAttachedOrElse(ModAttachments.IRON_MAN_H_SUIT, "");
		} else if (!lent) {
			return IronManUiLayout.HUD_Y;
		}
		if (calls || lent) {
			bits.add(new Bit(IronManGui.fit(font, hKey.getString(), 44), 0xFFFFFFFF, 7));
		}
		if (lent) { // (user) a squad mate or a pet has one: H calls it to you, Shift + H sends it back to Sentry Mode
			below.add(tinted(Component.translatable("hud.projecthero.ironman.panel.lent_home", hKey).getString(), IronManGui.TEXT));
		}
		int w = 2 + SuitFace.SIZE + 3 + 2;
		for (Bit b : bits) {
			w += b.gap + font.width(b.text);
		}
		w -= bits.isEmpty() ? 0 : bits.get(0).gap; // no gap before the first word
		String mode = s == null ? null : state(s) != null ? "" : mode(s);
		if (mode != null && !mode.isEmpty()) { // the mode or the wearer first; a long name is cut to what is left
			mode = IronManGui.fit(font, mode, Math.max(24, Math.min(64, room - w - 5)));
			w += font.width(mode) + (bits.isEmpty() ? 0 : bits.get(0).gap);
			bits.add(0, new Bit(mode, colour, 0));
		}
		List<FormattedCharSequence> lines = new ArrayList<>();
		int wide = w;
		for (Component c : below) {
			for (FormattedCharSequence l : font.split(c, room - 6)) {
				lines.add(l);
				wide = Math.max(wide, font.width(l) + 6);
			}
		}
		boolean parts = s != null && HulkbusterHealth.has(s.suitId()) && HulkbusterParts.brokenPieces(s.stack(1)) != 0;
		wide = parts ? Math.max(wide, HulkbusterHealthHud.W) : wide;
		// under the effect icons, the squad's locator bar, and on a narrow screen the boss bars
		int x = right - w, y = Math.max(IronManUiLayout.HUD_Y, HulkbusterUplinkHud.effectsBottom(p) + 3);
		if (right - wide < sw / 2 + 93) {
			y = Math.max(y, 19 * IronManVisorHud.bossBars(Minecraft.getInstance()) + 4);
		}
		y = SquadLocatorBarHud.clear(sw, right - wide, y, wide);
		g.fill(x, y, right, y + H - 1, PLATE);
		g.fill(x, y + H - 1, right, y + H, colour);
		SuitFace.draw(g, face, x + 2, y + 1);
		int tx = x + 2 + SuitFace.SIZE + 3;
		for (Bit b : bits) {
			tx += b == bits.get(0) ? 0 : b.gap;
			tx = g.drawString(font, b.text, tx, y + 2, b.colour, true) - 1;
		}
		y += H + 1;
		if (!lines.isEmpty()) {
			int lw = 0;
			for (FormattedCharSequence l : lines) {
				lw = Math.max(lw, font.width(l) + 6);
			}
			g.fill(right - lw, y, right, y + 1 + lines.size() * 10, PLATE);
			for (FormattedCharSequence l : lines) {
				g.drawString(font, l, right - 3 - font.width(l), y + 1, IronManGui.TEXT, true);
				y += 10;
			}
			y += 2;
		}
		if (parts) { // which parts of a parked Hulkbuster are broken
			HulkbusterHealthHud.loose(g, s.stack(1), s.integrity(), right - HulkbusterHealthHud.W, y, s.level().getGameTime());
			y += HulkbusterHealthHud.H + 1;
		}
		return y + 2;
	}

	/** Who has the suit on, or null. */
	private static LivingEntity wearer(IronManSentryEntity s) {
		return (s.stepKind() == IronManSentryEntity.STEP_LENT || s.stepKind() == IronManSentryEntity.STEP_PET)
				&& s.level().getEntity(s.stepperId()) instanceof LivingEntity who ? who : null;
	}

	/** The line's colour: cyan its mode, orange defending itself or no way in, green worn by somebody, red not powered. */
	private static int colour(IronManSentryEntity s) {
		return s.waitingOutside() ? IronManGui.ORANGE : wearer(s) != null ? WITH : !s.powered() ? IronManGui.RED
				: s.autoDefending() ? IronManGui.ORANGE : IronManGui.CYAN;
	}

	/** What needs words, on a line of its own; null in every ordinary mode. */
	private static String state(IronManSentryEntity s) {
		if (s.waitingOutside()) {
			return word("waiting");
		}
		if (wearer(s) != null) {
			return null;
		}
		if (s.broken() || s.off()) { // (user) at 0 it stands there till it gets iron; Shift + right-click held switches it off
			return word(s.broken() ? "broken" : "off");
		}
		return s.powered() ? null : word(s.downKind() == SentryFall.DESTROYED ? "destroyed" : s.fallen() ? "empty" : "offline");
	}

	private static String mode(IronManSentryEntity s) {
		LivingEntity who = wearer(s);
		return who != null ? who.getDisplayName().getString().toUpperCase(Locale.ROOT) : word("mode." + s.mode());
	}

	/** "I 100%  P 100%" (the power only of a suit that runs on it while it stands, or that somebody wears). */
	private static void numbers(List<Bit> to, IronManSentryEntity s) {
		float most = IronManEnergy.maxIntegrity(s.suitId());
		number(to, "int", IronManGui.CYAN, most <= 0f ? 0f : s.integrity() / most);
		boolean worn = wearer(s) != null;
		if (worn || s.realCharge()) {
			float cap = s.suit() == null ? 0f : s.suit().energyCapacity();
			number(to, "pwr", IronManGui.GOLD, worn ? s.lentCharge() / 100f : cap <= 0f ? 0f : s.shownCharge() / cap);
		}
	}

	private static void number(List<Bit> to, String name, int colour, float share) {
		float f = Mth.clamp(share, 0f, 1f);
		to.add(new Bit(word(name), colour, 5));
		to.add(new Bit(Mth.ceil(f * 100f - 0.001f) + "%", f < 0.3f ? IronManGui.RED : f < 0.6f ? IronManGui.AMBER : 0xFFFFFFFF, 2));
	}

	private static Component tinted(String text, int colour) {
		return Component.literal(text).withStyle(st -> st.withColor(colour & 0xFFFFFF));
	}

	private static String word(String what) {
		return Component.translatable("hud.projecthero.ironman.panel." + what).getString();
	}
}
