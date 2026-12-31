package com.projecthero.mod.ironman.suit.flight;

import java.util.ArrayDeque;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.suit.MicroRepeaterPaths;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "make the armour load in chunks and then also not fly through blocks in order to get to you, the armour needs a clear
 * path to fly through, some armour pieces can knock into things and slow down"): the real flight of one called suit, on the server. The
 * twelve parts come off the suit, follow the way {@link FlightPlanner} finds, round corners with their own weight (and knock into them
 * when they take one too fast), gather round the player and go on one at a time -- a part has landed when it is there, not before.
 *
 * <p>Nothing here is ever inside a block: every step is a swept move against the blocks' true shapes ({@link FlightAir}). Nothing here
 * can lose the armour either: these are only bodies; the four real pieces stay with the call on the player
 * ({@code ModAttachments.MICRO_REPEATER_STACKS}). Held by {@code MicroRepeaterCall}, one a player, dropped when the call ends.
 */
public final class SuitFlight {
	/** Cruising speed, blocks a tick (44 a second over the ground). */
	public static final double CRUISE = 2.3;
	/** A rescue part's speed, and how far from the suit a rescue still is one. */
	public static final double RESCUE = 7.5, RESCUE_RANGE = 150;
	/** Straight flight to a player in sight from this far. */
	private static final double SIGHT = 48;
	private static final int SWEEPS = 4;

	/** What a tick of a flight tells the call. */
	public interface Host {
		/** The next part to go on (skipping those not there yet), or null while the last one is still too fresh. */
		Part next(java.util.function.Predicate<Part> ready);

		void landed(Part p, boolean fast);
	}

	public final ServerLevel level;
	final FlightAir air;
	final FlightPlanner plan;
	private final FlightBody[] bodies;
	/** Not twelve parts but the whole suit, upright, as one body. */
	private final boolean whole;
	private final long seed;
	private final Vec3 from;
	private float yaw;
	public final long started;
	private int ticks;
	private Vec3 playerPos, playerVel = Vec3.ZERO;

	// for the trials and the log
	public int overlaps, bumps, squeezed, safeguards, smashed, starved, tickets;
	public long nanos, worst;

	/**
	 * The suit comes apart at {@code feet}, facing {@code yaw}. {@code fallback}: where the parts go if that spot is walled in (over the
	 * pad). Null when there isn't room for a single part.
	 */
	public static SuitFlight burst(Entity player, Vec3 feet, float yaw, Vec3 fallback, long seed, Vec3 drift, boolean rush) {
		ServerLevel level = (ServerLevel) player.level();
		FlightAir air = new FlightAir(level, FlightSize.PART);
		Vec3 centre = null;
		for (Vec3 c : new Vec3[] { feet.add(0, 1.0, 0), feet.add(0, 0.5, 0), feet.add(0, 1.5, 0), fallback.add(0, 1.0, 0), fallback.add(0, 0.5, 0),
				fallback.add(0, 1.6, 0) }) {
			if (air.free(c)) {
				centre = c;
				break;
			}
		}
		return centre == null ? null : new SuitFlight(player, level, air, centre, feet, yaw, seed, drift, rush);
	}

