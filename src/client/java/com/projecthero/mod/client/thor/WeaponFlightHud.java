package com.projecthero.mod.client.thor;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.projecthero.mod.hammer.WeaponFlightPayload;
import com.projecthero.mod.item.ModItems;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: all the screen says about a called Thor weapon that is still far off or can't get in: its small icon by the left edge and a
 * small arrow towards it, blue on its way, amber while it waits outside. No words, as with the called armour ({@code SuitFlightHud}).
 * Never shown for an ordinary throw.
 */
public final class WeaponFlightHud {
	private static final int LIT = 0x7FE6FF, AMBER = 0xFFB84A;

	private static WeaponFlightPayload now;
	private static Vec3 from = Vec3.ZERO, to = Vec3.ZERO;
	private static long at;

	private WeaponFlightHud() {
	}

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(WeaponFlightPayload.TYPE, (p, context) -> context.client().execute(() -> take(p)));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> now = null);
		HudRenderCallback.EVENT.register(WeaponFlightHud::render);
	}

	private static void take(WeaponFlightPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (p.state() == 0 || mc.level == null) {
			now = null;
			return;
		}
		Vec3 v = new Vec3(p.x(), p.y(), p.z());
		from = now == null || to.distanceTo(v) > 60 ? v : to;
		to = v;
		now = p;
		at = mc.level.getGameTime();
	}

	private static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (now == null || mc.player == null || mc.level == null || mc.options.hideGui || mc.screen != null) {
			return;
		}
		float age = mc.level.getGameTime() - at + delta.getGameTimeDeltaPartialTick(false);
		if (age > 20 || age < 0) { // nothing heard of it for a second: it is here, or lies somewhere
			now = null;
			return;
		}
		boolean waiting = now.state() == 2;
		float time = mc.level.getGameTime() % 24000 + delta.getGameTimeDeltaPartialTick(false);
		int rgb = waiting ? AMBER : LIT;
		float pulse = waiting ? 0.65f + 0.35f * Mth.sin(time * 0.25f) : 0.85f;
		int x = 5, y = g.guiHeight() / 2 + 16; // (under the place of the called armour's little suit)
		g.fill(x + 2, y + 17, x + 14, y + 19, 0xA0101418);
		g.fill(x + 3, y + 17, x + 13, y + 18, (int) (255 * pulse) << 24 | rgb);
		g.renderFakeItem(new ItemStack(now.axe() ? ModItems.STORMBREAKER : ModItems.MJOLNIR), x, y);
		arrow(g, mc, from.lerp(to, Math.min(1f, age / 4f)), (int) (255 * pulse) << 24 | rgb);
	}

	private static void arrow(GuiGraphics g, Minecraft mc, Vec3 target, int colour) {
		Camera cam = mc.gameRenderer.getMainCamera();
		Vec3 d = target.subtract(cam.getPosition());
		Vector3f v = new Vector3f((float) d.x, (float) d.y, (float) d.z).rotate(new Quaternionf(cam.rotation()).conjugate());
		// (camera space: x right, y up, looking down -z)
		float cx = g.guiWidth() / 2f, cy = g.guiHeight() / 2f, tan = (float) Math.tan(Math.toRadians(mc.options.fov().get()) / 2);
		float mx = Math.min(cx - 26, cy * 1.5f), my = cy - 44; // clear of the hotbar and the icon
		if (v.z < -0.05f) {
			float sx = v.x / -v.z / tan * cy, sy = -v.y / -v.z / tan * cy;
			if (Math.abs(sx) < mx && Math.abs(sy) < my) {
				chevron(g, cx + sx, Math.max(12, cy + sy - 9), (float) Math.PI / 2, colour); // over it, pointing down at it
				return;
			}
		}
		float dx = v.x, dy = Math.abs(v.x) + Math.abs(v.y) < 1e-3f ? 1 : -v.y, len = (float) Math.sqrt(dx * dx + dy * dy);
		chevron(g, cx + dx / len * mx, cy + dy / len * my, (float) Math.atan2(dy, dx), colour);
	}

	/** A small arrow head at (x, y) pointing along {@code angle}. */
	private static void chevron(GuiGraphics g, float x, float y, float angle, int argb) {
		var pose = g.pose();
		pose.pushPose();
		pose.translate(x, y, 0);
		pose.mulPose(new Quaternionf().rotationZ(angle));
		int shade = (argb >>> 24) * 3 / 5 << 24 | 0x101418;
		for (int i = -4; i <= 4; i++) {
			int a = 4 - Math.abs(i);
			g.fill(a - 4, i - 1, a + 2, i + 2, shade);
		}
		for (int i = -3; i <= 3; i++) {
			int a = 3 - Math.abs(i);
			g.fill(a - 2, i, a + 1, i + 1, argb);
		}
		pose.popPose();
	}
}
