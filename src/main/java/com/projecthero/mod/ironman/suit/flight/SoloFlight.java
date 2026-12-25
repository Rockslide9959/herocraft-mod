package com.projecthero.mod.ironman.suit.flight;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "it cant return to the player through blocks it must find an open path similar to the micro repeaters"): one small thing
 * flying home on its own -- Mjolnir and Stormbreaker ({@code hammer/HomeFlight}, {@code hammer/FarReturn}). The way is the called armour's
 * ({@link FlightPlanner}); the flying is simpler: no swinging, no knocks, at whatever speed the caller asks for, straight from point to
 * point. With the player in plain sight nothing is searched at all.
 *
 * <p>Every step is swept against the real blocks before it is taken, so it can't enter a solid one whatever the plan says. Server only; it
 * holds its level, so whoever keeps one must let go of it when the server stops.
 */
public final class SoloFlight {
	/** Nothing further away than this counts as in sight. */
	private static final double SIGHT = 128;
	/** Looked for every tick this near, now and then further off. */
	private static final double NEAR = 40;

	private final ServerLevel level;
	private final FlightAir air;
	private FlightPlanner plan;
	private FlightRoute route;
	private Vec3 pos;
	private int aim, ticks, held;
	private boolean direct;
	/** Something soft in its way may not be broken here (protected land): no more trying on this trip. */
	private boolean gentle;
	private long flown;
	private Vec3 target = Vec3.ZERO;

	// for the trials
	public int restarts, smashed;
	public long nanos, worst;

	private SoloFlight(ServerLevel level, FlightAir air, Entity player, Vec3 at) {
		this.level = level;
		this.air = air;
		this.pos = at;
		start(player);
	}

	private void start(Entity player) {
		plan = new FlightPlanner(level, air, FlightSize.PART, pos, !gentle && player instanceof ServerPlayer p && SoftBlocks.allowed(level, p));
		route = plan.route;
		aim = 0;
		held = 0;
	}

	/**
	 * Sets off from {@code at}, or from the nearest place beside it with room. {@code way}: where the player has been since it left their hand
	 * (may be empty) -- back the way it came is always open, so it needn't wait for a search. Null when there is no room at all.
	 */
	public static SoloFlight from(ServerLevel level, Entity player, Vec3 at, List<Vec3> way) {
		FlightAir air = new FlightAir(level, FlightSize.PART);
		Vec3 room = room(level, air, at);
		air.rest();
		if (room == null) {
			return null;
		}
		SoloFlight f = new SoloFlight(level, air, player, room);
		f.back(way, player);
		air.rest();
		return f;
	}

	/** Back along the throw, then in the player's own steps. */
	private void back(List<Vec3> way, Entity player) {
		if (way.isEmpty() || !air.sweep(pos, way.get(0)) || way.get(way.size() - 1).distanceTo(plan.inside(player)) > 6) {
			return;
		}
		FlightRoute r = new FlightRoute();
		r.add(pos, 0);
		for (Vec3 p : way) {
			r.add(p, 0);
			plan.crumbs.add(p);
		}
		r.complete = true;
		plan.route = route = r;
		plan.goal = FlightPlanner.Goal.JOINED;
	}

	/** Is there room for it exactly here (and is the land loaded)? */
	public static boolean fits(ServerLevel level, Vec3 at) {
		return new FlightAir(level, FlightSize.PART).free(at);
	}

	/** Where the middle of a thing with this player's steps behind it would pass: a place inside them with room. */
	public static Vec3 inside(Entity player) {
		return player.position().add(0, Math.max(0.3, player.getBbHeight() * 0.55), 0);
	}

	/** The nearest place with room, without going through anything to get there if that can be helped. */
	private static Vec3 room(ServerLevel level, FlightAir air, Vec3 at) {
		if (air.free(at)) {
			return at;
		}
		Vec3 any = null;
		for (double r = 0.125; r <= 2.0; r += r < 0.5 ? 0.125 : 0.25) {
			for (int y = 1; y >= -1; y--) {
				for (int x = 0; x < 3; x++) {
					for (int z = 0; z < 3; z++) {
						Vec3 p = at.add((x == 2 ? -1 : x) * r, y * r, (z == 2 ? -1 : z) * r);
						if (!air.free(p)) {
							continue;
						}
						if (level.clip(new ClipContext(p, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
								net.minecraft.world.phys.shapes.CollisionContext.empty())).getType() == HitResult.Type.MISS) {
							return p;
						}
						any = any == null ? p : any;
					}
				}
			}
		}
		return any;
	}

