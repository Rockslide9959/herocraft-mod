package com.projecthero.mod.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.mojang.math.Axis;
import com.projecthero.mod.city.CityMapFeed;
import com.projecthero.mod.city.CityMapFeed.Spot;
import com.projecthero.mod.client.city.CityMapTexture;
import com.projecthero.mod.client.waypoint.WaypointHud;
import com.projecthero.mod.waypoint.SoftMark;
import com.projecthero.mod.waypoint.SoftMarks;
import com.projecthero.mod.waypoint.Waypoint;
import com.projecthero.mod.waypoint.WaypointMod;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user): the comma menu's City Map, open only to somebody who is in a City: the City from above with its names, the player,
 * their friends and waypoints, and everything that is going on. Drag it, zoom with the wheel, click a spot to be shown the way there.
 * What there is comes from {@link CityMapFeed}.
 */
public final class CityMapPage {
	private static final int INK = 0xFFFFFFFF, MUTED = 0xFF8D94AD, GOLD = 0xFFE8C766;
	private static final int DISTRICT = 0xFFFFE9B0;

	private static CityMapFeed.Here here = new CityMapFeed.Here(0, false);
	private static CityMapFeed.Names names;
	private static CityMapFeed.Now now;

	private Font font;
	private int x, y, w, h;
	private Button clear;
	/** Screen pixels per block; 0 = not looked at yet. The middle of the view, in blocks of the world. */
	private double zoom, midX, midZ;
	private long shown;
	private boolean open, held;
	private double moved;

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(CityMapFeed.Here.TYPE, (p, ctx) -> here = p);
		ClientPlayNetworking.registerGlobalReceiver(CityMapFeed.Names.TYPE, (p, ctx) -> names = p);
		ClientPlayNetworking.registerGlobalReceiver(CityMapFeed.Now.TYPE, (p, ctx) -> now = p);
		ClientPlayConnectionEvents.DISCONNECT.register((hd, mc) -> mc.execute(() -> {
			here = new CityMapFeed.Here(0, false);
			names = null;
			now = null;
		}));
	}

	/** The page can only be used in a City. */
	public static boolean inCity() {
		return here.city() != 0;
	}

	void init(Consumer<AbstractWidget> widgets, Font font, int x, int y, int w, int h) {
		this.font = font;
		this.x = x;
		this.y = y + 10;
		this.w = w;
		this.h = h - 12;
		if (!open && ClientPlayNetworking.canSend(CityMapFeed.Look.TYPE)) {
			open = true;
			ClientPlayNetworking.send(new CityMapFeed.Look(true));
		}
		int by = this.y + this.h - 17;
		widgets.accept(Button.builder(Component.translatable("screen.projecthero.comma_menu.map.me"), b -> me()).bounds(x + 3, by, 62, 14).build());
		clear = Button.builder(Component.translatable("screen.projecthero.comma_menu.map.clear"), b -> ClientPlayNetworking.send(new CityMapFeed.Pick(false, 0, 0))).bounds(x + 68, by, 74, 14).build();
		widgets.accept(clear);
	}

	void closed() {
		if (open && ClientPlayNetworking.canSend(CityMapFeed.Look.TYPE)) {
			ClientPlayNetworking.send(new CityMapFeed.Look(false));
		}
		open = false;
	}

	private void me() {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p != null) {
			midX = p.getX();
			midZ = p.getZ();
		}
	}

	private boolean ready() {
		return here.drawn() && names != null && names.city() == here.city() && CityMapTexture.of(here.city()) != null;
	}

	private boolean over(double mx, double my) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}

	private double least() {
		return Math.max(w, h) / (double) names.size();
	}

	private void hold() {
		zoom = Mth.clamp(zoom, least(), 4);
		midX = Mth.clamp(midX, names.x0() + w / 2.0 / zoom, names.x0() + names.size() - w / 2.0 / zoom);
		midZ = Mth.clamp(midZ, names.z0() + h / 2.0 / zoom, names.z0() + names.size() - h / 2.0 / zoom);
	}

	// ---------------------------------------------------------------- input

	boolean pressed(double mx, double my, int button) {
		held = button == 0 && ready() && over(mx, my);
		moved = 0;
		return held;
	}

	boolean dragged(double dx, double dy) {
		if (!held) {
			return false;
		}
		moved += Math.abs(dx) + Math.abs(dy);
		midX -= dx / zoom;
		midZ -= dy / zoom;
		hold();
		return true;
	}

	/** A click that didn't move the map marks the spot; on the mark itself it takes it away again. */
	void released(double mx, double my) {
		if (held && moved < 4 && over(mx, my) && ClientPlayNetworking.canSend(CityMapFeed.Pick.TYPE)) {
			SoftMark old = picked();
			boolean off = old != null && Math.hypot(sx(old.at().x) - mx, sy(old.at().z) - my) < 7;
			ClientPlayNetworking.send(new CityMapFeed.Pick(!off, Mth.floor(midX + (mx - x - w / 2.0) / zoom), Mth.floor(midZ + (my - y - h / 2.0) / zoom)));
		}
		held = false;
	}

	boolean scrolled(double mx, double my, double by) {
		if (!ready() || !over(mx, my)) {
			return false;
		}
		double ax = midX + (mx - x - w / 2.0) / zoom;
		double az = midZ + (my - y - h / 2.0) / zoom;
		zoom = Mth.clamp(zoom * Math.pow(1.25, by), least(), 4);
		midX = ax - (mx - x - w / 2.0) / zoom; // (what is under the mouse stays there)
		midZ = az - (my - y - h / 2.0) / zoom;
		hold();
		return true;
	}

	private static SoftMark picked() {
		for (SoftMarks.Group g : WaypointHud.shown()) {
			if (g.source().equals(CityMapFeed.PICKED) && !g.marks().isEmpty()) {
				return g.marks().get(0);
			}
		}
		return null;
	}

	private double sx(double wx) {
		return x + w / 2.0 + (wx - midX) * zoom;
	}

	private double sy(double wz) {
		return y + h / 2.0 + (wz - midZ) * zoom;
	}

	// ---------------------------------------------------------------- drawing

	void background(GuiGraphics g) {
		clear.visible = picked() != null;
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF8C7536);
		g.fill(x, y, x + w, y + h, 0xFF23262B);
		LocalPlayer me = Minecraft.getInstance().player;
		if (!ready() || me == null) {
			int ty = y + h / 2 - 10;
			for (FormattedCharSequence l : font.split(Component.translatable(here.drawn() ? "screen.projecthero.city_table.map_soon" : "screen.projecthero.city_table.no_map"), w - 20)) {
				g.drawCenteredString(font, l, x + w / 2, ty, MUTED);
				ty += 10;
			}
			return;
		}
		if (zoom == 0 || shown != here.city()) {
			shown = here.city();
			zoom = least() * 1.7;
			me();
		}
		hold();
		CityMapTexture.Sheet s = CityMapTexture.of(here.city());
		g.enableScissor(x, y, x + w, y + h);
		g.pose().pushPose();
		g.pose().translate(sx(names.x0()), sy(names.z0()), 0);
		float k = (float) (names.size() * zoom / s.size());
		g.pose().scale(k, k, 1);
		g.blit(s.id(), 0, 0, 0, 0, s.size(), s.size(), s.size(), s.size());
		g.pose().popPose();
		g.disableScissor();
	}

	private record Text(double x, double y, Component c, int rgb, float scale, boolean down) {
	}

	void render(GuiGraphics g, int mx, int my) {
		LocalPlayer me = Minecraft.getInstance().player;
		if (names != null && names.city() == here.city()) {
			g.drawString(font, names.name(), x, y - 10, GOLD, false);
		}
		if (!ready() || me == null) {
			return;
		}
		g.enableScissor(x, y, x + w, y + h);
		float small = small();
		List<double[]> taken = new ArrayList<>();
		taken.add(new double[] {x, y + h - 20, clear.visible ? 146 : 68, 20});
		List<Spot> on = new ArrayList<>(); // what can be pointed at
		List<Text> texts = new ArrayList<>();

		// everything that is an icon first, so that no name covers one
		List<Spot> live = new ArrayList<>(now != null && now.city() == here.city() ? now.spots() : List.of());
		for (SoftMarks.Group group : WaypointHud.shown()) {
			if (group.source().equals(CityMapFeed.PICKED) || group.source().equals("job")) {
				for (SoftMark m : group.marks()) {
					live.add(new Spot(m.icon().ordinal(), m.rgb(), Mth.floor(m.at().x), Mth.floor(m.at().z), m.label()));
				}
			}
		}
		String dim = me.level().dimension().location().toString();
		for (Waypoint p : WaypointMod.of(me).list()) {
			if (!p.hidden() && p.dimension().equals(dim)) {
				live.add(new Spot(p.kind().ordinal(), p.rgb(), p.pos().getX(), p.pos().getZ(), p.title()));
			}
		}
		for (Spot s : live) {
			double px = sx(s.x() + 0.5);
			double py = sy(s.z() + 0.5);
			if (over(px, py)) {
				taken.add(new double[] {px - 6, py - 6, 12, 12});
				on.add(s);
				texts.add(new Text(px, py + 7, s.label(), 0xFF000000 | s.rgb(), small, false));
			}
		}
		for (Spot s : names.spots()) {
			double px = sx(s.x() + 0.5);
			double py = sy(s.z() + 0.5);
			if (!over(px, py)) {
				continue;
			}
			switch (s.kind()) {
				case CityMapFeed.STATION -> {
					taken.add(new double[] {px - 5, py - 5, 10, 10});
					on.add(s);
					if (zoom > 0.9) {
						texts.add(new Text(px, py + 6, s.label(), 0xFFB8C8FF, small, false));
					}
				}
				case CityMapFeed.DISTRICT -> texts.add(new Text(px, py - 4, s.label(), DISTRICT, zoom < 0.7 ? small : 1, false));
				case CityMapFeed.BUILDING -> {
					on.add(s);
					if (zoom > 0.75) {
						texts.add(new Text(px, py - 3, s.label(), INK, small, false));
					}
				}
				default -> {
					if (zoom > 1.1) {
						texts.add(new Text(px, py - 3, s.label(), 0xFFC8D0E0, small, s.kind() == CityMapFeed.STREET_DOWN));
					}
				}
			}
		}
		for (Text t : texts) {
			label(g, t, taken);
		}
		for (Spot s : names.spots()) {
			if (s.kind() == CityMapFeed.STATION) {
				pin(g, SoftMark.Icon.TRAIN, s);
			}
		}
		for (int i = live.size() - 1; i >= 0; i--) {
			pin(g, SoftMark.Icon.values()[Mth.clamp(live.get(i).kind(), 0, SoftMark.Icon.values().length - 1)], live.get(i));
		}
		arrow(g, sx(me.getX()), sy(me.getZ()), me.getYRot());
		g.disableScissor();

		if (over(mx, my) && !held) {
			Spot best = null;
			double near = 7;
			for (Spot s : on) {
				double d = Math.hypot(sx(s.x() + 0.5) - mx, sy(s.z() + 0.5) - my);
				if (d < near) {
					near = d;
					best = s;
				}
			}
			if (best != null) {
				Component far = Component.translatable("waypoint.projecthero.metres", Math.round(new Vec3(best.x() + 0.5 - me.getX(), 0, best.z() + 0.5 - me.getZ()).length()));
				g.renderTooltip(font, font.split(Component.empty().append(best.label()).append("  ").append(far), TooltipWrap.MAX_WIDTH), mx, my);
			}
		}
	}

	/** Small, but whole pixels. */
	private static float small() {
		double gui = Minecraft.getInstance().getWindow().getGuiScale();
		return (float) (Math.ceil(gui * 0.6) / gui);
	}

	private void label(GuiGraphics g, Text t, List<double[]> taken) {
		double tw = font.width(t.c) * t.scale;
		double th = 9 * t.scale;
		double bw = t.down ? th : tw;
		double bh = t.down ? tw : th;
		double left = t.x - bw / 2;
		double top = t.down ? t.y - bh / 2 : t.y;
		if (left < x + 1 || top < y + 1 || left + bw > x + w - 1 || top + bh > y + h - 1) {
			return;
		}
		for (double[] o : taken) {
			if (left < o[0] + o[2] && o[0] < left + bw && top < o[1] + o[3] && o[1] < top + bh) {
				return;
			}
		}
		taken.add(new double[] {left - 2, top - 1, bw + 4, bh + 2});
		g.pose().pushPose();
		g.pose().translate(Math.round(left), Math.round(top), 0);
		if (t.down) {
			g.pose().translate(bw, 0, 0);
			g.pose().mulPose(Axis.ZP.rotationDegrees(90));
		}
		g.pose().scale(t.scale, t.scale, 1);
		g.fill(-2, -1, font.width(t.c) + 1, 9, 0x90101216);
		g.drawString(font, t.c, 0, 0, t.rgb, false);
		g.pose().popPose();
	}

	private void pin(GuiGraphics g, SoftMark.Icon icon, Spot s) {
		int px = (int) Math.round(sx(s.x() + 0.5));
		int py = (int) Math.round(sy(s.z() + 0.5));
		if (!over(px, py)) {
			return;
		}
		g.fill(px - 5, py - 6, px + 6, py + 7, 0xD0101216);
		g.fill(px - 6, py - 5, px + 7, py + 6, 0xD0101216);
		WaypointHud.icon(g, icon, s.rgb(), px, py, 1);
	}

	/** You, and which way you look. */
	private static void arrow(GuiGraphics g, double px, double py, float yaw) {
		g.pose().pushPose();
		g.pose().translate(px, py, 0);
		g.pose().mulPose(Axis.ZP.rotationDegrees(yaw + 180));
		for (int pass = 0; pass < 2; pass++) {
			int o = pass == 0 ? 1 : 0;
			int c = pass == 0 ? 0xFF000000 : 0xFFFFFFFF;
			for (int i = 0; i < 9; i++) { // a slim arrowhead, tip up
				int half = i / 2;
				int notch = Math.max(0, i - 6);
				g.fill(-half - o, i - 5 - o, half + 1 + o, i - 4 + o, c);
				if (pass == 1 && notch > 0) {
					g.fill(-notch + 1, i - 5, notch, i - 4, 0xFF000000);
				}
			}
		}
		g.pose().popPose();
	}
}
