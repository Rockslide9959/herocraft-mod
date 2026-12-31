package com.projecthero.mod.ironman.suit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.LegionCalls;
import com.projecthero.mod.ironman.data.StarkPlatformRegistry;
import com.projecthero.mod.ironman.data.StarkSentryRegistry;
import com.projecthero.mod.ironman.data.StarkSuitReturnQueue;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.network.IronManSuitListPayload;
import com.projecthero.mod.server.DimensionLocks;
import com.projecthero.mod.server.ServerRulesText;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;

/**
 * v0.18.11 (user: "you should also be able to call the mark 13 space armour through dimensions"): the Mk XIII, parked or on a Suit Platform in
 * another dimension, comes to its owner ({@link StarboundRoute} finds the way, {@code entity.SentryCross} flies it). It costs a great deal of
 * its charge, so it is only ever called from the menu, where the price stands. Nothing is touched until the way is known and the suit is there.
 */
public final class StarboundCall {
	/** Share of its charge for each dimension it passes into, on top of a call's usual cost; and the most it ever takes. */
	public static final float CROSSING = 0.35f, MOST = 0.85f;
	/** Out of a sky it starts about this far off. */
	private static final double FROM_SKY = 150;
	private static final int LOCATE_TICKS = 240, SEARCH_TICKS = 1200;

	/** The Mk XIII somewhere else: a sentry ({@code sentry}), or racked at {@code pos}. {@code charge} / {@code integrity} below 0 = not known. */
	private record Abroad(UUID sentry, ResourceKey<Level> level, BlockPos pos, float charge, float integrity, com.projecthero.mod.ironman.storage.StoredSuits.Note stored) {
		Abroad(UUID sentry, ResourceKey<Level> level, BlockPos pos, float charge, float integrity) {
			this(sentry, level, pos, charge, integrity, null);
		}
	}

	private record Job(Abroad suit, ResourceKey<Level> to, StarboundRoute route, float cost, int start, com.projecthero.mod.ironman.entity.SentryDuty duty) {
	}

	private static final Map<UUID, Job> JOBS = new HashMap<>();
	/** Owner to the server tick their suit was last seen on its way between dimensions. */
	private static final Map<UUID, Integer> CROSSING_NOW = new HashMap<>();
	private static final Map<UUID, String> SAID = new HashMap<>();

