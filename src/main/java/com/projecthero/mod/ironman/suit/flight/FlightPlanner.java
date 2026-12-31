package com.projecthero.mod.ironman.suit.flight;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 suit flight: finds and keeps the way from a suit to its player. Three pieces, joined into one {@link FlightRoute}:
 * <ol>
 *   <li><b>the player's end</b>, searched from the player outwards: straight to the suit when it is near, else the shortest way from
 *       them to the open sky (out of the cave, the house, the tunnel). When there is none, the same search goes through walls to learn
 *       which opening would be nearest, and the way ends outside it.
 *       v0.18.11: before that -- never while there is any open way -- a second look may open doors and break a few soft blocks
 *       ({@link SoftBlocks}, {@code DIG});</li>
 *   <li><b>the suit's end</b>: out from wherever it stands to the open sky (or, with a roof over the whole world as in the Nether,
 *       block by block towards the player, chunk after chunk);</li>
 *   <li><b>the cruise</b> between the two, over the land as its chunks come in.</li>
 * </ol>
 * After that the player's own steps are added to the end -- where they walked, a part can fly -- and now and then a shorter way is
 * looked for. All searches run on {@link SearchPool} over copied blocks; this class only ever reads loaded chunks.
 */
final class FlightPlanner {
	enum Goal {
		/** Nothing known yet. */
		NONE,
		/** The player's end reaches the open sky. */
		SKY,
		/** No way in: the player's end stops outside. */
		SHUT,
		/** Open, but towards land that isn't loaded, under a roof: work towards the player from the suit's side. */
		OPEN,
		/** The route already runs all the way (or all the way to the waiting place). */
		JOINED
	}

	private enum Kind {
		GOAL, BREACH, LEG, DIG
	}

	private record Job(Kind kind, CompletableFuture<PathSearch.Result> result, WorldSnapshot snap, PathSearch.Request rq, int stage, long at,
			int epoch, int crumb, int cut, boolean toPlayer, int round, boolean near) {
	}

	/** A snapshot being gathered, a few chunks a tick. */
	private static final class Gather {
		Kind kind;
		WorldSnapshot snap;
		LongArrayList todo;
		int next, maxAge, stage, cut, missing;
		/** How often this look has been carried on into more land ({@link #grow}). */
		int round;
		long until;
		/** What the look before this one has explored already. */
		PathSearch from;
		/** How much land that one knew, and what more it wanted. */
		int had;
		java.util.Set<Long> wanted = java.util.Set.of();
		/** Land it would like as well, but doesn't wait for. */
		LongArrayList ahead = new LongArrayList();
		boolean toPlayer;
		/** A quick look from in front of a shut door ({@link #nearLook}). */
		boolean near;
	}

	/** Chunks copied a tick at most, and for how long at most (one always). */
	private static final int COPIES = 40;
	private static final long COPY_NANOS = 1_200_000L;
	/**
	 * Half the side of the searched square, in chunks, for a first look and a wider one, both in land that is there anyway. The third look, for a
	 * cave whose way out is far off, carries on from the second and loads only the chunks the cave really runs into ({@link #grow}), so far out.
	 */
	private static final int[] STAGES = { 2, 5, 20 };
	private static final int[] NODES = { 250_000, 1_200_000, 7_000_000 };
	private static final long[] NANOS = { 2_000_000_000L, 6_000_000_000L, 25_000_000_000L };
	private static final int WIDE = 2, ROUNDS = 45, GROW = 150, AHEAD = 60;
	/** After a widest look found nothing, only quick ones for this long (unless the player moves on). */
	private static final int REST = 600;
	/** A long search under a roof covers this many chunks ahead. */
	private static final int ROLL = 6;
	private static final double MARGIN = 9.0;

	final ServerLevel level;
	final FlightAir air;
	final FlightSize size;
	private final WorldSnapshot.Copies copies = new WorldSnapshot.Copies(), soft = new WorldSnapshot.Copies();
	/** The look that found the player shut in, while a way to dig in to them is looked for, and when that was last done. */
	private Job sealed;
	private long digAt = Long.MIN_VALUE / 2;
	private BlockPos stand;
	private final boolean roof;
	/** The search that is out only asks whether the parts are in a closed hole. */
	private boolean pocket;
	/** Soft blocks may be broken and doors opened when there is no open way. */
	boolean smash;
	/** A whole suit may open doors (until one turns out to be locked to it). */
	boolean hinges = true;

	FlightRoute route = new FlightRoute();
	private boolean tailSky;
	Goal goal = Goal.NONE;
	private List<Vec3> goalPts = List.of();
	private boolean[] goalBreak = new boolean[0];
	private Vec3 goalRoot = Vec3.ZERO;
	private long goalAt;
	private int goalCrumb;
	private long wideAt = Long.MIN_VALUE / 2;
	private Vec3 wideRoot = Vec3.ZERO;
	private Job job;
	/** A long look at the player's cave that waits until the parts have found their own way out, and whether they are off towards the player meanwhile. */
	private Job later;
	private boolean meanwhile;
	private Gather gather;
	private long retryAt, checkAt;
	/** The player has no way to them right now, and the parts know it. */
	boolean shut;
	/** Nothing leads on from the end of the way: the suit can't get out, or something shut behind them on the way ({@link #neverGotOut}). */
	boolean suitShut;
	private final Vec3 start;
	/** Where the suit stood is in the same closed place as they are now. */
	private boolean homeToo;

	/** Where the player has been since this flight began (places a body fits), and a count of the times they jumped away. */
	final List<Vec3> crumbs = new ArrayList<>();
	private int epoch;
	private Vec3 lastSeen;
	private final Long2IntOpenHashMap tried = new Long2IntOpenHashMap();
	private int fruitless;
	/** So many long looks that led nowhere, and they may go back where they came from. */
	private static final int PATIENCE = 3;
	/** In front of something shut only the near land is looked at (doors that open and shut again), with a long look every {@code REST_LEG} ticks. */
	private static final int REST_LEG = 200;
	private long wideLegAt, breachAt, breachRest;
	/** Under a roof: a long look found no way that brings the parts nearer, so they feel their way from dead end to dead end until this near. */
	private double lost = -1;
	/** The player's side was asked from here already (and goes on for ever too). */
	private boolean askedNear;
	/** Under a roof the parts only set off along an unfinished way that ends this much nearer. */
	private static final double GAIN = 24;
	private static final int DEEPER = 40, DEEP_NODES = 6_000_000;

	// ------------------------------------------------------------------ from one moving door to the next

	/** So long after the last shut door they are still taken to be on a way with more of those. */
	private static final int BETWEEN = 300, STRAGGLE = 2400;
	/** Without a change to the blocks round them they look again this often, in front of a shut door. */
	private static final int NEAR_REST = 20, NEAR_NODES = 60_000;
	private long doorsAt = Long.MIN_VALUE / 2, movedAt, sideAt, softAt;
	/** The place the last quick look was asked from while the way ended at a shut door, and how far along the foremost part is. */
	private Vec3 askedTail;
	private int leading;
	private final DoorWatch watch = new DoorWatch();
	private boolean opened;

	/** Shut in between two things that open and shut again (never under a roof over the whole world: that has a way of its own). */
	private boolean between(long now) {
		return !roof && now - doorsAt < BETWEEN;
	}

	/** Some of them may still be waiting behind a door the others came through. */
	private boolean pastDoors(long now) {
		return !roof && now - doorsAt < STRAGGLE;
	}

	/**
	 * In front of a shut door: is there a way on now, as far as the next one? Only the land close by, as it is this very moment, and always
	 * towards the player themself.
	 */
	private void nearLook(long now, Vec3 me) {
		opened = false;
		Gather g = gather(Kind.LEG, 0, now, me, route.size() - 1, NEAR_REST);
		g.until = now; // (what isn't loaded isn't waited for)
		g.toPlayer = true;
		g.near = true;
	}