	/** Is the land where the suit stands loaded? If not it is asked for: try again next tick. */
	public static boolean landThere(ServerLevel level, Vec3 feet) {
		boolean all = true;
		int cx = Mth.floor(feet.x) >> 4, cz = Mth.floor(feet.z) >> 4;
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				FlightTickets.want(level, cx + x, cz + z); // (all nine, every time: the first must not go again while the last is still coming)
				all &= level.getChunkSource().getChunkNow(cx + x, cz + z) != null;
			}
		}
		return all;
	}

	/**
	 * Is a suit standing here closed in on all sides (no way to the open sky or to the player, doors as they are now)? Only looks a little
	 * way: a big cave or hall is never called closed here. A quick look at the press, not a search on another thread.
	 */
	public static boolean sealedIn(Entity player, Vec3 feet, Vec3 fallback) {
		return sealedIn(player, feet, fallback, player instanceof ServerPlayer p ? p : null);
	}

	/** {@code owner}: whose suit it is (it may be sent to somebody else), so who has to be allowed to break anything. */
	public static boolean sealedIn(Entity player, Vec3 feet, Vec3 fallback, ServerPlayer owner) {
		ServerLevel level = (ServerLevel) player.level();
		FlightAir air = new FlightAir(level, FlightSize.PART);
		Vec3 c = null;
		for (Vec3 v : new Vec3[] { feet.add(0, 1.0, 0), feet.add(0, 0.5, 0), fallback.add(0, 1.0, 0), fallback.add(0, 0.5, 0) }) {
			if (air.free(v)) {
				c = v;
				break;
			}
		}
		return c == null || FlightPlanner.sealed(level, FlightSize.PART, c, player, SoftBlocks.allowed(level, owner));
	}

	private SuitFlight(Entity player, ServerLevel level, FlightAir air, Vec3 centre, Vec3 feet, float yaw, long seed, Vec3 drift, boolean rush) {
		this.level = level;
		this.air = air;
		this.seed = seed;
		this.from = centre;
		this.yaw = yaw;
		this.started = level.getGameTime();
		this.whole = false;
		this.bodies = new FlightBody[MicroRepeaterSchedule.COUNT];
		this.plan = new FlightPlanner(level, air, FlightSize.PART, centre, player instanceof ServerPlayer p && SoftBlocks.allowed(level, p));
		this.owner = new java.lang.ref.WeakReference<>(player instanceof ServerPlayer p ? p : null);
		for (Part p : MicroRepeaterSchedule.PARTS) {
			bodies[p.ordinal()] = new FlightBody(p.ordinal(), mass(p), centre, plan.route);
		}
		this.leaving = new ArrayDeque<>(MicroRepeaterSchedule.leaving(seed, yaw, player.getX() - feet.x, player.getZ() - feet.z, rush));
		this.body = new FlightAir(level, FlightSize.SUIT);
		this.hull = feet;
		this.core = centre.subtract(feet);
		this.hullVel = drift.length() > 0.8 ? drift.scale(0.8 / drift.length()) : drift;
	}

	// ------------------------------------------------------------------ v0.18.11 (user): one piece at a time

	/** The parts still on the suit, the next one to go first (empty for a suit that comes whole). */
	private final ArrayDeque<MicroRepeaterSchedule.Leaving> leaving;
	/** What is left of the suit: air for all of it, where its feet are, where a part is taken to be while it is still on, and how it moves. */
	private final FlightAir body;
	private Vec3 hull, core, hullVel;

	/**
	 * What is left of the suit flies on along the way while it comes undone -- faster the less there is of it, never through anything a whole
	 * suit wouldn't fit through -- and lets go of the parts whose turn it is.
	 */
	private void comeApart() {
		if (leaving.isEmpty()) {
			return;
		}
		if (wearer != null) { // still on somebody: it goes where they go
			hullVel = wearer.position().subtract(hull);
			hullVel = hullVel.length() > 0.8 ? Vec3.ZERO : hullVel;
			hull = wearer.position();
			yaw = yaw(wearer);
			for (FlightBody o : bodies) {
				if (o.state == FlightBody.HELD) {
					o.pos = hull.add(core);
				}
			}
			while (!leaving.isEmpty() && leaving.peek().at() <= ticks) {
				letGo(bodies[leaving.poll().part().ordinal()]);
			}
			return;
		}
		int gone = MicroRepeaterSchedule.COUNT - leaving.size();
		FlightBody b = bodies[leaving.peek().part().ordinal()];
		FlightRoute r = b.route;
		b.aim = Math.min(b.aim, r.size() - 1);
		Vec3 at = hull.add(core);
		while (b.aim < r.size() - 1 && !r.is(b.aim + 1, FlightRoute.BREAK) && at.distanceTo(r.at(b.aim)) < 0.6) {
			b.aim++;
		}
		Vec3 way = r.at(b.aim).subtract(at);
		double far = way.length(), top = Math.min(0.45, Math.max(0.03 + 0.035 * gone, hullVel.length()));
		Vec3 want = stays || far < 0.3 ? Vec3.ZERO : way.scale(Math.min(top, far * 0.5) / far);
		Vec3 dv = want.subtract(hullVel);
		hullVel = dv.length() > 0.05 ? hullVel.add(dv.scale(0.05 / dv.length())) : want;
		body.hot = air.hot;
		Vec3 c = FlightSize.SUIT.centre(hull);
		if (hullVel.lengthSqr() > 1.0e-7 && body.free(c)) {
			Vec3 m = body.move(c, hullVel);
			if (body.free(c.add(m)) && air.free(at.add(m))) {
				hull = hull.add(m);
				hullVel = m;
			} else {
				hullVel = Vec3.ZERO;
			}
		} else {
			hullVel = Vec3.ZERO;
		}
		body.rest();
		at = hull.add(core);
		for (FlightBody o : bodies) {
			if (o.state == FlightBody.HELD) {
				o.pos = at;
				if (o.route == b.route) {
					o.aim = b.aim;
				}
			}
		}
		while (!leaving.isEmpty() && leaving.peek().at() <= ticks) {
			letGo(bodies[leaving.poll().part().ordinal()]);
		}
	}

	/** v0.18.11: whoever the suit is coming off, or null when it comes apart empty. */
	private Entity wearer;

	/** The suit is on {@code who} and comes apart round them ({@code SentryLend}: a squad mate or a dog gives it back). */
	public SuitFlight off(Entity who) {
		wearer = who;
		return this;
	}

	/** v0.18.11 (user): what is left of it stays where it stands while it comes apart. */
	private boolean stays;
	/** It is a suit in plates: each part sets off as it comes off, and goes straight on as it arrives. */
	private boolean plates;

	/** The Mk XVI's plates: quicker on the way, and no part waits for another, neither to leave nor to go on. {@code rush}: a fall. */
	public SuitFlight plates(boolean rush) {
		pace = PLATE_PACE;
		plates = true;
		stays = !rush;
		if (!rush && !leaving.isEmpty()) {
			List<MicroRepeaterSchedule.Leaving> all = List.copyOf(leaving);
			leaving.clear();
			for (MicroRepeaterSchedule.Leaving l : all) {
				leaving.add(new MicroRepeaterSchedule.Leaving(l.part(), (int) Math.round((l.at() - all.get(0).at()) * MicroRepeaterSchedule.PLATE_LEAVE)));
			}
		}
		return this;
	}

	private static final float PLATE_PACE = 1.5f;

	/** Clear of the suit, and on its way. */
	private boolean leaves(FlightBody b) {
		return plates ? b.age > 1 : b.age > 9 + b.index % 4;
	}

	/** Is {@code p} on its last stretch, onto its place? */
	public boolean docking(Part p) {
		return bodies[p.ordinal()].state == FlightBody.DOCK;
	}

	/** Has every part let go of it? */
	public boolean undone() {
		return leaving.isEmpty();
	}

	/** Off the suit: from its own place, straight out along the side it sat on. */
	private void letGo(FlightBody b) {
		Vec3 centre = hull.add(core), at = hull.add(wearer != null ? place(wearer, MicroRepeaterSchedule.PARTS[b.index]) : spot(MicroRepeaterSchedule.PARTS[b.index], yaw, 1));
		if (!air.sweep(centre, at)) {
			at = centre;
		}
		Vec3 out = at.subtract(centre);
		b.pos = at;
		b.vel = (out.lengthSqr() < 1e-3 ? new Vec3(0, 0.12, 0) : out.normalize().scale(0.16 / b.mass).add(0, 0.08, 0)).add(hullVel);
		b.to(FlightBody.BURST);
	}

	/** Is {@code p} still on the suit? */
	public boolean held(Part p) {
		return !whole && bodies[p.ordinal()].state == FlightBody.HELD;
	}

	private SuitFlight(Entity player, ServerLevel level, FlightAir air, Vec3 centre, float yaw) {
		this.level = level;
		this.air = air;
		this.seed = 0;
		this.from = centre;
		this.yaw = yaw;
		this.started = level.getGameTime();
		this.whole = true;
		this.leaving = new ArrayDeque<>();
		this.body = null;
		this.plan = new FlightPlanner(level, air, FlightSize.SUIT, centre, player instanceof ServerPlayer p && SoftBlocks.allowed(level, p));
		this.owner = new java.lang.ref.WeakReference<>(player instanceof ServerPlayer p ? p : null);
		this.bodies = new FlightBody[] { new FlightBody(0, 1.6, centre, plan.route) };
		this.bodies[0].to(FlightBody.FOLLOW);
	}

	/** A whole suit standing (or hanging in the air) at {@code feet} sets off, upright and in one piece. Null when it has no room there. */
	public static SuitFlight whole(Entity player, Vec3 feet, float yaw) {
		FlightAir air = new FlightAir((ServerLevel) player.level(), FlightSize.SUIT);
		Vec3 c = room(air, feet);
		return c == null ? null : new SuitFlight(player, (ServerLevel) player.level(), air, c, yaw);
	}

	private static Vec3 room(FlightAir air, Vec3 feet) {
		for (double up : new double[] { 0, 0.25, 0.55, -0.07, -0.25 }) { // (down: its head against a ceiling, a hair short of room)
			Vec3 c = FlightSize.SUIT.centre(feet).add(0, up, 0);
			if (air.free(c)) {
				return c;
			}
		}
		return null;
	}

	/** As {@link #sealedIn(Entity, Vec3, Vec3)}, for a whole suit: is it shut in where it stands? */
	public static boolean sealedInWhole(Entity player, Vec3 feet) {
		ServerLevel level = (ServerLevel) player.level();
		FlightAir air = new FlightAir(level, FlightSize.SUIT);
		if (!air.loaded(feet.x, feet.z)) {
			return false; // can't tell yet: the flight itself finds out
		}
		Vec3 c = room(air, feet);
		return c == null || FlightPlanner.sealed(level, FlightSize.SUIT, c, player, SoftBlocks.allowed(level, player instanceof ServerPlayer p ? p : null));
	}

	private static double mass(Part p) {
		return switch (p) {
			case CHEST -> 1.8;
			case BACK -> 1.5;
			case HELMET, RIGHT_HIP, LEFT_HIP -> 1.1;
			case FACEPLATE -> 0.6;
			default -> 0.9;
		};
	}

	/** Whose suit it is: they have to be allowed to break what it breaks. */
	private java.lang.ref.WeakReference<ServerPlayer> owner;
	private long lastTick;

	/** It flies to somebody else, but it is {@code who}'s (before its first tick). */
	public SuitFlight by(ServerPlayer who) {
		owner = new java.lang.ref.WeakReference<>(who);
		plan.smash = SoftBlocks.allowed(level, who);
		return this;
	}

	private static float yaw(Entity who) {
		return who instanceof net.minecraft.world.entity.LivingEntity l ? l.yBodyRot : who.getYRot();
	}

	private static float scale(Entity who) {
		return who instanceof net.minecraft.world.entity.LivingEntity l ? l.getScale() : 1f;
	}

	/** Where part {@code p} sits on {@code who} right now (from their feet): on a dog, where its own armour goes. */
	public static Vec3 place(Entity who, Part p) {
		return who instanceof net.minecraft.world.entity.LivingEntity pet && com.projecthero.mod.ironman.entity.PetBody.of(pet) != null
				? com.projecthero.mod.ironman.entity.PetBody.spot(p, pet) : spot(p, yaw(who), scale(who));
	}

	/** Roughly where part {@code p} sits on a body (from its feet), blocks. */
	public static Vec3 spot(Part p, float yaw, float scale) {
		double side = switch (p) {
			case RIGHT_SHOULDER, RIGHT_GAUNTLET -> -0.36;
			case LEFT_SHOULDER, LEFT_GAUNTLET -> 0.36;
			case RIGHT_HIP, RIGHT_BOOT -> -0.13;
			case LEFT_HIP, LEFT_BOOT -> 0.13;
			default -> 0;
		};
		double front = switch (p) {
			case CHEST -> 0.14;
			case BACK, HELMET -> -0.14;
			case FACEPLATE -> 0.24;
			case RIGHT_BOOT, LEFT_BOOT -> -0.1;
			default -> 0;
		};
		double up = switch (p) {
			case HELMET, FACEPLATE -> 1.6;
			case CHEST, BACK -> 1.15;
			case RIGHT_SHOULDER, LEFT_SHOULDER -> 1.38;
			case RIGHT_GAUNTLET, LEFT_GAUNTLET -> 0.85;
			case RIGHT_HIP, LEFT_HIP -> 0.62;
			case RIGHT_BOOT, LEFT_BOOT -> 0.12;
		};
		double r = Math.toRadians(yaw), sin = Math.sin(r), cos = Math.cos(r);
		return new Vec3(side * cos - front * sin, up, side * sin + front * cos).scale(scale);
	}

	// ------------------------------------------------------------------ asked by the call

	/** Knocks so far. */
	public int knocks() {
		return bumps;
	}

	public boolean landed(Part p) {
		return bodies[p.ordinal()].state == FlightBody.LANDED;
	}

	/** Waiting outside: there is no way in right now, and they have got as near as they can. */
	public boolean waiting() {
		return (plan.shut && plan.route.waiting || plan.held()) && nearEnd();
	}

	/** The suit can't get out of where it stood. */
	public boolean shutIn() {
		return plan.neverGotOut();
	}

	private boolean nearEnd() {
		for (FlightBody b : bodies) {
			if (b.state != FlightBody.LANDED && b.pos.distanceTo(plan.route.tail()) < 6) {
				return true;
			}
		}
		return false;
	}

	/** Any part within {@code r} blocks of the player (still in the air). */
	public boolean near(double r) {
		for (FlightBody b : bodies) {
			if (b.state != FlightBody.LANDED && playerPos != null && b.pos.distanceToSqr(playerPos) < r * r) {
				return true;
			}
		}
		return false;
	}

	public boolean docking() {
		for (FlightBody b : bodies) {
			if (b.state == FlightBody.DOCK) {
				return true;
			}
		}
		return false;
	}

	/** A fall: the parts that stop it fly for all they are worth, if they have a chance. */
	public void rescue(Entity player) {
		for (Part p : MicroRepeaterSchedule.RESCUE_PARTS) {
			FlightBody b = bodies[p.ordinal()];
			b.fast |= b.state != FlightBody.LANDED && b.pos.distanceTo(player.position()) <= RESCUE_RANGE;
			if (b.fast && b.state == FlightBody.HELD && leaving.removeIf(l -> l.part() == p)) {
				letGo(b);
			}
			if (b.fast && b.state == FlightBody.BURST) {
				b.to(FlightBody.FOLLOW);
			}
		}
	}

	public Vec3 pos(Part p) {
		return bodies[p.ordinal()].pos;
	}

	public String report() {
		return "searches " + plan.searches + " nodes " + plan.nodes + " search_ms " + plan.searchNanos / 1_000_000 + " longest_ms " + plan.longest / 1_000_000
				+ " replans " + plan.replans + " bumps " + bumps + " overlaps " + overlaps + " squeezed " + squeezed + " safeguards " + safeguards
				+ " smashed " + smashed + " starved " + starved + " tickets " + tickets + " tick_us " + nanos / 1000 / Math.max(1, ticks) + " worst_us "
				+ worst / 1000 + " ticks " + ticks;
	}

	/** One line on where everything is, for the trials. */
	public String describe() {
		StringBuilder s = new StringBuilder("route " + plan.route.size() + (plan.route.complete ? " whole" : "") + (plan.shut ? " shut" : "")
				+ (plan.busy() ? " searching" : "") + " " + plan.goal + " " + plan.trace);
		for (FlightBody b : bodies) {
			if (b.state != FlightBody.LANDED) {
				s.append(String.format(java.util.Locale.ROOT, " | %d s%d %.1f %.1f %.1f v%.2f aim %d/%d%s%s", b.index, b.state, b.pos.x, b.pos.y, b.pos.z,
						b.vel.length(), b.aim, b.route.size(), b.direct ? " D" : "", b.rail > 0 ? " R" : ""));
				if (b.aim < b.route.size() - 1 && b.pos.distanceTo(b.route.at(b.aim)) < 2 && !air.sweep(b.route.at(b.aim), b.route.at(b.aim + 1))) {
					Vec3 p = b.route.at(b.aim), q = b.route.at(b.aim + 1);
					s.append(String.format(java.util.Locale.ROOT, " NO WAY %s -> %s%s", p, q, b.route.is(b.aim + 1, FlightRoute.BREAK) ? " (break)" : ""));
					for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(air.box(p).minmax(air.box(q)).getMinPosition()),
							BlockPos.containing(air.box(p).minmax(air.box(q)).getMaxPosition()))) {
						if (!level.getBlockState(at).isAir()) {
							s.append(" ").append(at.toShortString()).append("=").append(level.getBlockState(at));
						}
					}
				}
			}
		}
		return s.toString();
	}

	// ------------------------------------------------------------------ the whole suit

	private Vec3 landAt;

	/** One tick of a whole suit on its way to come down at {@code spot} (feet; null while that is still far off). True once it is there. */
	public boolean tickWhole(Entity player, Vec3 spot) {
		landAt = spot == null ? null : FlightSize.SUIT.centre(spot);
		tick(player, NOBODY);
		FlightBody b = bodies[0];
		return b.direct && (landAt != null && b.pos.distanceTo(landAt) < 0.3
				|| b.pos.distanceTo(playerPos) < 1.7 && (landAt == null || !air.sweep(b.pos, landAt)));
	}

	private static final Host NOBODY = new Host() {
		@Override
		public Part next(java.util.function.Predicate<Part> ready) {
			return null;
		}

		@Override
		public void landed(Part p, boolean fast) {
		}
	};

	/** Where the whole suit's feet are. */
	public Vec3 feet() {
		return FlightSize.SUIT.feet(bodies[0].pos);
	}

	public Vec3 velocity() {
		return bodies[0].vel;
	}

	/** In sight of the player with nothing between: straight down onto the landing spot, slowing. */
	private Vec3 come(FlightBody b, Vec3 me, double toMe) {
		if (landAt == null || toMe > 20 || !air.sweep(b.pos, landAt)) {
			return homing(b, me, toMe);
		}
		b.aim = b.route.size() - 1;
		b.lost = 0;
		b.still(20);
		Vec3 d = landAt.subtract(playerVel).subtract(b.pos); // (their step of this tick is added at the end: don't count it twice)
		double len = d.length();
		return len < 1e-3 ? Vec3.ZERO : d.scale(Math.min(len, Math.min(top(b), 0.1 + 0.14 * len)) / len).add(playerVel);
	}

	// ------------------------------------------------------------------ the tick

	public void tick(Entity player, Host host) {
		long t0 = System.nanoTime();
		ticks++;
		lastTick = level.getGameTime();
		Vec3 me = plan.inside(player);
		Vec3 feet = player.position();
		Vec3 v = playerPos == null ? Vec3.ZERO : me.subtract(playerPos);
		playerVel = v.lengthSqr() > 64 ? Vec3.ZERO : v;
		playerPos = me;
		air.hot = !player.isInLava(); // round it, unless that is where they are
		int lead = 0;
		FlightBody first = null;
		double best = Double.MAX_VALUE;
		for (FlightBody b : bodies) {
			if (b.state == FlightBody.LANDED) {
				continue;
			}
			if (b.route == plan.route) {
				lead = Math.max(lead, b.aim);
			}
			double d = b.pos.distanceToSqr(me);
			if (d < best) {
				best = d;
				first = b;
			}
		}
		if (first == null) {
			return;
		}
		FlightRoute was = plan.route;
		plan.tick(player, lead, first.pos);
		if (plan.route != was) {
			moveOver(was);
		}
		if (ticks % 10 == 1) {
			askForLand(first.pos, me);
		}
		comeApart();
		for (FlightBody b : bodies) {
			if (b.state != FlightBody.LANDED && b.state != FlightBody.HELD) {
				step(b, player, me);
			}
		}
		// whose turn is it?
		for (int i = 0; i < bodies.length; i++) { // (more than one at a time only for a suit in plates)
			Part next = host.next(p -> {
				FlightBody b = bodies[p.ordinal()];
				return b.state == FlightBody.ORBIT || b.fast && b.direct && b.state == FlightBody.FOLLOW;
			});
			if (next == null) {
				break;
			}
			bodies[next.ordinal()].to(FlightBody.DOCK);
		}
		for (FlightBody b : bodies) {
			if (b.state == FlightBody.DOCK && touches(b, player, feet)) {
				b.to(FlightBody.LANDED);
				host.landed(MicroRepeaterSchedule.PARTS[b.index], b.fast);
			}
		}
		air.rest();
		long n = System.nanoTime() - t0;
		nanos += n;
		worst = Math.max(worst, n);
	}

	/** A new plan: the parts that hadn't flown past the change go along with it. */
	private void moveOver(FlightRoute was) {
		FlightRoute now = plan.route;
		for (FlightBody b : bodies) {
			if (b.state == FlightBody.LANDED || b.route != was) {
				continue;
			}
			boolean same = b.aim < now.size() && b.aim < was.size() && now.at(b.aim) == was.at(b.aim);
			if (same) {
				b.route = now;
			} else if (!was.complete) {
				// past the change on a way that leads nowhere any more: back onto the new one where it can be seen
				b.route = now;
				b.aim = Math.min(b.aim, now.size() - 1);
				b.lost = 1;
			}
		}
	}

	/** Load the land the foremost parts are about to fly over, and what every part is over now. */
	private void askForLand(Vec3 lead, Vec3 me) {
		FlightTickets.take();
		for (FlightBody b : bodies) {
			if (b.state != FlightBody.LANDED) {
				around(b.pos, 1);
			}
		}
		double dx = me.x - lead.x, dz = me.z - lead.z, d = Math.hypot(dx, dz);
		// further on only what the line itself passes over: land nobody has seen yet has to be made first, and that is what they wait for
		double ux = d < 1 ? 0 : dx / d, uz = d < 1 ? 0 : dz / d;
		for (double s = 8; s <= Math.min(150, d); s += 8) {
			for (int k = -4; k <= 4; k += 4) {
				FlightTickets.want(level, Mth.floor(lead.x + ux * s - uz * k) >> 4, Mth.floor(lead.z + uz * s + ux * k) >> 4);
			}
		}
		tickets += FlightTickets.take();
	}

	private void around(Vec3 p, int r) {
		int cx = Mth.floor(p.x) >> 4, cz = Mth.floor(p.z) >> 4;
		for (int x = -r; x <= r; x++) {
			for (int z = -r; z <= r; z++) {
				FlightTickets.want(level, cx + x, cz + z);
			}
		}
	}

	// ------------------------------------------------------------------ one part, one tick

	private void step(FlightBody b, Entity player, Vec3 me) {
		b.age++;
		if (b.gliding) {
			glide(b);
			return;
		}
		if (!air.free(b.pos)) {
			if (!air.loaded(b.pos.x, b.pos.z)) {
				starved++;
				b.vel = Vec3.ZERO;
				return; // its chunk slipped away: hold still until it is back
			}
			squeeze(b);
		}
		double toMe = b.pos.distanceTo(me);
		if (b.state != FlightBody.BURST && (ticks + b.index) % 3 == 0) {
			boolean d = toMe < (b.fast ? RESCUE_RANGE : SIGHT) && air.sweep(b.pos, me); // (a fall can't wait for a search when the sky between is clear)
			if (d && !b.direct && !plan.route.complete && b.state == FlightBody.FOLLOW) {
				plan.inSight(b.pos, b.route == plan.route ? b.aim : -1);
			}
			b.direct = d;
		}
		if (b.stun > 0) {
			b.stun--;
		}
		Vec3 want;
		double push;
		switch (b.state) {
			case FlightBody.BURST -> {
				if (leaves(b)) {
					b.to(FlightBody.FOLLOW);
				}
				want = b.vel.scale(0.9);
				push = 0.05;
			}
			case FlightBody.DOCK -> {
				if (b.age > 70 || !b.direct && b.age > 12) {
					b.to(FlightBody.FOLLOW); // something got between them: come round again
				}
				want = dock(b, player, me);
				push = b.fast ? 1.4 : 0.42 * pace;
			}
			default -> {
				if (whole) {
					want = b.direct ? come(b, me, toMe) : follow(b, me);
					push = 0.17 + 0.12 * b.vel.length();
					break;
				}
				if (b.direct && toMe < 9) {
					b.to(FlightBody.ORBIT);
				} else if (b.state == FlightBody.ORBIT && (!b.direct || toMe > 13)) {
					b.to(FlightBody.FOLLOW);
				}
				want = b.state == FlightBody.ORBIT ? orbit(b, me) : b.direct ? homing(b, me, toMe) : follow(b, me);
				push = b.fast ? 1.6 : b.state == FlightBody.ORBIT ? 0.2 : (0.17 + 0.12 * b.vel.length()) * (plates ? 1.8 : 1);
			}
		}
		if (b.rail > 0) {
			b.rail--;
			b.vel = want; // creeping: exactly along the way, no swinging wide
		} else {
			if (b.stun > 0) {
				push *= 0.35;
			}
			if (b.state != FlightBody.DOCK && !b.fast) {
				want = want.add(apart(b));
			}
			Vec3 dv = want.subtract(b.vel);
			double len = dv.length(), most = push / (0.6 + 0.4 * b.mass);
			b.vel = len > most ? b.vel.add(dv.scale(most / len)) : want;
			if (air.inWater(b.pos)) {
				b.vel = b.vel.scale(0.94);
			}
		}
		fly(b);
	}

	/** Move, in steps short enough never to skip a wall, stopping (and bouncing) at what is in the way. */
	private void fly(FlightBody b) {
		double len = b.vel.length();
		if (len < 1.0e-6) {
			return;
		}
		int n = Mth.ceil(len / 0.9);
		for (int i = 0; i < n; i++) {
			Vec3 d = b.vel.scale(1.0 / n);
			Vec3 to = b.pos.add(d);
			if (!air.over(to.y) && !air.loaded(to.x + Math.signum(d.x), to.z + Math.signum(d.z))) {
				starved++;
				b.vel = Vec3.ZERO;
				return;
			}
			if (to.y - 2 > air.top(Mth.floor(to.x), Mth.floor(to.z)) && air.free(to)) {
				b.pos = to;
				continue;
			}
			Vec3 m = air.move(b.pos, d);
			Vec3 at = b.pos.add(m);
			if (!air.free(at)) {
				if (air.loaded(at.x - air.HW, at.z - air.HW) && air.loaded(at.x + air.HW, at.z + air.HW) && air.loaded(at.x - air.HW, at.z + air.HW)
						&& air.loaded(at.x + air.HW, at.z - air.HW) && !air.inLava(at)) {
					overlaps++; // (never seen: the move itself is swept)
				} else {
					starved++;
				}
				b.vel = Vec3.ZERO;
				return;
			}
			b.pos = at;
			boolean x = Math.abs(m.x - d.x) > 1e-6, y = Math.abs(m.y - d.y) > 1e-6, z = Math.abs(m.z - d.z) > 1e-6;
			if (x || y || z) {
				knock(b, x, y, z);
				return;
			}
		}
	}

	/** It ran into something: a hard knock throws it back and leaves it tumbling, a soft one just stops it that way. */
	private void knock(FlightBody b, boolean x, boolean y, boolean z) {
		double hit = Math.sqrt((x ? b.vel.x * b.vel.x : 0) + (y ? b.vel.y * b.vel.y : 0) + (z ? b.vel.z * b.vel.z : 0));
		boolean hard = hit > 0.28 && b.rail == 0;
		double back = hard ? -0.32 / b.mass : 0, along = hard ? 0.72 : 0.96;
		b.vel = new Vec3(b.vel.x * (x ? back : along), b.vel.y * (y ? back : along), b.vel.z * (z ? back : along));
		if (hard) {
			b.stun = (int) Math.round(Math.min(9, 3 + hit * 4) / b.mass);
			b.bumps++;
			bumps++;
		}
	}

	/** A block turned up where the part is (sand fell on it, somebody built there): out of it by the shortest way. */
	private void squeeze(FlightBody b) {
		squeezed++;
		b.vel = Vec3.ZERO;
		for (double r = 0.25; r <= 2.0; r += 0.25) {
			for (int x = -1; x <= 1; x++) {
				for (int y = 1; y >= -1; y--) {
					for (int z = -1; z <= 1; z++) {
						Vec3 p = b.pos.add(x * r, y * r, z * r);
						if (air.free(p)) {
							ProjectHeroMod.LOGGER.debug("suit flight: part {} pushed out of a block by {} at {}", b.index, r, p);
							b.pos = p;
							return;
						}
					}
				}
			}
		}
		join(b, "buried");
	}

	/** Another part it could go on with from where that is, or null. */
	private FlightBody company(FlightBody b) {
		for (FlightBody o : bodies) {
			if (o != b && o.state != FlightBody.LANDED && o.lost == 0 && !o.gliding && air.free(o.pos)) {
				return o;
			}
		}
		return null;
	}

	/** One tick of the last resort: straight on through whatever is in the way, in plain sight, until it has open air and company again. */
	private void glide(FlightBody b) {
		FlightBody to = company(b);
		Vec3 at = to != null ? to.pos : playerPos != null && air.free(playerPos) && landedAny() ? playerPos : null;
		if (at == null) {
			b.vel = Vec3.ZERO; // (it hangs where it is until there is a way)
			return;
		}
		Vec3 d = at.subtract(b.pos);
		double far = d.length();
		if (air.free(b.pos) && (far < 0.9 || air.sweep(b.pos, at))) {
			b.gliding = false;
			b.lost = 0;
			b.route = to != null ? to.route : plan.route;
			b.aim = to != null ? to.aim : plan.route.size() - 1;
			return;
		}
		b.vel = far < 1e-3 ? Vec3.ZERO : d.scale(Math.min(far, Math.max(0.45, far / 25)) / far);
		b.pos = b.pos.add(b.vel);
	}

	/** The last resort: a part that can get nowhere on its own glides through to another one ({@link #glide}). Rare, logged and counted. */
	private void join(FlightBody b, String why) {
		FlightBody to = company(b);
		Vec3 at = to != null ? to.pos : playerPos != null && air.free(playerPos) && landedAny() ? playerPos : null;
		if (at == null) {
			return;
		}
		safeguards++;
		ProjectHeroMod.LOGGER.warn("suit flight: part {} {} at {} in {} (route point nearest {}) -- gliding to {}", MicroRepeaterSchedule.PARTS[b.index], why, b.pos,
				level.getBlockState(BlockPos.containing(b.pos)), nearest(plan.route, b.pos), at);
		b.vel = Vec3.ZERO;
		b.lost = 0;
		b.gliding = true;
		if (b.state == FlightBody.ORBIT || b.state == FlightBody.DOCK) {
			b.to(FlightBody.FOLLOW);
		}
	}

	private boolean landedAny() {
		for (FlightBody b : bodies) {
			if (b.state == FlightBody.LANDED) {
				return true;
			}
		}
		return false;
	}

	/** Keep a little distance from the others. */
	private Vec3 apart(FlightBody b) {
		double x = 0, y = 0, z = 0;
		for (FlightBody o : bodies) {
			if (o == b || o.state == FlightBody.LANDED || o.state == FlightBody.HELD) {
				continue;
			}
			double dx = b.pos.x - o.pos.x, dy = b.pos.y - o.pos.y, dz = b.pos.z - o.pos.z, d2 = dx * dx + dy * dy + dz * dz;
			if (d2 < 0.81) {
				double d = Math.sqrt(d2);
				if (d < 1e-3) {
					dx = Math.cos(b.index * 2.4) * 0.01;
					dz = Math.sin(b.index * 2.4) * 0.01;
					dy = (b.index % 3 - 1) * 0.01;
					d = 0.01;
				}
				double f = (0.9 - d) * 0.22 / d;
				x += dx * f;
				y += dy * f;
				z += dz * f;
			}
		}
		return new Vec3(x, y, z);
	}

	// ------------------------------------------------------------------ on the way

	/** Of its usual speed: a whole suit with another one in its arms is slower. */
	public float pace = 1f;

	private double top(FlightBody b) {
		return b.fast ? RESCUE : pace * Math.max(CRUISE, Math.min(4, playerVel.length() * 1.4 + 0.4));
	}

	/** Straight to a player in sight. */
	private Vec3 homing(FlightBody b, Vec3 me, double d) {
		if (b.route != plan.route && plan.route.complete) {
			b.route = plan.route;
		}
		b.aim = b.route.size() - 1;
		b.lost = 0;
		b.still(20);
		Vec3 to = me.add(playerVel.scale(Math.min(6, d / 3))).subtract(b.pos);
		return to.normalize().scale(Math.min(top(b), 0.35 + (b.fast ? 0.5 : 0.13) * d)).add(playerVel.scale(d < 14 ? 0.8 : 0));
	}

	private Vec3 follow(FlightBody b, Vec3 me) {
		if (b.route == plan.route && b.route == b.on && b.aim > b.reached) {
			b.loops = 0;
		}
		// (a way of its own is no progress yet: a part that keeps finding one and gets nowhere on it must not start its count again)
		if (b.route == plan.route && (b.route != b.on || b.lost == 0 && (b.aim > b.reached || b.aim >= b.route.size() - 1))) {
			if (b.route != b.on || b.aim > b.reached) { // (only aiming at the end again, after a swing in front of a doorway, is no way further)
				b.swung = 0;
			}
			b.on = b.route;
			b.reached = b.aim;
			b.away = 0;
		} else if (++b.away > (b.route.is(Math.min(b.aim, b.route.size() - 1), FlightRoute.FREE) /* (land that is slow to come) */ || plan.route.waiting || plan.held() || b.cutOff ? 1200 : 500)) {
			b.away = 0;
			b.reached = 0;
			join(b, "got no further");
		} else if (b.away % 100 == 60 && b.lost == 0 && !b.route.is(Math.min(b.aim, b.route.size() - 1), FlightRoute.FREE)) {
			b.rail = 80; // back and forth at the same bend: take it exactly
		}
		if (b.lost > 0) {
			return lost(b, me);
		}
		FlightRoute r = b.route;
		int n = r.size();
		b.aim = Math.min(b.aim, n - 1);
		if (b.rail > 0) {
			return creep(b);
		}
		// look on along the way for as long as the straight line there is clear
		int tries = b.fast ? 10 : SWEEPS;
		boolean bend = false;
		while (b.aim < n - 1) {
			double d = b.pos.distanceTo(r.at(b.aim));
			if (r.is(b.aim, FlightRoute.FREE) && r.is(b.aim + 1, FlightRoute.FREE)) {
				if (d > 5 + 8 * b.vel.length()) {
					break;
				}
				if (d > 1 && air.blocked(b.pos, r.at(b.aim + 1))) { // v0.18.11: no short cut into the hill the way goes over
					bend = true;
					break;
				}
				b.aim++;
				continue;
			}
			if (d < 1.1 && !outOfTheDoorway(b, r.at(b.aim + 1))) {
				return Vec3.ZERO;
			}
			if (r.is(b.aim + 1, FlightRoute.BREAK) && d < 1.1 && !smash(b, r.at(b.aim + 1))) {
				return Vec3.ZERO;
			}
			if (d > 26 || tries-- <= 0 || !air.sweep(b.pos, r.at(b.aim + 1))) {
				break;
			}
			b.aim++;
		}
		if (r.is(b.aim, FlightRoute.BREAK)) {
			smash(b, r.at(b.aim));
		}
		Vec3 to = r.at(b.aim);
		boolean free = r.is(b.aim, FlightRoute.FREE);
		if ((ticks + b.index) % 4 == 0 && (free ? air.blocked(b.pos, to) : !air.sweep(b.pos, to))) {
			// swung out of line (or something is new in the way): back to the last point it can see
			int k = b.aim - 1, low = Math.max(0, b.aim - 12);
			while (k >= low && !air.sweep(b.pos, r.at(k))) {
				k--;
			}
			if (k >= low) {
				b.aim = k;
				to = r.at(k);
				free = r.is(k, FlightRoute.FREE);
				if (++b.swung >= 2) {
					b.rail = 40; // the same bend again: take it exactly
				}
			} else {
				b.lost = 1;
			}
		}
		double sight = b.pos.distanceTo(to);
		boolean end = b.aim == n - 1;
		if (b.still(24) && (!end || sight > 3)) {
			b.rail = 50;
		}
		if (end && sight < 1.6 && r != plan.route) {
			b.route = plan.route; // that way led nowhere: find the others
			b.aim = plan.route.size() - 1;
			b.lost = 1;
			if (++b.loops > 8) {
				b.loops = 0;
				join(b, "went round in circles");
			}
		}
		if (end && !r.complete) {
			b.loops = r == plan.route ? 0 : b.loops; // (waiting with the others is not going round in circles)
			// the way isn't known further than this yet: wait there, moving a little
			double a = ticks * 0.06 + b.index * 0.52;
			Vec3 near = to.add(Math.cos(a) * 1.3, Math.sin(a * 1.7) * 0.5 + 0.2, Math.sin(a) * 1.3);
			if (!air.sweep(to, near)) {
				near = to;
			}
			Vec3 d = near.subtract(b.pos);
			double len = d.length();
			return len < 1e-3 ? Vec3.ZERO : d.scale(Math.min(CRUISE, 0.16 * len) / len);
		}
		// the further it sees, the faster it goes; it slows for the bend it is coming to
		double speed = free && !bend ? top(b) : Math.min(top(b), 0.42 + (b.fast ? 0.5 : 0.15) * sight);
		if (!b.fast) {
			for (FlightBody o : bodies) { // no running into the one in front
				if (o != b && o.route == r && o.aim >= b.aim && o.state == FlightBody.FOLLOW && o.pos.distanceToSqr(b.pos) < 1.2
						&& to.subtract(b.pos).dot(o.pos.subtract(b.pos)) > 0.3 * sight) {
					speed = Math.min(speed, o.vel.length() + 0.1);
				}
			}
			speed = Math.max(speed, 0.2);
		}
		return sight < 1e-3 ? Vec3.ZERO : to.subtract(b.pos).scale(speed / sight);
	}

	/** After getting stuck: from point to point, exactly, slowly. A way that was found can always be flown like this. */
	private Vec3 creep(FlightBody b) {
		FlightRoute r = b.route;
		Vec3 to = r.at(b.aim);
		if (!air.sweep(b.pos, to)) {
			for (int k = b.aim - 1; k >= Math.max(0, b.aim - 16); k--) {
				if (air.sweep(b.pos, r.at(k))) {
					b.aim = k;
					b.blocked = 0;
					return exact(b, r.at(k));
				}
			}
			b.lost = 1;
			b.rail = 0;
			return Vec3.ZERO;
		}
		if (b.pos.distanceTo(to) < 0.02 && b.aim < r.size() - 1) {
			Vec3 next = r.at(b.aim + 1);
			if (!outOfTheDoorway(b, next)) {
				return Vec3.ZERO;
			}
			if (r.is(b.aim + 1, FlightRoute.BREAK) && !smash(b, next)) {
				return Vec3.ZERO;
			}
			if (air.sweep(b.pos, next)) {
				b.aim++;
				b.blocked = 0;
				to = next;
			} else if (++b.blocked > 6) {
				b.blocked = 0;
				if (r == plan.route) {
					plan.blocked(b.aim); // the world has changed: think again
					moveOver(r);
				} else {
					b.lost = 1;
				}
				b.rail = 0;
				return Vec3.ZERO;
			} else {
				b.rail = Math.max(b.rail, 10);
				return Vec3.ZERO;
			}
		}
		if (b.pos.distanceTo(to) > 4 && !r.is(b.aim, FlightRoute.FREE)) { // (in the open sky there is nothing to be exact about for long)
			b.rail = Math.max(b.rail, 10); // a long straight leg: see it through
		}
		return exact(b, to);
	}

	private static Vec3 exact(FlightBody b, Vec3 to) {
		Vec3 d = to.subtract(b.pos);
		double len = d.length();
		double v = Mth.clamp(0.2 * len, 0.35, 1.4); // (the line is clear all the way, so a long one needn't be crawled)
		return len <= v ? d : d.scale(v / len);
	}

	/** Out of sight of its own way: the nearest point of the plan it can see, else a search of its own, else -- much later -- {@link #join}. */
	private Vec3 lost(FlightBody b, Vec3 me) {
		b.lost++;
		if (b.search != null) {
			if (b.search.isDone()) {
				PathSearch.Result r = b.search.join();
				b.search = null;
				b.dig = r.status() == PathSearch.Status.SEALED; // (shut in: something it may break its way out of?)
				b.cutOff = !r.found(); // (a door shut behind the others: it waits for it a good while)
				FlightRoute way = r.found() ? onto(b.pos, FlightPlanner.aloneRoute(b.searchSnap, r)) : null;
				if (way != null) { // (one it can't get onto from here is no way: the count goes on, and the next look differs)
					b.route = way;
					b.aim = 0;
					b.rail = 30;
					b.lost = 0;
				}
				b.searchSnap = null;
			}
			return Vec3.ZERO;
		}
		if (b.lost % 5 == 2) {
			FlightRoute r = plan.route;
			int seen = -1;
			// close by first (the way may wind about for hundreds of points between here and its end), the furthest along of those
			for (int k = r.size() - 1, tested = 0; k >= 0 && tested < 60; k--) {
				if (r.at(k).distanceToSqr(b.pos) < 3.5 * 3.5) {
					tested++;
					if (air.sweep(b.pos, r.at(k))) {
						seen = k;
						break;
					}
				}
			}
			if (seen < 0) {
				int k = nearestAt(r, b.pos); // (the way may pass here more than once: the very nearest point always gets its turn)
				if (air.sweep(b.pos, r.at(k))) {
					seen = k;
				}
			}
			double best = 40 * 40;
			for (int k = r.size() - 1, tested = 0; seen < 0 && k >= 0 && tested < 24; k--) {
				if (r.at(k).distanceToSqr(b.pos) < best) {
					tested++;
					if (air.sweep(b.pos, r.at(k))) {
						seen = k;
						break;
					}
				}
			}
			if (seen >= 0) {
				b.search = null;
				b.route = r;
				b.aim = seen;
				b.lost = 0;
				b.rail = 0;
				return Vec3.ZERO;
			}
		}
		if (b.lost % 40 == 4) {
			WorldSnapshot[] s = new WorldSnapshot[1];
			b.search = plan.alone(b.pos, nearest(plan.route, b.pos), b.lost % 80 >= 40, b.dig, s);
			b.searchSnap = s[0];
		}
		if (b.lost > (b.cutOff ? 1200 : 300)) {
			join(b, "lost its way");
		}
		return Vec3.ZERO;
	}

	/**
	 * {@code way} from exactly here. It starts in the middle of the block the part is in, which may be round a corner from the part itself:
	 * then one axis after the other, and if that is no good either, from the next point along that can be reached. Null when none can.
	 */
	private FlightRoute onto(Vec3 from, FlightRoute way) {
		for (int k = 0; k < Math.min(4, way.size()); k++) {
			Vec3 to = way.at(k);
			Vec3[] bends = null;
			if (!air.sweep(from, to)) {
				for (int o = 0; o < AXES.length && bends == null; o++) {
					Vec3 a = from.with(AXES[o][0], to.get(AXES[o][0])), c = a.with(AXES[o][1], to.get(AXES[o][1]));
					if (air.sweep(from, a) && air.sweep(a, c) && air.sweep(c, to)) {
						bends = new Vec3[] { a, c };
					}
				}
				if (bends == null) {
					continue;
				}
			}
			FlightRoute n = new FlightRoute();
			if (bends != null) {
				n.add(bends[0], 0);
				n.add(bends[1], 0);
			}
			for (int i = k; i < way.size(); i++) {
				n.add(way.at(i), way.is(i, FlightRoute.BREAK) ? FlightRoute.BREAK : 0);
			}
			return n;
		}
		return null;
	}

	private static final net.minecraft.core.Direction.Axis[][] AXES = axes();

	private static net.minecraft.core.Direction.Axis[][] axes() {
		var x = net.minecraft.core.Direction.Axis.X;
		var y = net.minecraft.core.Direction.Axis.Y;
		var z = net.minecraft.core.Direction.Axis.Z;
		return new net.minecraft.core.Direction.Axis[][] { { y, x }, { y, z }, { x, y }, { z, y }, { x, z }, { z, x } };
	}

	private static Vec3 nearest(FlightRoute r, Vec3 p) {
		return r.at(nearestAt(r, p));
	}

	private static int nearestAt(FlightRoute r, Vec3 p) {
		int best = r.size() - 1;
		for (int k = best - 1; k >= 0; k--) {
			if (r.at(k).distanceToSqr(p) < r.at(best).distanceToSqr(p)) {
				best = k;
			}
		}
		return best;
	}

	/** The first to break something: the heaviest pieces. */
	private static final Part[] RAMS = { Part.CHEST, Part.RIGHT_BOOT, Part.LEFT_BOOT };
	/** How long the others wait for one of those. */
	private static final int RAM_WAIT = 30;
	private int ramAt = -1;

	/** Break (or open) what a body at {@code p} would touch. True when nothing is in the way there any more. */
	private boolean smash(FlightBody b, Vec3 p) {
		if (b.pos.distanceTo(p) > 1.7) {
			return true; // (not there yet)
		}
		if (air.sweep(b.pos, p)) { // (a door stands at the edge of its block: there is room in front of it, and no way on)
			return openDoors(b, p, false);
		}
		for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(p.x - air.HW, p.y - air.HH, p.z - air.HW), BlockPos.containing(p.x + air.HW, p.y + air.HH, p.z + air.HW))) {
			if (air.brittle(at.getX(), at.getY(), at.getZ()) && !smash(b, at.immutable())) {
				return false;
			}
		}
		return true;
	}

	/** The shut doors in the blocks a body at {@code p} is in: opened, whichever edge they stand at. False while one isn't yet. */
	private boolean openDoors(FlightBody b, Vec3 p, boolean traps) {
		for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(p.x - air.HW, p.y - air.HH, p.z - air.HW), BlockPos.containing(p.x + air.HW, p.y + air.HH, p.z + air.HW))) {
			BlockState s = level.getBlockState(at);
			if (SoftBlocks.opens(s) && (traps || s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock) && !smash(b, at.immutable())) {
				return false;
			}
		}
		return true;
	}

	/** It is in a doorway already, in front of the shut door, and has to go through it: that is opened. False while it isn't yet. */
	private boolean outOfTheDoorway(FlightBody b, Vec3 next) {
		return !whole || b.pos.distanceTo(next) > 1.7 || air.sweep(b.pos, next) || openDoors(b, b.pos, true);
	}

	private boolean smash(FlightBody b, BlockPos at) {
		if (!air.settled(at.getX(), at.getZ())) {
			return false; // (land still coming in next door)
		}
		if (level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
			return true;
		}
		boolean door = SoftBlocks.opens(level.getBlockState(at));
		if (!door && !whole && waitForRam(b)) {
			return false;
		}
		if (door && !clearOfTheSwing(at)) {
			return false;
		}
		ServerPlayer who = owner.get();
		if (who != null && level.getServer().getPlayerList().getPlayer(who.getUUID()) != null) {
			who = level.getServer().getPlayerList().getPlayer(who.getUUID()); // (a new one after a respawn)
		}
		if (who == null || !SoftBlocks.clear(level, who, at, through(at, b.pos))) {
			if (door && whole) {
				plan.hinges = false;
			} else {
				plan.smash = false; // it is protected: find a way that breaks nothing
			}
			FlightRoute r = b.route;
			if (r == plan.route) {
				plan.blocked(Math.max(0, r.is(b.aim, FlightRoute.BREAK) ? b.aim - 1 : b.aim));
				moveOver(r);
			}
			return false;
		}
		if (door) {
			return true;
		}
		ramAt = -1;
		smashed++;
		b.bumps++;
		b.vel = b.vel.scale(0.6);
		b.stun = 3;
		return true;
	}

	private int swingWait;

	/** A door swings into the space beside it: parts hanging there back off first (for a second at most). */
	private boolean clearOfTheSwing(BlockPos at) {
		List<AABB> panel = new java.util.ArrayList<>();
		for (int y = -1; y <= 1; y++) {
			BlockPos p = at.above(y);
			BlockState s = level.getBlockState(p);
			if (y == 0 || s.is(level.getBlockState(at).getBlock()) && s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock) {
				BlockState open = s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN, true);
				open.getCollisionShape(level, p).toAabbs().forEach(a -> panel.add(a.move(p).inflate(0.05)));
			}
		}
		// off to the side of the shut door they are on, never sideways into its frame
		BlockState shut = level.getBlockState(at);
		Direction.Axis axis = shut.getBlock() instanceof net.minecraft.world.level.block.TrapDoorBlock || !shut.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
				? Direction.Axis.Y : shut.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING).getAxis();
		net.minecraft.world.phys.shapes.VoxelShape leaf = shut.getCollisionShape(level, at);
		double mid = at.get(axis) + (leaf.isEmpty() ? 0.5 : (leaf.min(axis) + leaf.max(axis)) / 2);
		boolean clear = true;
		for (FlightBody o : bodies) {
			if (o.state == FlightBody.LANDED) {
				continue;
			}
			AABB me = AABB.ofSize(o.pos, 2 * air.HW, 2 * air.HH, 2 * air.HW);
			for (AABB a : panel) {
				if (a.intersects(me)) {
					clear = false;
					o.vel = Vec3.ZERO.with(axis, o.pos.get(axis) < mid ? -0.25 : 0.25);
					o.stun = Math.max(o.stun, 2);
				}
			}
		}
		swingWait = clear ? 0 : swingWait + 1;
		if (swingWait > 40) {
			swingWait = 0;
			return true;
		}
		return clear;
	}

	private boolean waitForRam(FlightBody b) {
		boolean coming = false;
		for (Part p : RAMS) {
			FlightBody o = bodies[p.ordinal()];
			if (o == b) {
				return false;
			}
			coming |= o.state <= FlightBody.FOLLOW && o.route == b.route && o.pos.distanceToSqr(b.pos) < 24 * 24;
		}
		if (ramAt < 0 || ticks - ramAt > RAM_WAIT + 40) {
			ramAt = ticks;
		}
		return coming && ticks - ramAt < RAM_WAIT;
	}

	/** For a door they opened: true once every part has come out on its other side (or the flight is over). */
	private java.util.function.BooleanSupplier through(BlockPos at, Vec3 opener) {
		Vec3 c = Vec3.atCenterOf(at), side = opener.subtract(c);
		net.minecraft.core.Direction out = net.minecraft.core.Direction.getNearest(side.x, side.y, side.z);
		Vec3 front = Vec3.atLowerCornerOf(out.getNormal());
		AABB doorway = new AABB(at).inflate(air.HW + 0.3, air.HH + 1, air.HW + 0.3);
		boolean[] seen = new boolean[bodies.length];
		return () -> {
			if (level.getGameTime() - lastTick > 3) {
				return true;
			}
			boolean all = true;
			for (int i = 0; i < bodies.length; i++) {
				FlightBody o = bodies[i];
				if (o.state == FlightBody.LANDED) {
					continue;
				}
				Vec3 d = o.pos.subtract(c);
				seen[i] |= d.lengthSqr() < 3 * 3;
				all &= seen[i] && d.dot(front) < 0 && !doorway.contains(o.pos);
			}
			return all;
		};
	}

	// ------------------------------------------------------------------ at the player

	/** Round and round until its turn comes, wherever there is room. */
	private Vec3 orbit(FlightBody b, Vec3 me) {
		double a = ticks * 0.11 + b.index * Mth.TWO_PI / 12 * 5, r = 2.3 + 0.35 * (b.index % 3), h = 0.35 + 0.5 * (b.index % 4) - 0.4;
		Vec3 to = null;
		for (int i = 0; i < 3 && to == null; i++, r *= 0.6) {
			Vec3 c = me.add(Math.cos(a) * r, h, Math.sin(a) * r);
			if (air.sweep(me, c) && (i > 0 || air.sweep(b.pos, c))) {
				to = c;
			}
		}
		if (to == null) {
			to = b.pos.distanceTo(me) > 2.2 ? me : b.pos;
		}
		Vec3 d = to.subtract(playerVel).subtract(b.pos);
		double len = d.length();
		return (len < 1e-3 ? Vec3.ZERO : d.scale(Math.min(0.75, 0.24 * len) / len)).add(playerVel);
	}

	/** Its turn: round to the side it comes in from (when there is room), then onto its place. */
	private Vec3 dock(FlightBody b, Entity player, Vec3 me) {
		Part p = MicroRepeaterSchedule.PARTS[b.index];
		Vec3 stop = latch(player, p);
		if (!b.turned && !b.fast) {
			if (b.age <= 1) {
				Vec3 on = new Vec3(stop.x - b.pos.x, 0, stop.z - b.pos.z);
				on = on.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : on.normalize();
				b.turn = plates ? round(p, on, yaw(player)) : MicroRepeaterPaths.turn(p, seed, on, yaw(player), stop.y - player.getY());
			}
			Vec3 via = b.turn == null ? null : stop.add(b.turn);
			if (via == null || b.age > 16 || b.pos.distanceTo(via) < 0.7 || !air.sweep(b.pos, via) || !air.sweep(via, stop)) {
				b.turned = true;
			} else {
				Vec3 d = via.subtract(playerVel).subtract(b.pos);
				return d.normalize().scale(Math.min(0.8 * pace, 0.25 + 0.3 * d.length())).add(playerVel);
			}
		}
		Vec3 d = stop.subtract(playerVel).subtract(b.pos); // (see come)
		double len = d.length();
		if (len < 1e-3) {
			return playerVel;
		}
		// the last stretch: quick, but not a bullet -- and never slower than the player runs away
		double speed = Math.min(b.fast ? 4 : pace, (b.fast ? 0.6 : 0.3) + (b.fast ? 0.6 : 0.22) * len);
		return d.scale(Math.min(speed, len) / len).add(playerVel);
	}

	/** A suit in plates: straight on, but for its back, which goes round them when it comes from in front. */
	private static Vec3 round(Part p, Vec3 on, float yaw) {
		double r = Math.toRadians(yaw);
		Vec3 front = new Vec3(-Math.sin(r), 0, Math.cos(r)), side = new Vec3(front.z, 0, -front.x);
		return p != Part.BACK || on.dot(front) > -0.3 ? null : front.scale(-0.7).add(side.scale(on.dot(side) > 0 ? -1.1 : 1.1));
	}

	/** Where the part goes on, kept where its body has room (a player against a wall is still inside their own box). */
	private Vec3 latch(Entity player, Part p) {
		Vec3 at = player.position().add(place(player, p));
		AABB box = player.getBoundingBox();
		double w = Math.max(0, box.getXsize() / 2 - air.HW), y0 = Math.min(box.minY + air.HH + 0.01, box.getCenter().y);
		double cx = player.getX(), cz = player.getZ();
		Vec3 in = new Vec3(Mth.clamp(at.x, cx - w, cx + w), Mth.clamp(at.y, y0, Math.max(y0, box.maxY - air.HH - 0.01)), Mth.clamp(at.z, cz - w, cz + w));
		return air.free(at) ? at : in;
	}

	/** Is it there? Near its place on the body (or passing it this tick), with nothing solid between. */
	private boolean touches(FlightBody b, Entity player, Vec3 feet) {
		Vec3 stop = latch(player, MicroRepeaterSchedule.PARTS[b.index]);
		Vec3 rel = b.pos.subtract(stop), before = rel.subtract(b.vel.subtract(playerVel));
		Vec3 d = rel.subtract(before);
		double l2 = d.lengthSqr(), t = l2 < 1e-9 ? 1 : Mth.clamp(-before.dot(d) / l2, 0, 1);
		if (before.add(d.scale(t)).length() > 0.5 && player.getBoundingBox().distanceToSqr(b.pos) > 0.12 * 0.12) {
			return false;
		}
		return air.loaded(b.pos.x, b.pos.z) && air.loaded(stop.x, stop.z)
				&& level.clip(new ClipContext(b.pos, stop, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
	}

	// ------------------------------------------------------------------ for the screen

	/** Send where everything is: every tick to those who can see it, now and then to the player it is coming for. */
	public void send(Entity owner, String suitId) {
		SuitFlightPayload all = null;
		for (ServerPlayer v : level.players()) {
			double d = Double.MAX_VALUE;
			for (FlightBody b : bodies) {
				if (b.state != FlightBody.LANDED) {
					d = Math.min(d, b.pos.distanceToSqr(v.position()));
				}
			}
			if (whole ? v == owner && ticks % 2 == 0 : d < 128 * 128 || v == owner && ticks % 4 == 0) { // (a whole suit is an entity: seen anyway)
				if (all == null) {
					all = payload(owner, suitId);
				}
				if (net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(v, SuitFlightPayload.TYPE)) {
					net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(v, all);
				}
			}
		}
	}

	/** A part still on the suit is wherever the suit's feet are: the screens put it in its place there. */
	private Vec3 shown(FlightBody b) {
		return b.state == FlightBody.HELD ? hull : b.pos;
	}

	private SuitFlightPayload payload(Entity owner, String suitId) {
		float[] xyz = new float[MicroRepeaterSchedule.COUNT * 3];
		if (whole) {
			Vec3 at = bodies[0].pos;
			byte[] all = new byte[MicroRepeaterSchedule.COUNT];
			java.util.Arrays.fill(all, (byte) FlightBody.FOLLOW);
			return new SuitFlightPayload(owner.getId(), level.getGameTime(), suitId, yaw, waiting() || shutIn(), true, at.x, at.y, at.z,
					owner.getX(), owner.getY(), owner.getZ(), all, xyz);
		}
		byte[] st = new byte[MicroRepeaterSchedule.COUNT];
		Vec3 base = null;
		for (FlightBody b : bodies) {
			if (b.state != FlightBody.LANDED && base == null) {
				base = shown(b);
			}
		}
		if (base == null) {
			base = from;
		}
		for (FlightBody b : bodies) {
			int i = b.index;
			Vec3 at = shown(b);
			xyz[i * 3] = (float) (at.x - base.x);
			xyz[i * 3 + 1] = (float) (at.y - base.y);
			xyz[i * 3 + 2] = (float) (at.z - base.z);
			st[i] = (byte) (b.state | (b.bumps & 15) << 3);
		}
		return new SuitFlightPayload(owner.getId(), level.getGameTime(), suitId, yaw, waiting() || shutIn(), false, base.x, base.y, base.z,
				owner.getX(), owner.getY(), owner.getZ(), st, xyz);
	}

	/** Every part still in the air (for the harness's own overlap check). */
	public List<AABB> boxes() {
		List<AABB> out = new java.util.ArrayList<>();
		for (FlightBody b : bodies) {
			if (b.state != FlightBody.LANDED) {
				out.add(air.box(b.pos));
			}
		}
		return out;
	}
}
