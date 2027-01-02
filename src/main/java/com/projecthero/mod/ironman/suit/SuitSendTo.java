package com.projecthero.mod.ironman.suit;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.data.StarkSentryRegistry;
import com.projecthero.mod.ironman.endosym.EndoSymSuit;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.entity.SentrySend;
import com.projecthero.mod.ironman.extremis.EveryMark;
import com.projecthero.mod.ironman.extremis.Extremis;
import com.projecthero.mod.ironman.gear.StarkGear;
import com.projecthero.mod.ironman.storage.StorageCall;
import com.projecthero.mod.ironman.storage.StoredSuits;
import com.projecthero.mod.ironman.suit.SuitStatus.State;
import com.projecthero.mod.network.SuitMatesPayload;
import com.projecthero.mod.network.SuitMatesPayload.Mate;
import com.projecthero.mod.network.SuitStatusPayload.Row;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;
import com.projecthero.mod.squad.Squads;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * v0.18.12 (user: "the player should be able to call armours and send them straight to players from the suit menu"): the Armour menu's "Send to".
 * Which suit can go and to whom is decided here; getting it off its platform, out of a chest or off the ground is {@link SuitErrands}' work, and
 * from the moment it sets off it is a sent suit ({@link SentryLend}). It follows the rules of a call: same gear, same dimension, and the way costs
 * the same charge. However far that is: the 100 blocks of Shift + hold H are only for pointing at somebody.
 */
public final class SuitSendTo {
	private SuitSendTo() {
	}

	/** The ONE rule about who may be sent a suit: squad mates. (To let others have one as well, widen this.) */
	public static boolean mayGet(ServerPlayer owner, ServerPlayer who) {
		return Squads.areAllies(owner, who);
	}

	// ------------------------------------------------------------------ can it go

	/** Why the suit on card {@code r} can't be sent to anybody now (the end of {@code screen.projecthero.suit_call.why.*}); null = it can. */
	public static String cantSend(ServerPlayer p, Row r) {
		String id = r.suitId();
		State st = State.of(r.state());
		if (EndoSymSuit.SUIT.equals(id)) {
			return EndoSymSuit.cantSend(p, r); // v0.18.12 (user)
		}
		if (!SentrySend.kind(id)) {
			IronManSuit suit = IronManSuits.byId(id);
			return suit != null && suit.hulkbuster() || EraThree.HULKBUSTER.equals(id) ? "send_big" : EraFour.nano(id) ? "send_nano" : "send_old";
		}
		switch (st) {
			case WORN -> {
				return !IronManArmor.wearingFullSuit(p, id) ? "incomplete" : !IronManSentryEntity.canLeave(p) || !p.onGround() && !p.isInWater() ? "send_land"
						: r.integrity() == 0 ? "wrecked" : r.charge() == 0 ? "low_charge" : null;
			}
			case LENT -> {
				return "lent";
			}
			case UNKNOWN -> {
				return "unknown";
			}
			case BROKEN, DOWN_EMPTY, DOWN_DESTROYED -> {
				return "wrecked";
			}
			case IN_PACK, IN_UNIT, IN_CASE, IN_CRATE, IN_ORBIT -> {
				return "send_stand";
			}
			default -> {
			}
		}
		if (!r.where().isEmpty()) {
			return "send_elsewhere";
		}
		if (r.integrity() == 0) {
			return "wrecked";
		}
		boolean racked = st == State.RACKED || st == State.CHARGING;
		if (!racked && st != State.STORED && st != State.PARKED && st != State.FOLLOWING && st != State.DEFENDING && st != State.GUARDING && st != State.PATROLLING
				&& st != State.WAITING && st != State.POWERED_DOWN || SuitErrands.waiting(p, id) || StorageCall.leaving(p, id)) {
			return "busy";
		}
		if (racked && !EveryMark.byVirus(p, id) && !(MicroRepeaterCall.callable(id) && StarkGear.hasRepeaters(p))) { // as for a call
			return Extremis.has(p) ? "blocked" : MicroRepeaterCall.callable(id) ? "repeaters" : "extremis";
		}
		return r.charge() == 0 ? "low_charge" : null;
	}

