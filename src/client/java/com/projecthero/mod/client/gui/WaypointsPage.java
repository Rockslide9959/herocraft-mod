package com.projecthero.mod.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.projecthero.mod.client.waypoint.WaypointHud;
import com.projecthero.mod.waypoint.SoftMark;
import com.projecthero.mod.waypoint.SpawnWaypoint;
import com.projecthero.mod.waypoint.Waypoint;
import com.projecthero.mod.waypoint.WaypointMod;
import com.projecthero.mod.waypoint.WaypointMod.Edit;
import com.projecthero.mod.waypoint.Waypoints;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/**
 * v0.18.11 (user): the comma menu's Waypoints page. On top a colour, a name and either "Drop here" or typed coordinates; under it all of
 * the player's waypoints. Edit puts one of them in the form on top. The server keeps them ({@link WaypointMod}).
 */
final class WaypointsPage {
	private static final int ROW = 17;
	private static final int BUTTON = 74;
	private static final int LIST_TOP = 52;
	private static final int TEXT = 0xFFE8ECF8, MUTED = 0xFF8D94AD, DIM = 0xFF5C6070, GOLD = 0xFFE8C766, RED = 0xFFFF7A6A;

	private Font font;
	private int x, y, w, h;
	private EditBox name;
	private final EditBox[] at = new EditBox[3];
	private Button drop, add;
	private int scroll;

	// (kept while the window is resized)
	private String typed = "";
	private final String[] typedAt = {"", "", ""};
	private int colour;
	/** The waypoint in the form, or -1 for a new one. */
	private int editing = -1;
	/** The one whose Delete was clicked once. */
	private int sure = -1;

	void init(Consumer<AbstractWidget> widgets, Consumer<GuiEventListener> focus, Font font, int x, int y, int w, int h) {
		this.font = font;
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
		name = new EditBox(font, x + 20, y + 1, w - 24 - BUTTON, 16, Component.translatable("screen.projecthero.comma_menu.waypoints.name"));
		name.setMaxLength(Waypoint.NAME_MAX);
		name.setHint(Component.translatable("screen.projecthero.comma_menu.waypoints.name").withColor(0x707890));
		name.setValue(typed);
		name.setResponder(s -> typed = s);
		widgets.accept(name);
		int box = (w - 4 - BUTTON - 3 * 10) / 3;
		for (int i = 0; i < 3; i++) {
			int k = i;
			at[i] = new EditBox(font, x + 9 + i * (box + 10), y + 21, box, 16, Component.literal("XYZ".substring(i, i + 1)));
			at[i].setMaxLength(9);
			at[i].setFilter(s -> s.matches("-?\\d*"));
			at[i].setValue(typedAt[i]);
			at[i].setResponder(s -> typedAt[k] = s);
			widgets.accept(at[i]);
		}
		drop = Button.builder(Component.empty(), b -> first()).bounds(x + w - BUTTON, y, BUTTON, 18).build();
		add = Button.builder(Component.empty(), b -> second()).bounds(x + w - BUTTON, y + 20, BUTTON, 18).build();
		widgets.accept(drop);
		widgets.accept(add);
		tick();
	}

	private static Waypoints all() {
		LocalPlayer p = Minecraft.getInstance().player;
		return p == null ? Waypoints.EMPTY : WaypointMod.of(p);
	}

	/** Not a waypoint yet: the line that offers one at the spawn point the player set. */
	private static final Waypoint OFFER = new Waypoint(-2, Waypoint.Kind.SPAWN, "", "", BlockPos.ZERO, 1, true, 0);

	/** Spawn first (or the line to add it), then where you died, then your own in the order they were made. */
	private static List<Waypoint> rows() {
		List<Waypoint> out = new ArrayList<>();
		LocalPlayer me = Minecraft.getInstance().player;
		if (me != null && me.getAttachedOrElse(SpawnWaypoint.OFFER, false)) {
			out.add(OFFER);
		}
		for (Waypoint.Kind k : new Waypoint.Kind[] {Waypoint.Kind.SPAWN, Waypoint.Kind.DEATH, Waypoint.Kind.OWN}) {
			all().list().stream().filter(w -> w.kind() == k).forEach(out::add);
		}
		return out;
	}

