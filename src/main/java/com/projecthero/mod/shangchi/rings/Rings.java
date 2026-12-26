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
	/** Farther than this a ring doesn't fly home, it burns out and forms again on his arm. */
	public static final double MAX_HOME = 48.0;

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
		int reserved;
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
			put(p, i, Ring.shot(now(p), ticks, from, stop(p, from, to.get()), bend));
		});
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
	 * {@code n} rings for a new construct, from wherever they are: whatever else is out ends, and the rings go straight from the old shape
	 * into the new one. The ones it doesn't need fly home.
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
			if (out.size() < n) {
				out.add(i);
				t.reserved |= 1 << i;
			}
			if (!s.rings[i].home() && s.rings[i].mode() != Ring.BACK) {
				s.rings[i] = wayHome(p, where(p, old, i), 0); // unless the new shape calls it
			}
		}
		set(p, s);
		return out;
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
			case Ring.PLACED -> r.b();
			case Ring.BACK -> r.a();
			case Ring.SHAPE -> {
				RingShape sh = s.shape(r.shape());
				if (sh == null) {
					yield chest;
				}
				yield RingShape.chain(sh.kind()) ? chest.lerp(sh.a(), (r.idx() + 0.5) / Math.max(1, sh.n()))
						: sh.kind() == RingShape.CAGE || sh.kind() == RingShape.GIANT || sh.kind() == RingShape.SAW ? sh.a() : chest;
			}
			default -> chest;
		};
	}

	private static Ring wayHome(ServerPlayer p, Vec3 from, int delay) {
		Vec3 chest = p.position().add(0, p.getBbHeight() * 0.6, 0);
		double dist = from.distanceTo(chest);
		boolean ghost = dist > MAX_HOME
				|| p.level().clip(new ClipContext(chest, from, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS
						&& p.level().clip(new ClipContext(chest.add(0, 2.5, 0), from.add(0, 0.6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p))
								.getType() != HitResult.Type.MISS;
		return Ring.back(now(p) + delay, ghost ? 16 : RingPaths.homeTicks(dist), from, ghost);
	}

	/** Every ring that is out comes home, {@code gap} ticks apart; everything they made is gone. */
	public static void recall(ServerPlayer p, int gap) {
		Track t = track(p);
		t.tasks.clear();
		t.reserved = 0;
		RingsState s = peek(p).copy();
		s.shapes.clear();
		int k = 0;
		for (int i = 0; i < RingsState.COUNT; i++) {
			Ring r = s.rings[i];
			if (!r.home() && r.mode() != Ring.BACK) {
				s.rings[i] = wayHome(p, where(p, peek(p), i), k++ * gap);
			}
		}
		set(p, s);
	}

	/** {@code kind} ends and its rings come home (a no-op when it isn't out). */
	public static void end(ServerPlayer p, int kind) {
		RingsState old = peek(p);
		if (old.shape(kind) == null) {
			return;
		}
		RingsState s = old.copy();
		s.shapes.removeIf(o -> o.kind() == kind);
		int k = 0;
		for (int i = 0; i < RingsState.COUNT; i++) {
			Ring r = s.rings[i];
			boolean mine = r.mode() == Ring.SHAPE && r.shape() == kind
					|| r.mode() == Ring.PLACED && (kind == RingShape.BRIDGE || kind == RingShape.LADDER || kind == RingShape.LAUNCHER);
			if (mine) {
				s.rings[i] = wayHome(p, where(p, old, i), k++ / 2);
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

	/** All ten on his arms, now, with nothing left out. */
	public static void reset(ServerPlayer p) {
		TRACKS.remove(p.getUUID());
		RingsState s = p.getAttachedOrElse(ShangAttachments.RINGS, null);
		if (s != null && (s.onArms() < RingsState.COUNT || !s.shapes.isEmpty())) {
			set(p, new RingsState());
		}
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
		if (s.onArms() == RingsState.COUNT && s.shapes.isEmpty()) {
			return;
		}
		for (RingShape sh : List.copyOf(s.shapes)) {
			if (sh.until() > 0 && now >= sh.until()) {
				end(p, sh.kind());
			}
		}
		s = peek(p);
		RingsState n = null;
		for (int i = 0; i < RingsState.COUNT; i++) {
			Ring r = s.rings[i];
			long age = now - r.at();
			Ring next = switch (r.mode()) {
				case Ring.SHOT -> {
					strike(p, t.casts[i], r, age);
					yield age >= r.ticks() ? wayHome(p, r.b(), 0) : r;
				}
				case Ring.PLACED -> age >= r.ticks() ? wayHome(p, r.b(), 0) : r;
				case Ring.SHAPE -> s.shape(r.shape()) == null ? wayHome(p, where(p, s, i), 0) : r;
				case Ring.BACK -> {
					strikeBack(p, t.casts[i], r, age);
					if (age >= r.ticks()) {
						t.casts[i] = null;
						yield Ring.ON_ARM;
					}
					yield r;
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

	private static void strikeBack(ServerPlayer p, Cast c, Ring r, long age) {
		if (c != null && c.back > 0 && !r.ghost() && age > 0) {
			Vec3 to = p.position().add(0, p.getBbHeight() * 0.6, 0);
			hits(p, c, c.hitBack, c.back, r.a().lerp(to, (age - 1) / (double) r.ticks()), r.a().lerp(to, Math.min(1, age / (double) r.ticks())));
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
