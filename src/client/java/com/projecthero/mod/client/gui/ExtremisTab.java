package com.projecthero.mod.client.gui;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.ironman.extremis.ExtremisPayload;
import com.projecthero.mod.ironman.extremis.Undersheath;
import com.projecthero.mod.ironman.gear.StarkGearLayout;
import com.projecthero.mod.network.SuitOrderPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11 (user: "add an extremis tab to the stark Shift+N menu where you can change the colour of the inner lining ... Also show me the new passive
 * and abilities the player gets with extremis"): the second page of the {@link StarkGearScreen}, there once the serum has been taken. Left: him in
 * the inner suit, back to gold, the House Party. Right: ready colours, any colour (three bars or a hex number), and what the virus gives him. A
 * colour is worn as soon as it is picked; everybody sees it. Places: {@link StarkGearLayout}.
 */
final class ExtremisTab {
	private static final String P = "screen.projecthero.stark_gear.extremis.";
	private static final int L = StarkGearLayout.TAB_LEFT_X, LW = StarkGearLayout.TAB_LEFT_W, R = StarkGearLayout.TAB_RIGHT_X, RW = StarkGearLayout.TAB_RIGHT_W,
			TOP = StarkGearLayout.PANEL_Y, BOTTOM = StarkGearLayout.H - 6, IN = R + StarkGearLayout.PAD, W = RW - 2 * StarkGearLayout.PAD;

	private record Line(FormattedCharSequence text, int colour, int y) {
	}

	private final Font font;
	final IronManGui.StarkButton gold, party;
	final EditBox hex;
	private int x, y;
	/** What the picture wears, what the server was told last, and the bars. */
	private int colour, told;
	private float hue, sat, val;
	private int dragging = -1;
	private boolean typing = true, live;
	private final List<Line> lines = new ArrayList<>();
	private int height, scroll, ticks;

	ExtremisTab(Font font, int left, int top, Player p, Runnable close) {
		this.font = font;
		x = left;
		y = top;
		colour = told = Undersheath.colour(p);
		gold = new IronManGui.StarkButton(x + L + 4, y + BOTTOM - 38, LW - 8, 16, Component.translatable(P + "gold"), () -> pick(Undersheath.GOLD));
		party = new IronManGui.StarkButton(x + L + 4, y + BOTTOM - 20, LW - 8, 16, Component.empty(), () -> {
			ClientPlayNetworking.send(new SuitOrderPayload(SuitOrderPayload.PARTY, "", 0, ""));
			close.run(); // to see them come
		});
		hex = new EditBox(font, x + IN + 20, y + StarkGearLayout.TAB_HEX_Y, 62, 14, Component.translatable(P + "hex"));
		hex.setMaxLength(7);
		hex.setResponder(s -> {
			if (typing && s.matches("#?[0-9a-fA-F]{6}")) {
				colour = Integer.parseInt(s.replace("#", ""), 16);
				bars();
				tell();
			}
		});
		bars();
		number();
		text();
	}

	void show(boolean on) {
		live = on;
		gold.visible = party.visible = hex.visible = on;
		hex.setFocused(false);
		dragging = -1;
	}

	/** The colour as numbers: gold is the middle of its own ramp. */
	private int rgb() {
		return colour == Undersheath.GOLD ? StarkGearLayout.GOLD_SHOWN : colour;
	}

	private void bars() {
		float[] h = SymbioteColourScreen.rgbToHsv(rgb());
		hue = h[0];
		sat = h[1];
		val = h[2];
	}

	private void number() {
		typing = false;
		hex.setValue(String.format("#%06X", rgb()));
		typing = true;
	}

	private void pick(int c) {
		colour = c;
		bars();
		number();
		tell();
	}

	private void tell() {
		if (told != colour) {
			told = colour;
			ClientPlayNetworking.send(new ExtremisPayload(ExtremisPayload.COLOUR, colour));
		}
	}

	void tick() {
		if (live && ticks++ % 20 == 0) { // how the party stands
			ClientPlayNetworking.send(new SuitOrderPayload(SuitOrderPayload.WATCH, "", 0, ""));
		}
	}

	// ------------------------------------------------------------------ the mouse

	private int swatchAt(double mx, double my) {
		for (int i = 0; i < StarkGearLayout.COLOURS.length; i++) {
			int sx = x + IN + i * StarkGearLayout.SWATCH_STEP, sy = y + StarkGearLayout.TAB_SWATCH_Y;
			if (mx >= sx && mx < sx + StarkGearLayout.SWATCH && my >= sy && my < sy + StarkGearLayout.SWATCH) {
				return i;
			}
		}
		return -1;
	}

	private int barAt(double mx, double my) {
		int bx = x + IN + StarkGearLayout.BAR_X;
		for (int i = 0; i < 3; i++) {
			int by = y + StarkGearLayout.TAB_BARS_Y + i * StarkGearLayout.BAR_STEP;
			if (mx >= bx - 2 && mx < bx + StarkGearLayout.BAR_W + 2 && my >= by - 1 && my < by + StarkGearLayout.BAR_STEP - 1) {
				return i;
			}
		}
		return -1;
	}

	private void drag(int bar, double mx) {
		float t = Mth.clamp((float) (mx - x - IN - StarkGearLayout.BAR_X) / (StarkGearLayout.BAR_W - 1), 0f, 1f);
		if (bar == 0) {
			hue = t;
		} else if (bar == 1) {
			sat = t;
		} else {
			val = t;
		}
		colour = Mth.hsvToRgb(Math.min(hue, 0.9999f), sat, val) & 0xFFFFFF;
		number();
	}

	boolean clicked(double mx, double my) {
		int s = swatchAt(mx, my), b = barAt(mx, my);
		if (s >= 0) {
			pick(StarkGearLayout.COLOURS[s].rgb());
			Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
		} else if (b >= 0) {
			dragging = b;
			drag(b, mx);
		}
		return s >= 0 || b >= 0;
	}

	boolean dragged(double mx) {
		if (dragging >= 0) {
			drag(dragging, mx);
		}
		return dragging >= 0;
	}

	/** Let go: now the colour is worn (not on the way there). */
	void released() {
		if (dragging >= 0) {
			dragging = -1;
			tell();
		}
	}

	void scrolled(double by) {
		scroll = Mth.clamp(scroll - (int) Math.round(by * 18), 0, Math.max(0, height - (BOTTOM - StarkGearLayout.TAB_LIST_Y - 4)));
	}

	// ------------------------------------------------------------------ the list

	private static Component key(String id) {
		Options o = Minecraft.getInstance().options;
		Component n = ModKeyBindings.MAX_STEEL_TRANSFORM.getTranslatedKeyMessage();
		return switch (id) {
			case "tap", "hold" -> n;
			case "call" -> ModKeyBindings.POWER_SELECT.getTranslatedKeyMessage();
			case "jump" -> o.keyJump.getTranslatedKeyMessage();
			case "dash" -> ModKeyBindings.ABILITY_3.getTranslatedKeyMessage();
			case "repulsor" -> ModKeyBindings.ABILITY_1.getTranslatedKeyMessage();
			case "wheel" -> ModKeyBindings.ABILITY_SLOTS[4].getTranslatedKeyMessage();
			default -> Component.empty();
		};
	}

	private void text() {
		lines.clear();
		height = 0;
		for (String head : new String[] { "passives", "abilities" }) {
			add(Component.translatable(P + head), IronManGui.GOLD, 3);
			for (String id : "passives".equals(head) ? StarkGearLayout.PASSIVES : StarkGearLayout.ABILITIES) {
				add(Component.translatable(P + id + ".name", key(id)), IronManGui.CYAN, 0);
				add(Component.translatable(P + id), IronManGui.TEXT, 4);
			}
		}
	}

	private void add(Component c, int colour, int after) {
		for (FormattedCharSequence s : font.split(c, W - 6)) {
			lines.add(new Line(s, colour, height));
			height += 9;
		}
		height += after;
	}

	// ------------------------------------------------------------------ drawing

	void render(GuiGraphics g, int mx, int my, float seconds, @Nullable Player p) {
		IronManGui.panel(g, x + L, y + TOP, LW, BOTTOM - TOP, 0xD0061624, IronManGui.PANEL_BORDER, IronManGui.CYAN_DIM);
		IronManGui.panel(g, x + R, y + TOP, RW, BOTTOM - TOP, 0xD0061624, IronManGui.PANEL_BORDER, IronManGui.CYAN_DIM);
		int floor = y + BOTTOM - 48;
		g.fill(x + L + 14, floor, x + L + LW - 14, floor + 1, IronManGui.alpha(IronManGui.CYAN, 0.45f));
		if (p != null) { // in the finished inner suit, whatever he wears; turning, so that every side is seen
			com.projecthero.mod.client.ironman.extremis.UndersheathView.preview(colour,
					() -> StarkGearScreen.renderTurning(g, x + L, y + TOP, LW, BOTTOM - TOP - 40, floor, 62f, 180f + seconds * 28f, p));
		}
		party.setMessage(IronManSuitCallScreen.partyLabel());

		g.drawString(font, IronManGui.fit(font, Component.translatable(P + "colour"), W), x + IN, y + TOP + 4, IronManGui.GOLD, false);
		int over = swatchAt(mx, my);
		for (int i = 0; i < StarkGearLayout.COLOURS.length; i++) {
			int c = StarkGearLayout.COLOURS[i].rgb(), sx = x + IN + i * StarkGearLayout.SWATCH_STEP, sy = y + StarkGearLayout.TAB_SWATCH_Y, s = StarkGearLayout.SWATCH;
			g.fill(sx, sy, sx + s, sy + s, 0xFF000000 | (c == Undersheath.GOLD ? StarkGearLayout.GOLD_SHOWN : c));
			g.renderOutline(sx, sy, s, s, c == colour ? 0xFFFFFFFF : i == over ? IronManGui.CYAN : 0xFF05070A);
			if (c == colour) {
				g.renderOutline(sx - 1, sy - 1, s + 2, s + 2, IronManGui.CYAN);
			}
		}
		for (int i = 0; i < 3; i++) {
			int bx = x + IN + StarkGearLayout.BAR_X, by = y + StarkGearLayout.TAB_BARS_Y + i * StarkGearLayout.BAR_STEP;
			g.drawString(font, IronManGui.fit(font, Component.translatable("screen.projecthero.symbiote_colours." + (i == 0 ? "hue" : i == 1 ? "saturation" : "brightness")),
					StarkGearLayout.BAR_X - 4), x + IN, by, IronManGui.TEXT_DIM, false);
			g.fill(bx - 1, by - 1, bx + StarkGearLayout.BAR_W + 1, by + 9, 0xFF000000);
			for (int k = 0; k < StarkGearLayout.BAR_W; k += 2) {
				float t = k / (float) (StarkGearLayout.BAR_W - 1), h = Math.min(i == 0 ? t : hue, 0.9999f);
				g.fill(bx + k, by, bx + k + 2, by + 8, 0xFF000000 | Mth.hsvToRgb(h, i == 0 ? 1f : i == 1 ? t : sat, i == 0 ? 1f : i == 1 ? Math.max(val, .15f) : t));
			}
			int at = bx + Math.round((i == 0 ? hue : i == 1 ? sat : val) * (StarkGearLayout.BAR_W - 1));
			g.fill(at - 2, by - 2, at + 2, by + 10, 0xFF000000);
			g.fill(at - 1, by - 1, at + 1, by + 9, 0xFFFFFFFF);
		}
		int hy = y + StarkGearLayout.TAB_HEX_Y;
		g.fill(x + IN, hy, x + IN + 14, hy + 14, 0xFF000000 | rgb());
		g.renderOutline(x + IN, hy, 14, 14, 0xFF05070A);
		String name = Component.translatable(P + "colour." + StarkGearLayout.colourName(colour)).getString();
		g.drawString(font, IronManGui.fit(font, name, W - 92), x + IN + 90, hy + 3, IronManGui.TEXT_DIM, false);

		int ly = y + StarkGearLayout.TAB_LIST_Y, lb = y + BOTTOM - 3, room = lb - ly;
		g.fill(x + IN, ly - 4, x + IN + W, ly - 3, IronManGui.alpha(IronManGui.CYAN_DIM, 0.6f));
		g.enableScissor(x + IN, ly, x + IN + W, lb);
		for (Line l : lines) {
			int at = ly + l.y() - scroll;
			if (at > ly - 9 && at < lb) {
				g.drawString(font, l.text(), x + IN, at, l.colour(), false);
			}
		}
		g.disableScissor();
		if (height > room) {
			int size = Math.max(12, room * room / height), sy = ly + (room - size) * scroll / Math.max(1, height - room);
			g.fill(x + IN + W - 2, ly, x + IN + W, lb, 0x30FFFFFF);
			g.fill(x + IN + W - 2, sy, x + IN + W, sy + size, IronManGui.CYAN_DIM);
		}
	}
}
