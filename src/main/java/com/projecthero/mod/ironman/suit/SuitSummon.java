package com.projecthero.mod.ironman.suit;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentrySend;
import com.projecthero.mod.ironman.entity.SentrySendHome;
import com.projecthero.mod.ironman.endosym.EndoSymSuit;
import com.projecthero.mod.ironman.extremis.EveryMark;
import com.projecthero.mod.ironman.extremis.Extremis;
import com.projecthero.mod.ironman.extremis.ExtremisCall;
import com.projecthero.mod.ironman.gear.StarkGear;
import com.projecthero.mod.ironman.nanite.EraFourUnit;
import com.projecthero.mod.ironman.nano.NanoUnit;
import com.projecthero.mod.ironman.suit.SuitStatus.State;
import com.projecthero.mod.network.IronManSuitListPayload;
import com.projecthero.mod.network.SuitStatusPayload.Row;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.11 (user): can this suit come, can it go home, and doing it. The Armour menu asks and orders through here only, so a new way for a suit
 * to travel is added in this class and the menu shows it by itself. Reasons are the end of a lang key, {@code screen.projecthero.suit_call.why.*}.
 */
public final class SuitSummon {
	/** What became of "Send all home": how many went, and the suits (ids) that stayed for want of a free platform, or for something else. */
	public record Sent(int went, List<String> noPlatform, List<String> other) {
	}

	/** {@link #cantSendHome}: there is nothing to send, so no button either. */
	public static final String NOTHING = "-";

	private SuitSummon() {
	}

	/** v0.18.12 (user: "dont have it say you need extremis or micro repeaters to call an armour, just have it be darker"): reasons nobody is told. */
	public static boolean unsaid(String why) {
		return "extremis".equals(why) || "repeaters".equals(why) || "blocked".equals(why);
	}

	/** Why the suit on card {@code r} can't come now; null = it can. */
	public static String cantCall(ServerPlayer p, Row r) {
		String id = r.suitId();
		State st = State.of(r.state());
		if (EndoSymSuit.SUIT.equals(id)) {
			return EndoSymSuit.cantCall(p, r); // the living suit: always, and with no Micro-Repeaters (user)
		}
		boolean worn = IronManArmor.wearingAnyIronMan(p);
		if (st == State.WORN) {
			return "worn";
		}
		boolean virus = EveryMark.byVirus(p, id) && !worn; // v0.18.11 (user): every suit
		if (st == State.COMING || EraThreeCall.coming(p) || EveryMark.coming(p) || SuitErrands.waiting(p, id)) {
			return "coming";
		}
		switch (st) {
			case UNKNOWN -> {
				return "unknown";
			}
			case IN_CASE, IN_CRATE -> {
				return "unpack";
			}
			case IN_ORBIT -> {
				return !virus ? worn && EveryMark.byVirus(p, id) ? "take_off" : "uplink" : r.integrity() == 0 ? "wrecked" : null;
			}
			case BROKEN, DOWN_EMPTY, DOWN_DESTROYED -> {
				return "wrecked";
			}
			case IN_UNIT -> {
				return worn ? "take_off" : null;
			}
			case IN_PACK -> {
				return worn ? "take_off" : r.source() == IronManSuitListPayload.SOURCE_INVENTORY || virus && IronManSuitCall.fullyInInventory(p, id) ? null : IronManSuits.byId(id).eraOne() ? "gantry" : "incomplete";
			}
			default -> {
			}
		}
		if (r.source() == IronManSuitListPayload.SOURCE_ABROAD) {
			return StarboundCall.canCome(p) ? null : "low_charge";
		}
		if (!r.where().isEmpty()) {
			return "other_dimension";
		}
		if (r.integrity() == 0) {
			return "wrecked";
		}
		if (st == State.GOING_HOME && EveryMark.ownWay(id)) {
			return "busy";
		}
		if (r.source() < 0 && !virus) {
			if (worn && (SentrySend.kind(id) || EveryMark.byVirus(p, id))) {
				return "take_off";
			}
			return Extremis.has(p) ? "blocked"
					: !MicroRepeaterCall.callable(id) ? "extremis" : !StarkGear.hasRepeaters(p) ? "repeaters" : tooLow(p, r) ? "low_charge" : "busy";
		}
		if (r.source() < 0 && (st == State.BUSY || st == State.PARTY || st == State.REVIVING || st == State.LENT)) {
			return "busy";
		}
		return tooLow(p, r) ? "low_charge" : null;
	}