	void tick() {
		Waypoint e = all().byId(editing);
		if (e == null && editing >= 0) {
			clear();
		}
		boolean own = e == null || e.kind() == Waypoint.Kind.OWN;
		boolean room = all().own() < Waypoints.MOST;
		boolean place = place() != null;
		for (EditBox b : at) {
			b.setEditable(own);
		}
		if (e != null) {
			drop.setMessage(Component.translatable("screen.projecthero.comma_menu.waypoints.save"));
			drop.active = !own || place;
			drop.setTooltip(null);
			add.setMessage(CommonComponents.GUI_CANCEL);
			add.active = true;
			add.setTooltip(null);
			return;
		}
		drop.setMessage(Component.translatable("screen.projecthero.comma_menu.waypoints.drop"));
		drop.active = room;
		add.setMessage(Component.translatable("screen.projecthero.comma_menu.waypoints.add"));
		add.active = room && place;
		Tooltip full = room ? null : Tooltip.create(Component.translatable("waypoint.projecthero.full", Waypoints.MOST));
		drop.setTooltip(full != null ? full : Tooltip.create(Component.translatable("screen.projecthero.comma_menu.waypoints.drop.tip")));
		add.setTooltip(full != null ? full : Tooltip.create(Component.translatable("screen.projecthero.comma_menu.waypoints.add.tip")));
	}

	/** The coordinates in the boxes, or null if there is one missing. */
	private BlockPos place() {
		int[] v = new int[3];
		for (int i = 0; i < 3; i++) {
			try {
				v[i] = Integer.parseInt(at[i].getValue());
			} catch (NumberFormatException e) {
				return null;
			}
		}
		return new BlockPos(v[0], v[1], v[2]);
	}

	private void clear() {
		editing = -1;
		name.setValue("");
		for (EditBox b : at) {
			b.setValue("");
		}
	}

	private static void send(int what, int id, String name, BlockPos pos, int colour) {
		if (ClientPlayNetworking.canSend(Edit.TYPE)) {
			ClientPlayNetworking.send(new Edit(what, id, name, pos == null ? BlockPos.ZERO : pos, colour));
		}
	}

	/** Drop here, or Save. */
	private void first() {
		Waypoint e = all().byId(editing);
		if (e != null) {
			send(Edit.CHANGE, e.id(), name.getValue(), e.kind() == Waypoint.Kind.OWN ? place() : e.pos(), colour);
			colour = 0;
		} else {
			send(Edit.DROP, 0, name.getValue(), null, colour);
			colour = (colour + 1) % Waypoint.COLOURS.length;
		}
		clear();
		tick();
	}

	/** Add at the coordinates, or Cancel. */
	private void second() {
		if (editing < 0) {
			send(Edit.ADD, 0, name.getValue(), place(), colour);
			colour = (colour + 1) % Waypoint.COLOURS.length;
		} else {
			colour = 0;
		}
		clear();
		tick();
	}

	/** Enter in one of the boxes: the coordinates if they are being typed, or else here. */
	void enter() {
		tick();
		if (editing < 0 && place() != null && add.active) {
			second();
		} else if (drop.active && (editing >= 0 || List.of(at).stream().allMatch(b -> b.getValue().isEmpty()))) {
			first();
		}
	}

	private void edit(Waypoint p) {
		editing = p.id();
		colour = Math.floorMod(p.colour(), Waypoint.COLOURS.length);
		name.setValue(p.name());
		at[0].setValue(String.valueOf(p.pos().getX()));
		at[1].setValue(String.valueOf(p.pos().getY()));
		at[2].setValue(String.valueOf(p.pos().getZ()));
		tick();
	}

	// ---------------------------------------------------------------- the list

	private int visible() {
		return Math.max(1, (h - LIST_TOP - 2) / ROW);
	}

	private int row(double mx, double my) {
		int i = (int) Math.floor((my - y - LIST_TOP) / ROW);
		return mx < x || mx >= x + w || my < y + LIST_TOP || i >= visible() || i + scroll >= rows().size() ? -1 : i + scroll;
	}

	/** "Add", or "Move" if the spawn waypoint is still at another bed. */
	private static String offer(String key) {
		return "screen.projecthero.comma_menu.waypoints.spawn." + (all().first(Waypoint.Kind.SPAWN) == null ? "add" : "move") + key;
	}

	private Component word(Waypoint p, int button) {
		return Component.translatable("screen.projecthero.comma_menu.waypoints." + (button == 0 ? "edit" : button == 1 ? p.hidden() ? "show" : "hide" : sure == p.id() ? "sure" : "delete"));
	}

