package com.projecthero.mod.ironman.suit;

import java.util.List;

import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.data.SuitOrders;
import com.projecthero.mod.network.IronManSuitListPayload;
import com.projecthero.mod.network.SuitOrderPayload;
import com.projecthero.mod.network.SuitStatusPayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/** v0.18.11 (user): what the Armour menu's buttons do. Everything the client says is checked here. */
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
			case SuitOrderPayload.CALL, SuitOrderPayload.SEND_HOME -> {
				if (suit && p.isAlive() && !p.isSpectator()) {
					one(p, o.suitId(), o.action() == SuitOrderPayload.CALL);
				}
			}
			case SuitOrderPayload.SEND_ALL_HOME -> {
				if (p.isAlive() && !p.isSpectator()) {
					sendAllHome(p);
				}
			}
			case SuitOrderPayload.SQUAD_MAY_USE -> {
				if (com.projecthero.mod.ironman.entity.SentrySend.kind(o.suitId())) {
					SuitOrders.change(p, s -> s.squadMayUse(o.suitId(), on));
				}
			}
			case SuitOrderPayload.MATES -> {
				if (suit) {
					SuitSendTo.tell(p, o.suitId());
				}
			}
			case SuitOrderPayload.SEND_TO -> {
				try {
					if (suit) {
						SuitSendTo.send(p, o.suitId(), java.util.UUID.fromString(o.text()));
					}
				} catch (IllegalArgumentException notOne) {
					// (nobody)
				}
			}
			case SuitOrderPayload.CALL_BACK -> SuitSendTo.callBack(p, o.suitId());
			case SuitOrderPayload.PARTY -> HouseParty.press(p);
			case SuitOrderPayload.WARNINGS -> SuitOrders.change(p, s -> s.quiet(!on));
			default -> {
			}
		}
	}

	/** N: every suit of theirs and what it can do now; with a suit on, a click changes into another one. */
	public static void open(ServerPlayer p) {
		if (!TonyStark.hasPower(p) || !p.isAlive() || p.isSpectator()) {
			return;
		}
		OPENED.merge(p.getUUID(), 1, Integer::sum);
		if (ServerPlayNetworking.canSend(p, IronManSuitListPayload.TYPE)) {
			SuitStatus.send(p, true);
			ServerPlayNetworking.send(p, new IronManSuitListPayload(List.of()));
		}
	}

	/** How often it opened, per player (gametests: a mock player gets no packets). */
	private static final java.util.Map<java.util.UUID, Integer> OPENED = new java.util.concurrent.ConcurrentHashMap<>();

	public static int takeOpened(ServerPlayer p) {
		Integer n = OPENED.remove(p.getUUID());
		return n == null ? 0 : n;
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		OPENED.clear();
	}

	/** One suit comes, or goes home; else a line with its name and what the card said. True when it goes. */
	public static boolean one(ServerPlayer p, String suitId, boolean comes) {
		SuitStatusPayload.Row r = SuitStatus.row(p, suitId);
		String why = r == null ? "unknown" : comes ? r.why() : r.home();
		if (SuitSummon.NOTHING.equals(why) || SuitSummon.unsaid(why)) {
			return false; // (no button, or a card that is only darker)
		}
		if (!why.isEmpty()) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.menu.cant", EraThreeCall.name(suitId),
					Component.translatable("screen.projecthero.suit_call.why." + why)).withStyle(ChatFormatting.RED), true);
			return false;
		}
		if (comes) {
			SuitSummon.call(p, r);
			return true;
		}
		boolean went = SuitSummon.sendHome(p, r);
		SuitStatus.send(p, true);
		return went;
	}

	/** How many went, and the ones without a free platform by name; in the chat too, which has the room for many. */
	public static SuitSummon.Sent sendAllHome(ServerPlayer p) {
		SuitSummon.Sent sent = SuitSummon.sendAllHome(p);
		int stay = sent.noPlatform().size() + sent.other().size();
		p.displayClientMessage((sent.other().isEmpty() && stay > 0 ? Component.translatable("message.projecthero.ironman.menu.sent_some", sent.went(), names(sent.noPlatform()))
				: Component.translatable("message.projecthero.ironman.menu." + (stay > 0 ? "sent_other" : sent.went() > 0 ? "sent_all" : "sent_none"), sent.went(), stay))
				.withStyle(stay > 0 ? ChatFormatting.GOLD : ChatFormatting.AQUA), true);
		tell(p, "no_platform", sent.noPlatform());
		tell(p, "stayed", sent.other());
		SuitStatus.send(p, true);
		return sent;
	}

	private static Component names(List<String> suits) {
		MutableComponent names = Component.empty();
		for (int i = 0; i < suits.size(); i++) {
			names.append(i == 0 ? "" : ", ").append(EraThreeCall.name(suits.get(i)));
		}
		return names;
	}

	private static void tell(ServerPlayer p, String key, List<String> suits) {
		if (!suits.isEmpty()) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.menu." + key, names(suits)).withStyle(ChatFormatting.GOLD), false);
		}
	}
}
