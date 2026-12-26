package com.projecthero.mod.ironman.suit;

import java.util.List;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.data.SuitOrders;
import com.projecthero.mod.network.IronManSuitListPayload;
import com.projecthero.mod.network.SuitOrderPayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** v0.18.11 (user): what the Call Armour menu's buttons do. Everything the client says is checked here. */
public final class SuitMenuOrders {
	private SuitMenuOrders() {
	}

	public static void handle(ServerPlayer p, SuitOrderPayload o) {
		if (!TonyStark.hasPower(p)) {
			return;
		}
		boolean on = o.number() != 0, suit = IronManSuits.byId(o.suitId()) != null;
		switch (o.action()) {
			case SuitOrderPayload.WATCH -> SuitStatus.send(p, false);
			case SuitOrderPayload.OPEN -> open(p);
			case SuitOrderPayload.EMERGENCY -> {
				if (suit) {
					SuitOrders.change(p, s -> s.emergency(o.suitId(), on));
				}
			}
			case SuitOrderPayload.WARNINGS -> SuitOrders.change(p, s -> s.quiet(!on));
			default -> {
			}
		}
	}

	/** From the I screen: with a suit on, a click in the menu changes into another one. */
	private static void open(ServerPlayer p) {
		if (!IronManArmor.wearingAnyIronMan(p)) {
			IronManSuitCall.openHList(p);
			return;
		}
		if (!IronManSuitUpManager.inTransition(p) && ServerPlayNetworking.canSend(p, IronManSuitListPayload.TYPE)) {
			SuitStatus.send(p, true);
			ServerPlayNetworking.send(p, new IronManSuitListPayload(List.of()));
		}
	}
}
