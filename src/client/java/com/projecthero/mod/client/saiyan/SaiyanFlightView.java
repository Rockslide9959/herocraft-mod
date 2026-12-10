package com.projecthero.mod.client.saiyan;

import com.mojang.math.Axis;
import com.projecthero.mod.client.FlightPoseHelper;
import com.projecthero.mod.client.quirk.QuirkFirstPersonPose;
import com.projecthero.mod.flight.FlightBoost;
import com.projecthero.mod.flight.FlightSpeeds;
import com.projecthero.mod.saiyan.Saiyan;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.3 (user: "how the flight looks in first person"): the Saiyan's flight seen from your own eyes. Before this the view showed
 * vanilla's one bare hand hanging in the corner whatever you were doing. Now:
 * <ul>
 *   <li><b>hovering</b>: both hands relaxed low at the sides, rising and falling a little with the hover;</li>
 *   <li><b>cruising</b>: the arms swept back out of the way, a faint glow of the aura's colour at the edges of the screen;</li>
 *   <li><b>sprinting / boosting</b>: the main fist out in front at the bottom of the screen, the other arm back; speed lines
 *       streaming past and a stronger aura edge, both growing with the speed;</li>
 *   <li><b>banking</b>: the hands lean into the turn, and the view rolls a little with it (a few degrees, only with View Bobbing on,
 *       and never on top of the Physics Flight camera roll).</li>
 * </ul>
 * The hands are a {@link QuirkFirstPersonPose} sample ({@code SaiyanKitPose.firstPerson} falls back to it); the edge glow and the
 * lines are a HUD layer, so F1 hides them with the rest. FOV is left alone (the flight boost's own FOV kick is unchanged).
 */
public final class SaiyanFlightView {
	private SaiyanFlightView() {
	}

	// pitch yaw roll x y z per arm (QuirkFirstPersonPose's columns, without the tick)
	private static final float[] HOVER = { 16, -4, -6, -0.03f, -0.12f, 0.03f };
	private static final float[] BACK = { 46, -12, -10, -0.05f, -0.4f, 0.16f };
	private static final float[] FIST = { -26, 18, 4, 0.17f, 0.05f, -0.14f };
	private static final float[] FIST_BOOST = { -32, 20, 2, 0.2f, 0.08f, -0.22f };

	/** Eased state of the local player's flight (render thread): flying, boosting, and the speed in blocks a second. */
	private static float fly, boost, speed;
	private static float lastT = Float.NaN;

	/** Eases the state once a frame (any of the three readers may come first). */
	private static void ease(LocalPlayer p, float t) {
		if (t == lastT) {
			return;
		}
		float dt = Float.isNaN(lastT) || t < lastT || t - lastT > 10f ? 0f : t - lastT;
		lastT = t;
		boolean flying = Saiyan.isFlying(p) && !p.isPassenger();
		fly = approach(fly, flying ? 1f : 0f, dt / (flying ? 6f : 4f));
		boost = approach(boost, flying && FlightBoost.on(p) ? 1f : 0f, dt / 5f);
		float v = (float) p.getDeltaMovement().length() * 20f;
		speed += (v - speed) * Math.min(1f, dt * 0.25f);
	}

	private static float approach(float x, float target, float step) {
		return target > x ? Math.min(target, x + step) : Math.max(target, x - step);
	}

	private static float smooth01(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	/** The first-person arms while flying, or null. */
	public static QuirkFirstPersonPose.Sample firstPerson(Player player, float partial) {
		Minecraft mc = Minecraft.getInstance();
		if (!(player instanceof LocalPlayer p) || p != mc.player) {
			return null;
		}
		float t = p.tickCount + partial;
		ease(p, t);
		float w = smooth01(fly);
		if (w <= 0.01f) {
			return null;
		}
		float cruise = FlightPoseHelper.cruise(p, partial), sprint = FlightPoseHelper.sprint(p, partial), bk = smooth01(boost);
		float bank = FlightPoseHelper.bank(p, partial);
		float side = p.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f;
		float[] v = new float[QuirkFirstPersonPose.COLS];
		v[0] = t;
		float c = smooth01(cruise), s = smooth01(sprint);
		for (int i = 0; i < 6; i++) {
			// main: hover -> back -> fist out -> fist further out (boost); off: hover -> back
			float m = Mth.lerp(c, HOVER[i], BACK[i]);
			m = Mth.lerp(s, m, FIST[i]);
			m = Mth.lerp(bk, m, FIST_BOOST[i]);
			v[1 + i] = m;
			v[7 + i] = Mth.lerp(Math.max(c, s), HOVER[i], BACK[i]);
		}
		// hovering: a slow bob, the two hands a little out of step (View Bobbing only)
		if (mc.options.bobView().get()) {
			float hov = 1f - Math.max(c, s);
			v[5] += 0.012f * hov * Mth.sin(t * 0.09f);
			v[11] += 0.012f * hov * Mth.sin(t * 0.09f + 0.9f);
			// the fist shivers a little at a boost
			v[1] += 0.9f * bk * Mth.sin(t * 2.9f);
			v[2] += 0.6f * bk * Mth.sin(t * 3.7f + 1f);
		}
		// banking: both hands lean into the turn (clockwise on screen for a right bank), the lower side dips
		float b = Mth.clamp(bank, -45f, 45f);
		v[3] += -0.3f * b * side;
		v[9] += 0.3f * b * side;
		v[5] += -0.0022f * b * side;
		v[11] += 0.0022f * b * side;
		return new QuirkFirstPersonPose.Sample(v, w, true);
	}

	/** The view's roll for a bank, degrees (+ = right side down), or 0: a tenth of the bank, at most 4 degrees, View Bobbing on. */
	public static float cameraRoll() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || !mc.options.getCameraType().isFirstPerson() || mc.getCameraEntity() != p || !mc.options.bobView().get()
				|| com.projecthero.mod.client.flight.PhysicsFlight.cameraRoll() != 0f) {
			return 0f;
		}
		float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
		float roll = fly > 0.01f ? Mth.clamp(FlightPoseHelper.bank(p, partial) * 0.1f, -4f, 4f) * smooth01(fly) : 0f;
		// v0.18.3: and a slight shake as a Kamehameha nears full charge
		return roll + com.projecthero.mod.client.saiyan.kit.SaiyanKitClient.kameShake(p, partial);
	}

	/** HUD layer: the aura's colour at the screen's edges and speed lines, first person while flying. */
	public static void hud(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.options.hideGui || !mc.options.getCameraType().isFirstPerson() || mc.getCameraEntity() != p) {
			return;
		}
		float partial = delta.getGameTimeDeltaPartialTick(false);
		float t = p.tickCount + partial;
		ease(p, t);
		float w = smooth01(fly);
		if (w <= 0.01f) {
			return;
		}
		FlightSpeeds fs = FlightSpeeds.saiyan(SaiyanFx.form(p));
		// 0 at a crawl .. 1 at full boost; the lines start a little under sprint speed
		float e = Mth.clamp((speed - 2f) / (float) Math.max(1.0, fs.boost - 2.0), 0f, 1f);
		float lines = Mth.clamp((speed - (float) fs.sprint * 0.6f) / (float) Math.max(1.0, fs.boost - fs.sprint * 0.6), 0f, 1f);
		lines = Math.max(lines, smooth01(boost) * 0.8f) * w;
		int rgb = SaiyanFx.form(p).auraColor & 0xFFFFFF;
		int W = g.guiWidth(), H = g.guiHeight();
		// the aura at the edges: faint cruising, stronger with the speed; a slow flicker
		float cruise = FlightPoseHelper.cruise(p, partial);
		float edge = w * (0.07f * smooth01(cruise) + 0.26f * e + 0.08f * smooth01(boost)) * (0.88f + 0.12f * Mth.sin(t * 0.6f));
		if (edge > 0.004f) {
			int th = (int) (Math.min(W, H) * (0.13f + 0.08f * e));
			int a = argb(rgb, edge), z = argb(rgb, 0f);
			g.fillGradient(0, 0, W, th, a, z);
			g.fillGradient(0, H - th, W, H, z, a);
			g.pose().pushPose();
			g.pose().translate(0, H, 0);
			g.pose().mulPose(Axis.ZP.rotationDegrees(-90f));
			g.fillGradient(0, 0, H, th, a, z);
			g.pose().popPose();
			g.pose().pushPose();
			g.pose().translate(W, 0, 0);
			g.pose().mulPose(Axis.ZP.rotationDegrees(90f));
			g.fillGradient(0, 0, H, th, a, z);
			g.pose().popPose();
		}
		// speed lines streaming out from round the middle of the view (never across it)
		if (lines > 0.01f) {
			float cx = W * 0.5f, cy = H * 0.5f, R = Mth.sqrt(cx * cx + cy * cy);
			int n = 34;
			for (int i = 0; i < n; i++) {
				float rate = 0.09f + 0.07f * hash(i * 5 + 1) + 0.08f * lines;
				float cyc = t * rate + hash(i * 3 + 7);
				int k = (int) Math.floor(cyc);
				float life = cyc - k;
				float ang = hash(k * 31 + i * 7) * Mth.TWO_PI;
				float r0 = R * (0.46f + 0.2f * hash(k * 17 + i)) + life * R * 0.5f;
				float len = R * (0.08f + 0.16f * lines) * (0.6f + 0.6f * hash(k * 13 + i));
				float a = Mth.sin(life * Mth.PI) * lines * (0.45f + 0.35f * hash(k * 11 + i));
				int col = argb(lighten(rgb, 0.7f), a), clear = argb(lighten(rgb, 0.7f), 0f);
				float half = 0.5f + 0.6f * lines * hash(k * 19 + i);
				g.pose().pushPose();
				g.pose().translate(cx, cy, 0);
				g.pose().mulPose(Axis.ZP.rotation(ang));
				g.pose().scale(half, 1f, 1f);
				g.fillGradient(-1, (int) r0, 1, (int) (r0 + len), clear, col);
				g.pose().popPose();
			}
		}
	}

	private static int argb(int rgb, float a) {
		return ((int) (Mth.clamp(a, 0f, 1f) * 255f) << 24) | (rgb & 0xFFFFFF);
	}

	private static int lighten(int rgb, float k) {
		int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
		return ((int) (r + (255 - r) * k) << 16) | ((int) (g + (255 - g) * k) << 8) | (int) (b + (255 - b) * k);
	}

	private static float hash(int n) {
		return com.projecthero.mod.client.saiyan.kit.SaiyanKitPose.hash(n);
	}

	/** Disconnect: forget the eased state. */
	public static void reset() {
		fly = boost = speed = 0f;
		lastT = Float.NaN;
	}
}
