package com.projecthero.mod.client.ironman.extremis;

import com.projecthero.mod.ironman.extremis.ExtremisPayload;
import com.projecthero.mod.ironman.extremis.Undersheath;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.player.LocalPlayer;

/** v0.18.11 (user: "give the inner lining a double jump"): Space again in the air, once until he stands somewhere. It is felt at once; the server checks it. */
public final class AirJump {
	private static boolean used;
	/** Ticks in the air: the press that leaves the ground is not the second one. */
	private static int air;

	private AirJump() {
	}

	/** Every tick. True when this press was the jump in the air. */
	public static boolean tick(LocalPlayer p, boolean pressed) {
		if (Undersheath.supported(p)) {
			used = false;
			air = 0;
			return false;
		}
		air++;
		if (!pressed || used || air < 2 || !Undersheath.canAirJump(p) || p.getAbilities().mayfly && !p.isCreative()
				|| com.projecthero.mod.ironman.entity.LentFlight.suitId(p) != null) {
			return false;
		}
		used = true;
		p.setDeltaMovement(Undersheath.airJump(p.getDeltaMovement()));
		p.fallDistance = 0f;
		ClientPlayNetworking.send(new ExtremisPayload(ExtremisPayload.JUMP, 0));
		return true;
	}
}
