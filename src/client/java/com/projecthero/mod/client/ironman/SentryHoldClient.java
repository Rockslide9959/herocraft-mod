package com.projecthero.mod.client.ironman;

import com.projecthero.mod.client.gui.IronManGui;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryPower;
import com.projecthero.mod.network.SentryHoldPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.EntityHitResult;

/** v0.18.11 (user): Shift + right-click held on your standing suit for a second powers it down or wakes it: how far along that is, under the crosshair. */
public final class SentryHoldClient {
	private static final int W = 62;
	/** The suit it is held on (its entity id; -1 = none), for how long, and was it off when that began. */
	private static int suit = -1, ticks;
	private static boolean wakes;

	private SentryHoldClient() {
	}

	static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(SentryHoldClient::tick);
		HudRenderCallback.EVENT.register((g, delta) -> draw(g, delta.getGameTimeDeltaPartialTick(true)));
	}

	private static void tick(Minecraft mc) {
		IronManSentryEntity s = held(mc);
		int now = s == null ? -1 : s.getId();
		if (suit >= 0 && now != suit) {
			if (mc.getConnection() != null && ClientPlayNetworking.canSend(SentryHoldPayload.TYPE)) {
				ClientPlayNetworking.send(new SentryHoldPayload(suit));
			}
			suit = -1;
		}
		if (s != null) {
			if (suit < 0) {
				suit = now;
				ticks = 0;
				wakes = s.off();
			} else {
				ticks++;
			}
		}
	}

	private static IronManSentryEntity held(Minecraft mc) {
		return mc.player != null && mc.level != null && mc.screen == null && mc.options.keyUse.isDown() && mc.player.isShiftKeyDown()
				&& mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof IronManSentryEntity s && s.isOwner(mc.player) && s.holds() ? s : null;
	}

	private static void draw(GuiGraphics g, float pt) {
		Minecraft mc = Minecraft.getInstance();
		if (suit < 0 || ticks < 3 || mc.options.hideGui) {
			return;
		}
		float f = Math.min(1f, (ticks + pt) / SentryPower.HOLD_TICKS);
		int x = g.guiWidth() / 2 - W / 2, y = g.guiHeight() / 2 + 14;
		int color = wakes ? IronManGui.CYAN : IronManGui.ORANGE;
		g.fill(x - 1, y - 1, x + W + 1, y + 4, 0xB0081018);
		g.fill(x, y, x + Math.round(W * f), y + 3, color);
		Component line = Component.translatable("hud.projecthero.ironman.sentry_hold." + (wakes ? "wake" : "off"));
		g.drawString(mc.font, line, g.guiWidth() / 2 - mc.font.width(line) / 2, y + 7, IronManGui.TEXT, true);
	}
}
