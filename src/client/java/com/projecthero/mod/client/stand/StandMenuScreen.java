package com.projecthero.mod.client.stand;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.stand.StandConfig;
import com.projecthero.mod.stand.StandMove;
import com.projecthero.mod.stand.StandType;
import com.projecthero.mod.stand.Stands;
import com.projecthero.mod.stand.data.StandState;
import com.projecthero.mod.stand.network.StandActionPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * v0.17.2: the Stand Menu (Shift+N). Left: the Stand's stat card (Power, Speed, Range, Stamina, Precision, Potential --
 * canon grades with a bar each), the pose picker (what N strikes) and the settings (floating ORA text, rush auto-face).
 * Right: the whole move list with each move's description, wrapped to the column and scrollable (the tooltip-wrap rule: no text runs off the panel).
 * Choices go to the server and are saved. The menu never pauses the game.
 */
public final class StandMenuScreen extends Screen {
	private static final int LEFT_W = 150;
	private static final int RIGHT_W = 220;
	private static final int PANEL_W = LEFT_W + RIGHT_W;
	private static final int PANEL_H = 236;
	private static final int LIST_TOP = 26;
	private static final int LIST_BOTTOM = PANEL_H - 32;
	private static final float SMALL = 0.8f;
	private static final String[] STAT_KEYS = { "power", "speed", "range", "stamina", "precision", "potential" };
	private static final String[] POSES = { "pointing" };

	private int pose = 1;
	private boolean oraText = true;
	private boolean autoFace = true;
	/** v0.17.3: the shared scroll logic (VanillaMenu.Scroll): wheel, a draggable bar, click the track to page, keys. */
	private final com.projecthero.mod.client.gui.VanillaMenu.Scroll scroll = new com.projecthero.mod.client.gui.VanillaMenu.Scroll(12, 1).glass(8);
	private List<FormattedCharSequence> listLines = List.of();
	private List<Integer> listColours = List.of();

	public StandMenuScreen() {
		super(Component.translatable("screen.projecthero.stand_menu.title"));
	}

