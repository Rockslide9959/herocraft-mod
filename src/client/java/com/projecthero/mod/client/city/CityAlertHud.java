package com.projecthero.mod.client.city;

import java.util.List;

import com.projecthero.mod.city.attack.AttackBannerPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/** v0.18.11 City v2 part 7: the red banner across the screen when a supervillain is on the way, and the green one when the City has won. */
final class CityAlertHud {
	private static AttackBannerPayload now;
	private static long since;

	private CityAlertHud() {
	}

	static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(AttackBannerPayload.TYPE, (p, ctx) -> {
			now = p;
			since = System.currentTimeMillis();
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> now = null));
		HudRenderCallback.EVENT.register(CityAlertHud::hud);
	}

	private static int alpha(float a, int rgb) {
		return (int) (Mth.clamp(a, 0, 1) * 255) << 24 | rgb;
	}

	private static void hud(GuiGraphics g, DeltaTracker tick) {
		Minecraft mc = Minecraft.getInstance();
		if (now == null || mc.player == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) {
			return;
		}
		float t = (System.currentTimeMillis() - since) / 50f;
		float in = Math.min(1, t / 6);
		float out = Math.min(1, (now.ticks() - t) / 12);
		if (out <= 0) {
			now = null;
			return;
		}
		float a = Math.min(in, out);
		if (a < 0.05f) {
			return;
		}
		Font font = mc.font;
		int w = Math.min(300, g.guiWidth() - 24);
		float big = Math.min(1.5f, (w - 20f) / Math.max(1, font.width(now.title())));
		List<FormattedCharSequence> lines = font.split(now.text(), w - 20);
		int h = (int) (9 * big) + 13 + lines.size() * 10;
		int x = (g.guiWidth() - w) / 2;
		int y = Math.max(62, g.guiHeight() / 5) - (int) ((1 - in) * 10);
		int band = now.alarm() ? 0x7A0F12 : 0x14522A;
		int edge = now.alarm() ? 0xFF4A3C : 0x6BE08A;
		float beat = now.alarm() ? 0.7f + 0.3f * Mth.sin(t * 0.35f) : 1;
		g.fill(x, y, x + w, y + h, alpha(a * 0.82f, band));
		for (int i = 0; i < 2; i++) { // striped edges, like a barrier
			int yy = i == 0 ? y : y + h - 3;
			g.fill(x, yy, x + w, yy + 3, alpha(a * 0.9f, 0x1A0606));
			for (int k = (int) (t * (now.alarm() ? 0.6f : 0)) % 12 - 12; k < w; k += 12) {
				int from = Math.max(0, k);
				int to = Math.min(w, k + 6);
				if (to > from) {
					g.fill(x + from, yy, x + to, yy + 3, alpha(a * beat, edge));
				}
			}
		}
		g.pose().pushPose();
		g.pose().translate(g.guiWidth() / 2f, y + 6, 0);
		g.pose().scale(big, big, 1);
		g.drawString(font, now.title(), -font.width(now.title()) / 2, 0, alpha(Math.max(0.1f, a), now.alarm() ? 0xFFE0D8 : 0xE4FFE9), true);
		g.pose().popPose();
		int ty = y + 8 + (int) (9 * big);
		for (FormattedCharSequence l : lines) {
			g.drawString(font, l, (g.guiWidth() - font.width(l)) / 2, ty, alpha(Math.max(0.1f, a), 0xFFFFFF), true);
			ty += 10;
		}
	}
}