	/** Where the suit on card {@code r} sets off from, or null. */
	private static BlockPos from(ServerPlayer p, Row r) {
		State st = State.of(r.state());
		if (st == State.WORN) {
			return p.blockPosition();
		}
		if (st == State.STORED) {
			return StorageCall.here(p).stream().filter(n -> n.whole() && n.suitId().equals(r.suitId())).findFirst().map(StoredSuits.Note::at).map(at -> at.pos()).orElse(null);
		}
		if (st == State.RACKED || st == State.CHARGING) {
			return SuitErrands.rackOf(p, r.suitId());
		}
		for (StarkSentryRegistry.Entry e : StarkSentryRegistry.get(p.server).ownedBy(p.getUUID())) {
			if (e.suitId().equals(r.suitId()) && e.dimension() == p.level().dimension()) {
				return p.serverLevel().getEntity(e.sentry()) instanceof IronManSentryEntity s ? s.blockPosition() : e.pos();
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ to whom

	/** Why {@code who} can't be sent one (the end of {@code screen.projecthero.suit_call.mate.*}), charge aside; null = they can. */
	private static String cantGet(ServerPlayer p, LivingEntity who) {
		if (who.level() != p.level()) {
			return "elsewhere";
		}
		if (who instanceof ServerPlayer mate && IronManArmor.wearingAnyIronMan(mate)) {
			return "in_suit";
		}
		if (SentryLend.sentTo(who) != null || who instanceof ServerPlayer mate && IronManSentryEntity.steppingIn(mate)) {
			return "has_one";
		}
		return SentrySend.fits(who) ? null : who instanceof ServerPlayer ? "cant" : "small";
	}

	private static List<ServerPlayer> online(ServerPlayer p) {
		List<ServerPlayer> out = new ArrayList<>();
		for (ServerLevel l : p.server.getAllLevels()) {
			l.players().stream().filter(x -> x != p && !x.isRemoved() && mayGet(p, x)).forEach(out::add);
		}
		return out;
	}

	/** Whoever could be sent the suit on card {@code r}: those who can have it first, the nearest on top; squad mates before pets. */
	public static List<Mate> mates(ServerPlayer p, Row r) {
		BlockPos from = from(p, r);
		List<Mate> out = new ArrayList<>();
		Set<UUID> seen = new LinkedHashSet<>();
		boolean living = EndoSymSuit.SUIT.equals(r.suitId());
		List<LivingEntity> all = new ArrayList<>(online(p));
		if (!living) { // (that one only takes hold of people)
			all.addAll(SentrySend.pets(p));
		}
		for (LivingEntity who : all) {
			seen.add(who.getUUID());
			String why = cantGet(p, who);
			boolean here = who.level() == p.level();
			if (why == null && living && who instanceof ServerPlayer mate && Extremis.has(mate)) {
				why = "extremis"; // wearing it would drive that out of them: nobody loses it to somebody else's click
			}
			if (why == null && !living && from != null && State.of(r.state()) != State.WORN && r.charge() >= 0 && r.charge() < 100f * cost(from, who)) {
				why = "far";
			}
			out.add(new Mate(who.getUUID(), com.projecthero.mod.ironman.entity.SentryLend.who(who).getString(), !(who instanceof ServerPlayer), here ? (int) who.distanceTo(p) : -1, why == null ? "" : why));
		}
		Squad squad = SquadManager.get(p.server).squadOf(p.getUUID());
		if (squad != null) {
			for (UUID id : squad.members()) {
				if (!id.equals(p.getUUID()) && !seen.contains(id)) {
					ServerPlayer there = StarboundCall.owner(p.server, id);
					out.add(new Mate(id, there != null ? com.projecthero.mod.ironman.entity.SentryLend.who(there).getString() : Squads.nameOf(p.server, id), false, -1, there != null ? "cant" : "offline"));
				}
			}
		}
		out.sort(Comparator.comparing((Mate m) -> !m.why().isEmpty()).thenComparing(Mate::pet).thenComparingInt(m -> m.distance() < 0 ? Integer.MAX_VALUE : m.distance()));
		return out;
	}

	/** The share of its charge the way from {@code from} to {@code who} takes: what a call over that distance does. */
	public static float cost(BlockPos from, LivingEntity who) {
		return EraThree.callCost(Math.sqrt(from.distSqr(who.blockPosition())));
	}

	/** {@code to}, if they can be sent a suit right now; else null. */
	public static LivingEntity find(ServerPlayer p, UUID to) {
		for (ServerPlayer x : online(p)) {
			if (x.getUUID().equals(to)) {
				return cantGet(p, x) == null ? x : null;
			}
		}
		for (LivingEntity x : SentrySend.pets(p)) {
			if (x.getUUID().equals(to)) {
				return cantGet(p, x) == null ? x : null;
			}
		}
		return null;
	}

	/** The menu asks who could have {@code suitId}. */
	public static void tell(ServerPlayer p, String suitId) {
		Row r = SuitStatus.row(p, suitId);
		if (r != null && ServerPlayNetworking.canSend(p, SuitMatesPayload.TYPE)) {
			ServerPlayNetworking.send(p, new SuitMatesPayload(suitId, mates(p, r)));
		}
	}

	// ------------------------------------------------------------------ who has it

	/** {@code suitId} at somebody's or on its way there or back, in whatever dimension; null = nobody has it. */
	public static IronManSentryEntity lent(ServerPlayer p, String suitId) {
		for (StarkSentryRegistry.Entry e : StarkSentryRegistry.get(p.server).ownedBy(p.getUUID())) {
			ServerLevel level = p.server.getLevel(e.dimension());
			if (e.suitId().equals(suitId) && level != null && level.getEntity(e.sentry()) instanceof IronManSentryEntity s && !s.isRemoved()
					&& s.phase() == IronManSentryEntity.PHASE_LEND) {
				return s;
			}
		}
		return null;
	}

	/** For its card: {@code >name} = on its way to them, {@code name} = with them, "" = nobody has it (or it is flying back). */
	static String holder(ServerPlayer p, String suitId) {
		if (EndoSymSuit.SUIT.equals(suitId) && EndoSymSuit.goingTo(p) != null) {
			return ">" + Squads.nameOf(p.server, EndoSymSuit.goingTo(p));
		}
		IronManSentryEntity s = lent(p, suitId);
		UUID id = s == null ? null : s.holder();
		if (id == null) {
			return "";
		}
		String name = ((ServerLevel) s.level()).getEntity(id) instanceof LivingEntity who ? com.projecthero.mod.ironman.entity.SentryLend.who(who).getString() : Squads.nameOf(p.server, id);
		return (s.onItsWayToThem() ? ">" : "") + name;
	}

	/** The menu's Call back: off whoever has it, as with Shift + H, wherever its owner is. */
	public static boolean callBack(ServerPlayer p, String suitId) {
		IronManSentryEntity s = lent(p, suitId);
		if (EndoSymSuit.SUIT.equals(suitId) && EndoSymSuit.stopGiving(p)) {
			return true;
		}
		if (s == null || !SentryLend.callBack(p, s)) {
			return SuitErrands.no(p, "not_lent", suitId);
		}
		return true;
	}

	/** v0.18.12 (user): why a suit somebody has can't go home straight off them; null = it can. */
	static String cantSendHome(ServerPlayer p, String suitId) {
		IronManSentryEntity s = lent(p, suitId);
		if (s == null) {
			return SuitSummon.NOTHING;
		}
		return s.integrity() <= 0f ? "wrecked" : s.reactorCharge() <= 0f && !EndoSymSuit.SUIT.equals(suitId) ? "low_charge"
				: com.projecthero.mod.ironman.entity.SentrySendHome.anyDock((ServerLevel) s.level(), p.getUUID(), suitId, s, s.blockPosition(), s.getUUID()) == null ? "no_platform" : null;
	}

	/** v0.18.12 (user): off whoever has it, and home. */
	static boolean sendHome(ServerPlayer p, String suitId) {
		IronManSentryEntity s = lent(p, suitId);
		if (s == null) {
			return SuitErrands.no(p, "not_lent", suitId);
		}
		com.projecthero.mod.ironman.entity.SentrySendHome.say(p, ChatFormatting.AQUA, "going", suitId);
		s.homeOffThem();
		return true;
	}

	// ------------------------------------------------------------------ off it goes

	/** The menu's pick. True when it has set off, or its land is being loaded; else a line has said why not. */
	public static boolean send(ServerPlayer p, String suitId, UUID to) {
		if (!TonyStark.hasPower(p) || !p.isAlive() || p.isSpectator()) {
			return false;
		}
		Row r = SuitStatus.row(p, suitId);
		String why = r == null ? "unknown" : cantSend(p, r);
		if (why != null && SuitSummon.unsaid(why)) {
			return false;
		}
		if (why != null) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.menu.cant", EraThreeCall.name(suitId),
					Component.translatable("screen.projecthero.suit_call.why." + why)).withStyle(ChatFormatting.RED), true);
			return false;
		}
		Mate mate = mates(p, r).stream().filter(m -> m.id().equals(to)).findFirst().orElse(null);
		if (mate == null) {
			return SuitErrands.no(p, "mate_gone", suitId); // (not in their squad, or no longer)
		}
		if (!mate.why().isEmpty()) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.menu.cant", mate.name(),
					Component.translatable("screen.projecthero.suit_call.mate." + mate.why())).withStyle(ChatFormatting.RED), true);
			return false;
		}
		if (EndoSymSuit.SUIT.equals(suitId)) {
			return EndoSymSuit.give(p, r, to);
		}
		if (State.of(r.state()) == State.WORN) {
			LivingEntity who = find(p, to);
			return who != null && SentrySend.sendWorn(p, who);
		}
		return SuitErrands.sendTo(p, suitId, to);
	}

	/** {@code s} is free and its land is there: to {@code to} with it. {@code paid}: the way has been paid for already. */
	static boolean setOff(ServerPlayer p, IronManSentryEntity s, UUID to, boolean paid) {
		LivingEntity who = find(p, to);
		if (who == null) {
			return SuitErrands.no(p, "mate_gone", s.suitId());
		}
		if (s.integrity() <= 0f || s.wrecked()) {
			return SuitErrands.no(p, "wrecked", s.suitId());
		}
		float cost = paid ? 0f : cost(s.blockPosition(), who);
		if (!s.powered() && !s.canWake() || s.reactorCharge() < IronManEnergy.capacity(s.suitId()) * cost) {
			return SuitErrands.no(p, "low_charge", s.suitId());
		}
		return SentrySend.sendPicked(p, s, who, cost) || SuitErrands.no(p, "busy", s.suitId());
	}

	/** Out of a chest, and on to them. */
	static StorageCall.Job job(UUID to) {
		return new StorageCall.Job() {
			@Override
			public boolean wanted(ServerPlayer p, ServerLevel box) {
				return p.level() == box && TonyStark.hasPower(p) && find(p, to) != null;
			}

			@Override
			public boolean go(ServerPlayer p, IronManSentryEntity s) {
				return setOff(p, s, to, false);
			}

			@Override
			public float cost(ServerPlayer p, BlockPos from) {
				LivingEntity who = find(p, to);
				return who == null ? 0f : SuitSendTo.cost(from, who);
			}
		};
	}
}
