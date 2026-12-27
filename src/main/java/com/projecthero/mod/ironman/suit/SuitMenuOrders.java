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
			case SuitOrderPayload.GO_HOME_LOW -> {
				if (com.projecthero.mod.ironman.entity.SentrySend.kind(o.suitId())) {
					SuitOrders.change(p, s -> s.goHomeLow(o.suitId(), on));
				}
			}
			case SuitOrderPayload.FAVOURITE -> {
				if (o.number() >= 0 && o.number() < SuitOrders.FAVOURITES.size() && (o.suitId().isEmpty() || com.projecthero.mod.ironman.entity.SentrySend.kind(o.suitId()))) {
					SuitOrders.change(p, s -> s.favourite(SuitOrders.FAVOURITES.get(o.number()), o.suitId()));
				}
			}
			case SuitOrderPayload.PLACE_SAVE -> SuitErrands.savePlace(p, o.text());
			case SuitOrderPayload.PLACE_DROP -> SuitOrders.change(p, s -> s.places(s.places().stream().filter(x -> !x.name().equals(o.text())).toList()));
			case SuitOrderPayload.PLACE_GO -> SuitErrands.toPlace(p, o.suitId(), o.text());
			case SuitOrderPayload.ROUTE_ADD -> SuitErrands.addPoint(p, o.text());
			case SuitOrderPayload.ROUTE_DROP -> SuitOrders.change(p, s -> s.routes(s.routes().stream().filter(x -> !x.name().equals(o.text())).toList()));
			case SuitOrderPayload.ROUTE_GO -> SuitErrands.toRound(p, o.suitId(), o.text());
			case SuitOrderPayload.HOLD, SuitOrderPayload.WANT, SuitOrderPayload.UNWANT, SuitOrderPayload.FETCH -> {
				if (com.projecthero.mod.ironman.entity.SentrySend.kind(o.suitId())) {
					switch (o.action()) {
						case SuitOrderPayload.HOLD -> SuitHold.open(p, o.suitId());
						case SuitOrderPayload.WANT -> SuitHold.want(p, o.suitId());
						case SuitOrderPayload.UNWANT -> SuitHold.unwant(p, o.suitId(), o.text());
						default -> SuitErrands.fetch(p, o.suitId());
					}
				}
			}
			case SuitOrderPayload.PARTY -> HouseParty.start(p);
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