	/** Left edge and width of a row's button, counted from the left: edit, hide, delete. */
	private int[] button(int b) {
		int[] widths = new int[3];
		for (int i = 0; i < 3; i++) {
			for (String k : i == 0 ? new String[] {"edit"} : i == 1 ? new String[] {"hide", "show"} : new String[] {"delete", "sure"}) {
				widths[i] = Math.max(widths[i], font.width(Component.translatable("screen.projecthero.comma_menu.waypoints." + k)) + 8);
			}
		}
		int right = x + w - 5;
		for (int i = 2; i > b; i--) {
			right -= widths[i] + 2;
		}
		return new int[] {right - widths[b], widths[b]};
	}

	private int buttonAt(double mx, double my, int row) {
		int top = y + LIST_TOP + (row - scroll) * ROW + 2;
		for (int b = 0; b < 3; b++) {
			int[] at = button(b);
			if (mx >= at[0] && mx < at[0] + at[1] && my >= top && my < top + ROW - 5) {
				return b;
			}
		}
		return -1;
	}

	private boolean swatch(double mx, double my) {
		return mx >= x && mx < x + 17 && my >= y + 1 && my < y + 18;
	}

	boolean clicked(double mx, double my, int mouse) {
		if (swatch(mx, my) && mouse <= 1) {
			colour = Math.floorMod(colour + (mouse == 0 ? 1 : -1), Waypoint.COLOURS.length);
			sound();
			return true;
		}
		int r = row(mx, my);
		if (mouse != 0 || r < 0) {
			sure = -1;
			return false;
		}
		Waypoint p = rows().get(r);
		int b = buttonAt(mx, my, r);
		int before = sure;
		sure = -1;
		if (p == OFFER) {
			if (b == 2) {
				send(Edit.SPAWN, 0, "", null, 0);
				sound();
			}
			return true;
		}
		switch (b) {
			case 0 -> edit(p);
			case 1 -> send(Edit.HIDE, p.id(), "", null, 0);
			case 2 -> {
				if (before == p.id()) {
					send(Edit.DELETE, p.id(), "", null, 0);
				} else {
					sure = p.id();
				}
			}
			default -> {
				return false;
			}
		}
		sound();
		return true;
	}

	private static void sound() {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
	}

	boolean scrolled(double by) {
		scroll = Mth.clamp(scroll - (int) Math.signum(by), 0, Math.max(0, rows().size() - visible()));
		return true;
	}

	// ---------------------------------------------------------------- drawing

	void background(GuiGraphics g, int mx, int my) {
		int rgb = Waypoint.COLOURS[colour];
		g.fill(x, y + 1, x + 17, y + 18, swatch(mx, my) ? 0xFFFFFFFF : 0xFF000000);
		g.fill(x + 1, y + 2, x + 16, y + 17, 0xFF000000 | rgb);
		List<Waypoint> rows = rows();
		scroll = Mth.clamp(scroll, 0, Math.max(0, rows.size() - visible()));
		int hover = row(mx, my);
		for (int i = scroll; i < Math.min(rows.size(), scroll + visible()); i++) {
			int ry = y + LIST_TOP + (i - scroll) * ROW;
			boolean on = rows.get(i).id() == editing;
			g.fill(x, ry, x + w, ry + ROW - 1, on ? 0x60283A60 : i == hover ? 0x50303C5C : 0x40181C2C);
			g.fill(x, ry, x + 2, ry + ROW - 1, (rows.get(i).hidden() ? 0x60000000 : 0xFF000000) | rows.get(i).rgb());
		}
		if (rows.size() > visible()) {
			int all = visible() * ROW - 1;
			int bar = Math.max(10, all * visible() / rows.size());
			int by = y + LIST_TOP + (all - bar) * scroll / (rows.size() - visible());
			g.fill(x + w - 3, y + LIST_TOP, x + w, y + LIST_TOP + all, 0x60000000);
			g.fill(x + w - 3, by, x + w, by + bar, 0xFF8C7536);
		}
	}

