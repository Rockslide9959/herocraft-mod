package com.projecthero.mod.shangchi.rings;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.data.ShangAttachments;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: the only code that moves the Ten Rings (server side). A move asks for rings that are on his arms ({@link #take}),
 * sends them out ({@link #shoot}, {@link #form}, {@link #place}), one after another if it likes ({@link #later}), and every one of them
 * comes home by itself: when its flight ends, its time is up, its shape is gone, or {@link #recall} calls it. {@link #reset} puts all ten
 * on his arms at once (death, a new world, leaving).
 */
public final class Rings {
	/** Farther than this (or where no land is loaded) a ring isn't followed all the way: it comes into view on the side it lies on. */
	public static final double MAX_HOME = 160.0;
	/** Ticks from the hand to its place on the forearm. */
	private static final int SLIDE = 4;
	/** A construct's rings go straight into the next one from this near. */
	private static final double HANDY = 24;

	/** One throw of rings: what it does to what it passes through, each creature once on the way out and once on the way back. */
	public static final class Cast {
		final float out, back;
		final double radius;
		final Set<Integer> hitOut = new HashSet<>(), hitBack = new HashSet<>();
		final Consumer<LivingEntity> onHit;

		public Cast(float out, float back, double radius, Consumer<LivingEntity> onHit) {
			this.out = out;
			this.back = back;
			this.radius = radius;
			this.onHit = onHit;
		}
	}

	private record Task(long at, int ring, Runnable run) {
	}

	/** Server-only bookkeeping of one player: rings about to leave, and what the flying ones do. */
	private static final class Track {
		final List<Task> tasks = new ArrayList<>();
		final Cast[] casts = new Cast[RingsState.COUNT];
		final Trip[] trips = new Trip[RingsState.COUNT];
		final Load[] loads = new Load[RingsState.COUNT];
		/** The one way that is being looked for, and the last ones found (another ring near by takes the same). */
		RingWay search;
		final List<Known> known = new ArrayList<>();
		int reserved;
	}

	/** A ring on its way home: how far it has come, how fast it goes, the last place he was in plain sight of its way, and since when it is there. */
	private static final class Trip {
		double s, v;
		Vec3 seen, him;
		long there;
	}

	private record Known(long at, List<Vec3> way) {
	}

	private static final Map<UUID, Track> TRACKS = new ConcurrentHashMap<>();

	private Rings() {
	}

	public static void clearSessionState() {
		TRACKS.clear();
	}

	public static void forget(UUID id) {
		TRACKS.remove(id);
	}

	private static Track track(Player p) {
		return TRACKS.computeIfAbsent(p.getUUID(), k -> new Track());
	}

	// ---------------------------------------------------------------- looking

	/** Client-safe. Never null: without the attachment all ten are on his arms. */
	public static RingsState peek(Player p) {
		RingsState s = p.getAttachedOrElse(ShangAttachments.RINGS, null);
		return s == null ? new RingsState() : s;
	}

	public static int onArms(Player p) {
		return peek(p).onArms();
	}

	/** Rings a move can have right now: on his arms and not already promised to one. */
	public static int free(ServerPlayer p) {
		return Math.max(0, onArms(p) - Integer.bitCount(track(p).reserved));
	}

	private static void set(ServerPlayer p, RingsState s) {
		p.setAttached(ShangAttachments.RINGS, s);
	}

	private static void put(ServerPlayer p, int ring, Ring r) {
		RingsState s = peek(p).copy();
		s.rings[ring] = r;
		set(p, s);
	}

	private static long now(Player p) {
		return p.level().getGameTime();
	}

	// ---------------------------------------------------------------- sending them out

	/**
	 * Up to {@code n} rings from his arms, the ones nearest the hands first, right and left in turn ({@code side} 1 = the right arm's
	 * only, -1 = the left's, 0 = both). They are kept for the caller until they leave.
	 */
	public static List<Integer> take(ServerPlayer p, int n, int side) {
		RingsState s = peek(p);
		Track t = track(p);
		List<Integer> out = new ArrayList<>();
		for (int k = 0; k < RingsState.COUNT && out.size() < n; k++) {
			int i = side == 0 ? (k % 2 == 0 ? k / 2 : 5 + k / 2) : side > 0 ? k : k + 5;
			if (side != 0 && k >= RingsState.PER_ARM) {
				break;
			}
			if (s.rings[i].home() && (t.reserved & 1 << i) == 0) {
				t.reserved |= 1 << i;
				out.add(i);
			}
		}
		return out;
	}

	/** Runs {@code run} for ring {@code i} in {@code delay} ticks (at once for 0); the ring stays promised until then. */
	private static void later(ServerPlayer p, int i, int delay, Runnable run) {
		Track t = track(p);
		t.reserved |= 1 << i;
		if (delay <= 0) {
			t.reserved &= ~(1 << i);
			run.run();
		} else {
			t.tasks.add(new Task(now(p) + delay, i, run));
		}
	}

	/** Ring {@code i} flies from his hand to {@code to} and comes back. {@code to} is worked out when it leaves. */
	public static void shoot(ServerPlayer p, int i, int delay, int ticks, float bend, java.util.function.Supplier<Vec3> to, Cast cast) {
		later(p, i, delay, () -> {
			Vec3 from = RingPaths.hand(p, i < RingsState.PER_ARM);
			track(p).casts[i] = cast;
			Vec3 end = stop(p, from, to.get());
			put(p, i, Ring.shot(now(p), ticks, from, end, bend == 0 || bowed(p, from, end, bend) ? bend : 0f));
		});
	}

	/** Ring {@code i} leaves the shape it is in, from {@code from}, and flies at {@code to}. */
	public static void dart(ServerPlayer p, int i, Vec3 from, Vec3 to, int ticks, float bend, Cast cast) {
		Vec3 end = stop(p, from, to);
		track(p).casts[i] = cast;
		put(p, i, Ring.shot(now(p), ticks, from, end, bowed(p, from, end, bend) ? bend : 0f));
	}

	/** On his arms, or no farther off than the end of a blow: what a punch has behind it. */
	public static int near(ServerPlayer p) {
		RingsState s = peek(p);
		int n = 0;
		for (int i = 0; i < RingsState.COUNT; i++) {
			Ring r = s.rings[i];
			n += r.home() || (r.mode() == Ring.SHOT || r.mode() == Ring.BACK) && where(p, s, i).distanceToSqr(RingPaths.chest(p)) < 16 ? 1 : 0;
		}
		return n;
	}

	/** Ring {@code i} goes for what lies at {@code at} and brings it to him. */
	public static void fetch(ServerPlayer p, int i, Vec3 at, int ticks) {
		later(p, i, 1, () -> {
			track(p).casts[i] = null;
			track(p).loads[i] = new Load();
			put(p, i, Ring.shot(now(p), ticks, RingPaths.hand(p, i < RingsState.PER_ARM), at, 0f));
		});
	}

	/** What a fetching ring carries. */
	private static final class Load {
		final List<net.minecraft.world.entity.item.ItemEntity> items = new ArrayList<>();
		final List<Integer> delay = new ArrayList<>();
		boolean there;
	}

	/** It is where they lie: the stack, and what lies right beside it, come along. Items kept for somebody else stay. */
	private static void load(ServerPlayer p, Load l, Vec3 at) {
		l.there = true;
		for (net.minecraft.world.entity.item.ItemEntity e : p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(at, at).inflate(1.6))) {
			java.util.UUID kept = ((com.projecthero.mod.mixin.ItemEntityPickupAccessor) e).projecthero$getTarget();
			if (e.isAlive() && (kept == null || kept.equals(p.getUUID())) && l.items.size() < 32) {
				l.items.add(e);
				e.setPickUpDelay(20); // on the way it is the ring's
			}
		}
		if (!l.items.isEmpty()) {
			p.level().playSound(null, at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.CHAIN_PLACE, net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 1.5f);
		}
	}

	private static void carry(Load l, Vec3 at) {
		for (var e : l.items) {
			if (e.isAlive()) {
				e.setPos(at.x, at.y - 0.15, at.z);
				e.setDeltaMovement(Vec3.ZERO);
				e.setPickUpDelay(20);
				e.hasImpulse = true;
			}
		}
	}

	/** Into his hands; what doesn't fit lies at his feet. */
	private static void unload(ServerPlayer p, Load l) {
		for (var e : l.items) {
			if (e.isAlive()) {
				e.setPos(p.getX(), p.getY() + 0.1, p.getZ());
				e.setDeltaMovement(Vec3.ZERO);
				e.setNoPickUpDelay();
				e.playerTouch(p);
			}
		}
	}

	/** Is there room for the curve? Else it goes straight. */
	private static boolean bowed(ServerPlayer p, Vec3 from, Vec3 to, float bend) {
		Vec3 last = from;
		for (int k = 1; k <= 6; k++) {
			Vec3 at = RingPaths.shot(from, to, bend, k / 6.0);
			if (p.level().clip(new ClipContext(last, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) {
				return false;
			}
			last = at;
		}
		return true;
	}

	/** {@code to}, or where the first block on the way is. */
	public static Vec3 stop(Player p, Vec3 from, Vec3 to) {
		HitResult h = p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		return h.getType() == HitResult.Type.MISS ? to : h.getLocation().add(from.subtract(to).normalize().scale(0.25));
	}

	/** These rings make {@code shape}, leaving {@code gap} ticks apart. */
	public static void form(ServerPlayer p, RingShape shape, List<Integer> rings, int gap) {
		RingsState s = peek(p).copy();
		s.put(shape);
		set(p, s);
		for (int k = 0; k < rings.size(); k++) {
			int i = rings.get(k), idx = k;
			later(p, i, k * gap, () -> {
				if (peek(p).shape(shape.kind()) != null) {
					put(p, i, Ring.inShape(now(p), shape.kind(), idx));
				}
			});
		}
	}

	/**
	 * {@code n} rings for a new construct: the ones on his arms, and the ones of an old construct near him, which go straight into the new one.
	 * Whatever else is out ends and flies home; a ring that is on its way can't be used yet.
	 */
	public static List<Integer> gather(ServerPlayer p, int n) {
		Track t = track(p);
		t.tasks.clear();
		t.reserved = 0;
		java.util.Arrays.fill(t.casts, null);
		RingsState old = peek(p), s = old.copy();
		s.shapes.clear();
		List<Integer> out = new ArrayList<>();
		for (int k = 0; k < RingsState.COUNT; k++) {
			int i = k % 2 == 0 ? k / 2 : 5 + k / 2;
			if (out.size() < n && ready(p, old, i)) {
				out.add(i);
				t.reserved |= 1 << i;
			}
			if (!s.rings[i].home() && s.rings[i].mode() != Ring.BACK) {
				s.rings[i] = wayHome(p, i, where(p, old, i), 0); // unless the new shape calls it
			}
		}
		set(p, s);
		return out;
	}

	private static boolean ready(ServerPlayer p, RingsState s, int i) {
		Ring r = s.rings[i];
		if (r.home()) {
			return true;
		}
		Vec3 at = where(p, s, i), to = RingPaths.chest(p);
		return r.mode() != Ring.BACK && at.distanceToSqr(to) < HANDY * HANDY && RingWay.clear(p.level(), p, at, to);
	}

	/** How many rings a construct could have right now. */
	public static int ready(ServerPlayer p) {
		RingsState s = peek(p);
		int n = 0;
		for (int i = 0; i < RingsState.COUNT; i++) {
			n += ready(p, s, i) ? 1 : 0;
		}
		return n;
	}

	/** The rings of {@code kind} fly off to where {@code to} says (index, count), and come home from there. */
	public static void fire(ServerPlayer p, int kind, java.util.function.BiFunction<Integer, Integer, Vec3> to, int ticks) {
		RingsState old = peek(p);
		if (old.shape(kind) == null) {
			return;
		}
		dropTasks(p);
		RingsState s = old.copy();
		s.shapes.removeIf(o -> o.kind() == kind);
		int n = 0;
		for (Ring r : s.rings) {
			n += r.mode() == Ring.SHAPE && r.shape() == kind ? 1 : 0;
		}
		int k = 0;
		for (int i = 0; i < RingsState.COUNT; i++) {
			if (s.rings[i].mode() == Ring.SHAPE && s.rings[i].shape() == kind) {
				Vec3 from = RingPaths.hand(p, i < RingsState.PER_ARM);
				track(p).casts[i] = null;
				s.rings[i] = Ring.shot(now(p), ticks, from, stop(p, from, to.apply(k++, n)), 0f);
			}
		}
		set(p, s);
	}

	/**
	 * {@code kind} is to be made of {@code want} rings, two and two. Too many: its last ones fly home from {@code from}. Too few: free ones from
	 * his arms join, the right arm's in the even places; while there aren't two it waits (call it again).
	 */
	public static void resize(ServerPlayer p, int kind, int want, Vec3 from) {
		RingsState old = peek(p);
		RingShape sh = old.shape(kind);
		if (sh == null) {
			return;
		}
		List<Integer> in = new ArrayList<>();
		for (int i = 0; i < RingsState.COUNT; i++) {
			if (old.rings[i].mode() == Ring.SHAPE && old.rings[i].shape() == kind) {
				in.add(i);
			}
		}
		in.sort(java.util.Comparator.comparingInt(i -> old.rings[i].idx()));
		int had = in.size();
		RingsState s = null;
		while (in.size() > want) {
			s = s == null ? old.copy() : s;
			int i = in.removeLast();
			track(p).casts[i] = null;
			s.rings[i] = wayHome(p, i, from, (had - 1 - in.size()) / 2);
		}
		while (in.size() < want && free(p) >= (in.size() % 2 == 0 ? 2 : 1)) {
			s = s == null ? old.copy() : s;
			for (int k = in.size() % 2; k < 2; k++) {
				List<Integer> one = take(p, 1, k == 0 ? 1 : -1);
				int i = (one.isEmpty() ? take(p, 1, 0) : one).getFirst();
				s.rings[i] = Ring.inShape(now(p), kind, in.size());
				in.add(i);
			}
		}
		if (s != null) {
			for (int i : in) {
				track(p).reserved &= ~(1 << i);
			}
			s.put(sh.rings(in.size()));
			set(p, s);
		}
	}

	/** Moves a shape that is out (a rolling wheel, the saw, a chain's hook). */
	public static void update(ServerPlayer p, RingShape shape) {
		if (peek(p).shape(shape.kind()) != null) {
			RingsState s = peek(p).copy();
			s.put(shape);
			set(p, s);
		}
	}

	/** Ring {@code i} hangs at {@code pos}, its hole facing {@code axis}, for {@code ticks}. */
	public static void place(ServerPlayer p, int i, int delay, int ticks, Vec3 pos, Vec3 axis, float radius) {
		later(p, i, delay, () -> put(p, i, Ring.placed(now(p), ticks, pos, axis, radius)));
	}

	// ---------------------------------------------------------------- coming home

	/** Where ring {@code i} is, near enough (for the way home). */
	public static Vec3 where(Player p, RingsState s, int i) {
		Ring r = s.rings[i];
		Vec3 chest = p.position().add(0, p.getBbHeight() * 0.6, 0);
		return switch (r.mode()) {
			case Ring.SHOT -> RingPaths.shot(r.a(), r.b(), r.bend(), (now(p) - r.at()) / (double) r.ticks());
			case Ring.PLACED, Ring.PILE -> r.b();
			case Ring.BACK -> {
				Track t = TRACKS.get(p.getUUID());
				yield t == null || t.trips[i] == null ? r.a() : RingPaths.along(r.a(), r.way(), chest, t.trips[i].s, new int[1]);
			}
			case Ring.SHAPE -> {
				RingShape sh = s.shape(r.shape());
				if (sh == null) {
					yield chest;
				}
				if (sh.kind() == RingShape.SKY) {
					yield RingPaths.sky(sh.a(), r.idx());
				}
				yield RingShape.chain(sh.kind()) ? chest.lerp(sh.a(), (r.idx() + 0.5) / Math.max(1, sh.n()))
						: sh.kind() == RingShape.CAGE || sh.kind() == RingShape.GIANT || sh.kind() == RingShape.SAW || sh.kind() == RingShape.STORM
								|| sh.kind() == RingShape.LODGE ? sh.a() : chest;
			}
			default -> chest;
		};
	}

	/** Ring {@code i} sets out for home from {@code from} in {@code delay} ticks: straight if it can, else it waits a moment for a way ({@link #ways}). */
	private static Ring wayHome(ServerPlayer p, int i, Vec3 from, int delay) {
		return wayHome(p, i, from, delay, 0.3);
	}

	private static Ring wayHome(ServerPlayer p, int i, Vec3 from, int delay, double speed) {
		Vec3 chest = RingPaths.chest(p);
		Trip trip = new Trip();
		trip.v = speed;
		trip.seen = chest;
		track(p).trips[i] = trip;
		long at = now(p) + delay;
		if (from.distanceTo(chest) > MAX_HOME || !RingWay.loaded(p.level(), from, chest)) {
			Vec3 in = RingWay.afar(p.level(), p, from, chest, 52);
			trip.v = RingPaths.FAST;
			return in == null ? Ring.back(at, Ring.GHOST, from, List.of(), 0f) : Ring.back(at, Ring.AFAR, in, List.of(), (float) RingPaths.FAST);
		}
		return Ring.back(at, RingWay.clear(p.level(), p, from, chest) ? Ring.FLY : Ring.WAIT, from, List.of(), (float) speed);
	}

	/** Calls the rings home from another world: {@code from} is where they lay, as seen from here. */
	public static void callFrom(ServerPlayer p, Vec3 from, int gap) {
		RingsState s = new RingsState();
		track(p);
		Vec3 far = from.subtract(RingPaths.chest(p));
		Vec3 out = RingPaths.chest(p).add((far.lengthSqr() < 1 ? new Vec3(1, 0, 0) : far.normalize()).scale(MAX_HOME * 2));
		for (int k = 0; k < RingsState.COUNT; k++) {
			s.rings[elbowFirst(k)] = wayHome(p, elbowFirst(k), out, k * gap);
		}
		set(p, s);
	}

	/** The ring for the place nearest the elbow goes first, right and left in turn: so none has to pass another on the arm. */
	private static int elbowFirst(int k) {
		return RingsState.PER_ARM - 1 - k / 2 + (k % 2 == 0 ? 0 : RingsState.PER_ARM);
	}

	/** The rings that wait for a way: one search at a time, a few cells of it a tick; the others near by then take the same way. */
	private static RingsState ways(ServerPlayer p, Track t, RingsState s, long now) {
		RingsState n = null;
		Vec3 chest = RingPaths.chest(p);
		t.known.removeIf(k -> now - k.at > 60);
		int first = -1;
		for (int i = 0; i < RingsState.COUNT; i++) {
			Ring r = s.rings[i];
			if (r.mode() != Ring.BACK || r.how() != Ring.WAIT) {
				continue;
			}
			List<Vec3> way = null;
			for (Known k : t.known) {
				way = way == null ? join(p, r.a(), k.way) : way;
			}
			if (way == null && t.search != null && t.search.ring().equals(r.a())) {
				if (!t.search.look(RingWay.STEP)) {
					return n == null ? s : n; // still looking: next tick
				}
				way = t.search.found() != null ? t.search.found() : RingWay.over(p.level(), p, r.a(), chest);
				t.search = null;
				if (way == null) { // shut in
					n = n == null ? s.copy() : n;
					n.rings[i] = Ring.back(now, Ring.GHOST, r.a(), List.of(), 0f);
					continue;
				}
				t.known.add(new Known(now, way));
			}
			if (way == null) {
				first = first < 0 ? i : first;
				continue;
			}
			n = n == null ? s.copy() : n;
			n.rings[i] = Ring.back(Math.max(now, r.at()), Ring.FLY, r.a(), way, r.bend());
			t.trips[i].seen = way.isEmpty() ? chest : null;
		}
		boolean running = false;
		for (Ring r : (n == null ? s : n).rings) {
			running |= t.search != null && r.how() == Ring.WAIT && r.mode() == Ring.BACK && r.a().equals(t.search.ring());
		}
		if (!running) {
			t.search = first < 0 ? null : new RingWay(p.level(), p, s.rings[first].a(), chest);
		}
		return n == null ? s : n;
	}

	/** From {@code from} onto a way that is known: at the last of its corners in sight. */
	private static List<Vec3> join(ServerPlayer p, Vec3 from, List<Vec3> way) {
		for (int k = way.size() - 1; k >= 0; k--) {
			if (from.distanceToSqr(way.get(k)) < 40 * 40 && RingWay.clear(p.level(), p, from, way.get(k))) {
				return way.subList(k, way.size());
			}
		}
		return null;
	}

	/** One tick of ring {@code i}'s way home: on along it, after him if he has moved on, and onto his arm. */
	private static Ring fly(ServerPlayer p, Track t, int i, Ring r, long now) {
		Trip q = t.trips[i];
		if (q == null) {
			q = t.trips[i] = new Trip();
			q.v = r.bend();
		}
		long age = now - r.at();
		if (age <= 0) {
			return r;
		}
		if (r.how() == Ring.GHOST || r.how() == Ring.FORM) {
			return age >= r.ticks() ? Ring.ON_ARM : r;
		}
		if (q.there > 0) {
			return now - q.there >= SLIDE ? Ring.ON_ARM : r;
		}
		Vec3 chest = RingPaths.chest(p);
		int[] leg = new int[1];
		Vec3 was = RingPaths.along(r.a(), r.way(), chest, q.s, leg);
		boolean last = leg[0] == r.way().size();
		if ((now + i) % 3 == 0 && was.distanceToSqr(chest) > 2) {
			if (!last && RingWay.clear(p.level(), p, was, chest)) { // he is in plain sight now
				if (RingPaths.length(r.a(), r.way(), chest) - q.s > was.distanceTo(chest) + 1) {
					q.s = 0;
					q.seen = chest;
					return Ring.back(now, Ring.FLY, was, List.of(), (float) q.v);
				}
			} else if (!RingWay.clear(p.level(), p, last ? was : r.way().getLast(), chest)) {
				// he went round a corner: after him, by the place where he was last seen
				if (q.seen != null && r.way().size() < 200 && RingWay.clear(p.level(), p, q.seen, chest)) {
					List<Vec3> on = new ArrayList<>(r.way());
					on.add(q.seen);
					q.seen = chest;
					return r.along(on);
				}
				Vec3 at = was;
				double v = q.v;
				return wayHome(p, i, at, 0, v); // (thrown by something, teleported: look again from here)
			} else {
				q.seen = chest;
			}
		}
		double left = RingPaths.length(r.a(), r.way(), chest) - q.s;
		Vec3 to = left < 1.0e-3 ? Vec3.ZERO : chest.subtract(last ? was : r.way().getLast()).normalize();
		q.v = RingPaths.speed(q.v, left, q.him == null ? 0 : chest.subtract(q.him).dot(to), age, 1, com.projecthero.mod.shangchi.item.ShangOutfitItem.ringReturn(p));
		q.him = chest;
		q.s += q.v;
		Vec3 at = RingPaths.along(r.a(), r.way(), chest, q.s, leg);
		Cast c = t.casts[i];
		if (c != null && c.back > 0) {
			hits(p, c, c.hitBack, c.back, was, at);
		}
		if (left - q.v < 0.9) {
			q.there = now;
		}
		return r;
	}

	/** Nothing is out: all on his arms, or away, or in their heap. */
	public static boolean still(Player p) {
		RingsState s = peek(p);
		for (Ring r : s.rings) {
			if (!r.home() && r.mode() != Ring.GONE && r.mode() != Ring.PILE) {
				return false;
			}
		}
		return s.shapes.isEmpty();
	}

	/** Every ring that is out comes home, {@code gap} ticks apart; everything they made is gone. */
	public static void recall(ServerPlayer p, int gap) {
		Track t = track(p);
		t.tasks.clear();
		t.reserved = 0;
		RingsState s = peek(p).copy();
		s.shapes.clear();
		int k = 0;
		for (int j = 0; j < RingsState.COUNT; j++) {
			int i = elbowFirst(j);
			Ring r = s.rings[i];
			if (!r.home() && r.mode() != Ring.BACK) {
				s.rings[i] = wayHome(p, i, where(p, peek(p), i), k++ * gap);
			}
		}
		set(p, s);
	}

	/** {@code kind} ends and its rings come home (a no-op when it isn't out). */
	public static void end(ServerPlayer p, int kind) {
		end(p, kind, 0);
	}

	/** The first of them sets out in {@code delay} ticks. */
	public static void end(ServerPlayer p, int kind, int delay) {
		RingsState old = peek(p);
		if (old.shape(kind) == null) {
			return;
		}
		RingsState s = old.copy();
		s.shapes.removeIf(o -> o.kind() == kind);
		int k = 0;
		for (int j = 0; j < RingsState.COUNT; j++) {
			int i = elbowFirst(j);
			Ring r = s.rings[i];
			boolean mine = r.mode() == Ring.SHAPE && r.shape() == kind
					|| r.mode() == Ring.PLACED && (kind == RingShape.BRIDGE || kind == RingShape.LADDER || kind == RingShape.LAUNCHER);
			if (mine) {
				s.rings[i] = wayHome(p, i, where(p, old, i), delay + k++ / 2);
			}
		}
		set(p, s);
		if (kind >= RingShape.BRIDGE) {
			dropTasks(p);
		}
	}

	private static void dropTasks(ServerPlayer p) {
		Track t = track(p);
		t.tasks.clear();
		t.reserved = 0;
	}

	/** Nothing left out: all ten are on his arms, or away, or in their heap in this world, whichever he left them. */
	public static void reset(ServerPlayer p) {
		TRACKS.remove(p.getUUID());
		RingsState s = p.getAttachedOrElse(ShangAttachments.RINGS, null), n = new RingsState();
		com.projecthero.mod.shangchi.data.ShangState st = ShangChi.peek(p);
		if (st != null && st.rings && (!st.on || !st.pileIn.isEmpty())) {
			boolean here = st.pileIn.equals(p.level().dimension().location().toString());
			for (int i = 0; i < RingsState.COUNT; i++) {
				n.rings[i] = here ? Ring.pile(0, 1, new Vec3(st.pileX, st.pileY, st.pileZ), i) : Ring.gone(0);
			}
		}
		if (s == null ? n.onArms() < RingsState.COUNT : !s.shapes.isEmpty() || !java.util.Arrays.equals(s.rings, n.rings)) {
			set(p, n);
		}
	}

	// ---------------------------------------------------------------- H: off, on, and the heap

	/** All ten slide off over his hands, go round once and are gone. */
	public static void away(ServerPlayer p) {
		RingsState s = settle(p);
		for (int k = 0; k < RingsState.COUNT; k++) {
			s.rings[k] = Ring.gone(now(p) + k % RingsState.PER_ARM);
		}
		set(p, s);
	}

	/** All ten form again beside him, go round once and slide on. */
	public static void on(ServerPlayer p) {
		RingsState s = settle(p);
		for (int k = 0; k < RingsState.COUNT; k++) {
			s.rings[elbowFirst(k)] = new Ring(Ring.BACK, (byte) 0, (byte) 0, now(p) + k / 2, Ring.CIRCLE + 8 + SLIDE, RingPaths.chest(p), Vec3.ZERO, 0.3f, Ring.FORM, List.of());
		}
		set(p, s);
	}

	/** All ten fly to {@code spot} and fall in a heap there. Ticks until the last one lies. */
	public static int drop(ServerPlayer p, Vec3 spot) {
		RingsState s = settle(p);
		int fly = Math.max(4, (int) Math.round(spot.distanceTo(p.getEyePosition()) / 1.6));
		for (int k = 0; k < RingsState.COUNT; k++) {
			int i = k % 2 == 0 ? k / 2 : 5 + k / 2;
			s.rings[i] = Ring.pile(now(p) + k, fly, spot, k);
		}
		set(p, s);
		return fly + RingsState.COUNT;
	}

	/** Out of the heap at {@code spot} in this world, home to him. */
	public static void pickUp(ServerPlayer p, Vec3 spot) {
		RingsState s = settle(p);
		for (int k = 0; k < RingsState.COUNT; k++) {
			s.rings[elbowFirst(k)] = wayHome(p, elbowFirst(k), spot.add(0, 0.5, 0), k);
		}
		set(p, s);
	}

	/** Whatever was going on is over. */
	private static RingsState settle(ServerPlayer p) {
		dropTasks(p);
		java.util.Arrays.fill(track(p).casts, null);
		RingsState s = peek(p).copy();
		s.shapes.clear();
		return s;
	}

	// ---------------------------------------------------------------- the tick

	public static void tick(ServerPlayer p) {
		Track t = track(p);
		long now = now(p);
		if (!t.tasks.isEmpty()) {
			List<Task> due = new ArrayList<>();
			t.tasks.removeIf(x -> x.at <= now && due.add(x));
			for (Task x : due) {
				t.reserved &= ~(1 << x.ring);
				x.run.run();
			}
		}
		RingsState s = peek(p);
		if (still(p)) {
			return;
		}
		for (RingShape sh : List.copyOf(s.shapes)) {
			if (sh.until() > 0 && now >= sh.until()) {
				end(p, sh.kind());
			}
		}
		s = peek(p);
		RingsState looked = ways(p, t, s, now), n = looked == s ? null : looked;
		s = looked;
		for (int i = 0; i < RingsState.COUNT; i++) {
			Ring r = s.rings[i];
			long age = now - r.at();
			Ring next = switch (r.mode()) {
				case Ring.SHOT -> {
					strike(p, t.casts[i], r, age);
					if (t.loads[i] != null && age >= r.ticks()) {
						load(p, t.loads[i], r.b());
					}
					yield age >= r.ticks() ? wayHome(p, i, r.b(), 0) : r;
				}
				case Ring.PLACED -> age >= r.ticks() ? wayHome(p, i, r.b(), 0) : r;
				case Ring.SHAPE -> s.shape(r.shape()) == null ? wayHome(p, i, where(p, s, i), 0) : r;
				case Ring.BACK -> {
					Ring on = r.how() == Ring.WAIT ? r : fly(p, t, i, r, now);
					Load l = t.loads[i];
					if (l != null && !on.home()) {
						carry(l, where(p, s, i));
					} else if (l != null) {
						unload(p, l);
						t.loads[i] = null;
					}
					if (on.home()) {
						t.casts[i] = null;
						t.trips[i] = null;
					}
					yield on;
				}
				default -> r;
			};
			if (next != r) {
				n = n == null ? s.copy() : n;
				n.rings[i] = next;
			}
		}
		if (n != null) {
			set(p, n);
		}
	}

	private static void strike(ServerPlayer p, Cast c, Ring r, long age) {
		if (c != null && age > 0) {
			hits(p, c, c.hitOut, c.out, RingPaths.shot(r.a(), r.b(), r.bend(), (age - 1) / (double) r.ticks()),
					RingPaths.shot(r.a(), r.b(), r.bend(), age / (double) r.ticks()));
		}
	}

	private static void hits(ServerPlayer p, Cast c, Set<Integer> done, float damage, Vec3 from, Vec3 to) {
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(c.radius + 0.5), e -> HeroTargets.canHarm(p, e))) {
			AABB box = e.getBoundingBox().inflate(c.radius);
			if ((box.contains(from) || box.clip(from, to).isPresent()) && done.add(e.getId()) && ShangChi.hit(p, e, damage) && c.onHit != null) {
				c.onHit.accept(e);
			}
		}
	}
}
