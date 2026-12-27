package com.projecthero.mod.client.city;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.city.CityOfficePayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 City v2 part 4: what the City Table and the Crime Board have in common. Both are drawn on a sheet of a fixed size in units
 * of their own, as big as the window allows in whole pixels whatever the GUI scale is, so the text always fits and stays
 * sharp. What is on it comes from the server once a second.
 */
abstract class CityOfficeScreen extends Screen {
	static final ItemStack EMERALD = new ItemStack(Items.EMERALD);

	protected CompoundTag data;
	private final int sheetW;
	private final int sheetH;
	/** Window pixels for one unit, and where the sheet begins, in GUI pixels. */
	private double unit = 1;
	private double left;
	private double top;
	private Vec3 standing;
	protected GuiGraphics g;

	// the map: its middle in blocks from the City's corner, and how many blocks one unit shows
	private double mapX;
	private double mapZ;
	private double zoom;
	private double[] frame;

	protected CityOfficeScreen(Component title, CompoundTag data, int sheetW, int sheetH) {
		super(title);
		this.data = data;
		this.sheetW = sheetW;
		this.sheetH = sheetH;
	}

	void refresh(CompoundTag fresh) {
		data = fresh;
	}

	@Override
	protected void init() {
		double gui = minecraft.getWindow().getGuiScale();
		double most = Math.min(width * gui / (sheetW + 8), height * gui / (sheetH + 8));
		unit = most >= 2 ? Math.floor(most) : Math.max(0.5, most);
		left = Math.round((width * gui - sheetW * unit) / 2) / gui;
		top = Math.round((height * gui - sheetH * unit) / 2) / gui;
		if (standing == null && minecraft.player != null) {
			standing = minecraft.player.position();
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void tick() {
		if (minecraft.player == null || !minecraft.player.isAlive() || standing != null && minecraft.player.position().distanceToSqr(standing) > 8 * 8) {
			onClose();
		}
	}

	@Override
	public void removed() {
		if (minecraft.getConnection() != null) {
			closed();
		}
	}

	/** Tells the server that nobody is looking any more. */
	protected void closed() {
		ClientPlayNetworking.send(new CityOfficePayload.Action(-1));
	}

	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		if (super.keyPressed(key, scan, modifiers)) {
			return true;
		}
		if (minecraft.options.keyInventory.matches(key, scan)) {
			onClose();
			return true;
		}
		return false;
	}

	private double toX(double mouse) {
		return (mouse - left) * minecraft.getWindow().getGuiScale() / unit;
	}

	private double toY(double mouse) {
		return (mouse - top) * minecraft.getWindow().getGuiScale() / unit;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
		super.render(graphics, mouseX, mouseY, partial);
		g = graphics;
		float k = (float) (unit / minecraft.getWindow().getGuiScale());
		g.pose().pushPose();
		g.pose().translate(left, top, 0);
		g.pose().scale(k, k, 1);
		Component hint = sheet(toX(mouseX), toY(mouseY));
		g.pose().popPose();
		if (hint != null) {
			g.renderTooltip(font, font.split(hint, Math.min(200, width / 2)), mouseX, mouseY);
		}
	}

	/** Draws the sheet; the mouse is at x, y in the sheet's units. What the tooltip should say, or null. */
	protected abstract Component sheet(double x, double y);

	protected boolean click(double x, double y) {
		return false;
	}

	protected boolean wheel(double x, double y, double by) {
		return false;
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		return button == 0 && click(toX(x), toY(y)) || super.mouseClicked(x, y, button);
	}

	@Override
	public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
		if (frame != null && in(toX(x), toY(y), frame[0], frame[1], frame[2], frame[3])) {
			double k = minecraft.getWindow().getGuiScale() / unit * zoom;
			mapX -= dx * k;
			mapZ -= dy * k;
			return true;
		}
		return super.mouseDragged(x, y, button, dx, dy);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sideways, double by) {
		if (frame != null && in(toX(x), toY(y), frame[0], frame[1], frame[2], frame[3])) {
			zoom *= Math.pow(0.85, by);
			return true;
		}
		return wheel(toX(x), toY(y), by) || super.mouseScrolled(x, y, sideways, by);
	}