	private static boolean tooLow(ServerPlayer p, Row r) {
		if (r.charge() < 0) {
			return false; // (found out on the way)
		}
		boolean refills = EraThree.standing(r.suitId()) || r.state() <= State.CHARGING.ordinal() || r.state() == State.STORED.ordinal() || inParts(p, r.suitId());
		return r.charge() < (refills ? cost(p, r) : 1); // (a Mk VI to IX that stands there comes on what it has)
	}

	private static boolean inParts(ServerPlayer p, String suitId) {
		return MicroRepeaterCall.may(p, suitId) && !IronManArmor.wearingAnyIronMan(p);
	}

	/** Percent of its charge the way here takes; -1 = none, or not known. */
	public static int cost(ServerPlayer p, Row r) {
		if (r.source() == IronManSuitListPayload.SOURCE_ABROAD) {
			IronManSuitListPayload.Option o = StarboundCall.option(p);
			return o == null ? -1 : o.cost();
		}
		State st = State.of(r.state());
		if (EndoSymSuit.SUIT.equals(r.suitId()) && EndoSymSuit.home(p) != null || r.distance() < 0 || !r.where().isEmpty() || st == State.WORN || st == State.IN_ORBIT || st.onHim()) {
			return -1;
		}
		return Math.round(100f * (inParts(p, r.suitId()) ? MicroRepeaterCall.costFraction(IronManSuits.byId(r.suitId()), r.distance()) : EraThree.callCost(r.distance())));
	}

	/** It comes ({@link #cantCall} was null). */
	public static void call(ServerPlayer p, Row r) {
		String id = r.suitId();
		if (EndoSymSuit.SUIT.equals(id)) {
			EndoSymSuit.callFrom(p, r);
		} else if (State.of(r.state()) == State.IN_UNIT) {
			if (!NanoUnit.unfold(p)) {
				EraFourUnit.unfold(p);
			}
		} else if (Extremis.SUIT.equals(id) && Extremis.active(p) && !IronManArmor.wearingAnyIronMan(p)) {
			ExtremisCall.summon(p);
		} else if (State.of(r.state()) == State.IN_ORBIT) {
			EveryMark.fromOrbit(p, id);
		} else if (State.of(r.state()) == State.IN_PACK && r.source() < 0) {
			IronManSuitUpManager.beginSuitUp(p, id); // a Mk I to V out of the pack, straight on
		} else if (r.source() != IronManSuitListPayload.SOURCE_INVENTORY && EveryMark.ownWay(id) && EveryMark.byVirus(p, id) && !IronManArmor.wearingAnyIronMan(p)) {
			SuitErrands.send(p, id, null);
		} else if (r.source() >= 0) {
			IronManSuitCall.execute(p, id, r.source());
		} else {
			SuitErrands.send(p, id, null);
		}
	}

