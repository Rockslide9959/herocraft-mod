package com.projecthero.mod.ironman.suit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.data.StarkPlatformRegistry;
import com.projecthero.mod.ironman.data.StarkSentryRegistry;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.flight.SuitFlight;
import com.projecthero.mod.network.IronManSuitListPayload;
import com.projecthero.mod.network.SuitStatusPayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** v0.18.11 (user: "live status in the menu"): what every Iron Man suit of a player's is doing, wherever it is. */
public final class SuitStatus {
	/** What a suit is doing. The menu's words are {@code screen.projecthero.suit_call.state.<name>}. Only ever add at the end. */
	public enum State {
		RACKED, CHARGING, PARKED, FOLLOWING, DEFENDING, COMING, GOING_HOME, FIGHTING, SQUAD, LENT, BROKEN, WORN, BUSY, GOING, GUARDING, PATROLLING, WAITING, PARTY, FETCHING, DOWN_EMPTY, DOWN_DESTROYED, CARRYING, BROUGHT_HOME, AT_SORTER, BRINGING, STORED,
		IN_PACK, IN_UNIT, IN_CASE, IN_CRATE, IN_ORBIT, UNKNOWN, POWERED_DOWN, REVIVING;

		/** On its owner, but not worn. */
		public boolean onHim() {
			return this == IN_PACK || this == IN_UNIT || this == IN_CASE || this == IN_CRATE;
		}

		public static State of(int i) {
			return i < 0 || i >= values().length ? BUSY : values()[i];
		}
	}

	/** Last time the menu of each player was answered. */
	private static final Map<UUID, Long> SENT = new HashMap<>();
	private static final int EVERY = 8;

	private SuitStatus() {
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		SENT.clear();
	}

	public static void send(ServerPlayer p, boolean now) {
		long t = p.server.getTickCount();
		Long last = SENT.get(p.getUUID());
		if (!now && last != null && t - last >= 0 && t - last < EVERY || !ServerPlayNetworking.canSend(p, SuitStatusPayload.TYPE)) {
			return;
		}
		SENT.put(p.getUUID(), t);
		ServerPlayNetworking.send(p, new SuitStatusPayload(rows(p), HouseParty.standing(p)));
	}

	/** One line per suit; of two of the same kind the one that is out, and then the nearer. With what the Armour menu may do with it. */
	public static List<SuitStatusPayload.Row> rows(ServerPlayer p) {
		return whereabouts(p).stream().map(r -> {
			IronManSuitListPayload.Option abroad = r.source() == IronManSuitListPayload.SOURCE_ABROAD ? StarboundCall.option(p) : null;
			int way = abroad == null ? 0 : abroad.way();
			String why = SuitSummon.cantCall(p, r), home = SuitSummon.cantSendHome(p, r);
			String send = SuitSendTo.cantSend(p, r), who = State.of(r.state()) == State.LENT ? SuitSendTo.holder(p, r.suitId()) : ""; // v0.18.12
			return r.with(why == null ? "" : why, home == null ? "" : home, SuitSummon.cost(p, r), way, send == null ? "" : send, who);
		}).toList();
	}

	/** The line of {@code suitId}, or null. */
	public static SuitStatusPayload.Row row(ServerPlayer p, String suitId) {
		return rows(p).stream().filter(r -> r.suitId().equals(suitId)).findFirst().orElse(null);
	}