	static boolean in(double x, double y, double bx, double by, double w, double h) {
		return x >= bx && y >= by && x < bx + w && y < by + h;
	}

	void clickSound() {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
	}

	// ---------------------------------------------------------------- drawing, in units

	static final double SMALL = 2 / 3.0;
	static final double BIG = 5 / 3.0;

	/** A text size that is a whole number of the window's pixels. */
	double size(double wanted) {
		if (unit < 2) {
			return wanted < 1 ? 1 : wanted;
		}
		return Math.max(1, wanted < 1 ? Math.ceil(wanted * unit - 0.01) : Math.round(wanted * unit)) / unit;
	}

	void box(double x, double y, double w, double h, int color) {
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale((float) (w / 16), (float) (h / 16), 1);
		g.fill(0, 0, 16, 16, color);
		g.pose().popPose();
	}

	/** One pixel of the look: a third of a unit in a big window. */
	double line() {
		return Math.max(1, Math.round(unit / 3.0 * 1.0)) / unit;
	}

	double width(FormattedText t, double size) {
		return font.width(t) * size;
	}

	private void draw(FormattedCharSequence t, double x, double y, double size, int color, boolean shadow) {
		g.pose().pushPose();
		g.pose().translate(Math.round(x * unit) / unit, Math.round(y * unit) / unit, 0);
		g.pose().scale((float) size, (float) size, 1);
		g.drawString(font, t, 0, 0, color, shadow);
		g.pose().popPose();
	}

	/** One line, made smaller and at last cut off with dots if it is wider than {@code most}. {@code align} 0 left, 0.5 middle, 1 right. */
	double text(Component c, double x, double y, double wanted, double most, double align, int color, boolean shadow) {
		double s = size(wanted);
		if (width(c, s) > most && s > size(SMALL)) {
			double less = size(SMALL);
			y += (s - less) * 4;
			s = less;
		}
		FormattedText t = c;
		if (width(c, s) > most) {
			t = FormattedText.composite(font.substrByWidth(c, (int) (most / s) - font.width("...")), FormattedText.of("..."));
		}
		double w = width(t, s);
		draw(Language.getInstance().getVisualOrder(t), x - w * align, y, s, color, shadow);
		return w;
	}

	/** Several lines, at most {@code lines}. The y under the last one. */
	double wrapped(Component c, double x, double y, double wanted, double most, int lines, double align, int color) {
		double s = size(wanted);
		List<FormattedText> all = font.getSplitter().splitLines(c, (int) (most / s), net.minecraft.network.chat.Style.EMPTY);
		for (int i = 0; i < Math.min(lines, all.size()); i++) {
			FormattedText t = all.get(i);
			if (i == lines - 1 && all.size() > lines) {
				t = FormattedText.composite(font.substrByWidth(t, (int) (most / s) - font.width("...")), FormattedText.of("..."));
			}
			draw(Language.getInstance().getVisualOrder(t), x - width(t, s) * align, y, s, color, false);
			y += 10 * s;
		}
		return y;
	}

	void item(ItemStack stack, double x, double y, double size) {
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale((float) (size / 16), (float) (size / 16), 1);
		g.renderFakeItem(stack, 0, 0);
		g.renderItemDecorations(font, stack, 0, 0);
		g.pose().popPose();
	}

	void emerald(double x, double y, double size) {
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale((float) (size / 16), (float) (size / 16), 1);
		g.renderFakeItem(EMERALD, 0, 0);
		g.pose().popPose();
	}

	/** Part of a 64 x 64 skin. */
	void skin(ResourceLocation id, double x, double y, double w, double h, int u, int v, int uw, int vh) {
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale((float) (w / uw), (float) (h / vh), 1);
		g.blit(id, 0, 0, u, v, uw, vh, 64, 64);
		g.pose().popPose();
	}

