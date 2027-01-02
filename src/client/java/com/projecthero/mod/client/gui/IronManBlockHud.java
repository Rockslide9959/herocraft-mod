package com.projecthero.mod.client.gui;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.ironman.SuitFace;
import com.projecthero.mod.ironman.PartDamage;
import com.projecthero.mod.ironman.suit.HudSuits;
import com.projecthero.mod.ironman.ui.IronManUiLayout;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.12 (user: "change it to say Integrity and Power ... and remove the hull and hull value number and power and power value number and
 * instead of having a paper doll in the top left maybe u can have the armour thing there to show which armour pieces are damaged"): the Iron
 * Man HUD's top-left block, and the suits in Sentry Mode or on a squad mate in the lower right corner.
 *
 * <p>The figure is {@link SuitHologram}; a Hulkbuster's is the little body of {@link HulkbusterHealthHud}, as big as the frame. Beside it the
 * bars, in a box only as tall as they need, and under that box, still beside the figure, what is wrong: a part that works badly, low power.
 */
final class IronManBlockHud {
	/** Two bars without words of their own under them: then the box may be shorter than the figure. */
	private static final int SHORT = 42;
	private static final int PILL_H = 11;
	/** No more parts than this are named; the figure shows them all. */
	private static final int NAMED = 3;

	private IronManBlockHud() {
	}

	/** The widest "Label (value)", with room for "(100%)" in every one, so that the box keeps its width while the numbers change. */
	static int wordsWidth(Font font, List<IronManVisorHud.Row> rows) {
		int w = 0;
		for (IronManVisorHud.Row r : rows) {
			String v = r.value() != null && r.value().endsWith("%") ? "100%" : r.value();
			w = Math.max(w, font.width(r.label()) + (v == null || v.isEmpty() ? 0 : font.width(" (" + v + ")")));
		}
		return w;
	}

	/**
	 * Draws the block and returns the y under everything.
	 *
	 * @param warnings what is wrong, the worst first ({@link #weak}); beside the figure if there is room
	 * @param crowded  a small window with boss bars: only the first warning
	 */
	static int draw(GuiGraphics g, Font font, Player player, String suitId, boolean retro, boolean hulkbuster, List<IronManVisorHud.Row> rows,
			List<VanillaHud.Tag> notes, List<VanillaHud.Tag> warnings, List<VanillaHud.Tag> pills, int bossBars, boolean crowded, int arcHalf, int y0, long now) {
		int x0 = IronManUiLayout.HUD_X, dollW = IronManUiLayout.VISOR_DOLL_W, dollH = IronManUiLayout.VISOR_DOLL_H;
		int accent = retro ? IronManGui.AMBER : IronManGui.CYAN, accentDim = retro ? IronManGui.AMBER_DIM : IronManGui.CYAN_DIM;
		int infoX = x0 + dollW + IronManUiLayout.VISOR_GAP, rowsRight = IronManUiLayout.visorRowsRight(g.guiWidth(), bossBars, arcHalf);

		// ---- measure: one bar length for all the rows, the words after it, or under it where it is narrow
		int textW = wordsWidth(font, rows), fit = IronManUiLayout.visorBarWidth(rowsRight - infoX, textW);
		boolean stacked = fit < 0;
		int barW = stacked ? Math.max(IronManUiLayout.VISOR_BAR_MIN, Math.min(IronManUiLayout.VISOR_BAR_MAX, rowsRight - infoX)) : fit;
		int infoW = stacked ? Math.max(barW, textW) : barW + 4 + textW;
		if (hulkbuster) {
			infoW = Math.max(infoW, IronManVisorHud.podsWidth(font));
		}
		int wide = infoW, rowH = IronManUiLayout.VISOR_ROW_H + (stacked ? 9 : 0), podsH = hulkbuster ? 12 : 0;
		List<FormattedCharSequence> lines = IronManVisorHud.flowTags(font, notes, infoW);
		int used = rows.size() * rowH + lines.size() * 9 + podsH;
		int boxH = used + 4 > SHORT - 2 ? Math.max(dollH - 2, used + 4) : used + 4, top = y0 + 2;
		IronManVisorHud.blockRight = infoX + infoW + 3;
		IronManVisorHud.blockBottom = Math.max(y0 + dollH, top + boxH);

		// ---- the box and the frame, with their borders
		int bg = retro ? 0x48140A02 : 0x48020A12;
		if (HudFlyIn.on()) { // then each comes with its frame, which is there before anything is in it
			HudFlyIn.panel(g, 0, x0, y0, dollW, dollH, accent, 0);
		} else {
			g.fill(infoX - 3, top, infoX + infoW + 3, top + boxH, bg);
		}
		HudFlyIn.panel(g, 1, infoX - 3, top, infoW + 6, boxH, accent, bg);

		// ---- the figure
		float[] parts = hulkbuster ? null : SuitHologram.parts(player, suitId);
		HudFlyIn.piece(g, HudFlyIn.Piece.DOLL, 0, x0, y0, dollW, dollH, false, () -> {
			IronManVisorHud.paperDollFrame(g, x0, y0, dollW, dollH, accent, accentDim, now);
			HudFlyIn.rising(g, x0, y0, dollW, dollH, () -> {
				if (hulkbuster) {
					HulkbusterHealthHud.framed(g, player, x0 + dollW / 2f, y0 + dollH - 4);
				} else {
					SuitHologram.draw(g, suitId, parts, retro, x0 + 1, y0 + 2);
				}
			});
		});
		if (!HudFlyIn.on()) {
			HudFlyIn.panel(g, 0, x0, y0, dollW, dollH, accent, 0); // its border, over the frame's own
		}

		// ---- the bars, in the middle of the box
		int y = top + (boxH - used) / 2 + 1;
		for (int row = 0; row < rows.size(); row++) {
			IronManVisorHud.Row r = rows.get(row);
			int at = y;
			boolean warning = row == 0 && r.frac() < 0.35f || r.valueColour() == IronManGui.RED;
			HudFlyIn.piece(g, HudFlyIn.Piece.ROW, row, infoX, at, wide, rowH, warning, () -> IronManVisorHud.row(g, font, r.filling(), stacked, infoX, at, barW, wide));
			y += rowH;
		}
		if (hulkbuster) { // what Veronica has left
			int at = y + 1;
			HudFlyIn.piece(g, HudFlyIn.Piece.PARTS, 0, infoX, at, wide, 9, false, () -> IronManVisorHud.hulkbusterPods(g, font, player, infoX, at, wide, now));
			y += podsH;
		}
		if (!lines.isEmpty()) {
			int at = y;
			HudFlyIn.piece(g, HudFlyIn.Piece.NOTES, 0, infoX, at, wide, lines.size() * 9, false, () -> {
				for (int i = 0; i < lines.size(); i++) {
					g.drawString(font, lines.get(i), infoX, at + 9 * i, IronManGui.TEXT_DIM, true);
				}
			});
		}

		// ---- what is wrong: under the short box, beside the figure, there is room for two lines; the rest goes under the block with the tags
		List<VanillaHud.Tag> rest = new ArrayList<>(stacked && crowded && warnings.size() > 1 ? warnings.subList(0, 1) : warnings);
		rest.addAll(pills);
		int under = top + boxH + 2;
		for (int line = 0; line < 2 && y0 + dollH - (top + boxH) >= 24; line++, under += PILL_H + 1) {
			int n = 0, x = infoX - 3;
			for (; n < rest.size() && x + IronManVisorHud.pillWidth(font, rest.get(n)) <= infoX + infoW + 3; n++) {
				x += IronManVisorHud.pillWidth(font, rest.get(n)) + 3;
			}
			IronManVisorHud.pills(g, font, infoX - 3, under, infoW + 6, rest.subList(0, n));
			rest = rest.subList(n, rest.size());
		}
		return IronManVisorHud.pills(g, font, x0, IronManVisorHud.blockBottom + (stacked ? 2 : 4), Math.max(dollW + IronManUiLayout.VISOR_GAP + infoW, 80), rest);
	}

	// ------------------------------------------------------------------ the warnings

	/** The red parts and what they cost right now, both arms or both legs as one. Orange and yellow ones only show on the figure. */
	static List<VanillaHud.Tag> weak(Player player, String suitId) {
		float[] left = SuitHologram.parts(player, suitId);
		boolean[] red = new boolean[PartDamage.COUNT];
		for (int i = 0; i < red.length; i++) {
			red[i] = left[i] < PartDamage.RED;
		}
		List<VanillaHud.Tag> out = new ArrayList<>();
		int loss = Math.round(PartDamage.RED_LOSS * 100f);
		both(out, red, PartDamage.LARM, PartDamage.RARM, "arm", loss, loss);
		both(out, red, PartDamage.LLEG, PartDamage.RLEG, "leg", Math.round(loss / 2f), loss);
		if (red[PartDamage.CHEST]) {
			out.add(tag("chest", loss));
		}
		if (red[PartDamage.HEAD]) {
			out.add(tag("helmet", loss));
		}
		return out.size() > NAMED ? out.subList(0, NAMED) : out;
	}

	private static void both(List<VanillaHud.Tag> out, boolean[] red, int l, int r, String name, int one, int two) {
		if (red[l] && red[r]) {
			out.add(tag(name + "s", two));
		} else if (red[l] || red[r]) {
			out.add(tag((red[l] ? "left_" : "right_") + name, one));
		}
	}

	private static VanillaHud.Tag tag(String what, int loss) {
		return new VanillaHud.Tag(Component.translatable("hud.projecthero.ironman.weak." + what, loss).getString(), IronManGui.RED);
	}

	// ------------------------------------------------------------------ the lower right corner

	/** The most lines of suits; what is over goes into the last one as a number. */
	private static final int SUITS = 4, SUIT_STEP = 12, WORN = 0xFF7CF08A;

	/**
	 * The player's suits in Sentry Mode, and those another player wears with that player's name (user); nothing when there are none. Over the
	 * {@code keys} (and their bars), or where a narrow window has moved those up, under them. Not while the move names are shown over the keys.
	 */
	static void corner(GuiGraphics g, Font font, Player player, VanillaHud.Stack keys) {
		List<HudSuits.Row> suits = player.getAttachedOrElse(ModAttachments.HUD_SUITS, HudSuits.NONE).rows();
		boolean over = keys.bottom > g.guiHeight() - 15;
		if (suits.isEmpty() || over && MoveListOverlay.held()) {
			return;
		}
		int sw = g.guiWidth(), right = sw - 11, last = (over ? keys.top() + 1 : g.guiHeight()) - 15;
		// over the keys up to the middle's sights, under them beside the hotbar (and the off hand there): a 16-letter name fits in a window 427 wide
		int beside = 93 + (player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT ? 29 : 0);
		int room = Math.max(40, over ? sw / 2 - 51 : sw / 2 - beside - 11);
		int most = Math.max(1, Math.min(SUITS, (last + SUIT_STEP - (over ? g.guiHeight() / 2 : keys.bottom + 3)) / SUIT_STEP));
		int shown = suits.size() <= most ? suits.size() : Math.max(1, most - 1), lines = Math.min(most, suits.size());
		for (int i = 0; i < lines; i++) {
			int y = last - (lines - 1 - i) * SUIT_STEP;
			if (i < shown) {
				suit(g, font, player, suits.get(i), right, y, room, i);
				continue;
			}
			String more = Component.translatable("hud.projecthero.ironman.near.more", suits.size() - shown).getString();
			int w = font.width(more);
			HudFlyIn.piece(g, HudFlyIn.Piece.SPOT, i, right - w, y, w, 9, false, () -> {
				back(g, right - w, y, w);
				g.drawString(font, more, right - w, y, IronManGui.TEXT_DIM, true);
			});
		}
	}

	/** [face] suit, who wears it, how far. With too little room the suit's name goes first when somebody wears it (the face says it), then the distance. */
	private static void suit(GuiGraphics g, Font font, Player player, HudSuits.Row s, int right, int y, int room, int i) {
		String name = Component.translatable("projecthero.ironman.suit." + s.suitId() + ".short").getString();
		String far = Component.translatable("hud.projecthero.ironman.near.far", Math.round(Math.sqrt(player.distanceToSqr(Vec3.atBottomCenterOf(s.pos()))))).getString();
		boolean worn = !s.wearer().isEmpty();
		int face = SuitFace.SIZE + 3, gap = 5, farW = gap + font.width(far);
		String who = worn ? s.wearer() : name, first = worn ? name : "";
		if (worn && face + font.width(first) + gap + font.width(who) + farW > room) {
			first = "";
		}
		if (face + font.width(who) + farW > room) {
			far = "";
			farW = 0;
		}
		who = IronManGui.fit(font, who, room - face - farW - (first.isEmpty() ? 0 : font.width(first) + gap));
		String a = first, b = who, c = far;
		int aw = a.isEmpty() ? 0 : font.width(a) + gap, w = face + aw + font.width(b) + farW, x = right - w;
		HudFlyIn.piece(g, HudFlyIn.Piece.SPOT, i, x, y, w, 9, false, () -> {
			back(g, x, y, w);
			SuitFace.draw(g, s.suitId(), x, y - 1);
			g.drawString(font, a, x + face, y, IronManGui.CYAN, true);
			g.drawString(font, b, x + face + aw, y, worn ? WORN : IronManGui.CYAN, true);
			g.drawString(font, c, right - font.width(c), y, 0xFFFFFFFF, true);
		});
	}

	/** The soft dark backing the telemetry strip has too. */
	private static void back(GuiGraphics g, int x, int y, int w) {
		g.fill(x - 3, y - 1, x + w + 3, y + 9, 0x50020A12);
	}

	/** The name of the biome they are in, for the strip at the top. */
	static Component biome(Minecraft mc, Player player) {
		return mc.level.getBiome(player.blockPosition()).unwrapKey().map(k -> {
			String key = net.minecraft.Util.makeDescriptionId("biome", k.location());
			if (Language.getInstance().has(key)) {
				return (Component) Component.translatable(key);
			}
			StringBuilder out = new StringBuilder(); // a biome without a name: made from its id
			String path = k.location().getPath();
			for (String w : path.substring(path.lastIndexOf('/') + 1).split("_")) {
				if (!w.isEmpty()) {
					out.append(out.isEmpty() ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
				}
			}
			return Component.literal(out.toString());
		}).orElse(Component.empty());
	}
}
