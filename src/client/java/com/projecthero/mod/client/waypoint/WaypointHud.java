package com.projecthero.mod.client.waypoint;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.mojang.blaze3d.systems.RenderSystem;
import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.client.city.CityShiftHud;
import com.projecthero.mod.client.galactus.GalactusCinematicClient;
import com.projecthero.mod.client.viltrumite.ViltrumClient;
import com.projecthero.mod.waypoint.SoftMark;
import com.projecthero.mod.waypoint.SoftMarks;
import com.projecthero.mod.waypoint.Waypoint;
import com.projecthero.mod.waypoint.WaypointMod;

import org.joml.Matrix4f;
import org.joml.Vector4f;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user): waypoints on the screen, the player's own and the ones the game shows ({@link SoftMarks}). A small icon with a name
 * and how far it is, faint near the crosshair and gone when you are there. The game's own also have an arrow at the edge of the
 * screen when they are out of view, a radar in the corner when the exact spot is secret, and one line of what to do now on the left.
 */
public final class WaypointHud {
	private static final int ICON = 9, ICONS = 16;
	/** How many arrows there may be at the edge of the screen. */
	private static final int ARROWS = 4;
	private static final int STEP_W = 138;
	private static final int RADAR = 26;

	private static final Matrix4f VIEW = new Matrix4f(), PROJECTION = new Matrix4f();
	private static Vec3 camera = Vec3.ZERO;
	private static List<SoftMarks.Group> groups = List.of();

	private record Item(SoftMark.Icon icon, int rgb, Component label, Vec3 at, double far, boolean own) {
	}