	/** Cuts everything drawn from now on to this box (until {@code g.disableScissor()}). */
	void clip(double x, double y, double w, double h) {
		double k = unit / minecraft.getWindow().getGuiScale();
		g.enableScissor((int) Math.floor(left + x * k), (int) Math.floor(top + y * k), (int) Math.ceil(left + (x + w) * k), (int) Math.ceil(top + (y + h) * k));
	}

	/** Where a place on the map is in the sheet. */
	double[] onMap(CompoundTag place) {
		return new double[] {frame[0] + frame[2] / 2 + (place.getInt("X") + 0.5 - data.getInt("X0") - mapX) / zoom,
				frame[1] + frame[3] / 2 + (place.getInt("Z") + 0.5 - data.getInt("Z0") - mapZ) / zoom};
	}

	/** The City from above; it can be dragged, and the wheel makes it bigger. */
	void map(double x, double y, double w, double h) {
		int blocks = data.getInt("Size");
		CityMapTexture.Sheet sheet = data.getBoolean("Big") ? CityMapTexture.of(data.getLong("City")) : null;
		box(x, y, w, h, 0xFF23262B);
		if (sheet == null) {
			frame = null;
			wrapped(Component.translatable(data.getBoolean("Big") ? "screen.projecthero.city_table.map_soon" : "screen.projecthero.city_table.no_map"), x + w / 2, y + h / 2 - 10, 1, w - 20, 3,
					0.5, 0xFFB9BDC4);
			return;
		}
		if (zoom == 0) {
			mapX = mapZ = blocks / 2.0;
			zoom = (blocks - 90) / Math.max(w, h); // (the farmland round the edge isn't worth much of the picture)
			start();
		}
		zoom = Mth.clamp(zoom, 0.35, blocks / Math.max(w, h));
		mapX = Mth.clamp(mapX, w * zoom / 2, blocks - w * zoom / 2);
		mapZ = Mth.clamp(mapZ, h * zoom / 2, blocks - h * zoom / 2);
		frame = new double[] {x, y, w, h};
		clip(x, y, w, h);
		g.pose().pushPose();
		g.pose().translate(x + w / 2 - mapX / zoom, y + h / 2 - mapZ / zoom, 0);
		float k = (float) (blocks / zoom / sheet.size());
		g.pose().scale(k, k, 1);
		g.blit(sheet.id(), 0, 0, 0, 0, sheet.size(), sheet.size(), sheet.size(), sheet.size());
		g.pose().popPose();
		g.disableScissor();
	}

	/** Moves the map before it is seen the first time. */
	protected void start() {
	}

	void lookAt(double blocksX, double blocksZ) {
		mapX = blocksX;
		mapZ = blocksZ;
	}

	private record Pin(double x, double y, Component name, int color) {
	}

	private final List<Pin> pins = new ArrayList<>();

	/** A square and a name on the map, drawn by {@link #markers}; nothing if it lies outside the picture. */
	void marker(CompoundTag place, Component name, int color) {
		if (frame == null) {
			return;
		}
		double[] at = onMap(place);
		if (in(at[0], at[1], frame[0], frame[1], frame[2], frame[3])) {
			pins.add(new Pin(at[0], at[1], name, color));
		}
	}