	// ------------------------------------------------------------------ every tick: look, then one of straight / follow

	/** Look where the player is and keep the way up to date. {@code hand}: where it would like to end up (used when it can be reached). */
	public void look(Entity player, Vec3 hand) {
		long t0 = System.nanoTime();
		ticks++;
		air.hot = !player.isInLava();
		if (!air.free(pos) && air.loaded(pos.x, pos.z)) { // something was built or fell where it is
			Vec3 p = room(level, air, pos);
			if (p != null) {
				pos = p;
				start(player);
			}
		}
		Vec3 me = plan.inside(player);
		double d = pos.distanceTo(me);
		if (d < NEAR || ticks % 4 == 1) {
			boolean was = direct;
			direct = false;
			if (d < SIGHT) {
				if (air.sweep(pos, hand)) {
					direct = true;
					target = hand;
				} else if (air.sweep(pos, me) || d < 1.1 && level.clip(new ClipContext(pos, me, ClipContext.Block.COLLIDER,
						ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) {
					direct = true;
					target = me;
				}
			}
			if (direct && !(was && plan.route.complete)) {
				plan.inSight(pos);
			}
		} else if (direct) {
			target = hand; // (seen a moment ago; the step itself is checked)
		}
		if (plan.route != route) {
			moveOver();
		}
		plan.tick(player, direct ? route.size() - 1 : aim, pos);
		if (plan.route != route) {
			moveOver();
		}
		if (direct) {
			aim = route.size() - 1;
		}
		count(t0);
	}

	private void moveOver() {
		FlightRoute was = route;
		route = plan.route;
		if (!(aim < route.size() && aim < was.size() && route.at(aim) == was.at(aim))) {
			aim = Math.min(aim, route.size() - 1);
			seek();
		}
	}

	/** The furthest point of the way, of those close by, that can be seen from here. False when none can. */
	private boolean seek() {
		for (int k = route.size() - 1, tested = 0; k >= 0 && tested < 60; k--) {
			if (route.at(k).distanceToSqr(pos) < 24 * 24) {
				tested++;
				if (air.sweep(pos, route.at(k))) {
					aim = k;
					return true;
				}
			}
		}
		return false;
	}

	/** Nothing between it and the player: fly at {@link #target}. */
	public boolean direct() {
		return direct;
	}

	public Vec3 target() {
		return target;
	}

	/** Straight at the target. */
	public Vec3 straight(double speed) {
		Vec3 d = target.subtract(pos);
		double len = d.length();
		Vec3 to = len <= speed ? target : pos.add(d.scale(speed / len));
		if (len > 1e-4 && air.sweep(pos, to)) {
			pos = to;
		} else {
			direct = false;
		}
		air.rest();
		return pos;
	}

	/** On along the way, up to {@code speed} blocks. */
	public Vec3 follow(Entity player, double speed) {
		long t0 = System.nanoTime();
		Vec3 from = pos, at = pos;
		double left = speed;
		int sweeps = 24;
		flown = level.getGameTime();
		while (left > 1e-3 && sweeps > 0) {
			int n = route.size();
			aim = Math.min(aim, n - 1);
			while (aim < n - 1 && sweeps-- > 0) { // as far on as it can see
				// (a leg may be longer than that, a long way down from the clouds say: then from its very start)
				if (at.distanceTo(route.at(aim + 1)) > 32 && at.distanceTo(route.at(aim)) > 0.01 || !air.sweep(at, route.at(aim + 1))) {
					break;
				}
				aim++;
			}
			if (aim < n - 1 && at.distanceTo(route.at(aim)) < 0.05 && !air.sweep(at, route.at(aim + 1))
					&& (route.is(aim, FlightRoute.BREAK) && make(player, route.at(aim)) // (a shut door stands at the edge of the block it is in by now)
							|| route.is(aim + 1, FlightRoute.BREAK) && make(player, route.at(aim + 1)))) {
				break; // (the hole is there for the next step)
			}
			Vec3 to = route.at(aim), d = to.subtract(at);
			double len = d.length();
			if (len < 1e-3) {
				break;
			}
			Vec3 next = len <= left ? to : at.add(d.scale(left / len));
			if (!air.sweep(from, next)) { // (the whole step is flown in one line)
				break;
			}
			at = next;
			left -= Math.min(len, left);
		}
		boolean end = aim == route.size() - 1 && at.distanceTo(route.at(aim)) < 0.5;
		if (end || at.distanceToSqr(from) > 1e-4) {
			held = 0;
		} else if (++held % 4 == 0 && air.loaded(pos.x, pos.z)) {
			int was = aim;
			if ((!seek() || aim == was) && held >= (restarts > 8 ? 60 : 12)) {
				restarts++; // out of sight of its own way, or that is shut just ahead: think again from here
				start(player);
			}
		}
		pos = at;
		air.rest();
		count(t0);
		return pos;
	}

	/**
	 * No open way in anywhere, only something soft (leaves, glass, dirt, a door): the called armour's own rule for what may go ({@link SoftBlocks}).
	 * Break or open what stands at {@code to}. True when that did something.
	 */
	private boolean make(Entity player, Vec3 to) {
		int was = smashed;
		for (BlockPos b : BlockPos.betweenClosed(BlockPos.containing(to.x - air.HW, to.y - air.HH, to.z - air.HW),
				BlockPos.containing(to.x + air.HW, to.y + air.HH, to.z + air.HW))) {
			if (!air.settled(b.getX(), b.getZ())) {
				return false; // (land still coming in next door)
			}
			if (!air.brittle(b.getX(), b.getY(), b.getZ())) {
				continue;
			}
			BlockPos hole = b.immutable();
			Vec3 mid = Vec3.atCenterOf(hole);
			// a door shuts again once this is well past it, or is home
			if (!(player instanceof ServerPlayer p) || !SoftBlocks.clear(level, p, hole, () -> level.getGameTime() - flown > 10 || pos.distanceTo(mid) > 2.5)) {
				gentle = true; // not to be touched here: a way that breaks nothing, or wait
				start(player);
				return true;
			}
			smashed++;
		}
		return smashed > was;
	}

	/** Have the land under it, and what it is about to fly over, loaded (for a flight no entity's own chunks look after). */
	public void askForLand(Entity player) {
		int cx = Mth.floor(pos.x) >> 4, cz = Mth.floor(pos.z) >> 4;
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				FlightTickets.want(level, cx + x, cz + z);
			}
		}
		double dx = player.getX() - pos.x, dz = player.getZ() - pos.z, d = Math.hypot(dx, dz);
		for (double s = 8; s <= Math.min(200, d); s += 8) {
			FlightTickets.want(level, Mth.floor(pos.x + dx / d * s) >> 4, Mth.floor(pos.z + dz / d * s) >> 4);
		}
		FlightTickets.take();
	}

	private void count(long t0) {
		long n = System.nanoTime() - t0;
		nanos += n;
		worst = Math.max(worst, n);
	}

	// ------------------------------------------------------------------ asked

	public ServerLevel level() {
		return level;
	}

	public Vec3 pos() {
		return pos;
	}

	/** Outside whatever shuts the player in, or shut in itself, with nothing to do but wait. */
	public boolean waiting() {
		return !direct && (plan.neverGotOut() || (plan.suitShut || plan.shut && plan.route.waiting) && pos.distanceTo(plan.route.tail()) < 2);
	}

	/** In the open sky. */
	public boolean outside() {
		return !level.dimensionType().hasCeiling() && air.underSky(pos);
	}

	public String report() {
		return "ticks " + ticks + " searches " + plan.searches + " search_ms " + plan.searchNanos / 1_000_000 + " restarts " + restarts + " smashed " + smashed + " tick_us "
				+ nanos / 1000 / Math.max(1, ticks) + " worst_us " + worst / 1000 + " route " + route.size() + " aim " + aim + " " + plan.goal
				+ (plan.shut ? " shut" : "") + (direct ? " direct" : "") + " " + plan.trace;
	}
}