	private static List<SuitStatusPayload.Row> whereabouts(ServerPlayer p) {
		Map<String, Integer> source = new HashMap<>();
		boolean worn = IronManArmor.wearingAnyIronMan(p);
		if (worn) {
			for (String id : EraThreeCall.swaps(p)) {
				source.put(id, IronManSuitListPayload.SOURCE_SWAP);
			}
		} else {
			for (IronManSuitListPayload.Option o : IronManSuitCall.hOptions(p)) {
				source.putIfAbsent(o.suitId(), o.source());
			}
		}
		Map<String, SuitStatusPayload.Row> out = new LinkedHashMap<>();
		String on = IronManArmor.wornSuitId(p);
		if (on != null && IronManSuits.byId(on) != null) {
			out.put(on, new SuitStatusPayload.Row(on, State.WORN.ordinal(), -1, 0, -1, share(IronManEnergy.energy(p, on), IronManEnergy.capacity(on)),
					share(IronManEnergy.integrity(p, on), IronManEnergy.maxIntegrity(on)), "", hold(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)),
					PartyWear.on(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST))));
		}
		for (com.projecthero.mod.ironman.storage.StoredSuits.Note n : com.projecthero.mod.ironman.storage.StorageCall.here(p)) { // v0.18.11 (user): what would come out of a chest
			if (n.whole() && source.getOrDefault(n.suitId(), -1) == IronManSuitListPayload.SOURCE_STORED) {
				out.putIfAbsent(n.suitId(), stored(p, n, IronManSuitListPayload.SOURCE_STORED));
			}
		}
		for (StarkSentryRegistry.Entry e : StarkSentryRegistry.get(p.server).ownedBy(p.getUUID())) {
			ServerLevel level = p.server.getLevel(e.dimension());
			IronManSentryEntity s = level != null && level.getEntity(e.sentry()) instanceof IronManSentryEntity x && !x.isRemoved() ? x : null;
			add(out, sentry(p, e, s, source.getOrDefault(e.suitId(), -1)));
		}
		for (StarkPlatformRegistry.Entry e : StarkPlatformRegistry.get(p.server).racksOf(p.getUUID())) {
			if (e.pieceMask() == 15) {
				int charge = share(e.suitEnergy(), IronManEnergy.capacity(e.suitId())), whole = share(e.suitIntegrity(), IronManEnergy.maxIntegrity(e.suitId()));
				add(out, new SuitStatusPayload.Row(e.suitId(), (charge < 100 ? State.CHARGING : State.RACKED).ordinal(), source.getOrDefault(e.suitId(), -1),
						far(p, e.dimension(), e.blockPos()), -1, charge, whole, elsewhere(p, e.dimension()), List.of(), e.partyWorn()));
			}
		}
		for (ServerLevel level : p.server.getAllLevels()) {
			for (com.projecthero.mod.ironman.storage.StoredSuits.Note n : com.projecthero.mod.ironman.storage.StorageCall.in(p, level)) {
				out.putIfAbsent(n.suitId(), stored(p, n, source.getOrDefault(n.suitId(), -1)));
			}
		}
		onHim(p, out);
		MicroRepeaterCall.State parts = MicroRepeaterCall.state(p);
		String flying = parts != null ? parts.suitId() : com.projecthero.mod.ironman.crate.HulkbusterCrate.folding(p) ? com.projecthero.mod.ironman.crate.HulkbusterCrate.SUIT_ID : null;
		if (flying != null) { // v0.18.11: in pieces on its way, or being built round him
			out.putIfAbsent(flying, new SuitStatusPayload.Row(flying, State.COMING.ordinal(), -1, 0, -1, share(IronManEnergy.energy(p, flying), IronManEnergy.capacity(flying)),
					share(IronManEnergy.integrity(p, flying), IronManEnergy.maxIntegrity(flying)), "", List.of(), false));
		}
		for (com.projecthero.mod.ironman.crate.HulkbusterOrbit.Slot s : com.projecthero.mod.ironman.crate.HulkbusterOrbit.get(p.server).all()) {
			if (s.inOrbit && p.getUUID().equals(s.owner)) {
				out.putIfAbsent(s.suit, new SuitStatusPayload.Row(s.suit, State.IN_ORBIT.ordinal(), -1, 0, -1, share(s.energy(), IronManEnergy.capacity(s.suit)), s.integrityPct(), "", List.of(), false));
			}
		}
		for (com.projecthero.mod.ironman.crate.StandingSuitEntity s : p.serverLevel().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(com.projecthero.mod.ironman.crate.StandingSuitEntity.class),
				s -> p.getUUID().equals(s.ownerId()) && !s.isRemoved())) {
			if (IronManSuits.byId(s.suitId()) != null) {
				out.putIfAbsent(s.suitId(), new SuitStatusPayload.Row(s.suitId(), State.PARKED.ordinal(), -1, far(p, s.level().dimension(), s.blockPosition()), -1,
						share(s.energy(), IronManEnergy.capacity(s.suitId())), share(s.integrity(), s.maxIntegrity()), "", List.of(), false));
			}
		}
		for (com.projecthero.mod.ironman.extremis.SuitSpots.Spot s : com.projecthero.mod.ironman.extremis.SuitSpots.get(p.server).of(p.getUUID())) { // v0.18.11: on their way by the virus, or standing far off
			State st = !s.carried() ? State.PARKED : s.dock().isPresent() ? State.GOING_HOME : State.COMING;
			SuitStatusPayload.Row row = new SuitStatusPayload.Row(s.suitId(), st.ordinal(), -1, far(p, s.at().dimension(), s.at().pos()), -1, s.charge(), s.integrity(),
					elsewhere(p, s.at().dimension()), List.of(), false);
			out.putIfAbsent(s.suitId(), row);
		}
		for (String id : com.projecthero.mod.ironman.TonyStark.state(p).builtSuits) { // built once, and nowhere to be found
			if (IronManSuits.byId(id) != null) {
				out.putIfAbsent(id, new SuitStatusPayload.Row(id, State.UNKNOWN.ordinal(), -1, -1, -1, -1, -1, "", List.of(), false));
			}
		}
		return new ArrayList<>(out.values());
	}

	/** v0.18.11: what he carries: loose in the pack, in the chest unit, in a case or a crate. A whole set in the pack goes before one on a rack. */
	private static void onHim(ServerPlayer p, Map<String, SuitStatusPayload.Row> out) {
		Map<String, List<ItemStack>> loose = new LinkedHashMap<>();
		for (ItemStack s : p.getInventory().items) {
			if (s.getItem() instanceof IronManArmorItem a) {
				loose.computeIfAbsent(a.suitId(), k -> new ArrayList<>()).add(s);
			} else if (s.getItem() instanceof com.projecthero.mod.ironman.item.SuitCrateItem) {
				packed(out, State.IN_CRATE, com.projecthero.mod.ironman.item.SuitcaseContents.nonEmpty(s));
			} else if (s.getItem() instanceof com.projecthero.mod.ironman.item.StarkAttacheItem) {
				packed(out, State.IN_CASE, com.projecthero.mod.ironman.item.SuitcaseContents.nonEmpty(s));
			}
		}
		packed(out, State.IN_UNIT, com.projecthero.mod.ironman.nano.NanoUnit.pieces(p));
		packed(out, State.IN_UNIT, com.projecthero.mod.ironman.nanite.EraFourUnit.pieces(p));
		SuitStatusPayload.Row living = com.projecthero.mod.ironman.endosym.EndoSymSuit.row(p);
		if (living != null) {
			out.put(living.suitId(), living);
		}
		loose.forEach((id, pieces) -> {
			boolean whole = IronManSuitCall.fullyInInventory(p, id), later = !com.projecthero.mod.ironman.ability.era1.IronManEraOne.isEraOne(id);
			SuitStatusPayload.Row had = out.get(id);
			if (had == null || whole && (had.state() <= State.CHARGING.ordinal() || had.state() == State.STORED.ordinal())) {
				out.put(id, on(State.IN_PACK, whole && later ? IronManSuitListPayload.SOURCE_INVENTORY : -1, pieces));
			}
		});
	}

	private static void packed(Map<String, SuitStatusPayload.Row> out, State st, List<ItemStack> pieces) {
		if (!pieces.isEmpty() && pieces.get(0).getItem() instanceof IronManArmorItem a && IronManSuits.byId(a.suitId()) != null) {
			SuitStatusPayload.Row had = out.get(a.suitId());
			if (had == null || had.state() <= State.CHARGING.ordinal()) {
				out.put(a.suitId(), on(st, -1, pieces));
			}
		}
	}

	private static SuitStatusPayload.Row on(State st, int source, List<ItemStack> pieces) {
		ItemStack ref = pieces.stream().filter(s -> s.getItem() instanceof IronManArmorItem a && a.getType() == net.minecraft.world.item.ArmorItem.Type.CHESTPLATE).findFirst().orElse(pieces.get(0));
		String id = ((IronManArmorItem) ref.getItem()).suitId();
		return new SuitStatusPayload.Row(id, st.ordinal(), source, 0, -1, share(IronManEnergy.stackEnergy(ref, id), IronManEnergy.capacity(id)),
				share(IronManEnergy.stackIntegrity(ref, id), IronManEnergy.maxIntegrity(id)), "", hold(ref), PartyWear.on(ref));
	}

	private static SuitStatusPayload.Row stored(ServerPlayer p, com.projecthero.mod.ironman.storage.StoredSuits.Note n, int source) {
		return new SuitStatusPayload.Row(n.suitId(), State.STORED.ordinal(), source, far(p, n.at().dimension(), n.at().pos()), -1, share(n.charge(), 1f), share(n.integrity(), 1f),
				elsewhere(p, n.at().dimension()), List.of(), false);
	}

	private static void add(Map<String, SuitStatusPayload.Row> out, SuitStatusPayload.Row r) {
		SuitStatusPayload.Row had = out.get(r.suitId());
		if (had == null || had.state() <= State.CHARGING.ordinal() && r.state() <= State.CHARGING.ordinal() && r.distance() >= 0
				&& (had.distance() < 0 || r.distance() < had.distance())) {
			out.put(r.suitId(), r);
		}
	}

	private static SuitStatusPayload.Row sentry(ServerPlayer p, StarkSentryRegistry.Entry e, IronManSentryEntity s, int source) {
		String where = elsewhere(p, e.dimension());
		if (s == null) {
			State st = EraThreeCall.onItsWay(p, e.sentry()) ? State.COMING : e.dock().isPresent() ? State.GOING_HOME : State.PARKED;
			return new SuitStatusPayload.Row(e.suitId(), st.ordinal(), source, far(p, e.dimension(), e.pos()), -1, e.charge(), e.integrity(), where, List.of(), false);
		}
		State st = state(s);
		int far = far(p, e.dimension(), s.blockPosition()), eta = -1;
		if (far >= 0 && st == State.COMING) {
			eta = eta(far) + 2; // (and closing)
		} else if (st == State.GOING_HOME && s.homeDock() != null) {
			eta = eta(Math.sqrt(s.homeDock().distSqr(s.blockPosition())));
		} else if (st == State.GOING) {
			eta = eta(s.duty().spot().distanceTo(s.position()));
		}
		return new SuitStatusPayload.Row(e.suitId(), st.ordinal(), source, far, eta, share(s.reactorCharge(), IronManEnergy.capacity(s.suitId())),
				share(s.integrity(), IronManEnergy.maxIntegrity(s.suitId())), where, hold(s.stack(1)), PartyWear.on(s.stack(1)));
	}

	private static List<SuitStatusPayload.Held> hold(net.minecraft.world.item.ItemStack chest) {
		return SuitHold.read(chest).stream().filter(x -> !x.isEmpty()).limit(SuitHold.SLOTS)
				.map(x -> new SuitStatusPayload.Held(net.minecraft.core.registries.BuiltInRegistries.ITEM.getId(x.getItem()), x.getCount())).toList();
	}

	/** The one place that says what a suit is up to. */
	public static State state(IronManSentryEntity s) {
		if (s.fall() != null) { // v0.18.11 (user)
			return !s.fall().loose() ? State.BROUGHT_HOME : s.downKind() == com.projecthero.mod.ironman.entity.SentryFall.DESTROYED ? State.DOWN_DESTROYED : State.DOWN_EMPTY;
		}
		if (s.integrity() <= 0f || s.wrecked()) {
			return State.BROKEN;
		}
		return switch (s.phase()) {
			case IronManSentryEntity.PHASE_LEND -> State.LENT;
			case IronManSentryEntity.PHASE_HOME, IronManSentryEntity.PHASE_SLIP -> State.GOING_HOME;
			case IronManSentryEntity.PHASE_ARRIVE, IronManSentryEntity.PHASE_CROSS, IronManSentryEntity.PHASE_CATCH, IronManSentryEntity.PHASE_FLY_ON,
					IronManSentryEntity.PHASE_RESCUE -> State.COMING;
			case IronManSentryEntity.PHASE_IDLE -> s.duty() != null && s.duty().job() == com.projecthero.mod.ironman.entity.SentryDuty.Job.PARTY ? State.PARTY
					: s.duty() != null && s.duty().job() == com.projecthero.mod.ironman.entity.SentryDuty.Job.REVIVE ? State.REVIVING
					: s.duty() != null && s.duty().job() == com.projecthero.mod.ironman.entity.SentryDuty.Job.CARRY ? State.CARRYING
					: s.duty() != null && s.duty().job() == com.projecthero.mod.ironman.entity.SentryDuty.Job.FETCH ? s.duty().atSorter() ? State.AT_SORTER : s.duty().bringing() ? State.BRINGING : State.FETCHING : s.duty() != null && s.duty().under() ? State.GOING : s.fighting() ? State.FIGHTING : s.command() != null ? State.SQUAD
					: s.off() ? State.POWERED_DOWN : s.mode() == IronManSentryEntity.DEFENSIVE ? State.DEFENDING : s.duty() != null && s.duty().job() == com.projecthero.mod.ironman.entity.SentryDuty.Job.PATROL ? s.duty().waiting() ? State.WAITING : State.PATROLLING : s.duty() != null ? State.GUARDING : State.PARKED;
			default -> State.BUSY;
		};
	}

	private static int eta(double blocks) {
		return (int) Math.ceil(blocks / (SuitFlight.CRUISE * 20));
	}

	private static int far(ServerPlayer p, ResourceKey<Level> dimension, BlockPos pos) {
		return dimension == p.level().dimension() ? (int) Math.sqrt(pos.distSqr(p.blockPosition())) : -1;
	}

	private static String elsewhere(ServerPlayer p, ResourceKey<Level> dimension) {
		return dimension == p.level().dimension() ? "" : dimension.location().toString();
	}

	public static int share(float now, float max) {
		return Math.max(0, Math.min(100, Math.round(now * 100f / Math.max(1f, max))));
	}
}