	@Override
	protected void init() {
		StandState s = minecraft.player == null ? null : Stands.peek(minecraft.player);
		if (s != null) {
			pose = Mth.clamp(s.pose, 1, POSES.length);
			oraText = s.oraText;
			autoFace = s.autoFace;
		}
		int left = (width - PANEL_W) / 2;
		int top = (height - PANEL_H) / 2;
		for (int i = 0; i < POSES.length; i++) {
			int index = i + 1;
			int bx = left + 10;
			int by = top + 128 + i * 22;
			addRenderableWidget(Button.builder(poseLabel(index), b -> {
				pose = index;
				ClientPlayNetworking.send(new StandActionPayload(StandActionPayload.Action.SET_POSE, index));
				rebuildWidgets();
			}).bounds(bx, by, LEFT_W - 20, 20).tooltip(Tooltip.create(Component.translatable("screen.projecthero.stand_menu.pose." + POSES[i] + ".tip"))).build());
		}
		// v0.18.2: the barrage settings belong to the punching Stands (The World's floating text says MUDA)
		StandType type = minecraft.player == null ? null : Stands.type(minecraft.player);
		if (type == null || type.humanoid()) {
			String textKey = type == StandType.THE_WORLD ? "muda_text" : "ora_text";
			addRenderableWidget(Button.builder(toggleLabel(textKey, oraText), b -> {
				oraText = !oraText;
				sendSettings();
				b.setMessage(toggleLabel(textKey, oraText));
			}).bounds(left + 10, top + 184, LEFT_W - 20, 18).tooltip(Tooltip.create(Component.translatable("screen.projecthero.stand_menu." + textKey + ".tip"))).build());
			addRenderableWidget(Button.builder(toggleLabel("auto_face", autoFace), b -> {
				autoFace = !autoFace;
				sendSettings();
				b.setMessage(toggleLabel("auto_face", autoFace));
			}).bounds(left + 10, top + 206, LEFT_W - 20, 18).tooltip(Tooltip.create(Component.translatable("screen.projecthero.stand_menu.auto_face.tip"))).build());
		}
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
				.bounds(left + LEFT_W + RIGHT_W / 2 - 40, top + PANEL_H - 26, 80, 20).build());
		buildList();
	}

	private Component poseLabel(int index) {
		Component name = Component.translatable("screen.projecthero.stand_menu.pose." + POSES[index - 1]);
		return index == pose ? Component.literal("» ").append(name).withStyle(ChatFormatting.LIGHT_PURPLE) : name;
	}

	private Component toggleLabel(String key, boolean on) {
		return Component.translatable("screen.projecthero.stand_menu." + key,
				Component.translatable(on ? "options.on" : "options.off"));
	}

	/** The Act the move list was built for (0: not Tusk). */
	private int listAct;

	private void sendSettings() {
		ClientPlayNetworking.send(new StandActionPayload(StandActionPayload.Action.SET_SETTINGS, (oraText ? 1 : 0) | (autoFace ? 2 : 0)));
	}

	/** The move list, wrapped once to the column at the small scale. */
	private void buildList() {
		int wrap = (int) ((RIGHT_W - 22) / SMALL);
		List<FormattedCharSequence> lines = new ArrayList<>();
		List<Integer> colours = new ArrayList<>();
		StandType type = minecraft.player == null ? null : Stands.type(minecraft.player);
		StandState state = minecraft.player == null ? null : Stands.peek(minecraft.player);
		int act = type == StandType.TUSK && state != null ? Mth.clamp(state.tuskAct, 1, 4) : 0;
		listAct = act;
		List<StandMove> moves = type == null ? StandMove.STAR_PLATINUM : type.shown(state).moves(); // Tusk: the current Act's
		boolean humanoid = type == null || type.humanoid();
		addLines(lines, colours, Component.literal("H  ").withStyle(ChatFormatting.GOLD)
				.append(Component.translatable("projecthero.stand.move.summon").withStyle(ChatFormatting.WHITE)), wrap, 0xFFFFFFFF);
		addLines(lines, colours, Component.translatable(type == null || type == StandType.STAR_PLATINUM ? "projecthero.stand.move.summon.desc"
				: "projecthero.stand.move.summon.desc_" + type.id()), wrap, 0xFFB0A8C0);
		addLines(lines, colours, Component.literal("N  ").withStyle(ChatFormatting.GOLD)
				.append(Component.translatable("projecthero.stand.move.pose").withStyle(ChatFormatting.WHITE)), wrap, 0xFFFFFFFF);
		addLines(lines, colours, Component.translatable("projecthero.stand.move.pose.desc"), wrap, 0xFFB0A8C0);
		// v0.17.3: the left mouse button's two jobs (punching, mining)
		for (String lmb : humanoid ? new String[] { "punch", "mining" } : new String[0]) {
			addLines(lines, colours, Component.literal("LMB  ").withStyle(ChatFormatting.GOLD)
					.append(Component.translatable("projecthero.stand.move." + lmb).withStyle(ChatFormatting.WHITE)), wrap, 0xFFFFFFFF);
			addLines(lines, colours, Component.translatable("projecthero.stand.move." + lmb + ".desc"), wrap, 0xFFB0A8C0);
		}
		if (act == 4) {
			addMove(lines, colours, "LMB", "projecthero.stand.move.tusk_fists", "projecthero.stand.move.tusk_fists.desc", wrap, false);
		}
		for (StandMove m : moves) {
			addMove(lines, colours, keyOf(m), m.nameKey(), m.descKey(), wrap, false);
		}
		if (act > 0) {
			String legs = act == 4 ? "projecthero.stand.move.walking" : "projecthero.stand.move.crippled";
			addMove(lines, colours, "~", legs, legs + ".desc", wrap, false);
		}
		// the next Act, dimmed: what changes when Tusk evolves
		if (act > 0 && act < 4) {
			addLines(lines, colours, Component.literal(" "), wrap, 0xFF000000);
			addLines(lines, colours, Component.translatable("screen.projecthero.stand_menu.tusk_next", act + 1,
					com.projecthero.mod.stand.Tusk.xpFor(act + 1)), wrap, 0xFFC09A3A);
			if (act == 3) {
				addMove(lines, colours, "LMB", "projecthero.stand.move.tusk_fists", "projecthero.stand.move.tusk_fists.desc", wrap, true);
			}
			for (StandMove m : StandType.tuskAct(act + 1).moves()) {
				if (moves.stream().noneMatch(o -> o.nameKey().equals(m.nameKey()))) {
					addMove(lines, colours, keyOf(m), m.nameKey(), m.descKey(), wrap, true);
				}
			}
			if (act == 3) {
				addMove(lines, colours, "~", "projecthero.stand.move.walking", "projecthero.stand.move.walking.desc", wrap, true);
			}
		}
		listLines = lines;
		listColours = colours;
	}

	private void addMove(List<FormattedCharSequence> lines, List<Integer> colours, String key, String name, String desc, int wrap, boolean dim) {
		addLines(lines, colours, Component.literal(key + "  ").withStyle(dim ? ChatFormatting.DARK_GRAY : ChatFormatting.GOLD)
				.append(Component.translatable(name).withStyle(dim ? ChatFormatting.GRAY : ChatFormatting.WHITE)), wrap, 0xFFFFFFFF);
		addLines(lines, colours, Component.translatable(desc), wrap, dim ? 0xFF6E6880 : 0xFFB0A8C0);
	}

	/** The key a move sits on: "R", "Hold R", "Shift+G" ... */
	private static String keyOf(StandMove m) {
		String k = switch (m.slot()) {
			case 1 -> "R";
			case 2 -> "G";
			case 3 -> "X";
			case 4 -> "Z";
			case 5 -> "V";
			case 6 -> "C";
			default -> "N";
		};
		return m.shift() ? "Shift+" + k : m.held() && (m.slot() == 1 || m.slot() == 3) ? "Hold " + k : k;
	}

	private void addLines(List<FormattedCharSequence> lines, List<Integer> colours, Component text, int wrap, int colour) {
		for (FormattedCharSequence l : font.split(text, wrap)) {
			lines.add(l);
			colours.add(colour);
		}
	}

	private int listHeight() {
		return (int) (listLines.size() * 10 * SMALL);
	}

	/** Points the scroll at the move list (its column, its height, the bar at the column's right edge). */
	private void syncScroll() {
		int left = (width - PANEL_W) / 2;
		int top = (height - PANEL_H) / 2;
		int rx = left + LEFT_W + 6;
		scroll.layout(rx, top + LIST_TOP, rx + RIGHT_W - 12, top + LIST_BOTTOM, rx + RIGHT_W - 12);
		scroll.content(listHeight());
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
		syncScroll();
		return scroll.mouseScrolled(dy) || super.mouseScrolled(mouseX, mouseY, dx, dy);
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		syncScroll();
		return scroll.mouseClicked(mx, my, button) || super.mouseClicked(mx, my, button);
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		return scroll.mouseDragged(mx, my, button) || super.mouseDragged(mx, my, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		boolean was = scroll.mouseReleased(button);
		return super.mouseReleased(mx, my, button) || was;
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		syncScroll();
		return scroll.keyPressed(key, 10) || super.keyPressed(key, scan, mods);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		int left = (width - PANEL_W) / 2;
		int top = (height - PANEL_H) / 2;
		var player = minecraft.player;
		StandState s = player == null ? null : Stands.peek(player);
		StandType type = player == null ? null : Stands.type(player);
		g.drawCenteredString(font, title, width / 2, top + 7, 0xFFD8C2FF);
		if (s == null || type == null) {
			return;
		}
		if (type == StandType.TUSK && s.tuskAct != listAct) { // Tusk evolved with the menu open
			buildList();
		}
		// ---- the stat card
		g.drawString(font, Component.translatable(type.nameKey()).withStyle(ChatFormatting.BOLD), left + 10, top + 26, 0xFFFFFFFF, true);
		String[] grades = type == StandType.TUSK ? com.projecthero.mod.stand.Tusk.stats(s.tuskAct) : type.stats();
		if (type == StandType.TUSK) {
			Component act = Component.translatable("screen.projecthero.stand_menu.tusk_act", s.tuskAct);
			g.drawString(font, act, left + LEFT_W - 10 - font.width(act), top + 26, 0xFFF2C230, true);
		}
		for (int i = 0; i < 6; i++) {
			int y = top + 40 + i * 12;
			g.drawString(font, Component.translatable("screen.projecthero.stand_menu.stat." + STAT_KEYS[i]), left + 10, y, 0xFFB8B0C8, false);
			g.drawString(font, grades[i], left + 80, y, 0xFFFFE070, true);
			int segs = gradeSegments(grades[i]);
			for (int k = 0; k < 5; k++) {
				int sx = left + 92 + k * 9;
				g.fill(sx, y + 1, sx + 7, y + 7, k < segs ? 0xFF000000 | type.colour() : 0xFF2A2236);
			}
		}
		g.drawString(font, Component.translatable("screen.projecthero.stand_menu.pose"), left + 10, top + 116, 0xFFD8C2FF, true);
		if (type.humanoid()) {
			g.drawString(font, Component.translatable("screen.projecthero.stand_menu.settings"), left + 10, top + 174, 0xFFD8C2FF, false);
		} else if (type == StandType.TUSK) {
			tuskCard(g, s, left + 10, top + 170);
		} else if (type == StandType.MANDOM) {
			g.drawString(font, Component.translatable("screen.projecthero.stand_menu.mandom_title"), left + 10, top + 174, 0xFFD8C2FF, false);
			drawWrapped(g, Component.translatable("screen.projecthero.stand_menu.mandom_info", com.projecthero.mod.stand.Mandom.REWIND_TICKS / 20,
					com.projecthero.mod.stand.Mandom.REWIND_COOLDOWN / 20), left + 10, top + 186, LEFT_W - 20, 0xFFB0A8C0);
		}

		// ---- the move list (scrolls)
		int rx = left + LEFT_W + 6;
		g.enableScissor(rx, top + LIST_TOP, rx + RIGHT_W - 12, top + LIST_BOTTOM);
		g.pose().pushPose();
		syncScroll();
		double shown = scroll.eased();
		g.pose().translate(rx, top + LIST_TOP - (float) shown, 0);
		g.pose().scale(SMALL, SMALL, 1f);
		for (int i = 0; i < listLines.size(); i++) {
			g.drawString(font, listLines.get(i), 0, i * 10, listColours.get(i), false);
		}
		g.pose().popPose();
		g.disableScissor();
		scroll.renderGlass(g, 0xFFB07CFF, mouseX, mouseY);
	}

	/** v0.18.2 Tusk: the four Acts, which one it is, and the XP bar to the next. */
	private void tuskCard(GuiGraphics g, StandState s, int x, int y) {
		int open = Mth.clamp(s.tuskAct, 1, 4);
		g.drawString(font, Component.translatable("screen.projecthero.stand_menu.tusk_acts"), x, y, 0xFFD8C2FF, false);
		int w = (LEFT_W - 20 - 6) / 4;
		for (int a = 1; a <= 4; a++) {
			int bx = x + (a - 1) * (w + 2);
			boolean on = a <= open, cur = a == s.tuskAct;
			g.fill(bx, y + 12, bx + w, y + 26, cur ? 0xFF7A4C20 : on ? 0xFF3A2A12 : 0xFF1A1622);
			g.renderOutline(bx, y + 12, w, 14, cur ? 0xFFF2C230 : on ? 0xFF8A6A30 : 0xFF3A3446);
			String label = "Act " + a;
			g.drawString(font, label, bx + (w - font.width(label)) / 2, y + 15, on ? 0xFFFFE070 : 0xFF6A6478, false);
		}
		int next = open >= 4 ? 0 : com.projecthero.mod.stand.Tusk.xpFor(open + 1);
		float frac = open >= 4 ? 1f : (s.tuskXp - com.projecthero.mod.stand.Tusk.xpFor(open)) / (float) Math.max(1, next - com.projecthero.mod.stand.Tusk.xpFor(open));
		int barW = LEFT_W - 20;
		g.fill(x, y + 31, x + barW, y + 36, 0xFF2A2236);
		g.fill(x, y + 31, x + Math.round(barW * Mth.clamp(frac, 0f, 1f)), y + 36, 0xFFF2C230);
		Component xp = open >= 4 ? Component.translatable("screen.projecthero.stand_menu.tusk_xp_max", s.tuskXp)
				: Component.translatable("screen.projecthero.stand_menu.tusk_xp", s.tuskXp, next, open + 1);
		g.pose().pushPose();
		g.pose().translate(x, y + 40, 0);
		g.pose().scale(SMALL, SMALL, 1f);
		int ly = 0;
		for (FormattedCharSequence l : font.split(xp, (int) (barW / SMALL))) {
			g.drawString(font, l, 0, ly, 0xFFB0A8C0, false);
			ly += 10;
		}
		g.pose().popPose();
	}

	private void drawWrapped(GuiGraphics g, Component text, int x, int y, int w, int colour) {
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale(SMALL, SMALL, 1f);
		int ly = 0;
		for (FormattedCharSequence l : font.split(text, (int) (w / SMALL))) {
			g.drawString(font, l, 0, ly, colour, false);
			ly += 10;
		}
		g.pose().popPose();
	}

	/** A canon grade as bar segments: A 5 .. E 1 (anything else, "None" / "?", 0). */
	private static int gradeSegments(String grade) {
		return switch (grade) {
			case "A" -> 5;
			case "B" -> 4;
			case "C" -> 3;
			case "D" -> 2;
			case "E" -> 1;
			default -> 0;
		};
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.renderBackground(g, mouseX, mouseY, partial);
		int left = (width - PANEL_W) / 2;
		int top = (height - PANEL_H) / 2;
		g.fill(left, top, left + PANEL_W, top + PANEL_H, 0xE0100A18);
		g.renderOutline(left, top, PANEL_W, PANEL_H, 0xFF7A4CD0);
		g.fill(left + 1, top + 1, left + PANEL_W - 1, top + 20, 0xC03A1F66);
		g.fill(left + LEFT_W - 2, top + 24, left + LEFT_W - 1, top + PANEL_H - 30, 0x807A4CD0);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	public static void open() {
		Minecraft.getInstance().setScreen(new StandMenuScreen());
	}
}