	/** Why the suit on card {@code r} can't go home to a Suit Platform; {@link #NOTHING} = it is put away already; null = it can. */
	public static String cantSendHome(ServerPlayer p, Row r) {
		String id = r.suitId();
		if (EndoSymSuit.SUIT.equals(id) && (EndoSymSuit.home(p) != null || State.of(r.state()) == State.WORN)) {
			return EndoSymSuit.cantSendHome(p, r); // v0.18.12 (user)
		}
		boolean virus = EveryMark.byVirus(p, id);
		switch (State.of(r.state())) {
			case LENT -> {
				return SuitSendTo.cantSendHome(p, id); // v0.18.12 (user): straight off whoever has it
			}
			case IN_ORBIT, IN_UNIT -> {
				return !virus ? NOTHING : IronManSentryEntity.dock(p.serverLevel(), p, id) == null ? "no_platform" : null;
			}
			case WORN -> {
				if (!SentrySend.kind(id) && !virus) {
					return NOTHING;
				}
				if (!IronManArmor.wearingFullSuit(p, id)) {
					return "incomplete";
				}
				if (!IronManSentryEntity.canLeave(p)) {
					return "land";
				}
				if (Extremis.SUIT.equals(id) && Extremis.active(p)) {
					return null; // (it knows where it came from)
				}
			}
			case PARKED, FOLLOWING, DEFENDING, FIGHTING, SQUAD, GOING, GUARDING, PATROLLING, WAITING, DOWN_EMPTY, DOWN_DESTROYED -> {
				if (!r.where().isEmpty()) {
					return NOTHING;
				}
			}
			case IN_PACK -> {
				if (IronManArmor.wearingAnyIronMan(p) || com.projecthero.mod.ironman.crate.HulkbusterCrate.SUIT_ID.equals(id) && !(virus && IronManSuitCall.fullyInInventory(p, id))) {
					return NOTHING;
				}
				return IronManSentryEntity.dock(p.serverLevel(), p, id) == null ? "no_platform" : null;
			}
			default -> {
				return NOTHING;
			}
		}
		boolean down = State.of(r.state()) == State.DOWN_EMPTY || State.of(r.state()) == State.DOWN_DESTROYED; // (the drones fetch it)
		return !down && r.integrity() == 0 ? "wrecked" : !down && r.charge() == 0 ? "low_charge" : IronManSentryEntity.dock(p.serverLevel(), p, id) == null ? "no_platform" : null;
	}

	/** It goes home ({@link #cantSendHome} was null). False: a line has said why not after all. */
	public static boolean sendHome(ServerPlayer p, Row r) {
		String id = r.suitId();
		if (EndoSymSuit.SUIT.equals(id) && (EndoSymSuit.home(p) != null || State.of(r.state()) == State.WORN)) {
			return EndoSymSuit.sendHome(p);
		}
		return switch (State.of(r.state())) {
			case LENT -> SuitSendTo.sendHome(p, id);
			case WORN -> {
				if (EveryMark.byVirus(p, id)) {
					yield EveryMark.sendWorn(p, id);
				}
				IronManSentryEntity.sendOff(p, null, false);
				yield true;
			}
			case IN_ORBIT -> EveryMark.sendFromOrbit(p, id);
			case IN_UNIT -> EveryMark.sendUnit(p, id);
			case IN_PACK -> com.projecthero.mod.ironman.crate.HulkbusterCrate.SUIT_ID.equals(id) ? EveryMark.sendFromPack(p, id) : IronManSuitCall.sendBack(p, id) > 0;
			default -> {
				Boolean stood = EveryMark.byVirus(p, id) ? EveryMark.sendStanding(p, id) : null;
				yield stood != null ? stood : SentrySendHome.send(p, id);
			}
		};
	}

	/** Every suit that is out somewhere; not the one he wears, nor what he carries. */
	public static Sent sendAllHome(ServerPlayer p) {
		int went = 0;
		List<String> noPlatform = new ArrayList<>(), other = new ArrayList<>();
		for (Row r : SuitStatus.rows(p)) {
			State st = State.of(r.state());
			if (st == State.WORN || st == State.IN_ORBIT || st == State.LENT || st.onHim()) { // (orbit is where a Hulkbuster waits; nobody is undressed by this button)
				continue;
			}
			String why = cantSendHome(p, r); // (again: the last one may have taken the platform)
			if (NOTHING.equals(why)) {
				continue;
			}
			if (why == null && sendHome(p, r)) {
				went++;
			} else {
				("no_platform".equals(why) ? noPlatform : other).add(r.suitId());
			}
		}
		return new Sent(went, noPlatform, other);
	}
}
