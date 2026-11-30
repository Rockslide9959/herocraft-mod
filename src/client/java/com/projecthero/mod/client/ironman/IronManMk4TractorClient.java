package com.projecthero.mod.client.ironman;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves;
import com.projecthero.mod.network.IronManTractorDistancePayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * v0.17.7 (user) Mk IV Tractor Beam, client: while the beam holds something (the synced hold distance,
 * {@link EraOneMk4Moves#tractorSynced}) the scroll wheel moves the hold point in / out one block a notch (2..30) instead of
 * changing the hotbar slot ({@code mixin.IronManTractorScrollMixin}); each change is sent to the server, which clamps and eases
 * it. Only this client's own value is kept (a float), nothing that holds a world or an entity.
 */
public final class IronManMk4TractorClient {
	private static float want = -1f;
	private static long lastScroll;

	private IronManMk4TractorClient() {
	}

	/** The hold distance shown / being asked for while latched, else -1. */
	public static float distance(LocalPlayer p) {
		float synced = EraOneMk4Moves.tractorSynced(p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null));
		if (synced < 0f) {
			want = -1f;
			return -1f;
		}
		// take the server's value unless this client scrolled a moment ago (its packet may still be on the way)
		if (want < 0f || p.level().getGameTime() - lastScroll > 20) {
			want = synced;
		}
		return want;
	}

	/** A scroll notch: true when it was used for the beam (the hotbar must not move). */
	public static boolean onScroll(double yOffset) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.screen != null || yOffset == 0 || !EraOneMk4Moves.SUIT.equals(IronManArmor.wornSuitId(p))
				&& !com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.SUIT.equals(IronManArmor.wornSuitId(p)) // v0.17.7: the Mk III's V too
				&& !com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SUIT.equals(IronManArmor.wornSuitId(p)) // + the Mk VII module
				&& !com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.SUIT.equals(IronManArmor.wornSuitId(p))) { // + the Mk VIII Gravity Tether
			return false;
		}
		float d = distance(p);
		if (d < 0f) {
			return false;
		}
		want = EraOneMk4Moves.clampTractor(Math.round(d) + (float) Math.signum(yOffset) * EraOneMk4Moves.TRACTOR_SCROLL_STEP);
		lastScroll = p.level().getGameTime();
		ClientPlayNetworking.send(new IronManTractorDistancePayload(want));
		return true;
	}
}