	/** Draws the markers, every name on the side of its square where it covers nothing else. */
	void markers() {
		if (frame == null || pins.isEmpty()) {
			pins.clear();
			return;
		}
		clip(frame[0], frame[1], frame[2], frame[3]);
		double s = size(SMALL);
		double h = 9 * s + 2;
		List<double[]> taken = new ArrayList<>();
		for (Pin p : pins) {
			taken.add(new double[] {p.x - 3.7, p.y - 3.7, 7.4, 7.4});
		}
		for (int i = 0; i < pins.size(); i++) {
			Pin p = pins.get(i);
			double w = width(p.name, s) + 4;
			double[][] sides = {{p.x + 4, p.y - h / 2}, {p.x - 4 - w, p.y - h / 2}, {p.x - w / 2, p.y - 4.5 - h}, {p.x - w / 2, p.y + 4.5}, {p.x + 4, p.y - 4.5 - h}, {p.x + 4, p.y + 4.5},
					{p.x - 4 - w, p.y - 4.5 - h}, {p.x - 4 - w, p.y + 4.5}};
			for (double[] at : sides) {
				boolean free = at[0] >= frame[0] && at[1] >= frame[1] && at[0] + w <= frame[0] + frame[2] && at[1] + h <= frame[1] + frame[3];
				for (int k = 0; k < taken.size() && free; k++) {
					double[] t = taken.get(k);
					free = k == i || at[0] + w <= t[0] || at[0] >= t[0] + t[2] || at[1] + h <= t[1] || at[1] >= t[1] + t[3];
				}
				if (free) { // (no room at all: only the square)
					taken.add(new double[] {at[0], at[1], w, h});
					box(at[0], at[1], w, h, 0xB0101216);
					text(p.name, at[0] + 2, at[1] + 1 + s, SMALL, 200, 0, 0xFFFFFFFF, false);
					break;
				}
			}
		}
		for (Pin p : pins) {
			box(p.x - 3.7, p.y - 3.7, 7.4, 7.4, 0xFF000000);
			box(p.x - 2.4, p.y - 2.4, 4.8, 4.8, p.color);
		}
		pins.clear();
		g.disableScissor();
	}

	static List<CompoundTag> list(CompoundTag t, String key) {
		List<CompoundTag> out = new ArrayList<>();
		ListTag l = t.getList(key, Tag.TAG_COMPOUND);
		for (int i = 0; i < l.size(); i++) {
			out.add(l.getCompound(i));
		}
		return out;
	}

	/** "Main Street 14", "City Hall", or the coordinates in a City whose streets have no names. */
	static Component address(CompoundTag t) {
		if (!t.getString("Building").isEmpty()) {
			return Component.translatable("city.projecthero.building." + t.getString("Building"));
		}
		if (!t.getString("Street").isEmpty()) {
			return Component.literal(t.getString("Street") + (t.getInt("Number") > 0 ? " " + t.getInt("Number") : ""));
		}
		return Component.literal(t.getInt("X") + ", " + t.getInt("Z"));
	}

	static final int DARK = 0xFF404040;
	static final int GREY = 0xFF7B7B7B;

	/** The grey window of the game's own menus. */
	void window(double w, double h) {
		double l = line();
		box(-3 * l, -2 * l, w + 6 * l, h + 4 * l, 0xFF000000);
		box(-2 * l, -3 * l, w + 4 * l, h + 6 * l, 0xFF000000);
		box(0, 0, w, h, 0xFF555555);
		box(0, 0, w - 1, h - 1, 0xFFFFFFFF);
		box(1, 1, w - 2, h - 2, 0xFFC6C6C6);
	}

	void inset(double x, double y, double w, double h, int color) {
		box(x, y, w, h, 0xFFFFFFFF);
		box(x, y, w - 1, h - 1, 0xFF373737);
		box(x + 1, y + 1, w - 2, h - 2, color);
	}

	static Component number(long n) {
		return Component.literal(String.format(java.util.Locale.ROOT, "%,d", n));
	}

	static ResourceLocation crook(int face) {
		return ProjectHeroMod.id("textures/entity/syndicate/" + new String[] {"thug_a", "thug_c", "gunman"}[Math.floorMod(face, 3)] + ".png");
	}

	static void show(CityOfficePayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.screen instanceof CityOfficeScreen s && s.getClass() == (p.board() ? CrimeBoardScreen.class : CityTableScreen.class)) {
			s.refresh(p.data());
		} else if (p.open()) {
			mc.setScreen(p.board() ? new CrimeBoardScreen(p.data()) : new CityTableScreen(p.data()));
		}
	}
}
