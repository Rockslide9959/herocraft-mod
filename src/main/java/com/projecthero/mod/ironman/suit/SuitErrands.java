package com.projecthero.mod.ironman.suit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.storage.StorageCall;
import com.projecthero.mod.ironman.ability.era1.LegionCalls;
import com.projecthero.mod.ironman.data.StarkPlatformRegistry;
import com.projecthero.mod.ironman.data.StarkSentryRegistry;
import com.projecthero.mod.ironman.data.StarkSuitReturnQueue;
import com.projecthero.mod.ironman.data.SuitOrders;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryDuty;
import com.projecthero.mod.ironman.entity.SentrySend;
import com.projecthero.mod.ironman.extremis.EveryMark;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;

/**
 * v0.18.11 (user): getting a suit to set off, wherever it is: standing somewhere, on a Suit Platform, or in land that has to load first. What it
 * then does is its {@link SentryDuty}; with none it comes to its owner. And the suits that are away charging, which go back when they are full.
 */
public final class SuitErrands {
	/** Low suits go home under {@link SuitWarnings#LOW} and leave again from this much on. */
	public static final float FULL = 0.9f;
	/** Kept back on top of what the way takes. */
	private static final float SPARE = 0.1f;
	private static final int LOAD_TICKS = 200, EVERY = 20, GONE = 6;

	/** One whose land is loading: {@code sentry} null = it is on the platform at {@code pos}. Ids and numbers only. */
	private record Errand(String suitId, UUID sentry, ResourceKey<Level> level, BlockPos pos, SentryDuty duty, UUID to, long since) {
	}

	private static final Map<UUID, List<Errand>> WAITING = new HashMap<>();
	/** Owner and suit to how often in a row a charging suit was not found. */
	private static final Map<String, Integer> MISSED = new HashMap<>();
	private static final Map<UUID, String> SAID = new HashMap<>();