	/** Its answer. Up to the next shut door if this one is open, else on waiting. */
	private void nearLeg(Job j, PathSearch.Result r, long now, Vec3 me) {
		boolean ends = goal == Goal.JOINED && shut && route.waiting;
		switch (r.status()) {
			case TARGET -> {
				append(j.snap, r.path(), r.path().length);
				finish(route, j.crumb);
				doorsAt = between(now) ? now : doorsAt;
				return;
			}
			case SKY -> { // out in the open: from here it is the usual way
				append(j.snap, r.path(), r.path().length);
				fruitless = 0;
				suitShut = false;
				tailSky = true;
				doorsAt = Long.MIN_VALUE / 2;
				return;
			}
			default -> {
			}
		}
		boolean sealed = r.status() == PathSearch.Status.SEALED;
		if (!sealed && !between(now)) {
			return; // (it goes on somewhere: nothing to wait for here)
		}
		long[] p = r.path();
		if (p.length > 4 && toTarget(j, p[0]) - toTarget(j, p[p.length - 1]) >= 1) {
			// a little back from the next shut door, so that nothing shuts on them
			append(j.snap, p, sealed && p.length > 8 ? p.length - 2 : p.length);
			doorsAt = movedAt = now;
			suitShut = false;
			fruitless = 1;
			opened = true;
			return;
		}
		if (sealed && smash && !j.snap.dig && now - softAt > 100) {
			softAt = now;
			Gather g = gather(Kind.LEG, 0, now, me, route.size() - 1, 20, true); // shut in by something soft?
			g.until = now;
			g.toPlayer = true;
			g.near = true;
			return;
		}
		if (sealed) {
			doorsAt = now;
			if (!ends) {
				homeToo = j.rq.homeReached || route.tail().distanceTo(start) < 2;
				suitShut = true;
				fruitless = Math.max(1, fruitless);
			}
		}
		if (watch.on(route.tail())) {
			retryAt = now + NEAR_REST;
		} else {
			watch.start(route.tail(), j.snap, cells(j.snap, route.tail()));
			watch.changed(level);
			retryAt = now + 1; // (something may have moved since that copy was taken: once more, then only when something does)
		}
	}

	/** No way on from the end of the way that is known of: from now on the blocks there are watched. */
	private void deadEnd(Job j, long now) {
		if (!between(now)) {
			movedAt = now;
		}
		doorsAt = now;
		if (!watch.on(route.tail())) {
			watch.start(route.tail(), j.snap, cells(j.snap, route.tail()));
			watch.changed(level);
		}
	}

	/** The blocks round the closed place they wait in: any change to one of them may be the door. */
	private final class DoorWatch {
		private static final int CELLS = 4000, MOST = 4000;
		private Vec3 from;
		private final it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap<net.minecraft.world.level.block.state.BlockState> seen =
				new it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap<>();
		private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

		boolean on(Vec3 tail) {
			return from != null && from.distanceToSqr(tail) < 0.01;
		}

		void start(Vec3 tail, WorldSnapshot s, long[] cells) {
			from = tail;
			seen.clear();
			var been = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
			LongArrayList todo = new LongArrayList();
			for (long c : cells) {
				been.add(c);
				todo.add(c);
			}
			for (int i = 0; i < todo.size() && i < CELLS && seen.size() < MOST; i++) {
				long c = todo.getLong(i);
				if ((info(s, c) & FlightGrid.PLAIN) == 0) {
					seen.put(c, null);
				}
				for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
					long n = FlightGrid.pack(FlightGrid.x(c) + d.getStepX(), FlightGrid.y(c) + d.getStepY(), FlightGrid.z(c) + d.getStepZ());
					int k = FlightGrid.kind(info(s, n));
					if (k == FlightGrid.SOLID || k == FlightGrid.OPEN && !linked(s, c, n)) {
						seen.put(n, null);
					} else if (k == FlightGrid.OPEN && been.add(n)) {
						todo.add(n);
					}
				}
			}
		}

