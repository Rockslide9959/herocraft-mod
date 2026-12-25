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
 * Right-click (the use key) down / up while a weapon module is out: Blade Whirl, the shield's block / bash, the tractor's grab /
 * throw. (The Afterburner is the shared flight boost, FlightBoostClient.)
 */
public final class IronManMk7Client {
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
		// ---- right-click with a module out
		boolean blades = !suited && CenturionBladeLayer.wearing(p) && p.getAttachedOrElse(ModAttachments.IRON_MAN_BLADES, false); // v0.18.11: the Mk XII's and Mk XIV's
		boolean want = mc.screen == null && mc.options.keyUse.isDown()
				&& (blades || suited && EraOneMk7Moves.moduleOutSynced(p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null)));
		if (want != useSent && ClientPlayNetworking.canSend(CenturionActionPayload.TYPE)) {
			useSent = want;
			ClientPlayNetworking.send(new CenturionActionPayload(want ? CenturionActionPayload.Action.USE_DOWN : CenturionActionPayload.Action.USE_UP));
		}
	}
}