	void render(GuiGraphics g, int mx, int my) {
		for (int i = 0; i < 3; i++) {
			g.drawString(font, "XYZ".substring(i, i + 1), at[i].getX() - 8, y + 25, MUTED, false);
		}
		Waypoint e = all().byId(editing);
		g.drawString(font, e != null ? Component.translatable("screen.projecthero.comma_menu.waypoints.editing", e.title()) : Component.translatable("screen.projecthero.comma_menu.waypoints.yours", all().own(), Waypoints.MOST),
				x, y + 42, GOLD, false);
		LocalPlayer me = Minecraft.getInstance().player;
		List<Waypoint> rows = rows();
		int hover = row(mx, my);
		Component tip = swatch(mx, my) ? Component.translatable("screen.projecthero.comma_menu.waypoints.colour.tip") : null;
		for (int i = scroll; i < Math.min(rows.size(), scroll + visible()); i++) {
			Waypoint p = rows.get(i);
			int ry = y + LIST_TOP + (i - scroll) * ROW;
			WaypointHud.icon(g, SoftMark.Icon.values()[p.kind().ordinal()], p.rgb(), x + 10, ry + 8, p.hidden() ? 0.4f : 1f);
			if (p == OFFER) {
				int[] at = button(2);
				boolean over = i == hover && buttonAt(mx, my, i) == 2;
				Component word = Component.translatable(offer(""));
				Component says = Component.translatable(offer(".line"));
				int room = at[0] - 5 - (x + 18);
				g.drawString(font, font.width(says) <= room ? says.getString() : font.plainSubstrByWidth(says.getString(), room - 6) + "...", x + 18, ry + 4, MUTED, false);
				g.fill(at[0], ry + 2, at[0] + at[1], ry + ROW - 3, over ? 0x80405070 : 0x60303850);
				g.drawString(font, word, at[0] + (at[1] - font.width(word)) / 2, ry + 4, over ? GOLD : TEXT, false);
				if (i == hover) {
					tip = Component.translatable(offer(".tip"));
				}
				continue;
			}
			boolean here = me != null && p.dimension().equals(me.level().dimension().location().toString());
			Component where = here ? Component.translatable("waypoint.projecthero.metres", Math.round(Math.sqrt(p.pos().distToCenterSqr(me.position())))) : dimension(p.dimension());
			int right = button(0)[0] - 5;
			int ww = Math.min(font.width(where), 70);
			String title = p.title().getString();
			int room = right - ww - 6 - (x + 18);
			String cut = font.width(title) <= room ? title : font.plainSubstrByWidth(title, room - 6) + "...";
			g.drawString(font, cut, x + 18, ry + 4, p.hidden() ? DIM : TEXT, false);
			g.drawString(font, font.plainSubstrByWidth(where.getString(), 70), right - ww, ry + 4, p.hidden() ? DIM : MUTED, false);
			int over = i == hover ? buttonAt(mx, my, i) : -1;
			for (int b = 0; b < 3; b++) {
				int[] at = button(b);
				Component word = word(p, b);
				g.fill(at[0], ry + 2, at[0] + at[1], ry + ROW - 3, over == b ? 0x80405070 : 0x60303850);
				g.drawString(font, word, at[0] + (at[1] - font.width(word)) / 2, ry + 4, b == 2 && sure == p.id() ? RED : over == b ? GOLD : TEXT, false);
			}
			if (i == hover && mx < x + 18 + Math.min(room, font.width(title))) { // (on the name, so the tip is never over the buttons)
				tip = Component.translatable("screen.projecthero.comma_menu.waypoints.row.tip", p.title(), p.pos().getX(), p.pos().getY(), p.pos().getZ(), dimension(p.dimension()));
			}
		}
		if (tip != null) {
			g.renderTooltip(font, font.split(tip, TooltipWrap.MAX_WIDTH), mx, my);
		}
	}

	/** "Overworld", "The Nether", "Moon". */
	private static Component dimension(String id) {
		ResourceLocation r = ResourceLocation.tryParse(id);
		String path = r == null ? id : r.getPath();
		String key = switch (id) {
			case "minecraft:overworld" -> "screen.projecthero.comma_menu.waypoints.overworld";
			case "minecraft:the_nether" -> "screen.projecthero.comma_menu.waypoints.nether";
			case "minecraft:the_end" -> "screen.projecthero.comma_menu.waypoints.end";
			default -> "dimension." + (r == null ? "" : r.getNamespace()) + "." + path;
		};
		StringBuilder b = new StringBuilder();
		for (String s : path.substring(path.lastIndexOf('/') + 1).split("_")) {
			b.append(b.isEmpty() ? "" : " ").append(s.isEmpty() ? "" : Character.toUpperCase(s.charAt(0)) + s.substring(1));
		}
		return Component.translatableWithFallback(key, b.toString());
	}
}