		/** Has any of them changed since the last time? What lies round it is watched from now on too. */
		boolean changed(ServerLevel level) {
			LongArrayList news = null;
			for (var e : seen.long2ObjectEntrySet()) {
				long c = e.getLongKey();
				at.set(FlightGrid.x(c), FlightGrid.y(c), FlightGrid.z(c));
				if (!air.loaded(at.getX(), at.getZ())) {
					continue;
				}
				var now = level.getBlockState(at);
				if (e.getValue() != now) {
					if (e.getValue() != null && e.getValue().getCollisionShape(level, at) != now.getCollisionShape(level, at)) { // (not for water or growing grass)
						news = news == null ? new LongArrayList() : news;
						news.add(c);
					}
					e.setValue(now);
				}
			}
			if (news == null) {
				return false;
			}
			for (int i = 0; i < news.size(); i++) {
				long c = news.getLong(i);
				copies.drop(FlightGrid.x(c) >> 4, FlightGrid.z(c) >> 4);
				soft.drop(FlightGrid.x(c) >> 4, FlightGrid.z(c) >> 4);
				for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
					if (seen.size() < MOST * 2) {
						seen.putIfAbsent(FlightGrid.pack(FlightGrid.x(c) + d.getStepX(), FlightGrid.y(c) + d.getStepY(), FlightGrid.z(c) + d.getStepZ()), null);
					}
				}
			}
			return true;
		}
	}

	// counters for the trials
	int searches, replans;
	long nodes, searchNanos, longest;
	/** The last searches in short, for {@link SuitFlight#describe}. */
	final java.util.ArrayDeque<String> trace = new java.util.ArrayDeque<>();

	FlightPlanner(ServerLevel level, FlightAir air, FlightSize size, Vec3 start, boolean smash) {
		this.size = size;
		this.level = level;
		this.air = air;
		this.smash = smash;
		this.roof = level.dimensionType().hasCeiling();
		this.start = start;
		route.add(start, 0);
	}

	// ------------------------------------------------------------------ the player

	/** Shut in where the suit stood. (Between two doors half way there they wait for one to open.) */
	boolean neverGotOut() {
		return suitShut && homeToo;
	}

	/** Stopped by something shut on their own side of the way. */
	boolean held() {
		return fruitless > 1 || suitShut && !neverGotOut();
	}

	/** A place inside the player where a part's body fits (or just their middle). */
	Vec3 inside(Entity p) {
		if (size.tall()) {
			Vec3 v = size.centre(p.position());
			for (double r : new double[] { 0, 0.3, 0.6, 1.0 }) { // (a player in the air can be where a standing suit just doesn't fit)
				for (int y = -1; y <= 1; y++) {
					for (int x = -1; x <= 1; x++) {
						for (int z = -1; z <= 1; z++) {
							Vec3 w = v.add(x * r, y * r, z * r);
							if (air.free(w)) {
								return w;
							}
						}
					}
				}
			}
			return v.add(0, 0.5, 0);
		}
		double h = p.getBbHeight();
		for (double f : new double[] { 0.55, 0.75, 0.3 }) {
			Vec3 v = new Vec3(p.getX(), p.getY() + Math.max(air.HH + 0.02, h * f), p.getZ());
			if (air.free(v)) {
				return v;
			}
		}
		return new Vec3(p.getX(), p.getY() + h * 0.55, p.getZ());
	}

	private void crumb(Vec3 now) {
		if (lastSeen != null && lastSeen.distanceTo(now) > 12) {
			epoch++; // gone in a blink (a pearl, a command): their steps no longer lead to them
			crumbs.clear();
			lost = -1;
			askedNear = false;
			crumbs.add(now);
			goal = Goal.NONE;
			gather = null;
			route = route.cut(route.size() - 1); // (ends nowhere near them any more)
			tailSky = air.underSky(route.tail());
			replans++;
		} else if (crumbs.isEmpty() || crumbs.get(crumbs.size() - 1).distanceToSqr(now) > 0.36) {
			if (!crumbs.isEmpty()) {
				corner(crumbs.get(crumbs.size() - 1), now);
			}
			crumbs.add(now);
		}
		lastSeen = now;
	}

	/** They slid round a corner between two steps: the straight line would clip it, so go round it as they did. */
	private void corner(Vec3 a, Vec3 b) {
		if (air.sweep(a, b)) {
			return;
		}
		Vec3[][] ways = {
				{ new Vec3(a.x, b.y, a.z), new Vec3(b.x, b.y, a.z) }, { new Vec3(a.x, b.y, a.z), new Vec3(a.x, b.y, b.z) },
				{ new Vec3(b.x, a.y, a.z), new Vec3(b.x, a.y, b.z) }, { new Vec3(a.x, a.y, b.z), new Vec3(b.x, a.y, b.z) },
				{ new Vec3(b.x, a.y, a.z), new Vec3(b.x, b.y, a.z) }, { new Vec3(a.x, a.y, b.z), new Vec3(a.x, b.y, b.z) } };
		for (Vec3[] w : ways) {
			if (air.sweep(a, w[0]) && air.sweep(w[0], w[1]) && air.sweep(w[1], b)) {
				crumbs.add(w[0]);
				crumbs.add(w[1]);
				return;
			}
		}
	}

	// ------------------------------------------------------------------ every tick

	/** {@code lead}: how far along {@link #route} the foremost part has got (a point index); {@code front}: where it is. */
	void tick(Entity player, int lead, Vec3 front) {
		long now = level.getGameTime();
		Vec3 me = inside(player);
		stand = player.blockPosition();
		int had = crumbs.size(), was = epoch;
		crumb(me);
		if (was == epoch && route.complete) {
			for (int i = had; i < crumbs.size(); i++) {
				route.add(crumbs.get(i), 0);
			}
		}
		if (was != epoch) {
			lead = Math.min(lead, route.size() - 1);
		}
		leading = lead;
		if (between(now) && !route.complete && !tailSky) {
			if (watch.on(route.tail())) {
				opened |= watch.changed(level);
			}
			boolean out = gather != null || job != null, near = gather != null && gather.near || job != null && job.near;
			// a door moved: that comes before any longer look (unless those doors have led nowhere for a good while)
			if (opened && (!out || !near && now - movedAt < 3 * REST_LEG)) {
				job = null;
				nearLook(now, me);
			}
		}
		if (gather != null) {
			gatherSome(now, me);
		} else if (job != null) {
			if (job.result.isDone()) {
				Job j = job;
				job = null;
				PathSearch.Result r;
				try {
					r = j.result.join();
				} catch (RuntimeException e) {
					ProjectHeroMod.LOGGER.error("suit flight: a search failed", e);
					retryAt = now + 40;
					return;
				}
				searches++;
				nodes += r.nodes();
				searchNanos += r.nanos();
				longest = Math.max(longest, r.nanos());
				trace.add(j.kind.name().charAt(0) + "" + j.stage + r.status() + ":" + r.nodes() + "n" + r.nanos() / 1_000_000 + "ms" + j.snap.size() + "c@" + now % 100_000);
				if (trace.size() > 24) {
					trace.poll();
				}
				if (j.epoch == epoch) {
					handle(j, r, now, me, lead);
				}
			}
		} else if (now >= retryAt) {
			decide(now, me, lead, front);
		}
		if (tailSky && (goal == Goal.SKY || goal == Goal.SHUT)) {
			cruise(lead);
		}
	}

	private void decide(long now, Vec3 me, int lead, Vec3 front) {
		if (between(now) && !route.complete && !tailSky) {
			if (now - sideAt < REST_LEG) {
				nearLook(now, me);
				return;
			}
			sideAt = now; // now and then the long looks all the same: another way may have opened, or one from the player's side
		} else if (!roof && goal == Goal.JOINED && shut && route.waiting && route.tail() != askedTail && !air.underSky(route.tail())) {
			askedTail = route.tail(); // the way ends at something shut: are they shut in there as well?
			nearLook(now, me);
			return;
		}
		switch (goal) {
			case NONE -> {
				meanwhile = false;
				gather(Kind.GOAL, 0, now, me, route.size() - 1, 100);
			}
			case SKY, SHUT -> {
				if (later != null && (tailSky || suitShut)) {
					carryOn(now, me);
					return;
				}
				double far = Math.hypot(goalPts.get(0).x - front.x, goalPts.get(0).z - front.z);
				if (later == null && (now - goalAt > 100 && far < 170 && far > 40 || now - goalAt > 60 && goalRoot.distanceTo(me) > 28)) {
					goalAt = now; // (asked once per stretch)
					gather(Kind.GOAL, 0, now, me, sureCut(lead), 60);
				} else if (!tailSky) {
					gather(Kind.LEG, 0, now, me, route.size() - 1, fruitless > 0 && !roof ? 5 : 100).toPlayer = between(now);
				}
			}
			case OPEN -> gather(Kind.LEG, 0, now, me, route.size() - 1, 200).toPlayer = true;
			case JOINED -> {
				if (later != null) {
					carryOn(now, me);
					return;
				}
				if (meanwhile || !shut && !route.complete) { // the long look came to nothing (they jumped away, the suit flew past where it began, ...): start again
					meanwhile = false;
					gather(Kind.GOAL, 0, now, me, route.size() - 1, 100);
					return;
				}
				if (now < checkAt) {
					return;
				}
				int cut = Math.min(route.size() - 1, lead + 1);
				if (shut) {
					checkAt = now + 20;
					gather(Kind.GOAL, 0, now, me, cut, 10);
					return;
				}
				checkAt = now + 10;
				double left = route.left(cut), line = route.at(cut).distanceTo(me);
				if (left > 1.5 * line + 10 && left > 14) {
					checkAt = now + 30;
					gather(Kind.GOAL, 0, now, me, cut, 40);
				}
			}
		}
	}

	/** The first point the route may be cut at without taking it away under the parts' noses. */
	private int sureCut(int lead) {
		int k = Math.min(route.size() - 1, lead + 3);
		while (k < route.size() - 1 && !route.is(k, FlightRoute.FREE)) {
			k++;
		}
		return k;
	}

	// ------------------------------------------------------------------ gathering blocks

	private Gather gather(Kind kind, int stage, long now, Vec3 me, int cut, int maxAge) {
		return gather(kind, stage, now, me, cut, maxAge, kind == Kind.DIG);
	}

	private Gather gather(Kind kind, int stage, long now, Vec3 me, int cut, int maxAge, boolean dig) {
		Gather g = new Gather();
		g.kind = kind;
		g.stage = stage;
		g.cut = cut;
		g.maxAge = maxAge;
		g.snap = look(dig);
		g.until = now + 60;
		Vec3 t = route.at(Math.min(cut, route.size() - 1));
		int r = STAGES[stage];
		int px = Mth.floor(me.x) >> 4, pz = Mth.floor(me.z) >> 4, tx = Mth.floor(t.x) >> 4, tz = Mth.floor(t.z) >> 4;
		boolean near = Math.abs(px - tx) <= 10 && Math.abs(pz - tz) <= 10;
		int x0, x1, z0, z1;
		int cx, cz;
		if (kind == Kind.LEG) {
			cx = tx;
			cz = tz;
			if (roof) {
				double dx = me.x - t.x, dz = me.z - t.z, d = Math.max(1, Math.hypot(dx, dz)), ahead = Math.min(ROLL, d / 16 + 1);
				int fx = (int) Math.round(dx / d * ahead), fz = (int) Math.round(dz / d * ahead), side = 3 + stage * 2;
				x0 = tx + Math.min(0, fx) - side;
				x1 = tx + Math.max(0, fx) + side;
				z0 = tz + Math.min(0, fz) - side;
				z1 = tz + Math.max(0, fz) + side;
			} else {
				x0 = tx - r;
				x1 = tx + r;
				z0 = tz - r;
				z1 = tz + r;
			}
		} else {
			cx = px;
			cz = pz;
			x0 = px - r;
			x1 = px + r;
			z0 = pz - r;
			z1 = pz + r;
			if (near) {
				x0 = Math.min(x0, tx - 2);
				x1 = Math.max(x1, tx + 2);
				z0 = Math.min(z0, tz - 2);
				z1 = Math.max(z1, tz + 2);
			}
		}
		List<Long> all = new ArrayList<>();
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				all.add(ChunkPos.asLong(x, z));
			}
		}
		all.sort(Comparator.comparingInt(c -> {
			int dx = ChunkPos.getX(c) - cx, dz = ChunkPos.getZ(c) - cz;
			return dx * dx + dz * dz;
		}));
		g.todo = new LongArrayList(all);
		gather = g;
		return g;
	}

	private WorldSnapshot look(boolean dig) {
		WorldSnapshot s = new WorldSnapshot(level, dig, size);
		s.stand = stand;
		s.hinges &= hinges;
		return s;
	}

	private WorldSnapshot.Copies copies(WorldSnapshot s) {
		return s.dig ? soft : copies;
	}

	/** How far a look goes. Under a roof (the Nether) the open air never ends: a way that isn't found in a third of it is as good as none. */
	private int nodes(int stage) {
		return stage == WIDE && level.dimensionType().hasCeiling() ? NODES[WIDE] / 3 : NODES[stage];
	}

	/** Carry on a look that ran into land that isn't there: load just that, and look again. False when there is nothing more to load. */
	private boolean grow(Job j, long now, Vec3 me) {
		Vec3 c = j.kind == Kind.LEG ? route.at(Math.min(j.cut, route.size() - 1)) : me;
		int cx = Mth.floor(c.x) >> 4, cz = Mth.floor(c.z) >> 4, most = STAGES[WIDE];
		it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet more = new it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet();
		for (int ring = 0; ring <= (j.round > 1 ? 2 : 1); ring++) { // what it touched, then the ones next to those
			for (long w : j.rq.wanted) {
				for (int x = -ring; x <= ring; x++) {
					for (int z = -ring; z <= ring; z++) {
						int wx = FlightGrid.x(w) + x, wz = FlightGrid.z(w) + z;
						if (more.size() < GROW && Math.abs(wx - cx) <= most && Math.abs(wz - cz) <= most && !j.snap.has(wx, wz)) {
							more.add(ChunkPos.asLong(wx, wz));
						}
					}
				}
			}
			if (ring == 0 && more.isEmpty() && j.stage == WIDE && !(j.rq.keepLimit && j.rq.kept != null)) {
				return false;
			}
		}
		if (j.round >= ROUNDS) {
			return false;
		}
		Gather g = new Gather();
		g.kind = j.kind;
		g.stage = WIDE;
		g.cut = j.cut;
		g.maxAge = 400;
		g.snap = j.snap;
		g.toPlayer = j.toPlayer;
		g.round = j.round + 1;
		g.from = j.rq.kept;
		g.had = j.snap.size();
		g.wanted = j.rq.wanted;
		g.until = now + 160;
		g.todo = new LongArrayList(more);
		// and what lies round it: the cave most likely goes on there, and land takes long to be made
		var ahead = new it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet();
		for (long w : more) {
			for (int x = -1; x <= 1; x++) {
				for (int z = -1; z <= 1; z++) {
					int wx = ChunkPos.getX(w) + x, wz = ChunkPos.getZ(w) + z;
					if (ahead.size() < AHEAD && Math.abs(wx - cx) <= most && Math.abs(wz - cz) <= most && !j.snap.has(wx, wz) && !more.contains(ChunkPos.asLong(wx, wz))) {
						ahead.add(ChunkPos.asLong(wx, wz));
					}
				}
			}
		}
		g.ahead = new LongArrayList(ahead);
		gather = g;
		return true;
	}

	private void carryOn(long now, Vec3 me) {
		Job j = later;
		later = null;
		if (j.epoch != epoch || !grow(j, now, me)) {
			meanwhile = false;
			goal = Goal.NONE;
		}
	}

	private void growSome(Gather g, long now, Vec3 me) {
		WorldSnapshot.Copies copies = copies(g.snap);
		int before = copies.copied;
		long t0 = System.nanoTime();
		LongArrayList left = new LongArrayList();
		for (int i = 0; i < g.todo.size(); i++) {
			long c = g.todo.getLong(i);
			int x = ChunkPos.getX(c), z = ChunkPos.getZ(c);
			boolean busy = copies.copied - before >= COPIES || copies.copied > before && System.nanoTime() - t0 > COPY_NANOS;
			if (busy || !g.snap.add(level, x, z, copies, g.maxAge)) {
				FlightTickets.want(level, x, z);
				left.add(c);
			}
		}
		g.next += g.todo.size() - left.size();
		g.todo = left;
		LongArrayList rest = new LongArrayList();
		for (int i = 0; i < g.ahead.size(); i++) {
			long c = g.ahead.getLong(i);
			int x = ChunkPos.getX(c), z = ChunkPos.getZ(c);
			boolean busy = copies.copied - before >= COPIES || copies.copied > before && System.nanoTime() - t0 > COPY_NANOS;
			if (busy || !g.snap.add(level, x, z, copies, g.maxAge)) {
				FlightTickets.want(level, x, z);
				rest.add(c);
			}
		}
		g.ahead = rest;
		// all there, or most of it and the rest is slow to come
		// (nothing new: the same look again would tell nothing -- wait for it, up to half a minute)
		if (left.isEmpty() || now > g.until - 140 && g.next >= Math.min(left.size(), 8) || now > g.until && g.next > 0 || now > g.until + 440) {
			if (g.next == 0 && !left.isEmpty()) {
				g.round = ROUNDS; // nothing comes: this is the last look
			}
			gather = null;
			submit(g, now, me);
		}
	}

	private void gatherSome(long now, Vec3 me) {
		Gather g = gather;
		if (g.round > 0) {
			growSome(g, now, me);
			return;
		}
		WorldSnapshot.Copies copies = copies(g.snap);
		int before = copies.copied;
		long t0 = System.nanoTime();
		boolean wait = g.kind == Kind.LEG && now < g.until; // land that may still be loading
		while (g.next < g.todo.size() && copies.copied - before < COPIES && (copies.copied == before || System.nanoTime() - t0 < COPY_NANOS)) {
			long c = g.todo.getLong(g.next);
			int x = ChunkPos.getX(c), z = ChunkPos.getZ(c);
			if (!g.snap.add(level, x, z, copies, g.maxAge)) {
				if (wait) {
					for (int i = g.next, n = 0; i < g.todo.size() && n < 12; i++, n++) { // (this one and the next few, so they load side by side)
						FlightTickets.want(level, ChunkPos.getX(g.todo.getLong(i)), ChunkPos.getZ(g.todo.getLong(i)));
					}
					g.missing++;
					if (g.missing < 40 || g.next == 0) {
						return; // come back next tick for the same chunk
					}
				}
			}
			g.missing = 0;
			g.next++;
		}
		if (g.next >= g.todo.size()) {
			gather = null;
			submit(g, now, me);
		}
	}

	// ------------------------------------------------------------------ asking

	private void submit(Gather g, long now, Vec3 me) {
		pocket &= g.kind == Kind.LEG;
		PathSearch.Request rq = new PathSearch.Request();
		Vec3 t = route.at(Math.min(g.cut, route.size() - 1));
		rq.sky = g.near && goal == Goal.JOINED ? -1f : 0f; // (once at the last door, not out and round again)
		rq.wanted = new java.util.HashSet<>();
		rq.keep = g.kind != Kind.BREACH && g.kind != Kind.DIG;
		rq.from = g.from;
		if (g.from != null && g.snap.size() == g.had) {
			rq.sameLand = true;
			rq.wanted.addAll(g.wanted);
		}
		rq.maxNodes = g.near ? NEAR_NODES : pocket ? NODES[0] : nodes(g.stage);
		rq.maxNanos = NANOS[g.stage];
		if (g.kind == Kind.LEG) {
			rq.starts = cells(g.snap, t);
			long[] home = cells(g.snap, start);
			rq.home = home.length > 0 ? home[0] : 0L;
			Vec3 to = g.toPlayer ? me : goalPts.get(0);
			target(rq, g.snap, to);
			if (!roof && (g.near || shut || goal == Goal.SHUT && !meanwhile || fruitless <= PATIENCE)) {
				rq.been = been();
			}
			if (roof && lost >= 0) {
				rq.tried = c -> tried.get(c) * 40.0;
			}
			if (roof && lost < 0 && goal == Goal.OPEN && !pocket) {
				rq.keepLimit = true;
				if (g.round > 0) {
					rq.maxNodes = DEEP_NODES;
					rq.maxNanos = NANOS[0];
				}
			}
		} else {
			rq.starts = cells(g.snap, me);
			target(rq, g.snap, t);
			rq.breach = g.kind == Kind.BREACH;
			if (rq.breach || g.kind == Kind.DIG) {
				rq.maxNodes = 700_000;
			}
		}
		rq.cruiseY = Mth.floor(Math.max(t.y, me.y));
		if (rq.starts.length == 0) {
			if (g.kind == Kind.LEG) {
				retryAt = now + (g.near ? 4 : 20);
				copies.clear();
				soft.clear();
				if (pocket) {
					pocket = false;
					gather(Kind.GOAL, 1, now, me, route.size() - 1, 100);
				}
				return;
			}
			// the player is somewhere no part fits (in a block, in a one-pixel gap): start from the cell they are in all the same
			rq.starts = new long[] { FlightGrid.pack(Mth.floor(me.x), Mth.floor(me.y), Mth.floor(me.z)) };
		}
		// (the search reads tried from another thread: hand it a copy)
		if (rq.tried != null) {
			Long2IntOpenHashMap copy = new Long2IntOpenHashMap(tried);
			rq.tried = c -> copy.get(c) * 40.0;
		}
		job = new Job(g.kind, SearchPool.submit(g.snap, rq), g.snap, rq, g.stage, now, epoch, crumbs.size() - 1, g.cut, g.toPlayer, g.round, g.near);
	}

	/**
	 * Where the way has been, a little round it, but for its last stretch. In a long tunnel shut at the far end the only land not looked
	 * at yet is what lies behind them: going there, and forward again from there, is how a suit flew back and forth for ever. They go as near
	 * as they get and look again from there. (Back it is only when that has come to nothing for a while and the player isn't shut in.)
	 */
	private it.unimi.dsi.fastutil.longs.LongOpenHashSet been() {
		var out = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
		Vec3 tail = route.tail();
		long last = Long.MIN_VALUE;
		double last2 = fruitless > 0 ? 24 * 24 : 64 * 64; // (a near look ends 32 blocks off)
		for (int i = 0; i < route.size(); i++) {
			Vec3 p = route.at(i);
			int x = Mth.floor(p.x) >> 4, y = Mth.floor(p.y) >> 4, z = Mth.floor(p.z) >> 4;
			long k = FlightGrid.pack(x, y, z);
			if (k == last || route.is(i, FlightRoute.FREE) || p.distanceToSqr(tail) < last2) {
				continue;
			}
			last = k;
			for (int a = -1; a <= 1; a++) {
				for (int b = -1; b <= 1; b++) {
					for (int c = -1; c <= 1; c++) {
						out.add(FlightGrid.pack(x + a, y + b, z + c));
					}
				}
			}
		}
		return out;
	}

	private static void target(PathSearch.Request rq, WorldSnapshot snap, Vec3 p) {
		long[] c = cells(snap, p);
		long k = c.length > 0 ? c[0] : FlightGrid.pack(Mth.floor(p.x), Mth.floor(p.y), Mth.floor(p.z));
		rq.tx = FlightGrid.x(k);
		rq.ty = FlightGrid.y(k);
		rq.tz = FlightGrid.z(k);
	}

	/** The open cells a body at {@code p} can start from: its own, else the ones it touches. */
	private static long[] cells(WorldSnapshot snap, Vec3 p) {
		int x = Mth.floor(p.x), y = Mth.floor(p.y), z = Mth.floor(p.z);
		if (FlightGrid.kind(snap.info(x, y, z)) == FlightGrid.OPEN) {
			return new long[] { FlightGrid.pack(x, y, z) };
		}
		LongArrayList out = new LongArrayList();
		int x0 = Mth.floor(p.x - 0.45), x1 = Mth.floor(p.x + 0.45), y0 = Mth.floor(p.y - 0.8), y1 = Mth.floor(p.y + 0.8),
				z0 = Mth.floor(p.z - 0.45), z1 = Mth.floor(p.z + 0.45);
		for (int i = x0; i <= x1; i++) {
			for (int j = y0; j <= y1; j++) {
				for (int k = z0; k <= z1; k++) {
					if (FlightGrid.kind(snap.info(i, j, k)) == FlightGrid.OPEN) {
						out.add(FlightGrid.pack(i, j, k));
					}
				}
			}
		}
		return out.toLongArray();
	}

	// ------------------------------------------------------------------ answers

	private void handle(Job j, PathSearch.Result r, long now, Vec3 me, int lead) {
		if (j.kind == Kind.LEG) {
			if (j.near) {
				nearLeg(j, r, now, me);
			} else {
				leg(j, r, now);
			}
			return;
		}
		if (j.cut < route.size() && j.cut < lead) {
			// the parts have flown past the point this was asked for
			if (r.status() == PathSearch.Status.TARGET) {
				return; // (and it leads just there: ask again from further on)
			}
			j = new Job(j.kind, j.result, j.snap, j.rq, j.stage, j.at, j.epoch, j.crumb, sureCut(lead), j.toPlayer, j.round, j.near);
		}
		if (j.kind == Kind.BREACH) {
			breach(j, r, now, me);
			return;
		}
		if (j.kind == Kind.DIG && (!r.found() || j.stage == 0 && j.rq.edge + PathSearch.DIG_COST < r.cost())) {
			undug(j, r, now, me);
			return;
		}
		boolean joined = goal == Goal.JOINED && !shut && !meanwhile && route.complete;
		switch (r.status()) {
			case TARGET -> {
				if (joined && r.path().length > route.left(j.cut) * 0.9) {
					checkAt = now + 60; // the way we have is as good
					return;
				}
				FlightRoute n = cutTo(j.cut);
				List<Vec3> way = points(j.snap, r.path(), true);
				boolean[] br = breaks(j.snap, r.path(), true);
				for (int i = 0; i < way.size(); i++) {
					n.add(way.get(i), br[i] ? FlightRoute.BREAK : 0);
				}
				finish(n, j.crumb);
			}
			case SKY -> {
				meanwhile = false;
				if (joined && !air.underSky(route.at(j.cut))) {
					checkAt = now + 60;
					return; // (they are deep in already: carry on along the player's steps)
				}
				goalPts = points(j.snap, r.path(), true);
				goalBreak = breaks(j.snap, r.path(), true);
				goalRoot = me;
				goalAt = now;
				goalCrumb = j.crumb;
				goal = Goal.SKY;
				shut = false;
				cutTo(j.cut);
			}
			case EDGE, LIMIT -> {
				if (joined) {
					checkAt = now + 100;
					return;
				}
				if (shut && goal == Goal.JOINED && j.stage > 0 && now - wideAt < REST && wideRoot.distanceTo(me) < 12) {
					checkAt = now + Math.max(40, r.nanos() * 3 / 50_000_000L); // looked everywhere a moment ago: nothing new close by
					return;
				}
				Vec3 t = route.at(Math.min(j.cut, route.size() - 1));
				boolean near = Math.max(Math.abs(t.x - me.x), Math.abs(t.z - me.z)) < 150;
				if (roof && !near) {
					goal = Goal.OPEN;
					shut = false;
				} else if (j.stage == 0 && roof && route.size() == 1) {
					// before looking far and wide from the player's side (it never ends under a roof): are the parts themselves in a closed hole?
					pocket = true;
					gather(Kind.LEG, 1, now, me, route.size() - 1, 100).toPlayer = true;
				} else if (j.stage == 0) {
					gather(Kind.GOAL, 1, now, me, j.cut, 100);
				} else if ((j.stage == 1 || r.status() == PathSearch.Status.EDGE) && grow(j, now, me)) {
					int top = air.top(Mth.floor(me.x), Mth.floor(me.z));
					if (goal == Goal.NONE && !roof && top != Integer.MIN_VALUE) {
						goalPts = List.of(new Vec3(Mth.floor(me.x) + 0.5, top + 1.5, Mth.floor(me.z) + 0.5)); // a long look: set off towards them meanwhile
						goalBreak = new boolean[1];
						goalRoot = me;
						goalAt = now;
						goalCrumb = j.crumb;
						goal = Goal.SHUT;
						meanwhile = true;
						if (!tailSky) {
							gather = null; // their own way out first
							later = j;
						}
					}
				} else if (roof) {
					goal = Goal.OPEN;
					shut = false;
				} else {
					wideAt = now;
					wideRoot = me;
					noWay(j, now, me);
				}
			}
			case SEALED -> {
				if (shut && goal == Goal.JOINED && goalRoot.distanceTo(me) < 5) {
					if (smash && now - digAt > 100 || due(now)) { // (they may have dug down to something softer, or a door on the way stands open now)
						noWay(j, now, me);
						return;
					}
					checkAt = now + Math.max(20, r.nanos() * 3 / 50_000_000L); // still no way in: keep waiting where we are
					return;
				}
				noWay(j, now, me);
			}
		}
	}

	/** There is no open way. If anything may be broken, look for a way through soft blocks; else for the best place to wait. */
	private void noWay(Job j, long now, Vec3 me) {
		if (!smash) {
			again(Kind.BREACH, j, now, me);
			return;
		}
		sealed = j;
		digAt = now;
		gather(Kind.DIG, 0, now, me, j.cut, 20);
	}

	/** Nothing soft enough to come through (or, from a first look, maybe an easier way just past its edge). */
	private void undug(Job j, PathSearch.Result r, long now, Vec3 me) {
		if (j.stage == 0 && r.touchedUnknown()) {
			gather(Kind.DIG, 1, now, me, j.cut, 20);
			return;
		}
		Vec3 t = route.at(Math.min(j.cut, route.size() - 1));
		if (roof && r.status() == PathSearch.Status.EDGE && Math.max(Math.abs(t.x - me.x), Math.abs(t.z - me.z)) >= 150) {
			goal = Goal.OPEN; // it does come out somewhere: go there first
			shut = false;
			return;
		}
		Job s = sealed;
		sealed = null;
		if (shut && goal == Goal.JOINED && goalRoot.distanceTo(me) < 5 && !due(now) || s == null) {
			checkAt = now + 20;
			retryAt = s == null ? now + 20 : retryAt;
			return;
		}
		again(Kind.BREACH, s, now, me);
	}

	/** Waiting at a shut door with more of them behind it: time to see whether the first is open now, and so to wait at the next one? */
	private boolean due(long now) {
		return now - breachAt > breachRest;
	}

	private void again(Kind kind, Job j, long now, Vec3 me) {
		Gather g = gather(kind, j.stage, now, me, j.cut, 100, j.snap.dig);
		g.snap = j.snap;
		g.next = g.todo.size(); // the same blocks will do
	}

	/** No way in: the way there would be if walls could be flown through, up to the first wall. */
	private void breach(Job j, PathSearch.Result r, long now, Vec3 me) {
		boolean waits = shut && goal == Goal.JOINED && goalRoot.distanceTo(me) < 5;
		if (waits) {
			breachAt = now;
			breachRest = Math.max(60, r.nanos() * 4 / 50_000_000L);
			if (j.stage == 0 && r.status() != PathSearch.Status.TARGET) {
				gather(Kind.BREACH, 1, now, me, j.cut, 5);
				return;
			}
			if (r.status() != PathSearch.Status.TARGET) {
				checkAt = now + 20; // waiting already, and nowhere better to
				return;
			}
		} else if (j.rq.edge < PathSearch.WALL_COST && (!r.found() || j.rq.edge + PathSearch.DOOR_COST / 2 < r.cost())) {
			// a way through fewer walls (a shut door) that runs on past the land looked at is the better place to wait: see where it goes first
			if (j.stage == 0) {
				gather(Kind.BREACH, 1, now, me, j.cut, 100);
				return;
			}
			if ((j.stage == 1 || j.round > 0 && j.round < 4) && grow(j, now, me)) {
				return;
			}
		}
		shut = true;
		meanwhile = false;
		goalRoot = me;
		goalAt = now;
		goalCrumb = j.crumb;
		if (r.found()) {
			long[] p = r.path(); // from the player outwards
			int k = p.length - 1;
			while (k > 0 && FlightGrid.kind(info(j.snap, p[k - 1])) == FlightGrid.OPEN && linked(j.snap, p[k], p[k - 1])) {
				k--;
			}
			long[] outside = java.util.Arrays.copyOfRange(p, k, p.length);
			List<Vec3> way = points(j.snap, outside, true);
			boolean[] br = breaks(j.snap, outside, true);
			if (r.status() == PathSearch.Status.TARGET) {
				fruitless = 0;
				if (waits && way.get(way.size() - 1).distanceTo(route.tail()) < 3) {
					checkAt = now + 20; // still the same door
					return;
				}
				FlightRoute n = cutTo(j.cut);
				for (int i = 0; i < way.size(); i++) {
					n.add(way.get(i), br[i] ? FlightRoute.BREAK : 0);
				}
				n.waiting = true;
				goal = Goal.JOINED;
				checkAt = now + 20;
				return;
			}
			goalPts = way;
			goalBreak = br;
		} else {
			// too deep to tell: over their heads
			int top = air.top(Mth.floor(me.x), Mth.floor(me.z));
			if (roof || top == Integer.MIN_VALUE) {
				route.waiting = true;
				goal = Goal.JOINED;
				checkAt = now + 100;
				return;
			}
			goalPts = List.of(new Vec3(Mth.floor(me.x) + 0.5, top + 1.5, Mth.floor(me.z) + 0.5));
			goalBreak = new boolean[1];
		}
		goal = Goal.SHUT;
		cutTo(j.cut);
	}

	/** The suit's own end: out to the sky, or on under the roof. */
	private void leg(Job j, PathSearch.Result r, long now) {
		suitShut = false;
		boolean first = pocket;
		pocket = false;
		if (first && (r.status() == PathSearch.Status.EDGE || r.status() == PathSearch.Status.LIMIT)) {
			if (r.status() == PathSearch.Status.EDGE && j.round < 8 && grow(j, now, Vec3.ZERO)) {
				pocket = true; // only land that wasn't there yet: see that first
				return;
			}
			gather(Kind.GOAL, 1, now, crumbs.get(crumbs.size() - 1), route.size() - 1, 100);
			return;
		}
		if (r.found()) {
			fruitless = 0;
		}
		switch (r.status()) {
			case TARGET -> {
				append(j.snap, r.path(), r.path().length);
				if (j.toPlayer) {
					finish(route, j.crumb);
				} else {
					joinGoal();
				}
			}
			case SKY -> {
				append(j.snap, r.path(), r.path().length);
				tailSky = true;
				if (goal == Goal.OPEN) {
					goal = Goal.NONE;
				}
			}
			case EDGE, LIMIT -> {
				if (!roof && j.stage == 0 && fruitless > 0) {
					long[] p = r.path();
					if (p.length > 4 && toTarget(j, p[0]) - toTarget(j, p[p.length - 1]) >= 1) { // it opened: go, before it shuts again
						append(j.snap, p, r.status() == PathSearch.Status.EDGE ? p.length : p.length - 2);
						return;
					}
					if (now - wideLegAt < REST_LEG) {
						retryAt = now + 10;
						return;
					}
				}
				if (!roof && j.stage == 0) {
					long[] p = r.path();
					if (toTarget(j, p[0]) - toTarget(j, p[p.length - 1]) < 1) {
						deadEnd(j, now); // a shut door, with the way they came open behind them? If it opens during the long look, that comes first
					}
					gather(Kind.LEG, 1, now, Vec3.ZERO, route.size() - 1, 100, j.snap.dig).toPlayer = j.toPlayer;
					return;
				}
				if (!roof && (j.stage == 1 || r.status() == PathSearch.Status.EDGE) && grow(j, now, Vec3.ZERO)) {
					return;
				}
				long[] p = r.path();
				if (roof && goal == Goal.OPEN) {
					// an unfinished way is only worth flying when it ends nearer to them; else look on from here until one does.
					// (Going to the nearest dead end each time is how a suit flies back and forth in front of a wall for ever.)
					double from = toTarget(j, p[0]), to = toTarget(j, p[p.length - 1]);
					if (lost >= 0 && to < lost - GAIN) {
						lost = -1;
						tried.clear();
					} else if (lost < 0 && from - to < Math.min(GAIN, from * 0.3)) {
						if (!askedNear && from < 150) {
							askedNear = true; // this near, look from their side first: a closed place shows at once there
							goal = Goal.NONE;
							return;
						}
						if (j.round < DEEPER && r.nodes() < DEEP_NODES && grow(j, now, Vec3.ZERO)) {
							return;
						}
						lost = from;
					} else {
						askedNear = false;
					}
				}
				int n = r.status() == PathSearch.Status.EDGE ? p.length : Math.max(1, p.length - 2);
				append(j.snap, p, n);
				for (int i = 0; i < n; i += 6) {
					tried.addTo(FlightGrid.pack(FlightGrid.x(p[i]) >> 3, FlightGrid.y(p[i]) >> 3, FlightGrid.z(p[i]) >> 3), 1);
				}
				fruitless = n < 8 ? fruitless + 1 : 0;
				if (!roof && fruitless > 0) {
					sideAt = now;
					deadEnd(j, now);
				}
				wideLegAt = now;
				retryAt = now + (fruitless > 2 ? 40 : 0);
				if (goal == Goal.OPEN && !roof) {
					goal = Goal.NONE;
				} else if (!roof && fruitless > 0 && now - goalAt > 2 * REST_LEG) {
					goal = Goal.NONE; // stuck in front of something: has a way opened on the player's side?
				} else if (roof && goal == Goal.OPEN) {
					// near enough for the player's own search to reach us? then ask that way round
					Vec3 t = route.tail();
					if (Math.max(Math.abs(t.x - crumbs.get(crumbs.size() - 1).x), Math.abs(t.z - crumbs.get(crumbs.size() - 1).z)) < 150
							&& fruitless > 0) {
						goal = Goal.NONE;
					}
				}
			}
			case SEALED -> {
				long[] p = r.path();
				homeToo = j.rq.homeReached || route.tail().distanceTo(start) < 2;
				if (!roof && !homeToo && p.length > 4 && toTarget(j, p[0]) - toTarget(j, p[p.length - 1]) >= 1) {
					append(j.snap, p, p.length); // shut further on as well, but a door has opened: up to the next one
					return;
				}
				if (smash && !j.snap.dig) {
					gather(Kind.LEG, 0, now, crumbs.get(crumbs.size() - 1), route.size() - 1, 20, true).toPlayer = j.toPlayer; // shut in by something soft?
					return;
				}
				suitShut = true;
				if (!neverGotOut()) {
					fruitless = Math.max(1, fruitless); // between two shut doors: look often, at the blocks as they are now
				}
				copies.clear();
				soft.clear();
				if (!roof && !neverGotOut()) {
					if (!between(now)) {
						movedAt = sideAt = now;
					}
					doorsAt = softAt = now;
					opened = true;
				}
				retryAt = now + (fruitless > 0 ? 10 : 40);
				if (goal == Goal.OPEN) {
					goal = Goal.NONE;
				}
			}
		}
	}

	private static double toTarget(Job j, long c) {
		double x = FlightGrid.x(c) - j.rq.tx, y = FlightGrid.y(c) - j.rq.ty, z = FlightGrid.z(c) - j.rq.tz;
		return Math.sqrt(x * x + y * y + z * z);
	}

	private static int info(WorldSnapshot s, long c) {
		return s.info(FlightGrid.x(c), FlightGrid.y(c), FlightGrid.z(c));
	}

	private static boolean linked(WorldSnapshot s, long a, long b) {
		int x = FlightGrid.x(a), y = FlightGrid.y(a), z = FlightGrid.z(a), u = FlightGrid.x(b), v = FlightGrid.y(b), w = FlightGrid.z(b);
		if (Math.abs(x - u) + Math.abs(y - v) + Math.abs(z - w) != 1) {
			return true; // a diagonal is only ever taken through plain air
		}
		return s.link(x, y, z, u, v, w);
	}

	/** The body's place in each cell of a path. */
	private static List<Vec3> points(WorldSnapshot s, long[] path, boolean reverse) {
		List<Vec3> out = new ArrayList<>(path.length);
		for (long c : path) {
			out.add(s.point(FlightGrid.x(c), FlightGrid.y(c), FlightGrid.z(c)));
		}
		if (reverse) {
			Collections.reverse(out);
		}
		return out;
	}

	private static boolean[] breaks(WorldSnapshot s, long[] path, boolean reverse) {
		boolean[] out = new boolean[path.length];
		for (int i = 0; i < path.length; i++) {
			out[reverse ? path.length - 1 - i : i] = (info(s, path[i]) & FlightGrid.BREAK) != 0;
		}
		return out;
	}

	private void append(WorldSnapshot s, long[] path, int n) {
		List<Vec3> p = points(s, path, false);
		boolean[] b = breaks(s, path, false);
		for (int i = 0; i < n; i++) {
			route.add(p.get(i), b[i] ? FlightRoute.BREAK : 0);
		}
	}

	/** Continue from point {@code k} of the route differently (a no-op while that is its end). */
	private FlightRoute cutTo(int k) {
		if (k < route.size() - 1 || route.complete || route.waiting) {
			route = route.cut(k);
			tailSky = air.underSky(route.tail());
			replans++;
		} else if (!tailSky) {
			tailSky = air.underSky(route.tail());
		}
		return route;
	}

	private void finish(FlightRoute n, int crumb) {
		fruitless = 0;
		for (int i = Math.max(0, crumb); i < crumbs.size(); i++) {
			n.add(crumbs.get(i), 0);
		}
		n.complete = true;
		n.waiting = false;
		route = n;
		goal = Goal.JOINED;
		shut = false;
		meanwhile = false;
		later = null;
		tailSky = false;
		checkAt = level.getGameTime() + 20;
	}

	/** The route has come to where the player's end begins. */
	private void joinGoal() {
		for (int i = 0; i < goalPts.size(); i++) {
			route.add(goalPts.get(i), goalBreak[i] ? FlightRoute.BREAK : 0);
		}
		if (goal == Goal.SHUT) {
			route.waiting = !meanwhile;
			goal = Goal.JOINED;
			tailSky = false;
			checkAt = level.getGameTime() + 20;
		} else {
			finish(route, goalCrumb);
		}
	}

	// ------------------------------------------------------------------ over the land

	/** Highest ground / water / treetops across the way at {@code s} blocks along it. MIN_VALUE = not loaded. */
	private int ground(double x, double z, double nx, double nz) {
		int h = Integer.MIN_VALUE;
		for (int k = -3; k <= 3; k += 1) {
			int t = air.top(Mth.floor(x - nz * k), Mth.floor(z + nx * k));
			if (t == Integer.MIN_VALUE) {
				return t;
			}
			h = Math.max(h, t);
		}
		return h;
	}

	/** Ticks the parts have hung about for land that is slow to come, and whether that has been long enough: see {@link #cruise}. */
	private int stalled;
	private boolean high;

	/**
	 * Carry the route on through the sky as far as the land is loaded, a little ahead of the parts. Land that takes too long to come (nobody
	 * has ever been there and the server is busy making it) is taken to be as high as the world can be built: they climb over all of it,
	 * where there can't be a block, and come down again where the land is known.
	 */
	private void cruise(int lead) {
		Vec3 end = goalPts.get(0);
		for (int round = 0; round < 12; round++) {
			Vec3 t = route.tail();
			double dx = end.x - t.x, dz = end.z - t.z, d = Math.hypot(dx, dz);
			if (route.size() - 1 - lead > 26) {
				return; // far enough ahead
			}
			if (d < 0.05) {
				joinGoal();
				return;
			}
			double nx = dx / d, nz = dz / d, step = Math.min(4, d);
			// how high it has to be at the next point, seen from everything ahead: up at most 0.9 a block, down at most 0.4
			double need = Double.NEGATIVE_INFINITY;
			boolean there = true;
			for (double s = 0; s <= Math.min(d, step + 72); s += 2) {
				double gx = t.x + nx * s, gz = t.z + nz * s;
				int g = ground(gx, gz, nx, nz);
				if (g == Integer.MIN_VALUE && high) {
					g = level.getMaxBuildHeight();
				}
				if (g == Integer.MIN_VALUE) {
					for (int k = -3; k <= 3; k += 3) {
						FlightTickets.want(level, Mth.floor(gx - nz * k) >> 4, Mth.floor(gz + nx * k) >> 4);
					}
					there = s >= step + 24;
					break;
				}
				double margin = Math.min(MARGIN, 1.6 + 0.35 * Math.max(0, d - s));
				double y = Math.max(g + margin, Math.min(end.y, t.y)); // (over the void: no lower than the lower end)
				need = Math.max(need, s <= step ? y : y - 0.9 * (s - step));
			}
			if (!there) {
				if (route.size() - 1 - lead < 8 && ++stalled > 40 && !level.dimensionType().hasCeiling()) {
					high = true;
				}
				return; // the land ahead isn't there yet
			}
			need = Math.max(need, t.y - Mth.clamp((t.y - end.y) / Math.max(d, 1), 0.4, 1.6) * step);
			if (d - step < 1.0E-3) {
				need = Math.max(need, end.y);
			}
			if (need > t.y + step * 1.3) {
				route.add(new Vec3(t.x, need - step * 0.9, t.z), clearSky(t.x, t.z, t.y) ? FlightRoute.FREE : 0); // a steep start: straight up first
				t = route.tail();
			} else if (!clearSky(t.x, t.z, t.y) && !air.sweep(t, new Vec3(t.x + nx * step, need, t.z + nz * step))) {
				route.add(new Vec3(t.x, need, t.z), 0); // low over a roof or a bank: the slope would cut through its next step
				t = route.tail();
			}
			Vec3 n = new Vec3(t.x + nx * step, need, t.z + nz * step);
			route.add(n, clearSky(n.x, n.z, n.y) && (clearSky(t.x, t.z, t.y) || route.is(route.size() - 1, FlightRoute.FREE)) ? FlightRoute.FREE : 0);
		}
	}

	/** Nothing within two blocks of this height for two blocks round the place. */
	private boolean clearSky(double x, double z, double y) {
		for (int i = -2; i <= 2; i += 2) {
			for (int k = -2; k <= 2; k += 2) {
				int t = air.top(Mth.floor(x) + i, Mth.floor(z) + k);
				if (t == Integer.MIN_VALUE && !air.over(y) || y < t + 1.2) {
					return false;
				}
			}
		}
		return true;
	}

	// ------------------------------------------------------------------ surprises

	/** The way is blocked after point {@code k} of the route (somebody built there, a door was shut): look again from there. */
	void blocked(int k) {
		long now = level.getGameTime();
		if (pastDoors(now)) {
			if (k < leading) {
				return; // a door has shut between them: the ones ahead go on, the others come when it opens again
			}
			job = null;
			gather = null;
			boolean ends = goal == Goal.JOINED && shut && route.waiting;
			route = route.cut(k);
			route.waiting = ends;
			tailSky = air.underSky(route.tail());
			if (goal == Goal.JOINED && !ends) {
				goal = Goal.NONE;
			}
			copies.clear();
			soft.clear();
			later = null;
			doorsAt = now;
			opened = true;
			replans++;
			return;
		}
		copies.clear();
		soft.clear();
		job = null;
		gather = null;
		route = route.cut(k);
		tailSky = air.underSky(route.tail());
		goal = Goal.NONE;
		later = null;
		replans++;
	}

	void inSight(Vec3 from) {
		inSight(from, -1);
	}

	/**
	 * A part sees the player: from here the way is the straight line. {@code aim}: the point of the route it was flying to (-1 = none); the way
	 * up to there stays, for the parts that come after it round the bends.
	 */
	void inSight(Vec3 from, int aim) {
		FlightRoute n = new FlightRoute();
		for (int k = Math.min(aim, route.size() - 1); k >= Math.max(0, aim - 12); k--) {
			if (air.sweep(route.at(k), from)) {
				n = route.cut(k);
				break;
			}
		}
		if (n.size() == 0 && pastDoors(level.getGameTime())) { // the ones a door has kept back need the way up to here
			for (int k = route.size() - 1, tested = 0; k >= 0 && tested < 40 && n.size() == 0; k--) {
				if (route.at(k).distanceToSqr(from) < 16 * 16) {
					tested++;
					if (air.sweep(route.at(k), from)) {
						n = route.cut(k);
					}
				}
			}
			if (n.size() == 0) {
				return; // (this one sees the player and flies straight there anyway)
			}
		}
		job = null;
		gather = null;
		n.add(from, 0);
		finish(n, crumbs.size() - 1);
	}

	/** Look for a way back to {@code to} for one part that lost the others, or out to the sky (its own search, off the server thread). */
	CompletableFuture<PathSearch.Result> alone(Vec3 from, Vec3 to, boolean sky, boolean dig, WorldSnapshot[] out) {
		WorldSnapshot s = look(dig && smash);
		int cx = Mth.floor(from.x) >> 4, cz = Mth.floor(from.z) >> 4;
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				s.add(level, cx + x, cz + z, copies(s), 20);
			}
		}
		PathSearch.Request rq = new PathSearch.Request();
		rq.starts = cells(s, from);
		if (rq.starts.length == 0) {
			return null;
		}
		target(rq, s, to);
		rq.sky = sky ? 0f : -1f;
		rq.maxNodes = 300_000;
		out[0] = s;
		searches++;
		return SearchPool.submit(s, rq);
	}

	/** Its answer as a route of its own, back to the others' way. */
	static FlightRoute aloneRoute(WorldSnapshot s, PathSearch.Result r) {
		FlightRoute n = new FlightRoute();
		List<Vec3> way = points(s, r.path(), false);
		boolean[] br = breaks(s, r.path(), false);
		for (int i = 0; i < way.size(); i++) {
			n.add(way.get(i), br[i] ? FlightRoute.BREAK : 0);
		}
		return n;
	}

	/** {@code smash}: something soft it could break its way out through counts as a way. */
	static boolean sealed(ServerLevel level, FlightSize size, Vec3 from, Entity player, boolean smash) {
		return sealed(level, size, from, player, false, 5000) && (!smash || sealed(level, size, from, player, true, 30_000));
	}

	private static boolean sealed(ServerLevel level, FlightSize size, Vec3 from, Entity player, boolean dig, int nodes) {
		WorldSnapshot s = new WorldSnapshot(level, dig, size);
		WorldSnapshot.Copies copies = new WorldSnapshot.Copies();
		int cx = Mth.floor(from.x) >> 4, cz = Mth.floor(from.z) >> 4;
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				s.add(level, cx + x, cz + z, copies, 0);
			}
		}
		PathSearch.Request rq = new PathSearch.Request();
		rq.starts = cells(s, from);
		target(rq, s, player.position().add(0, 1, 0));
		rq.sky = 0f;
		rq.cruiseY = Mth.floor(from.y);
		rq.maxNodes = nodes;
		return PathSearch.run(s, rq).status() == PathSearch.Status.SEALED;
	}

	boolean busy() {
		return job != null || gather != null;
	}
}
