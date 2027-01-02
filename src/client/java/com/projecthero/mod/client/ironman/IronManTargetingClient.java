package com.projecthero.mod.client.ironman;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.client.gui.HudFlyIn;
import com.projecthero.mod.client.gui.MoveListOverlay;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManHighlight;
import com.projecthero.mod.ironman.IronManTargetFilter;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.network.IronManTargetFilterPayload;
import com.projecthero.mod.network.IronManTargetKindsPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * v0.18.12: changing {@link IronManTargetFilter} without anything new on the screen: the mouse wheel while the weapon wheel is open, Left Alt
 * and the mouse wheel in any suit, the unbound "Next targeting preset" key, and the Targeting page. One short line says what it is now.
 */
public final class IronManTargetingClient {
	/** What a trackpad has scrolled of the next step. */
	private static double scrolled;

	private IronManTargetingClient() {
	}

	public static void initialize() {
		IronManHighlight.clientDisplay = p -> p instanceof LocalPlayer me && HudFlyIn.up(me);
		ClientPlayNetworking.registerGlobalReceiver(IronManTargetKindsPayload.TYPE, (payload, context) ->
				context.client().execute(() -> IronManTargetFilter.clientKinds(payload.kinds())));
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(() -> IronManTargetFilter.clientKinds(java.util.List.of())));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (ModKeyBindings.NEXT_TARGETING.consumeClick()) {
				if (mc.player != null && mc.screen == null && suited(mc.player)) {
					flick(1);
					say();
				}
			}
		});
	}

	private static boolean suited(LocalPlayer p) {
		TonyStarkState s = p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		return s != null && s.hasPower && IronManArmor.wearingAnyIronMan(p);
	}

	public static int now() {
		LocalPlayer p = Minecraft.getInstance().player;
		return p == null ? IronManTargetFilter.DEFAULT : IronManTargetFilter.packed(p);
	}

	public static void set(int packed) {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p != null && packed != IronManTargetFilter.packed(p)) {
			p.setAttached(ModAttachments.IRON_MAN_TARGET_FILTER, packed); // at once here; the server saves it and says so again
			ClientPlayNetworking.send(new IronManTargetFilterPayload(packed));
		}
	}

	public static void flick(int step) {
		set(IronManTargetFilter.flick(now(), step));
	}

	/** One wheel movement: down is the next preset, up the one before. True when it changed. */
	public static boolean scroll(double dy) {
		if (Math.signum(dy) != Math.signum(scrolled)) {
			scrolled = 0;
		}
		scrolled += dy;
		if (Math.abs(scrolled) < 1) {
			return false;
		}
		flick(scrolled < 0 ? 1 : -1);
		scrolled = 0;
		return true;
	}

	/** Left Alt (the move list) and the mouse wheel in a suit: true when the hotbar must not move. */
	public static boolean onScroll(double dy) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.screen != null || dy == 0 || mc.player.isSpectator() || !MoveListOverlay.held() || !suited(mc.player)
				|| !HudFlyIn.up(mc.player) || VanillaHud.secondaryOwnsHud()) {
			return false;
		}
		if (scroll(dy)) {
			say();
		}
		return true;
	}

	/** "Hostile" and so on. */
	public static Component name() {
		return Component.translatable(IronManTargetFilter.preset(now()).key());
	}

	/** "Targeting: Hostile". */
	public static Component line() {
		return Component.translatable("projecthero.targeting.now", name());
	}

	/** The short line over the hotbar, where the game's own short messages go; it is gone again after about two seconds. */
	public static void say() {
		Minecraft.getInstance().gui.setOverlayMessage(line(), false);
	}
}
