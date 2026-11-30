package com.projecthero.mod.client.ironman;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves;
import com.projecthero.mod.network.CenturionActionPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * v0.17.7 (user) Mk VII Silver Centurion, the client's inputs ({@link CenturionActionPayload}, every one re-checked by the server):
 * <ul>
 *   <li>The Afterburner: two presses of the physical sprint key (Left Ctrl) within {@link EraOneMk7Moves#AFTERBURNER_DOUBLE_TAP_TICKS}
 *       while sprint-flying out of the water (the Mk IV Hydro Boost's gesture). The speed is {@code DirectionalFlight} reading
 *       {@link EraOneMk7Moves#afterburning}; the look is the shared Mk III flight boost weight + FOV kick.</li>
 *   <li>Right-click (the use key) down / up while a weapon module is out: Blade Whirl, the shield's block / bash, the tractor's
 *       grab / throw.</li>
 * </ul>
 */
public final class IronManMk7Client {
	private static boolean sprintWasDown;
	private static int sinceSprintPress = Integer.MAX_VALUE;
	private static boolean useSent;

	private IronManMk7Client() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(IronManMk7Client::tick);
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.getConnection() == null) {
			useSent = false;
			return;
		}
		boolean suited = EraOneMk7Moves.wearing(p);
		// ---- the Afterburner gesture
		if (sinceSprintPress != Integer.MAX_VALUE) {
			sinceSprintPress++;
		}
		boolean down = mc.screen == null && com.projecthero.mod.client.speedforce.SpeedForceSprintKey.physicallyDown(mc);
		boolean pressed = down && !sprintWasDown;
		sprintWasDown = down;
		if (pressed) {
			boolean second = sinceSprintPress <= EraOneMk7Moves.AFTERBURNER_DOUBLE_TAP_TICKS;
			sinceSprintPress = 0;
			if (second && suited && p.isSprinting() && !p.isInWater() && p.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false)
					&& !EraOneMk7Moves.afterburning(p) && ClientPlayNetworking.canSend(CenturionActionPayload.TYPE)) {
				ClientPlayNetworking.send(new CenturionActionPayload(CenturionActionPayload.Action.AFTERBURNER));
				sinceSprintPress = Integer.MAX_VALUE;
			}
		}
		// ---- right-click with a module out
		boolean want = suited && mc.screen == null && mc.options.keyUse.isDown()
				&& EraOneMk7Moves.moduleOutSynced(p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null));
		if (want != useSent && ClientPlayNetworking.canSend(CenturionActionPayload.TYPE)) {
			useSent = want;
			ClientPlayNetworking.send(new CenturionActionPayload(want ? CenturionActionPayload.Action.USE_DOWN : CenturionActionPayload.Action.USE_UP));
		}
	}
}
