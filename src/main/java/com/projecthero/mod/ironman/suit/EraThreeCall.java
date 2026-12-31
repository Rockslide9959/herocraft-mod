package com.projecthero.mod.ironman.suit;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.data.StarkSentryRegistry;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.network.IronManSuitListPayload;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era III (user: "when the armour is put into sentry mode then the player can call it to their location without any stark
 * gear"; "make the mark 6 to 9 come from any distance too please"): the call. With no Iron Man armour on, tap H and the suit you parked last,
 * Mk VI or later, flies to you, opens and closes round you as you go on ({@code entity.SentryFlyOn}); hold H to choose from the list. It really
 * flies the whole way ({@code flight.SuitFlight}), however far that is; with no way in it waits outside. Same dimension only.
 *
 * <p>The suit is a real sentry the whole time (the land round it is held by short tickets), so logging out, dying or changing
 * dimension on the way just leaves it standing where it had got to: nothing is ever in limbo.
 */
public final class EraThreeCall {
	/** Ticks a far suit has to turn up once its chunk is asked for. */
	private static final int LOCATE_TICKS = 120;

	/** A far suit whose land is being loaded before it can set off (ids and numbers only). */
	private record Trip(UUID sentry, String suitId, BlockPos pos, double distance, long start) {
	}

	/** A suit in the air: where it was last seen and where it will be in a second (the land there has to be loaded and ticking). */
	private record Escort(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> level, BlockPos pos, BlockPos ahead, long seen) {
	}

	/** One suit that could be called: loaded ({@code sentry}) or known from the registry only. */
	private record Parked(IronManSentryEntity sentry, UUID id, String suitId, BlockPos pos, double distance) {
	}

	private static final Map<UUID, Trip> TRIPS = new HashMap<>();
	private static final Map<UUID, Escort> ESCORTS = new HashMap<>();
	/** When C went down (only while two or more suits are out and a hold would open the list). */
	private static final Map<UUID, Long> HOLDS = new HashMap<>();

	/** v0.18.11 (user: "dont have all the text on your hud"): a call that is going well says nothing; only one that can't come does. */
	private static final Set<String> QUIET = Set.of("coming", "coming_far", "catching", "on_its_way");

	/** The last line's key per player (for the gametests). */
	private static final Map<UUID, String> SAID = new HashMap<>();

	private EraThreeCall() {
	}

	/** v0.18.11: does a parked {@code suitId} come to {@code p} by this call: Mk VI and later, unless their Micro-Repeaters bring it in pieces. */
	private static boolean comes(ServerPlayer p, String suitId) {
		return EraThree.standing(suitId) || com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.MODE_SENTRY_SUITS.contains(suitId)
				&& !(com.projecthero.mod.ironman.gear.StarkGear.hasRepeaters(p) && MicroRepeaterCall.callable(suitId) && !IronManArmor.wearingAnyIronMan(p));
	}

	/** Has {@code p} a suit parked in this dimension that this call could bring, however far? */
	static boolean anyParked(ServerPlayer p) {
		for (StarkSentryRegistry.Entry e : StarkSentryRegistry.get(p.getServer()).ownedBy(p.getUUID())) {
			if (comes(p, e.suitId()) && e.dimension() == p.level().dimension()) {
				return true;
			}
		}
		return false;
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(EraThreeCall::serverTick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			TRIPS.remove(handler.getPlayer().getUUID());
			HOLDS.remove(handler.getPlayer().getUUID());
			SAID.remove(handler.getPlayer().getUUID());
		});
	}

	public static void clearSessionState() {
		TRIPS.clear();
		ESCORTS.clear();
		HOLDS.clear();
		SAID.clear();
	}

	public static boolean onItsWay(ServerPlayer p) {
		return TRIPS.containsKey(p.getUUID()) || StarboundCall.coming(p) || com.projecthero.mod.ironman.storage.StorageCall.coming(p);
	}

	/** v0.18.11: is that one being fetched from land that is still loading? */
	public static boolean onItsWay(ServerPlayer p, UUID sentry) {
		Trip t = TRIPS.get(p.getUUID());
		return t != null && t.sentry().equals(sentry);
	}

	// ------------------------------------------------------------------ the key

	/** C with no Iron Man armour on (never sneaking). True when the call took the key. */
	public static boolean key(ServerPlayer p, boolean pressed) {
		if (!pressed) {
			if (HOLDS.remove(p.getUUID()) == null) {
				return false;
			}
			callNewest(p);
			return true;
		}
		if (p.isShiftKeyDown() || !TonyStark.hasPower(p) || IronManArmor.wearingAnyIronMan(p)) {
			return false;
		}
		if (onItsWay(p) || arriving(p)) {
			sayOnItsWay(p);
			return true;
		}
		List<Parked> out = parked(p);
		if (out.isEmpty() || IronManSuitUpManager.inTransition(p)) {
			return sayNotReady(p); // else C's other uses still run
		}
		if (com.projecthero.mod.ironman.entity.SentryCatch.falling(p)) {
			callFalling(p, out); // no time for a list
			return true;
		}
		if (out.size() > 1) {
			HOLDS.put(p.getUUID(), p.level().getGameTime()); // a tap calls the last one, a hold opens the list
			return true;
		}
		call(p, out.get(0));
		return true;
	}

	/** C with no suit on did nothing at all: say why. */
	public static void explain(ServerPlayer p) {
		if (IronManArmor.wearingAnyIronMan(p)) {
			say(p, ChatFormatting.RED, "wearing");
			return;
		}
		if (IronManSuitUpManager.inTransition(p) || onItsWay(p) || arriving(p)) {
			sayOnItsWay(p);
			return;
		}
		List<Parked> out = parked(p);
		if (!out.isEmpty()) {
			say(p, ChatFormatting.RED, "no_shift", name(out.get(0).suitId())); // only Shift+C leaves one unanswered
			return;
		}
		if (StarboundCall.option(p) != null) {
			openList(p); // v0.18.11 (user): the Mk XIII can come from another dimension; its card says what that takes
			return;
		}
		if (StarboundCall.explain(p)) {
			return;
		}
		for (StarkSentryRegistry.Entry e : StarkSentryRegistry.get(p.getServer()).ownedBy(p.getUUID())) {
			if (comes(p, e.suitId()) && e.dimension() != p.level().dimension()) {
				say(p, ChatFormatting.RED, "other_dimension", name(e.suitId()));
				return;
			}
		}
		say(p, ChatFormatting.RED, "none");
	}

	/** One of theirs is still opening or closing (they only just stepped out): say so. */
	private static boolean sayNotReady(ServerPlayer p) {
		for (IronManSentryEntity s : p.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class),
				s -> comes(p, s.suitId()) && s.isOwner(p) && !s.isRemoved() && s.pieceCount() > 0
						&& (s.phase() != IronManSentryEntity.PHASE_IDLE || s.busy()))) {
			say(p, ChatFormatting.RED, "not_ready", name(s.suitId()));
			return true;
		}
		return false;
	}

	static void sayOnItsWay(ServerPlayer p) {
		say(p, ChatFormatting.AQUA, "on_its_way");
	}

	/** Called by a suit in flight every tick: keep the land under and ahead of it loaded and ticking. */
	public static void escort(IronManSentryEntity s) {
		ESCORTS.put(s.getUUID(), new Escort(s.level().dimension(), s.blockPosition(), BlockPos.containing(s.position().add(s.getDeltaMovement().scale(20))),
				s.level().getGameTime()));
	}

	/** It turned out there is no way out of where it stands. */
	public static void shutIn(ServerPlayer p, String suitId) {
		say(p, ChatFormatting.RED, "sealed_in", name(suitId));
	}

	private static void callNewest(ServerPlayer p) {
		List<Parked> out = parked(p);
		for (Parked s : out) {
			if (s.sentry() == null || refusal(s.sentry(), s.distance()) == null) {
				call(p, s);
				return;
			}
		}
		if (!out.isEmpty()) {
			call(p, out.get(0)); // says why not
		}
	}

	/** Does one of their parked suits have what it takes to come (one in an unloaded chunk: tried, and found out on the way)? */
	static boolean anyCanCome(ServerPlayer p) {
		return parked(p).stream().anyMatch(s -> s.sentry() == null || refusal(s.sentry(), s.distance()) == null);
	}

	/** v0.18.11: is one of {@code p}'s parked suits able to catch them out of the fall they are in? */
	public static boolean catchable(ServerPlayer p) {
		return com.projecthero.mod.ironman.entity.SentryCatch.falling(p) && TonyStark.hasPower(p) && !IronManArmor.wearingAnyIronMan(p)
				&& !IronManSuitUpManager.inTransition(p) && !onItsWay(p) && !arriving(p)
				&& parked(p).stream().anyMatch(s -> canCatch(p, s));
	}

	private static boolean canCatch(ServerPlayer p, Parked s) {
		return s.sentry() != null && !SentryLend.fetchable(s.sentry()) && !heavy(s.suitId()) && refusal(s.sentry(), s.distance()) == null && flatDistance(p, s) <= EraThree.CALL_NEAR
				&& com.projecthero.mod.ironman.entity.SentryCatch.inTime(p, s.distance());
	}

	/** The Hulkbuster V2 fits through no door: Veronica brings it ({@code hulkbuster2.HulkbusterCall}), it never flies here itself. */
	private static boolean heavy(String suitId) {
		return EraThree.HULKBUSTER.equals(suitId);
	}

	private static double flatDistance(ServerPlayer p, Parked s) {
		return Math.hypot(s.sentry().getX() - p.getX(), s.sentry().getZ() - p.getZ());
	}

	/** Falling: the first suit that can be there in time dives after them; with none, the usual call, and a line that says so. */
	private static void callFalling(ServerPlayer p, List<Parked> out) {
		for (Parked s : out) {
			if (s.sentry() != null && MicroRepeaterCall.plates(p, s.sentry())) {
				return; // (its boots and gauntlets come first, faster than any whole suit)
			}
			if (canCatch(p, s)) {
				s.sentry().callTo(p, EraThree.callCost(s.distance()));
				say(p, ChatFormatting.GOLD, "catching", name(s.suitId()));
				return;
			}
		}
		callNewest(p);
		String said = SAID.get(p.getUUID());
		Parked first = out.get(0);
		if (heavy(first.suitId()) && com.projecthero.mod.ironman.hulkbuster2.HulkbusterCall.catches(first.distance())) {
			return; // Veronica races this fall: not too late
		}
		if ("coming".equals(said) || "coming_far".equals(said)) {
			say(p, ChatFormatting.RED, "too_late", name(out.get(0).suitId()));
		}
	}

	/** The list's pick. */
	public static void callSuit(ServerPlayer p, String suitId) {
		if (!TonyStark.hasPower(p) || IronManArmor.wearingAnyIronMan(p) || IronManSuitUpManager.inTransition(p) || onItsWay(p) || arriving(p)) {
			return;
		}
		for (Parked s : parked(p)) {
			if (s.suitId().equals(suitId)) {
				call(p, s);
				return;
			}
		}
	}

	// ------------------------------------------------------------------ v0.18.11 (user): changing suits, and the emergency call

	/** With a suit on: the parked ones that could come and take its place. */
	public static List<String> swaps(ServerPlayer p) {
		if (!com.projecthero.mod.ironman.entity.SuitSwap.canLeave(p) || coming(p)) {
			return List.of();
		}
		return parked(p).stream().filter(s -> swappable(p, s) && (s.sentry() == null || refusal(s.sentry(), s.distance()) == null)).map(Parked::suitId).distinct().toList();
	}

	private static boolean swappable(ServerPlayer p, Parked s) {
		return !heavy(s.suitId()) && (s.sentry() == null || !SentryLend.fetchable(s.sentry())) && !s.suitId().equals(IronManArmor.wornSuitId(p));
	}

	/** Picked with a suit on: it comes, and the worn one goes home. */
	public static void swap(ServerPlayer p, String suitId) {
		if (!TonyStark.hasPower(p) || !IronManArmor.wearingAnyIronMan(p) || coming(p)) {
			return;
		}
		if (!com.projecthero.mod.ironman.entity.SuitSwap.canLeave(p)) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.suit_swap.cant").withStyle(ChatFormatting.RED), true);
			return;
		}
		for (Parked s : parked(p)) {
			if (s.suitId().equals(suitId) && swappable(p, s)) {
				call(p, s);
				return;
			}
		}
	}

	/** Nearly dead: the parked suit that should come by itself, or null. */
	public static String emergency(ServerPlayer p) {
		Parked best = null;
		var orders = com.projecthero.mod.ironman.data.SuitOrders.of(p);
		for (Parked s : parked(p)) {
			if (heavy(s.suitId()) || !orders.emergency(s.suitId()) || s.sentry() != null && (SentryLend.fetchable(s.sentry()) || refusal(s.sentry(), s.distance()) != null
					|| com.projecthero.mod.ironman.suit.flight.SuitFlight.sealedInWhole(p, s.sentry().position()))) {
				continue;
			}
			if (best == null || com.projecthero.mod.ironman.entity.SuitEmergency.worth(s.suitId(), s.distance())
					> com.projecthero.mod.ironman.entity.SuitEmergency.worth(best.suitId(), best.distance())) {
				best = s;
			}
		}
		return best == null ? null : best.suitId();
	}

	/** The player's parked suits in this dimension, loaded or not, the one parked last first. */
	private static List<Parked> parked(ServerPlayer p) {
		List<IronManSentryEntity> loaded = new ArrayList<>(p.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class),
				s -> s.isOwner(p) && !s.isRemoved() && s.pieceCount() > 0 // (somebody has it: any suit)
						&& (comes(p, s.suitId()) && (s.phase() == IronManSentryEntity.PHASE_IDLE && !s.busy() || s.homebound()) || SentryLend.fetchable(s))));
		loaded.sort(Comparator.comparingInt(s -> s.tickCount));
		List<Parked> out = new ArrayList<>();
		for (IronManSentryEntity s : loaded) {
			out.add(new Parked(s, s.getUUID(), s.suitId(), s.blockPosition(), s.position().distanceTo(p.position())));
		}
		Map<UUID, Long> since = new HashMap<>();
		for (StarkSentryRegistry.Entry e : StarkSentryRegistry.get(p.getServer()).ownedBy(p.getUUID())) {
			since.put(e.sentry(), e.since());
			if (comes(p, e.suitId()) && e.dimension() == p.level().dimension() && p.serverLevel().getEntity(e.sentry()) == null) {
				out.add(new Parked(null, e.sentry(), e.suitId(), e.pos(), Math.sqrt(e.pos().distSqr(p.blockPosition()))));
			}
			if (e.dock().isPresent()) {
				since.put(e.sentry(), -1L); // v0.18.11: sent home: it turns round when picked, but any other comes first
			}
		}
		// (not on record yet: only just parked; two of the same tick stay as sorted above, the one that has stood longer last)
		out.sort(Comparator.comparingLong((Parked s) -> since.getOrDefault(s.id(), Long.MAX_VALUE)).reversed());
		return out;
	}

	private static boolean arriving(ServerPlayer p) {
		return !p.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class),
				s -> s.isOwner(p) && !s.isRemoved() && s.calledIn()).isEmpty();
	}

	/** Why this suit can't come (a message key), or null when it can. */
	private static String refusal(IronManSentryEntity s, double distance) {
		if (s.integrity() <= 0f) {
			return "wrecked";
		}
		if (!EraThree.standing(s.suitId())) {
			return s.powered() ? null : "low_charge"; // (these don't refill while parked, so a low one still comes, on what it has)
		}
		float share = s.reactorCharge() / Math.max(1f, IronManEnergy.capacity(s.suitId()));
		return !s.powered() || share < EraThree.callCost(distance) ? "low_charge" : null;
	}

	/** Can't this suit come off whoever has it and to {@code p} (then a line has said why)? */
	public static boolean refuses(ServerPlayer p, IronManSentryEntity s) {
		double distance = s.position().distanceTo(p.position());
		boolean parts = MicroRepeaterCall.may(p, s.suitId()) && MicroRepeaterCall.callable(s.suitId());
		String why = refusal(s, distance);
		if (parts && s.integrity() > 0f) {
			if (MicroRepeaterCall.refuseLowPower(p, s.suit(), s.reactorCharge() / Math.max(1f, IronManEnergy.capacity(s.suitId())), distance)) {
				return true;
			}
		} else if (why != null) {
			sayRefusal(p, why, s.suitId(), distance);
			return true;
		}
		if (parts ? com.projecthero.mod.ironman.suit.flight.SuitFlight.sealedIn(p, s.position(), s.position())
				: com.projecthero.mod.ironman.suit.flight.SuitFlight.sealedInWhole(p, s.position())) {
			shutIn(p, s.suitId());
			return true;
		}
		return false;
	}

	/** It has come off somebody and stands ready: over to its owner, unless they have a suit on by now (then it stands guard there). */
	public static void bring(ServerPlayer p, IronManSentryEntity s) {
		if (TonyStark.hasPower(p) && !IronManArmor.wearingAnyIronMan(p) && !IronManSuitUpManager.inTransition(p) && !onItsWay(p) && !arriving(p)) {
			call(p, new Parked(s, s.getUUID(), s.suitId(), s.blockPosition(), s.position().distanceTo(p.position())));
		}
	}

	/** Is a suit already on its way to them, or going on? */
	public static boolean coming(ServerPlayer p) {
		return onItsWay(p) || arriving(p) || MicroRepeaterCall.active(p) || MicroRepeaterCall.locating(p) || IronManSuitUpManager.inTransition(p);
	}

	private static void sayRefusal(ServerPlayer p, String why, String suitId, double distance) {
		if ("low_charge".equals(why)) {
			say(p, ChatFormatting.RED, why, name(suitId), Math.round(EraThree.callCost(distance) * 100f));
		} else {
			say(p, ChatFormatting.RED, why, name(suitId));
		}
	}

	private static void call(ServerPlayer p, Parked s) {
		if (s.sentry() != null && SentryLend.fetchable(s.sentry())) {
			SentryLend.fetch(p, s.sentry()); // a squad mate or a dog has it: off them first, then it is called
			return;
		}
		if (s.sentry() != null) {
			String why = refusal(s.sentry(), s.distance());
			if (why != null) {
				sayRefusal(p, why, s.suitId(), s.distance());
				return;
			}
			if (MicroRepeaterCall.plates(p, s.sentry())) {
				return; // v0.18.11 (user): the Mk XVI comes apart where it stands
			}
			if (heavy(s.suitId())) {
				ticket(p.serverLevel(), s.pos());
				TRIPS.put(p.getUUID(), new Trip(s.id(), s.suitId(), s.pos(), s.distance(), p.level().getGameTime()));
				say(p, ChatFormatting.AQUA, "coming_far", name(s.suitId()));
				return;
			}
			if (com.projecthero.mod.ironman.suit.flight.SuitFlight.sealedInWhole(p, s.sentry().position())) {
				shutIn(p, s.suitId());
				return;
			}
			s.sentry().callTo(p, EraThree.callCost(s.distance()));
			if (com.projecthero.mod.ironman.entity.SuitEmergency.pending(p)) {
				s.sentry().forEmergency(p); // v0.18.11 (user)
			} else if (IronManArmor.wearingAnyIronMan(p)) {
				s.sentry().forSwap();
				p.displayClientMessage(Component.translatable("message.projecthero.ironman.suit_swap.coming", name(s.suitId())).withStyle(ChatFormatting.AQUA), true);
			}
			say(p, ChatFormatting.AQUA, "coming", name(s.suitId()));
			return;
		}
		long now = p.level().getGameTime();
		ticket(p.serverLevel(), s.pos());
		TRIPS.put(p.getUUID(), new Trip(s.id(), s.suitId(), s.pos(), s.distance(), now));
		say(p, ChatFormatting.AQUA, "coming_far", name(s.suitId()));
	}

	private static void ticket(ServerLevel level, BlockPos pos) {
		ChunkPos cp = new ChunkPos(pos);
		level.getChunkSource().addRegionTicket(MicroRepeaterCall.SENTRY_TICKET, cp, 2, cp);
		level.resetEmptyTime(); // (the game stops everything in a dimension with nobody in it after 15 seconds)
	}

	// ------------------------------------------------------------------ tick

	private static void serverTick(MinecraftServer server) {
		if (!ESCORTS.isEmpty() && server.getTickCount() % 5 == 0) {
			for (Iterator<Escort> it = ESCORTS.values().iterator(); it.hasNext(); ) {
				Escort e = it.next();
				ServerLevel level = server.getLevel(e.level());
				if (level == null || level.getGameTime() - e.seen() > 400) { // (landed or gone; while its land loads it can't report)
					it.remove();
				} else {
					ticket(level, e.pos());
					ticket(level, e.ahead());
				}
			}
		}
		if (!HOLDS.isEmpty()) {
			for (Iterator<Map.Entry<UUID, Long>> it = HOLDS.entrySet().iterator(); it.hasNext(); ) {
				Map.Entry<UUID, Long> e = it.next();
				ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
				if (p == null || !p.isAlive() || IronManArmor.wearingAnyIronMan(p)) {
					it.remove();
				} else if (holdDone(p, e.getValue(), p.level().getGameTime())) {
					it.remove();
					openList(p);
				}
			}
		}
		if (!TRIPS.isEmpty()) {
			for (UUID id : new ArrayList<>(TRIPS.keySet())) {
				ServerPlayer p = server.getPlayerList().getPlayer(id);
				if (p == null) {
					TRIPS.remove(id);
				} else {
					tickTrip(p);
				}
			}
		}
	}

	/** C has been down long enough to be a hold. */
	private static boolean holdDone(ServerPlayer p, long since, long now) {
		return now - since >= EraThree.CALL_HOLD_TICKS;
	}

	/** Gametests: C held {@code ticks} by now; true when that opened the list (and the release then calls nothing). */
	public static boolean holdForTests(ServerPlayer p, int ticks) {
		Long since = HOLDS.get(p.getUUID());
		if (since == null || !holdDone(p, since, since + ticks)) {
			return false;
		}
		HOLDS.remove(p.getUUID());
		openList(p);
		return true;
	}

	/** Gametests: the last line's key a player was shown, cleared by reading it. */
	public static String takeLastSaid(ServerPlayer p) {
		return SAID.remove(p.getUUID());
	}

	/** One tick of a far call. Public for the gametests (their mock players are not on the server's list). */
	public static void tickTrip(ServerPlayer p) {
		Trip t = TRIPS.get(p.getUUID());
		if (t == null) {
			return;
		}
		ServerLevel level = p.serverLevel();
		if (!p.isAlive() || IronManArmor.wearingAnyIronMan(p) && !com.projecthero.mod.ironman.entity.SuitSwap.canLeave(p)) {
			TRIPS.remove(p.getUUID());
			return;
		}
		StarkSentryRegistry.Entry known = null;
		for (StarkSentryRegistry.Entry e : StarkSentryRegistry.get(p.getServer()).ownedBy(p.getUUID())) {
			if (e.sentry().equals(t.sentry())) {
				known = e;
			}
		}
		if (known != null && known.dimension() != level.dimension()) {
			TRIPS.remove(p.getUUID()); // the player went through a portal: the suit stays where it is
			say(p, ChatFormatting.RED, "other_dimension", name(t.suitId()));
			return;
		}
		long waited = level.getGameTime() - t.start();
		if (waited % 40 == 39) {
			ticket(level, t.pos());
		}
		if (level.getEntity(t.sentry()) instanceof IronManSentryEntity s && !s.isRemoved()) {
			if (SentryLend.fetchable(s)) {
				TRIPS.remove(p.getUUID());
				SentryLend.fetch(p, s);
				return;
			}
			String why = refusal(s, t.distance());
			if (why != null || s.phase() != IronManSentryEntity.PHASE_IDLE && !s.homebound()) {
				TRIPS.remove(p.getUUID());
				sayRefusal(p, why == null ? "lost" : why, t.suitId(), t.distance());
			} else if (heavy(t.suitId())) {
				if (waited >= com.projecthero.mod.ironman.hulkbuster2.HulkbusterCall.ticks(p, t.distance())) {
					TRIPS.remove(p.getUUID());
					com.projecthero.mod.ironman.hulkbuster2.HulkbusterCall.arrive(p, s, EraThree.callCost(t.distance()));
				}
			} else {
				TRIPS.remove(p.getUUID());
				call(p, new Parked(s, s.getUUID(), t.suitId(), s.blockPosition(), t.distance())); // it is here: off it goes
			}
			return;
		}
		if (waited >= LOCATE_TICKS) {
			TRIPS.remove(p.getUUID());
			ChunkPos cp = new ChunkPos(t.pos());
			if (level.getChunkSource().getChunkNow(cp.x, cp.z) != null) {
				StarkSentryRegistry.get(p.getServer()).remove(t.sentry()); // its chunk is here and it isn't: a stale record
			}
			say(p, ChatFormatting.RED, "lost", name(t.suitId()));
		}
	}

	// ------------------------------------------------------------------ the list

	/** The hold-C list: one card per parked suit, with its distance and charge (-1 = not known until its chunk loads). */
	public static List<IronManSuitListPayload.Option> options(ServerPlayer p) {
		List<IronManSuitListPayload.Option> out = new ArrayList<>();
		Set<String> seen = new HashSet<>();
		for (Parked s : parked(p)) {
			if (seen.add(s.suitId())) {
				IronManSentryEntity e = s.sentry();
				out.add(new IronManSuitListPayload.Option(s.suitId(), IronManSuitListPayload.SOURCE_SENTRY,
						e == null ? -1f : e.reactorCharge() / Math.max(1f, IronManEnergy.capacity(s.suitId())),
						e == null ? -1f : e.integrity() / IronManEnergy.maxIntegrity(s.suitId()), (int) s.distance()));
			}
		}
		IronManSuitListPayload.Option abroad = StarboundCall.option(p); // v0.18.11 (user)
		if (abroad != null && seen.add(abroad.suitId())) {
			out.add(abroad);
		}
		return out;
	}

	private static void openList(ServerPlayer p) {
		List<IronManSuitListPayload.Option> options = options(p);
		if (!options.isEmpty() && ServerPlayNetworking.canSend(p, IronManSuitListPayload.TYPE)) {
			SuitStatus.send(p, true); // v0.18.11 (user)
			ServerPlayNetworking.send(p, new IronManSuitListPayload(options));
		}
	}

	public static Component name(String suitId) {
		IronManSuit suit = IronManSuits.byId(suitId);
		return suit == null ? Component.literal(suitId) : Component.translatable(suit.nameKey());
	}

	private static void say(ServerPlayer p, ChatFormatting colour, String key, Object... args) {
		SAID.put(p.getUUID(), key);
		if (QUIET.contains(key)) {
			return;
		}
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.era3_call." + key, args).withStyle(colour), true);
	}
}