	private SuitErrands() {
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(SuitErrands::tick);
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> HouseParty.leaving(handler.player));
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		WAITING.clear();
		MISSED.clear();
		SAID.clear();
		HouseParty.clearSessionState();
	}

	private static void tick(MinecraftServer server) {
		for (UUID id : List.copyOf(WAITING.keySet())) {
			ServerPlayer p = StarboundCall.owner(server, id);
			if (p == null) {
				WAITING.remove(id); // (it never left)
			}
		}
		HouseParty.tick(server);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			tickPlayer(p);
		}
	}

	private static boolean toParty(Errand e) {
		return e.duty() != null && e.duty().job() == SentryDuty.Job.PARTY;
	}

	/** How many of {@code owner}'s suits are still being woken up for the House Party. */
	static int comingToParty(UUID owner) {
		return StorageCall.toParty(owner) + (int) WAITING.getOrDefault(owner, List.of()).stream().filter(SuitErrands::toParty).count();
	}

	/** Those needn't come any more. */
	static void partyOver(UUID owner) {
		List<Errand> all = WAITING.get(owner);
		if (all != null) {
			all.removeIf(SuitErrands::toParty);
		}
	}

	/** Public for the gametests (their mock players are not on the server's list). */
	public static void tickPlayer(ServerPlayer p) {
		HouseParty.tickPlayer(p);
		List<Errand> all = WAITING.get(p.getUUID());
		if (all != null) {
			for (Errand e : List.copyOf(all)) {
				if (tryNow(p, e)) {
					all.remove(e);
				}
			}
			if (all.isEmpty()) {
				WAITING.remove(p.getUUID());
			}
		}
		if ((p.server.getTickCount() + p.getId()) % EVERY == 0 && !SuitOrders.of(p).posts().isEmpty()) {
			recharged(p);
		}
	}

	// ------------------------------------------------------------------ off it goes

	/** Is that suit's land being asked for? */
	public static boolean waiting(ServerPlayer p, String suitId) {
		return WAITING.getOrDefault(p.getUUID(), List.of()).stream().anyMatch(e -> e.suitId().equals(suitId));
	}

	/** The menu's order: {@code suitId} (the one parked last, else one off a platform, in this dimension) sets off on {@code duty}. False = a line said why not. */
	public static boolean send(ServerPlayer p, String suitId, SentryDuty duty) {
		return send(p, suitId, duty, null);
	}

	/** v0.18.12 (user): {@code suitId} to the squad mate or pet {@code to} ({@link SuitSendTo} did the checks). */
	static boolean sendTo(ServerPlayer p, String suitId, UUID to) {
		return send(p, suitId, null, to);
	}

	private static boolean send(ServerPlayer p, String suitId, SentryDuty duty, UUID to) {
		boolean virus = duty == null && to == null && EveryMark.byVirus(p, suitId); // v0.18.11 (user): with Extremis every suit comes
		if (!TonyStark.hasPower(p) || !SentrySend.kind(suitId) && !virus) {
			return false;
		}
		if (virus && EveryMark.coming(p) || waiting(p, suitId) || to == null && EraThreeCall.onItsWay(p) || StorageCall.leaving(p, suitId)) {
			return no(p, "busy", suitId);
		}
		ServerLevel level = p.serverLevel();
		IronManSentryEntity busy = null, ready = null;
		for (IronManSentryEntity s : out(p)) {
			if (!s.suitId().equals(suitId)) {
				continue;
			}
			if (free(s)) {
				ready = ready == null || s.tickCount < ready.tickCount ? s : ready;
			} else {
				busy = s;
			}
		}
		if (ready != null) {
			return to == null ? go(p, ready, duty) : ask(p, new Errand(suitId, ready.getUUID(), level.dimension(), ready.blockPosition(), null, to, level.getGameTime()));
		}
		for (StarkSentryRegistry.Entry e : StarkSentryRegistry.get(p.server).ownedBy(p.getUUID())) {
			if (e.suitId().equals(suitId) && e.dimension() == level.dimension() && e.dock().isEmpty() && level.getEntity(e.sentry()) == null) {
				return ask(p, new Errand(suitId, e.sentry(), level.dimension(), e.pos(), duty, to, level.getGameTime()));
			}
		}
		Boolean stood = virus ? EveryMark.callStanding(p, suitId) : null;
		if (stood != null) {
			return stood;
		}
		StarkPlatformRegistry.Entry rack = rack(p, suitId);
		if (rack != null) {
			return ask(p, new Errand(suitId, null, level.dimension(), rack.blockPos().immutable(), duty, to, level.getGameTime()));
		}
		if (busy == null && StorageCall.has(p, suitId)) { // v0.18.11 (user): in a chest
			return to != null ? StorageCall.send(p, suitId, SuitSendTo.job(to)) : duty == null ? StorageCall.call(p, suitId) : StorageCall.send(p, suitId, StorageCall.duty(duty));
		}
		return no(p, busy != null ? "busy" : "not_here", suitId);
	}

	/** Every suit of theirs that stands or flies somewhere in this dimension, loaded. */
	static List<IronManSentryEntity> out(ServerPlayer p) {
		return List.copyOf(p.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class), s -> s.isOwner(p) && !s.isRemoved() && s.pieceCount() > 0));
	}

	/** {@code suitId} standing somewhere here with nothing in its hands, the nearest one; or null. */
	static IronManSentryEntity standing(ServerPlayer p, String suitId) {
		return out(p).stream().filter(s -> s.suitId().equals(suitId) && free(s) && (s.duty() == null || !s.duty().under()))
				.min(java.util.Comparator.comparingDouble(s -> s.distanceToSqr(p))).orElse(null);
	}

	static boolean free(IronManSentryEntity s) {
		return s.phase() == IronManSentryEntity.PHASE_IDLE && !s.busy() && !s.asleep();
	}

	/** The platform {@code suitId} would come off, or null. */
	static BlockPos rackOf(ServerPlayer p, String suitId) {
		StarkPlatformRegistry.Entry e = rack(p, suitId);
		return e == null ? null : e.blockPos();
	}

	private static StarkPlatformRegistry.Entry rack(ServerPlayer p, String suitId) {
		StarkPlatformRegistry.Entry best = null;
		for (StarkPlatformRegistry.Entry e : StarkPlatformRegistry.get(p.serverLevel()).platformsFor(p.getUUID(), p.level().dimension())) {
			if (e.pieceMask() == 15 && e.suitId().equals(suitId) && e.ownedBy(p.getUUID()) && !StarkSuitReturnQueue.get(p.serverLevel()).hasPendingFor(p.serverLevel(), e.blockPos())
					&& (best == null || e.suitEnergy() > best.suitEnergy())) {
				best = e;
			}
		}
		return best;
	}

	/** {@code suitId} off the platform at {@code rack}, as soon as that is loaded. */
	static void ask(ServerPlayer p, String suitId, BlockPos rack, SentryDuty duty) {
		ask(p, new Errand(suitId, null, p.level().dimension(), rack, duty, null, p.level().getGameTime()));
	}

	private static boolean ask(ServerPlayer p, Errand e) {
		if (tryNow(p, e)) {
			return !"no".equals(OUTCOME.get());
		}
		LegionCalls.ticket(p.serverLevel(), e.pos());
		WAITING.computeIfAbsent(p.getUUID(), k -> new ArrayList<>()).add(e);
		return true;
	}

	/** What the last {@link #tryNow} that was over came to. */
	private static final ThreadLocal<String> OUTCOME = new ThreadLocal<>();

	private static boolean over(boolean went) {
		OUTCOME.set(went ? "yes" : "no");
		return true;
	}

	/** True once it is over, one way or the other. */
	private static boolean tryNow(ServerPlayer p, Errand e) {
		ServerLevel level = p.server.getLevel(e.level());
		if (level == null || !p.isAlive() || p.level() != level) {
			return over(false); // it stays where it is
		}
		if (e.to() != null && SuitSendTo.find(p, e.to()) == null) {
			return over(no(p, "mate_gone", e.suitId())); // v0.18.12: gone, or in another suit by now: it never left
		}
		long waited = level.getGameTime() - e.since();
		if (e.sentry() != null) {
			if (level.getEntity(e.sentry()) instanceof IronManSentryEntity s && !s.isRemoved() && (e.to() == null || waited > LOAD_TICKS
					|| level.isPositionEntityTicking(s.blockPosition()) && com.projecthero.mod.ironman.suit.flight.SuitFlight.landThere(level, s.position()))) {
				if (e.to() != null) {
					return over(free(s) ? SuitSendTo.setOff(p, s, e.to(), false) : no(p, "busy", e.suitId()));
				}
				return over(free(s) ? go(p, s, e.duty()) : no(p, "busy", e.suitId()));
			}
		} else if (level.isPositionEntityTicking(e.pos())) {
			return over(lift(p, level, e.pos(), e.suitId(), e.duty(), e.to()));
		}
		if (waited > LOAD_TICKS) {
			return over(no(p, "not_here", e.suitId()));
		}
		if (waited % 40 == 39) {
			LegionCalls.ticket(level, e.pos());
		}
		return false;
	}

	private static float cost(ServerPlayer p, SentryDuty duty, BlockPos from) {
		return duty == null ? EraThree.callCost(Math.sqrt(from.distSqr(p.blockPosition()))) : duty.cost(from, p);
	}

	private static boolean go(ServerPlayer p, IronManSentryEntity s, SentryDuty duty) {
		if (s.integrity() <= 0f || s.wrecked()) {
			return no(p, "wrecked", s.suitId());
		}
		float cost = cost(p, duty, s.blockPosition());
		if (!s.powered() && !s.canWake() || s.reactorCharge() < IronManEnergy.capacity(s.suitId()) * cost) {
			return no(p, "low_charge", s.suitId());
		}
		if (duty == null && EveryMark.ownWay(s.suitId()) && EveryMark.byVirus(p, s.suitId())) {
			return EveryMark.setOff(p, s, cost);
		}
		if (duty == null) {
			if (!MicroRepeaterCall.plates(p, s)) {
				s.callTo(p, cost);
			}
		} else {
			s.giveDuty(duty, cost);
		}
		said(p, duty, s.suitId());
		return true;
	}

	private static boolean lift(ServerPlayer p, ServerLevel level, BlockPos pos, String suitId, SentryDuty duty, UUID to) {
		if (!(level.getBlockEntity(pos) instanceof IronManSuitPlatformBlockEntity be) || !be.isFull() || !suitId.equals(be.storedSuitId())) {
			return no(p, "not_here", suitId);
		}
		if (be.suitIntegrity() <= 0f) {
			return no(p, "wrecked", suitId);
		}
		net.minecraft.world.entity.LivingEntity who = to == null ? null : SuitSendTo.find(p, to);
		float cost = who != null ? SuitSendTo.cost(pos, who) : cost(p, duty, pos);
		if (be.suitEnergy() < IronManEnergy.capacity(suitId) * cost) {
			return no(p, "low_charge", suitId);
		}
		if (duty == null && to == null && MicroRepeaterSchedule.plates(suitId) && MicroRepeaterCall.applies(p, com.projecthero.mod.ironman.suit.IronManSuits.byId(suitId), be)) {
			return MicroRepeaterCall.start(p, IronManSuits.byId(suitId), be); // v0.18.11 (user): steps off its platform and comes apart there
		}
		boolean own = duty == null && to == null && EveryMark.ownWay(suitId) && EveryMark.byVirus(p, suitId);
		Boolean off = own ? EveryMark.offRack(p, level, pos, be, suitId, cost) : null;
		if (off != null) {
			return off;
		}
		IronManSentryEntity s = LegionCalls.offRack(p, level, pos, suitId, cost);
		if (s == null) {
			return no(p, "no_room", suitId);
		}
		if (to != null) {
			if (!SuitSendTo.setOff(p, s, to, true)) {
				s.flyHome(pos);
				return false;
			}
			return true;
		}
		if (own) {
			if (!EveryMark.setOff(p, s, 0f)) {
				s.flyHome(pos);
				return false;
			}
		} else if (duty == null) {
			s.callTo(p, 0f);
		} else {
			s.giveDuty(duty, 0f);
		}
		said(p, duty, suitId);
		return true;
	}

	// ------------------------------------------------------------------ away charging

	/** {@code s} is nearly empty and its owner wants it to look after itself: home, for now. True when it went. */
	public static boolean goHomeLow(ServerPlayer p, IronManSentryEntity s) {
		if (!SuitOrders.of(p).goHomeLow().contains(s.suitId()) || !s.goHomeToCharge()) {
			return false;
		}
		SAID.put(p.getUUID(), "charging");
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.suit_duty.charging", EraThreeCall.name(s.suitId())).withStyle(ChatFormatting.GOLD), true);
		return true;
	}

	/** The suits with a post to go back to: on the platform they are kept charging, and at {@link #FULL} they leave. */
	private static void recharged(ServerPlayer p) {
		for (Map.Entry<String, SuitOrders.Post> e : SuitOrders.of(p).posts().entrySet()) {
			String suitId = e.getKey(), key = p.getUUID() + suitId;
			SuitOrders.Post post = e.getValue();
			StarkPlatformRegistry.Entry rack = null;
			for (StarkPlatformRegistry.Entry r : StarkPlatformRegistry.get(p.server).racksOf(p.getUUID())) {
				if (r.pieceMask() == 15 && r.suitId().equals(suitId) && r.dimension() == post.pos().dimension()) {
					rack = r;
				}
			}
			ServerLevel level = p.server.getLevel(post.pos().dimension());
			if (rack == null || level == null) {
				boolean flying = StarkSentryRegistry.get(p.server).ownedBy(p.getUUID()).stream().anyMatch(x -> x.suitId().equals(suitId) && x.dock().isPresent());
				if (flying) {
					MISSED.remove(key);
				} else if (MISSED.merge(key, 1, Integer::sum) >= GONE) {
					MISSED.remove(key);
					SuitOrders.change(p, o -> o.post(suitId, null)); // called, put on or taken away meanwhile: it is not going back
				}
				continue;
			}
			MISSED.remove(key);
			BlockPos at = rack.blockPos();
			LegionCalls.ticket(level, at); // (or it would never fill up)
			if (!level.isPositionEntityTicking(at) || !(level.getBlockEntity(at) instanceof IronManSuitPlatformBlockEntity be)
					|| be.suitEnergy() < IronManEnergy.capacity(suitId) * FULL) {
				continue;
			}
			SentryDuty duty = back(p, post);
			IronManSentryEntity s = LegionCalls.offRack(p, level, at, suitId, Math.min(FULL - SPARE, cost(p, duty, at)));
			if (s != null) { // (else something is in its way: again in a second)
				SuitOrders.change(p, o -> o.post(suitId, null));
				s.giveDuty(duty, 0f);
				SAID.put(p.getUUID(), "back");
				p.displayClientMessage(Component.translatable("message.projecthero.ironman.suit_duty.back", EraThreeCall.name(suitId)).withStyle(ChatFormatting.AQUA), true);
			}
		}
	}

	private static SentryDuty back(ServerPlayer p, SuitOrders.Post post) {
		BlockPos at = post.pos().pos();
		if (post.round()) {
			for (SuitOrders.Route r : SuitOrders.of(p).routes()) {
				if (r.name().equals(post.name()) && r.dimension() == post.pos().dimension() && r.points().size() >= SuitOrders.MIN_POINTS) {
					return SentryDuty.patrol(r.name(), r.points(), at);
				}
			}
			return SentryDuty.back(at, post.yaw(), post.mode()); // that round is gone: it stands guard where it was
		}
		return post.name().isEmpty() ? SentryDuty.back(at, post.yaw(), post.mode()) : SentryDuty.place(post.name(), at, post.yaw());
	}

	// ------------------------------------------------------------------ places

	/** Save where {@code p} stands under {@code name}. */
	public static void savePlace(ServerPlayer p, String name) {
		String said = net.minecraft.util.StringUtil.filterText(name).strip();
		if (said.isEmpty()) {
			return;
		}
		String cut = said.substring(0, Math.min(SuitOrders.NAME_LENGTH, said.length()));
		SuitOrders.Place now = new SuitOrders.Place(cut, GlobalPos.of(p.level().dimension(), p.blockPosition()), p.getYRot());
		List<SuitOrders.Place> all = new ArrayList<>(SuitOrders.of(p).places());
		int had = -1;
		for (int i = 0; i < all.size(); i++) {
			had = all.get(i).name().equals(cut) ? i : had;
		}
		if (had >= 0) {
			all.set(had, now);
		} else if (all.size() >= SuitOrders.MAX_PLACES) {
			SAID.put(p.getUUID(), "places_full");
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.suit_duty.places_full", SuitOrders.MAX_PLACES).withStyle(ChatFormatting.RED), true);
			return;
		} else {
			all.add(now);
		}
		SuitOrders.change(p, o -> o.places(all));
	}

	/** {@code suitId} to the saved place {@code name}. */
	public static boolean toPlace(ServerPlayer p, String suitId, String name) {
		for (SuitOrders.Place at : SuitOrders.of(p).places()) {
			if (at.name().equals(name)) {
				if (at.pos().dimension() != p.level().dimension()) {
					return no(p, "other_dimension", suitId);
				}
				SentryDuty duty = SentryDuty.place(name, at.pos().pos(), at.yaw());
				return StarboundCall.sendTo(p, suitId, duty) || send(p, suitId, duty);
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ patrols

	/** Where {@code p} stands is the next point of the round {@code name} (a new one, if there is none of that name here). */
	public static void addPoint(ServerPlayer p, String name) {
		String said = net.minecraft.util.StringUtil.filterText(name).strip();
		if (said.isEmpty()) {
			return;
		}
		String cut = said.substring(0, Math.min(SuitOrders.NAME_LENGTH, said.length()));
		List<SuitOrders.Route> all = new ArrayList<>(SuitOrders.of(p).routes());
		int had = -1;
		for (int i = 0; i < all.size(); i++) {
			had = all.get(i).name().equals(cut) ? i : had;
		}
		if (had < 0 && all.size() >= SuitOrders.MAX_ROUTES) {
			tell(p, "routes_full", SuitOrders.MAX_ROUTES);
			return;
		}
		if (had >= 0 && all.get(had).dimension() != p.level().dimension()) {
			tell(p, "route_elsewhere", cut);
			return;
		}
		List<BlockPos> points = new ArrayList<>(had < 0 ? List.of() : all.get(had).points());
		if (points.size() >= SuitOrders.MAX_POINTS) {
			tell(p, "points_full", SuitOrders.MAX_POINTS);
			return;
		}
		if (points.stream().anyMatch(x -> x.distSqr(p.blockPosition()) < 9)) {
			tell(p, "point_near", cut);
			return;
		}
		points.add(p.blockPosition());
		SuitOrders.Route now = new SuitOrders.Route(cut, p.level().dimension(), List.copyOf(points));
		if (had < 0) {
			all.add(now);
		} else {
			all.set(had, now);
		}
		SuitOrders.change(p, o -> o.routes(all));
		SAID.put(p.getUUID(), "point");
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.suit_duty.point", points.size(), cut).withStyle(ChatFormatting.AQUA), true);
	}

	private static void tell(ServerPlayer p, String key, Object arg) {
		SAID.put(p.getUUID(), key);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.suit_duty." + key, arg).withStyle(ChatFormatting.RED), true);
	}

	/** {@code suitId} on the round {@code name}. */
	public static boolean toRound(ServerPlayer p, String suitId, String name) {
		for (SuitOrders.Route r : SuitOrders.of(p).routes()) {
			if (r.name().equals(name)) {
				return r.dimension() != p.level().dimension() ? no(p, "other_dimension", suitId) : r.points().size() < SuitOrders.MIN_POINTS ? no(p, "points_few", suitId)
						: send(p, suitId, SentryDuty.patrol(name, r.points(), p.blockPosition()));
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ cargo

	/** {@code suitId} to the chests beside a platform of theirs and back with what they asked for. */
	public static boolean fetch(ServerPlayer p, String suitId) {
		if (SuitOrders.of(p).wanted().getOrDefault(suitId, List.of()).isEmpty()) {
			return no(p, "want_none", suitId);
		}
		IronManSentryEntity s = standing(p, suitId);
		StarkPlatformRegistry.Entry rack = s == null ? rack(p, suitId) : null;
		BlockPos pad = rack == null ? null : rack.blockPos();
		if (pad == null) {
			double best = Double.MAX_VALUE;
			for (StarkPlatformRegistry.Entry e : StarkPlatformRegistry.get(p.serverLevel()).docks(p.getUUID(), p.level().dimension())) {
				if (e.ownedBy(p.getUUID()) && !e.holdsAnything() && e.blockPos().distSqr(p.blockPosition()) < best) {
					best = e.blockPos().distSqr(p.blockPosition());
					pad = e.blockPos();
				}
			}
		}
		if (pad == null && s != null && !com.projecthero.mod.ironman.sorter.SorterStations.get(p.serverLevel()).near(s.blockPosition(), 50).isEmpty()) {
			return send(p, suitId, SentryDuty.fetch(null, s));
		}
		return pad == null ? no(p, "no_platform", suitId) : send(p, suitId, SentryDuty.fetch(pad, s));
	}

	// ------------------------------------------------------------------ favourites

	/** What {@code p} would want a suit for right now. */
	public static String need(ServerPlayer p) {
		return com.projecthero.mod.space.SpaceDimensions.isSpace(p.level().dimension()) ? "space" : p.level().dimension() == Level.NETHER ? "nether"
				: p.isUnderWater() ? "water" : "normal";
	}

	/** The favourite that would come: the one for this kind of place, else the everyday one; null when neither is on a platform here with charge for it. */
	public static String favourite(ServerPlayer p) {
		Map<String, String> all = SuitOrders.of(p).favourites();
		for (String what : List.of(need(p), "normal")) {
			String id = all.get(what);
			StarkPlatformRegistry.Entry rack = id == null ? null : rack(p, id);
			if (rack != null && rack.suitIntegrity() > 0f && rack.suitEnergy() >= IronManEnergy.capacity(id) * cost(p, null, rack.blockPos())) {
				return id;
			}
		}
		return null;
	}

	/** H tapped with nothing parked: the favourite comes off its platform, without any gear. */
	public static boolean callFavourite(ServerPlayer p) {
		String id = p.isShiftKeyDown() || EraThreeCall.anyParked(p) || EraThreeCall.coming(p) ? null : favourite(p);
		return id != null && send(p, id, null);
	}

	// ------------------------------------------------------------------ words

	public static void said(ServerPlayer p, SentryDuty duty, String suitId) {
		if (duty != null && duty.job() == SentryDuty.Job.PARTY) {
			return; // (it said so once for all of them)
		}
		String key = duty == null ? "coming" : duty.job() == SentryDuty.Job.PATROL ? "patrol" : duty.job() == SentryDuty.Job.FETCH ? "fetching" : "going";
		SAID.put(p.getUUID(), key);
		if (duty != null && duty.job() != SentryDuty.Job.PLACE) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.suit_duty." + key, EraThreeCall.name(suitId), duty.name()).withStyle(ChatFormatting.AQUA), true);
			return;
		}
		p.displayClientMessage((duty == null ? Component.translatable("message.projecthero.ironman.suit_duty.coming", EraThreeCall.name(suitId))
				: Component.translatable("message.projecthero.ironman.suit_duty.going", EraThreeCall.name(suitId), duty.name())).withStyle(ChatFormatting.AQUA), true);
	}

	/** Gametests: this was the last thing said. */
	public static void note(ServerPlayer p, String key) {
		SAID.put(p.getUUID(), key);
	}

	static boolean no(ServerPlayer p, String key, String suitId) {
		SAID.put(p.getUUID(), key);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.suit_duty." + key, EraThreeCall.name(suitId)).withStyle(ChatFormatting.RED), true);
		return false;
	}

	/** Gametests: the last line's key a player was shown, cleared by reading it. */
	public static String takeLastSaid(ServerPlayer p) {
		return SAID.remove(p.getUUID());
	}
}