	private WaypointHud() {
	}

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(SoftMarks.Payload.TYPE, (p, ctx) -> groups = List.copyOf(p.groups()));
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(() -> groups = List.of()));
		WorldRenderEvents.START.register(ctx -> {
			VIEW.set(ctx.positionMatrix());
			PROJECTION.set(ctx.projectionMatrix());
			camera = ctx.camera().getPosition();
		});
		HudRenderCallback.EVENT.register(WaypointHud::render);
	}

	/** Everything the game shows this player right now. */
	public static List<SoftMarks.Group> shown() {
		return groups;
	}

	/** The colour of the outline this entity has for this player, or -1. */
	public static int outline(Entity e) {
		if (groups.isEmpty()) {
			return -1;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || e.level() != mc.level) {
			return -1;
		}
		for (SoftMarks.Group g : groups) {
			for (SoftMark m : g.marks()) {
				if (m.glow() > 0 && m.entity() == e.getId() && e.distanceToSqr(mc.player) < m.glow() * m.glow()) {
					return m.rgb();
				}
			}
		}
		return -1;
	}

	// ---------------------------------------------------------------- what there is

	private static List<Item> items(Minecraft mc, float partial) {
		Vec3 me = mc.player.getPosition(partial);
		String here = mc.level.dimension().location().toString();
		List<Item> out = new ArrayList<>();
		for (Waypoint w : WaypointMod.of(mc.player).list()) {
			if (!w.hidden() && w.dimension().equals(here)) {
				Vec3 at = Vec3.atBottomCenterOf(w.pos()).add(0, 1.4, 0);
				out.add(new Item(SoftMark.Icon.values()[w.kind().ordinal()], w.rgb(), w.title(), at, at.distanceTo(me.add(0, 1.4, 0)), true));
			}
		}
		for (SoftMarks.Group g : groups) {
			for (SoftMark m : g.marks()) {
				if (m.radius() > 0) {
					continue;
				}
				Entity e = m.entity() < 0 ? null : mc.level.getEntity(m.entity());
				Vec3 at = e == null ? m.at() : e.getPosition(partial).add(0, e.getBbHeight() + 0.45, 0);
				double far = at.distanceTo(me.add(0, 1.4, 0));
				if (far >= m.beyond() && !(e != null && m.glow() > 0 && far < m.glow())) {
					out.add(new Item(m.icon(), m.rgb(), m.label(), at, far, false));
				}
			}
		}
		out.sort(Comparator.comparingDouble(Item::far));
		return out;
	}

	// ---------------------------------------------------------------- drawing

	private static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || mc.options.hideGui || mc.screen != null && !(mc.screen instanceof ChatScreen) || mc.getDebugOverlay().showDebugScreen()
				|| CinematicClient.active() || GalactusCinematicClient.active()) {
			return;
		}
		List<Item> all = items(mc, delta.getGameTimeDeltaPartialTick(false));
		List<Step> steps = steps(g, mc);
		List<int[]> taken = new ArrayList<>(); // (words that are there already)
		List<int[]> keep = new ArrayList<>(); // no marker goes under or over these
		keep.add(new int[] {g.guiWidth() / 2 - 95, g.guiHeight() - 52, 190, 52});
		int shift = CityShiftHud.bottom(g);
		if (shift > 0) {
			keep.add(new int[] {0, shift - 58, STEP_W + 6, 58});
		}
		steps.forEach(s -> keep.add(new int[] {0, s.y, STEP_W + 6, s.h}));
		int arrows = 0;
		RenderSystem.enableBlend();
		for (Item i : all) {
			Vec3 at = i.at.subtract(camera);
			Vector4f v = new Vector4f((float) at.x, (float) at.y, (float) at.z, 1f).mul(VIEW).mul(PROJECTION);
			float w = Math.max(1e-3f, Math.abs(v.w));
			float nx = v.x / w;
			float ny = v.y / w;
			if (v.w > 0 && Math.abs(nx) <= 1 && Math.abs(ny) <= 1) {
				inView(g, mc.font, i, (nx * 0.5f + 0.5f) * g.guiWidth(), (0.5f - ny * 0.5f) * g.guiHeight(), taken, keep);
			} else if (!i.own && arrows < ARROWS) {
				arrows++;
				atEdge(g, mc.font, i, nx, ny, taken, keep);
			}
		}
		g.setColor(1, 1, 1, 1);
		radar(g, mc);
		steps.forEach(s -> s.draw(g, mc.font));
		RenderSystem.disableBlend();
	}

	/** Text no smaller than is sharp, and no bigger than the icon needs. */
	static float small(Minecraft mc) {
		double gui = mc.getWindow().getGuiScale();
		return (float) (Math.ceil(gui * 0.6) / gui);
	}

	private static void inView(GuiGraphics g, Font font, Item i, float x, float y, List<int[]> taken, List<int[]> keep) {
		float cross = (float) Math.hypot(x - g.guiWidth() / 2f, y - g.guiHeight() / 2f);
		float a = Mth.clampedLerp(0.28f, i.own ? 0.8f : 0.95f, (cross - 14) / 40);
		a *= (float) Mth.clamp(i.own ? (i.far - 4) / 8 : (i.far - 1.5) / 3, 0, 1);
		if (a < 0.05f) {
			return;
		}
		int px = Math.round(x);
		int py = Mth.clamp(Math.round(y), 8, g.guiHeight() - 20);
		int[] beside = beside(px, py, keep);
		if (beside != null) {
			if (i.own) {
				return;
			}
			px = beside[0];
			py = beside[1];
		}
		icon(g, i.icon, i.rgb, px, py, a);
		label(g, font, Component.empty().append(i.label).append("  ").append(distance(i.far)), px, py + 6, a, taken, keep);
	}

	private static void atEdge(GuiGraphics g, Font font, Item i, float nx, float ny, List<int[]> taken, List<int[]> keep) {
		// on an oval inside the screen, clear of the hotbar and the corners
		double angle = Math.atan2(-ny * g.guiHeight(), nx * g.guiWidth());
		float x = (float) (g.guiWidth() / 2.0 + Math.cos(angle) * (g.guiWidth() / 2.0 - 34));
		float y = (float) (g.guiHeight() / 2.0 + Math.sin(angle) * (g.guiHeight() / 2.0 - 58));
		int px = Math.round(x);
		int py = Math.round(y);
		int[] beside = beside(px, py, keep);
		if (beside != null) {
			x = px = beside[0];
			y = py = beside[1];
		}
		icon(g, i.icon, i.rgb, px, py, 0.8f);
		g.pose().pushPose();
		g.pose().translate(x + 0.5 + Math.cos(angle) * 10, y + 0.5 + Math.sin(angle) * 10, 0);
		g.pose().mulPose(com.mojang.math.Axis.ZP.rotation((float) angle));
		int c = 0xC0000000 | i.rgb;
		g.fill(-1, -3, 0, 4, c);
		g.fill(0, -2, 1, 3, c);
		g.fill(1, -1, 2, 2, c);
		g.fill(2, 0, 3, 1, c);
		g.pose().popPose();
		label(g, font, distance(i.far), px, py + 6, 0.8f, taken, keep);
	}

	/** Where a marker goes that would be on the step's box or the hotbar: next to the one, above the other. Null if it can stay. */
	private static int[] beside(int x, int y, List<int[]> keep) {
		for (int[] r : keep) {
			if (x + 14 > r[0] && x - 14 < r[0] + r[2] && y + 15 > r[1] && y - 8 < r[1] + r[3]) {
				return r[0] == 0 ? new int[] {r[2] + 16, y} : new int[] {x, r[1] - 16};
			}
		}
		return null;
	}

	private static Component distance(double far) {
		return Component.translatable("waypoint.projecthero.metres", Math.round(far));
	}

	public static void icon(GuiGraphics g, SoftMark.Icon icon, int rgb, int x, int y, float alpha) {
		RenderSystem.enableBlend();
		g.setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, alpha);
		g.blit(SoftMark.ICONS, x - ICON / 2, y - ICON / 2, icon.ordinal() * ICON, 0, ICON, ICON, ICON * ICONS, ICON);
		g.setColor(1, 1, 1, 1);
	}

	/** Under an icon, in the middle; nothing where another one's text is already. */
	private static void label(GuiGraphics g, Font font, Component c, int x, int y, float alpha, List<int[]> taken, List<int[]> keep) {
		float s = small(Minecraft.getInstance());
		int w = Math.round(font.width(c) * s);
		int left = Mth.clamp(x - w / 2, 3, Math.max(3, g.guiWidth() - w - 3));
		int h = Math.round(9 * s);
		for (int[] r : keep) {
			if (r[0] == 0 && y + h > r[1] && y < r[1] + r[3]) {
				left = Math.max(left, r[2] + 2); // (starts next to the step's box, not under it)
			}
		}
		for (int[] t : taken) {
			if (left < t[0] + t[2] && t[0] < left + w && y < t[1] + t[3] && t[1] < y + h) {
				return;
			}
		}
		taken.add(new int[] {left, y, w, h});
		g.pose().pushPose();
		g.pose().translate(left, y, 0);
		g.pose().scale(s, s, 1);
		g.drawString(font, c, 0, 0, (int) (Math.max(0.1f, alpha) * 255) << 24 | 0xFFFFFF, true);
		g.pose().popPose();
	}

	/** What to do now, on the left; under the shift, if there is one. */
	private record Step(List<FormattedCharSequence> lines, int rgb, int y, int h) {
		void draw(GuiGraphics g, Font font) {
			g.fill(4, y, 4 + STEP_W, y + h, 0x80101216);
			g.fill(4, y, 6, y + h, 0xFF000000 | rgb);
			int ty = y + 3;
			for (FormattedCharSequence l : lines) {
				g.drawString(font, l, 11, ty, 0xFFF0F0F0, true);
				ty += 10;
			}
		}
	}

	private static List<Step> steps(GuiGraphics g, Minecraft mc) {
		int y = Math.max(CityShiftHud.bottom(g) + 4, g.guiHeight() * 2 / 5 - 12);
		List<Step> out = new ArrayList<>();
		for (SoftMarks.Group group : groups) {
			if (group.step().getString().isEmpty() || out.size() == 2) {
				continue;
			}
			List<FormattedCharSequence> lines = mc.font.split(group.step(), STEP_W - 12);
			int h = lines.size() * 10 + 5;
			int rgb = group.marks().isEmpty() ? 0xFFD84A : group.marks().get(0).rgb();
			out.add(new Step(lines, rgb, y, h));
			y += h + 3;
		}
		return out;
	}

	// ---------------------------------------------------------------- the radar

	/** Like the one for Viltrumite outposts: north is up, you are in the middle, and what you look for is somewhere in the circle. */
	private static void radar(GuiGraphics g, Minecraft mc) {
		List<SoftMark> secret = groups.stream().flatMap(x -> x.marks().stream()).filter(m -> m.radius() > 0).toList();
		if (secret.isEmpty()) {
			return;
		}
		Vec3 me = mc.player.position();
		SoftMark near = secret.stream().min(Comparator.comparingDouble(m -> Math.hypot(m.at().x - me.x, m.at().z - me.z))).orElseThrow();
		double far = Math.hypot(near.at().x - me.x, near.at().z - me.z);
		double range = Math.max(96, near.radius() * 2.5);
		int cx = g.guiWidth() - RADAR - 8;
		int cy = 8 + RADAR + (ViltrumClient.radarShown() ? 84 : 0);
		for (MobEffectInstance e : mc.player.getActiveEffects()) {
			if (e.showIcon()) {
				cy = Math.max(cy, 56 + RADAR); // (the effects are up there)
			}
		}
		for (int dy = -RADAR; dy <= RADAR; dy++) {
			int half = (int) Math.sqrt(RADAR * RADAR - dy * dy);
			g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, 0x90101216);
		}
		double k = RADAR / range;
		for (SoftMark m : secret) {
			double dx = (m.at().x - me.x) * k;
			double dz = (m.at().z - me.z) * k;
			double r = m.radius() * k;
			for (int dy = -RADAR + 1; dy < RADAR; dy++) { // where the two circles meet
				double b = r * r - (dy - dz) * (dy - dz);
				if (b <= 0) {
					continue;
				}
				double edge = Math.sqrt((RADAR - 1) * (RADAR - 1) - dy * dy);
				int from = (int) Math.round(Math.max(-edge, dx - Math.sqrt(b)));
				int to = (int) Math.round(Math.min(edge, dx + Math.sqrt(b)));
				if (to > from) {
					g.fill(cx + from, cy + dy, cx + to, cy + dy + 1, 0x70000000 | m.rgb());
				}
			}
			double d = Math.hypot(dx, dz);
			if (d - r > RADAR - 2) { // off the radar: a dot on the rim
				int x = cx + (int) Math.round(dx / d * (RADAR - 2));
				int z = cy + (int) Math.round(dz / d * (RADAR - 2));
				g.fill(x - 1, z - 1, x + 2, z + 2, 0xFF000000 | m.rgb());
			}
		}
		g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFFFFFF);
		double yaw = Math.toRadians(mc.player.getYRot());
		for (int i = 2; i <= 5; i++) {
			int x = cx + (int) Math.round(-Math.sin(yaw) * i);
			int z = cy + (int) Math.round(Math.cos(yaw) * i);
			g.fill(x, z, x + 1, z + 1, 0xFFFFFFFF);
		}
		g.drawString(mc.font, "N", cx - 2, cy - RADAR + 1, 0xFFB0B0B0, true);
		Component says = far < near.radius() ? Component.translatable("waypoint.projecthero.radar.here", near.label()) : Component.translatable("waypoint.projecthero.radar", near.label(), Math.round(far - near.radius()));
		int y = cy + RADAR + 4;
		for (FormattedCharSequence l : mc.font.split(says, 110)) {
			g.drawString(mc.font, l, g.guiWidth() - 6 - mc.font.width(l), y, 0xFFE0E0E0, true);
			y += 10;
		}
	}
}