	private StarboundCall() {
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (UUID id : List.copyOf(JOBS.keySet())) {
				ServerPlayer p = owner(server, id);
				if (p == null) {
					JOBS.remove(id);
				} else {
					tick(p);
				}
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			JOBS.remove(handler.getPlayer().getUUID());
			CROSSING_NOW.remove(handler.getPlayer().getUUID());
			SAID.remove(handler.getPlayer().getUUID());
		});
	}

	public static void clearSessionState() {
		JOBS.clear();
		CROSSING_NOW.clear();
		SAID.clear();
	}

	/** Wherever they are (found by level, so that mock players count), or null. */
	public static ServerPlayer owner(MinecraftServer server, UUID id) {
		if (id == null) {
			return null;
		}
		for (ServerLevel l : server.getAllLevels()) {
			if (l.getPlayerByUUID(id) instanceof ServerPlayer p && !p.isRemoved()) {
				return p;
			}
		}
		return null;
	}

	/** The suit in flight between dimensions reports itself every tick. */
	public static void crossing(MinecraftServer server, UUID owner) {
		CROSSING_NOW.put(owner, server.getTickCount());
	}

	/** Is it being got ready or on its way through? */
	public static boolean coming(ServerPlayer p) {
		return JOBS.containsKey(p.getUUID()) || p.server.getTickCount() - CROSSING_NOW.getOrDefault(p.getUUID(), Integer.MIN_VALUE / 2) < 60;
	}

	// ------------------------------------------------------------------ which, and what it takes

	/** Their Mk XIII in another dimension it could come from, the one parked last first, then a racked one; null with one in this dimension. */
	private static Abroad find(ServerPlayer p) {
		if (!TonyStark.hasPower(p)) {
			return null;
		}
		MinecraftServer server = p.server;
		Abroad best = null;
		for (StarkSentryRegistry.Entry e : StarkSentryRegistry.get(server).ownedBy(p.getUUID())) {
			if (!EraThree.STARBOUND.equals(e.suitId())) {
				continue;
			}
			if (e.dimension() == p.level().dimension()) {
				return null;
			}
			ServerLevel level = server.getLevel(e.dimension());
			if (best == null && level != null && StarboundRoute.open(e.dimension())) {
				IronManSentryEntity s = level.getEntity(e.sentry()) instanceof IronManSentryEntity i ? i : null;
				best = new Abroad(e.sentry(), e.dimension(), e.pos(), s == null ? -1f : s.reactorCharge() / IronManEnergy.capacity(e.suitId()),
						s == null ? -1f : s.integrity() / IronManEnergy.maxIntegrity(e.suitId()));
			}
		}
		if (best != null) {
			return best;
		}
		StarkPlatformRegistry platforms = StarkPlatformRegistry.get(server);
		for (ServerLevel level : server.getAllLevels()) {
			if (level == p.level() || !StarboundRoute.open(level.dimension())) {
				continue;
			}
			for (StarkPlatformRegistry.Entry e : platforms.platformsFor(p.getUUID(), level.dimension())) {
				float charge = e.suitEnergy() / IronManEnergy.capacity(EraThree.STARBOUND);
				if (e.pieceMask() == 15 && EraThree.STARBOUND.equals(e.suitId()) && (best == null || charge > best.charge())
						&& !StarkSuitReturnQueue.get(level).hasPendingFor(level, e.blockPos())) {
					best = new Abroad(null, level.dimension(), e.blockPos(), charge, e.suitIntegrity() / IronManEnergy.maxIntegrity(EraThree.STARBOUND));
				}
			}
		}
		for (ServerLevel level : best == null ? server.getAllLevels() : List.<ServerLevel>of()) { // v0.18.11 (user): last, one in a chest
			for (com.projecthero.mod.ironman.storage.StoredSuits.Note n : level == p.level() || !StarboundRoute.open(level.dimension()) ? List.<com.projecthero.mod.ironman.storage.StoredSuits.Note>of() : com.projecthero.mod.ironman.storage.StorageCall.in(p, level)) {
				if (n.whole() && EraThree.STARBOUND.equals(n.suitId()) && best == null) {
					best = new Abroad(null, level.dimension(), n.at().pos(), n.charge(), n.integrity(), n);
				}
			}
		}
		return best;
	}

	/** How far a call it counts as: through one portal, the way as measured on this side; out of a sky, from where it comes down. */
	private static double distance(ServerPlayer p, Abroad a) {
		ResourceKey<Level> to = p.level().dimension();
		if (StarboundRoute.portal(a.level(), to) && StarboundRoute.crossings(a.level(), to) == 1) {
			double s = DimensionType.getTeleportationScale(p.server.getLevel(a.level()).dimensionType(), p.level().dimensionType());
			return Math.hypot(a.pos().getX() * s - p.getX(), a.pos().getZ() * s - p.getZ());
		}
		return FROM_SKY;
	}

	/** The share of its charge the whole way takes. */
	public static float cost(int crossings, double distance) {
		return Math.min(MOST, crossings * CROSSING + EraThree.callCost(distance));
	}

	private static float cost(ServerPlayer p, Abroad a) {
		return cost(StarboundRoute.crossings(a.level(), p.level().dimension()), distance(p, a));
	}

	/** Why it can't come here at all, or null. */
	private static Component closed(ServerPlayer p, Abroad a) {
		if (!StarboundRoute.open(p.level().dimension())) {
			return line("closed", EraThreeCall.name(EraThree.STARBOUND)); // (an event's own place)
		}
		for (ResourceKey<Level> dim : StarboundRoute.through(a.level(), p.level().dimension())) {
			if (dim != p.level().dimension() && DimensionLocks.blocks(p.server, p, dim)) {
				return DimensionLocks.message(p.server, dim);
			}
		}
		return null;
	}

	/** Its card in the call menu, or null. */
	public static IronManSuitListPayload.Option option(ServerPlayer p) {
		Abroad a = coming(p) ? null : find(p);
		if (a == null || closed(p, a) != null) {
			return null;
		}
		boolean portal = StarboundRoute.portal(a.level(), p.level().dimension()), both = StarboundRoute.crossings(a.level(), p.level().dimension()) > 1;
		return new IronManSuitListPayload.Option(EraThree.STARBOUND, IronManSuitListPayload.SOURCE_ABROAD, a.charge(), a.integrity(), (int) distance(p, a),
				Math.round(cost(p, a) * 100f), a.level().location().toString(), both ? 2 : portal ? 1 : 0);
	}

	/** Is there one that could be called from the menu (its charge may still turn out too low)? */
	public static boolean canCome(ServerPlayer p) {
		IronManSuitListPayload.Option o = option(p);
		return o != null && (o.energyFrac() < 0f || o.integrityFrac() > 0f && Math.round(o.energyFrac() * 100f) >= o.cost());
	}

	/** Nothing in this dimension can come, and they are in a place it can't reach either: say so. */
	public static boolean explain(ServerPlayer p) {
		Abroad a = find(p);
		Component why = a == null ? null : closed(p, a);
		if (why == null) {
			return false;
		}
		tell(p, "closed", why);
		return true;
	}

	// ------------------------------------------------------------------ the call

	/** The menu's pick. */
	public static boolean call(ServerPlayer p) {
		return !IronManArmor.wearingAnyIronMan(p) && call(p, null);
	}

	/** v0.18.11 (user): {@code suitId} is the Mk XIII and in another dimension: from there to a place in this one. False = it isn't, try the ordinary way. */
	public static boolean sendTo(ServerPlayer p, String suitId, com.projecthero.mod.ironman.entity.SentryDuty duty) {
		return EraThree.STARBOUND.equals(suitId) && find(p) != null && call(p, duty);
	}

	private static boolean call(ServerPlayer p, com.projecthero.mod.ironman.entity.SentryDuty duty) {
		if (!TonyStark.hasPower(p) || EraThreeCall.coming(p)) {
			return false;
		}
		Abroad a = find(p);
		if (a == null) {
			return no(p, "lost");
		}
		Component shut = closed(p, a);
		if (shut != null) {
			tell(p, "closed", shut);
			return false;
		}
		float cost = cost(p, a);
		if (refuses(p, a.charge(), a.integrity(), cost)) {
			return false;
		}
		JOBS.put(p.getUUID(), new Job(a, p.level().dimension(), new StarboundRoute(p.server, a.level(), a.pos(), p.level().dimension(), p.blockPosition(), List.of()),
				cost, p.server.getTickCount(), duty));
		LegionCalls.ticket(p.server.getLevel(a.level()), a.pos());
		say(p, ChatFormatting.AQUA, "coming", EraThreeCall.name(EraThree.STARBOUND), ServerRulesText.dim(a.level()));
		return true;
	}

	private static boolean refuses(ServerPlayer p, float charge, float integrity, float cost) {
		if (charge < 0f) {
			return false; // (found out when its land is there)
		}
		if (integrity <= 0f) {
			no(p, "wrecked");
			return true;
		}
		if (charge < cost - 1.0e-4f) {
			say(p, ChatFormatting.RED, "low_charge", EraThreeCall.name(EraThree.STARBOUND), Math.round(cost * 100f), Math.round(charge * 100f));
			return true;
		}
		return false;
	}

	/** One tick of getting it ready. Public for the gametests. */
	public static void tick(ServerPlayer p) {
		Job j = JOBS.get(p.getUUID());
		if (j == null) {
			return;
		}
		ServerLevel level = p.server.getLevel(j.suit().level());
		int waited = p.server.getTickCount() - j.start();
		if (level == null || !p.isAlive() || j.duty() == null && IronManArmor.wearingAnyIronMan(p) || p.level().dimension() != j.to()) {
			JOBS.remove(p.getUUID()); // it never left
			if (p.isAlive() && p.level().dimension() != j.to()) {
				no(p, "moved");
			}
			return;
		}
		if (waited % 40 == 39) {
			LegionCalls.ticket(level, j.suit().pos());
		}
		StarboundRoute.State way = j.route().tick();
		if (way == StarboundRoute.State.NONE || waited > SEARCH_TICKS) {
			JOBS.remove(p.getUUID());
			say(p, ChatFormatting.RED, "no_portal", EraThreeCall.name(EraThree.STARBOUND), StarboundRoute.REACH);
			return;
		}
		boolean racked = j.suit().sentry() == null;
		IronManSentryEntity s = !racked && level.getEntity(j.suit().sentry()) instanceof IronManSentryEntity i && !i.isRemoved() ? i : null;
		if (racked ? !level.isPositionEntityTicking(j.suit().pos()) : s == null) {
			if (waited > LOCATE_TICKS) {
				JOBS.remove(p.getUUID());
				if (!racked && level.areEntitiesLoaded(new ChunkPos(j.suit().pos()).toLong())) {
					StarkSentryRegistry.get(p.server).remove(j.suit().sentry()); // its land is here and it isn't: a stale record
				}
				no(p, "lost");
			}
			return;
		}
		if (way != StarboundRoute.State.FOUND) {
			return;
		}
		JOBS.remove(p.getUUID());
		if (j.suit().stored() != null) {
			com.projecthero.mod.ironman.storage.StorageCall.start(p, j.suit().stored(), new OutOfBox(j.to(), j.route().legs(), j.cost(), j.duty())); // (a line has said why not)
			return;
		}
		if (racked) {
			s = LegionCalls.offRack(p, level, j.suit().pos(), EraThree.STARBOUND, j.cost());
			if (s == null) {
				no(p, "rack");
				return;
			}
			s.crossTo(p, 0f, j.route().legs());
			s.afterwards(j.duty());
			return;
		}
		if (s.phase() != IronManSentryEntity.PHASE_IDLE && !s.homebound() || s.busy()) {
			no(p, "busy");
		} else if (!refuses(p, s.reactorCharge() / IronManEnergy.capacity(s.suitId()), s.powered() || s.canWake() ? s.integrity() : 0f, j.cost())) {
			s.crossTo(p, j.cost(), new ArrayList<>(j.route().legs()));
			s.afterwards(j.duty());
		}
	}

	/** Out of a chest in its own dimension, and through to this one. */
	private record OutOfBox(ResourceKey<Level> to, List<StarboundRoute.Leg> legs, float share, com.projecthero.mod.ironman.entity.SentryDuty duty)
			implements com.projecthero.mod.ironman.storage.StorageCall.Job {
		@Override
		public boolean wanted(ServerPlayer p, ServerLevel box) {
			return p.level().dimension() == to && TonyStark.hasPower(p) && (duty != null || !IronManArmor.wearingAnyIronMan(p));
		}

		@Override
		public boolean go(ServerPlayer p, IronManSentryEntity s) {
			s.crossTo(p, share, new ArrayList<>(legs));
			s.afterwards(duty);
			return true;
		}

		@Override
		public float cost(ServerPlayer p, BlockPos from) {
			return share;
		}

		@Override
		public boolean toOwner() {
			return duty == null;
		}
	}

	// ------------------------------------------------------------------ words

	private static net.minecraft.network.chat.MutableComponent line(String key, Object... args) {
		return Component.translatable("message.projecthero.ironman.starbound_call." + key, args);
	}

	private static void tell(ServerPlayer p, String key, Component c) {
		SAID.put(p.getUUID(), key);
		p.displayClientMessage(c.copy().withStyle(ChatFormatting.RED), true);
	}

	public static void say(ServerPlayer p, ChatFormatting colour, String key, Object... args) {
		SAID.put(p.getUUID(), key);
		p.displayClientMessage(line(key, args).withStyle(colour), true);
	}

	/** {@code key}'s line about the suit, in red; always false. */
	public static boolean no(ServerPlayer p, String key) {
		say(p, ChatFormatting.RED, key, EraThreeCall.name(EraThree.STARBOUND));
		return false;
	}

	/** Gametests: the last line's key a player was shown, cleared by reading it. */
	public static String takeLastSaid(ServerPlayer p) {
		return SAID.remove(p.getUUID());
	}
}
