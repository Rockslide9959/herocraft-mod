package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.concurrent.CompletableFuture;

import net.minecraft.core.BlockPos;

/**
 * A big City's ways as data: nodes joined by links, worked out from the plan alone, so that somebody can be sent
 * across town through chunks nobody has loaded. Walking lines run along both pavements of every street; where two lines
 * meet there is a node, and every building's door hangs on the nearest line.
 *
 * <p>Working it out draws every building once (for its doors), so it happens on a worker thread: {@link #of} answers
 * null until it is done.
 */
public final class StreetNet {
	public enum Kind {
		/** Along a pavement or a path. */
		WALK,
		/** Over the road. */
		CROSSING,
		BRIDGE,
		/** From the pavement to a door. */
		DOOR,
		/** Down to or up from the sewers or the metro. */
		STAIRS,
		SEWER,
		/** By train. */
		METRO
	}

	/** {@code lot} is the building a door belongs to, or -1. The position is where feet stand, in the world. */
	public record Node(int id, BlockPos pos, int lot) {
	}

	public record Link(int from, int to, Kind kind, float length) {
	}

	private static final int STEP = 12;

	private final CityPlan plan;
	private final List<Node> nodes = new ArrayList<>();
	private final List<List<Link>> links = new ArrayList<>();
	private final Map<BlockPos, Integer> at = new HashMap<>();
	private final Map<Integer, List<Integer>> doors = new HashMap<>();
	private final Map<Long, List<Integer>> grid = new HashMap<>();
	/** Nodes on the avenues: people rather walk there, past the shops. */
	private final java.util.BitSet avenues = new java.util.BitSet();
	private static final float AVENUE = 0.6f;

	private StreetNet(CityPlan plan) {
		this.plan = plan;
		streets();
		doors();
		below();
	}

	/** The City's network, or null while it is still being worked out (ask again later). */
	public static StreetNet of(CityPlan plan) {
		CompletableFuture<StreetNet> f = plan.streets;
		if (f == null) {
			synchronized (plan) {
				f = plan.streets;
				if (f == null) {
					plan.streets = f = CompletableFuture.supplyAsync(() -> new StreetNet(plan), net.minecraft.Util.backgroundExecutor());
				}
			}
		}
		return f.getNow(null);
	}

	/** Works it out here and now (tests). */
	public static StreetNet now(CityPlan plan) {
		return new StreetNet(plan);
	}

	// ---------------------------------------------------------------- questions

	public List<Node> nodes() {
		return nodes;
	}

	public List<Link> links(int node) {
		return links.get(node);
	}

	/** The door nodes of a building, by its place in {@link CityPlan#lots()}. */
	public List<Integer> doors(int lot) {
		return doors.getOrDefault(lot, List.of());
	}

	/** The node nearest to a position, or -1 if none is within about 48 blocks. */
	public int nearest(BlockPos pos) {
		int best = -1;
		double far = Double.MAX_VALUE;
		int gx = pos.getX() >> 5;
		int gz = pos.getZ() >> 5;
		for (int a = gx - 1; a <= gx + 1; a++) {
			for (int b = gz - 1; b <= gz + 1; b++) {
				for (int i : grid.getOrDefault(key(a, b), List.of())) {
					BlockPos p = nodes.get(i).pos();
					double dy = p.getY() - pos.getY();
					double d = p.distSqr(pos) + 8 * dy * dy;
					if (d < far) {
						far = d;
						best = i;
					}
				}
			}
		}
		return best;
	}

	/** The way on foot from one node to another as positions to walk to one after the other; empty if there is none. */
	public List<BlockPos> route(int from, int to) {
		return route(from, to, false);
	}

	public List<BlockPos> route(int from, int to, boolean underground) {
		if (from < 0 || to < 0) {
			return List.of();
		}
		float[] cost = new float[nodes.size()];
		int[] back = new int[nodes.size()];
		Arrays.fill(cost, Float.MAX_VALUE);
		Arrays.fill(back, -1);
		BlockPos goal = nodes.get(to).pos();
		PriorityQueue<float[]> open = new PriorityQueue<>((a, b) -> Float.compare(a[0], b[0]));
		cost[from] = 0;
		open.add(new float[] {0, from, 0});
		while (!open.isEmpty()) {
			float[] head = open.poll();
			int n = (int) head[1];
			if (n == to) {
				break;
			}
			if (head[2] > cost[n]) {
				continue;
			}
			for (Link l : links.get(n)) {
				if (!underground && l.kind().ordinal() >= Kind.STAIRS.ordinal()) {
					continue;
				}
				float c = cost[n] + l.length() * (l.kind() == Kind.CROSSING ? 1.3f : l.kind() == Kind.METRO ? 0.3f : 1) * (avenues.get(n) && avenues.get(l.to()) ? AVENUE : 1);
				if (c < cost[l.to()]) {
					cost[l.to()] = c;
					back[l.to()] = n;
					float guess = (float) Math.sqrt(nodes.get(l.to()).pos().distSqr(goal)) * (underground ? 0.3f : AVENUE);
					open.add(new float[] {c + guess, l.to(), c});
				}
			}
		}
		if (from != to && back[to] < 0) {
			return List.of();
		}
		List<BlockPos> out = new ArrayList<>();
		for (int n = to; n >= 0; n = back[n]) {
			out.add(0, nodes.get(n).pos());
		}
		return out;
	}

	// ---------------------------------------------------------------- building it

	private static long key(int a, int b) {
		return (long) a << 32 | b & 0xffffffffL;
	}

	private int node(BlockPos pos, int lot) {
		Integer old = lot < 0 ? at.get(pos) : null;
		if (old != null) {
			return old;
		}
		int id = nodes.size();
		nodes.add(new Node(id, pos, lot));
		links.add(new ArrayList<>(4));
		if (lot < 0) {
			at.put(pos, id);
		} else {
			doors.computeIfAbsent(lot, k -> new ArrayList<>()).add(id);
		}
		grid.computeIfAbsent(key(pos.getX() >> 5, pos.getZ() >> 5), k -> new ArrayList<>()).add(id);
		return id;
	}

	private void link(int a, int b, Kind kind) {
		if (a == b) {
			return;
		}
		for (Link l : links.get(a)) {
			if (l.to() == b) {
				return;
			}
		}
		float d = (float) Math.sqrt(nodes.get(a).pos().distSqr(nodes.get(b).pos()));
		links.get(a).add(new Link(a, b, kind, d));
		links.get(b).add(new Link(b, a, kind, d));
	}

	private BlockPos street(int u, int v) {
		boolean country = plan.surfaceAt(u, v) == CityPlan.COUNTRY;
		int y = (int) Math.floor(plan.groundAt(u, v) + (country ? 0.5 : 0.26));
		return new BlockPos(plan.cx + u, (country && plan.water(u, v) ? Math.max(Terrain.SEA + 1, y) : y) + 1, plan.cz + v);
	}

	/** One line people walk along. */
	private static final class Line {
		final boolean x;
		final int c;
		final boolean avenue;
		int a0;
		int a1;
		final java.util.TreeSet<Integer> stops = new java.util.TreeSet<>();

		Line(boolean x, int c, int a0, int a1, boolean avenue) {
			this.avenue = avenue;
			this.x = x;
			this.c = c;
			this.a0 = a0;
			this.a1 = a1;
		}
	}

	private final List<Line> lines = new ArrayList<>();

	private void streets() {
		for (Road r : plan.roads) {
			int off = switch (r.kind()) {
				case AVENUE -> 6;
				case STREET -> 4;
				default -> 0;
			};
			int far = plan.core + CityPlan.LEVEL_RING - 1; // beyond, the land is as nature made it
			for (int side = off == 0 ? 1 : -1; side <= 1; side += 2) {
				lines.add(new Line(r.alongX(), r.c() + side * off, Math.max(-far, r.a0()), Math.min(far, r.a1()), r.kind() == Road.Kind.AVENUE));
			}
		}
		// a side street stops at the edge of the bigger one: let it reach the pavement's line
		for (Line l : lines) {
			int a0 = l.a0;
			int a1 = l.a1;
			for (Line o : lines) {
				if (o.x != l.x && l.c >= o.a0 - 3 && l.c <= o.a1 + 3) {
					if (o.c < l.a0 && o.c >= l.a0 - 6) {
						a0 = Math.min(a0, o.c);
					}
					if (o.c > l.a1 && o.c <= l.a1 + 6) {
						a1 = Math.max(a1, o.c);
					}
				}
			}
			l.stops.add(a0);
			l.stops.add(a1);
			for (int a = Math.floorDiv(l.a0, STEP) * STEP + STEP; a < l.a1; a += STEP) {
				l.stops.add(a);
			}
			l.a0 = a0;
			l.a1 = a1;
		}
		for (Line l : lines) {
			for (Line o : lines) {
				if (l.x && !o.x && l.c >= o.a0 && l.c <= o.a1 && o.c >= l.a0 && o.c <= l.a1) {
					l.stops.add(o.c);
					o.stops.add(l.c);
				}
			}
		}
	}

	private void joinLines() {
		for (Line l : lines) {
			int last = Integer.MIN_VALUE;
			for (int a : l.stops) {
				if (last != Integer.MIN_VALUE) {
					Kind kind = Kind.WALK;
					boolean gap = false;
					for (int k = last; k <= a; k++) {
						int u = l.x ? k : l.c;
						int v = l.x ? l.c : k;
						byte s = plan.surfaceAt(u, v);
						if (s == CityPlan.AVENUE || s == CityPlan.LINE || s == CityPlan.CROSSWALK || s == CityPlan.STREET) {
							kind = Kind.CROSSING;
						} else if (plan.water(u, v) && kind == Kind.WALK) {
							kind = Kind.BRIDGE;
						}
						gap |= s == CityPlan.RIVER;
					}
					if (!gap) {
						int from = node(l.x ? street(last, l.c) : street(l.c, last), -1);
						int to = node(l.x ? street(a, l.c) : street(l.c, a), -1);
						if (l.avenue) {
							avenues.set(from);
							avenues.set(to);
						}
						link(from, to, kind);
					}
				}
				last = a;
			}
		}
	}

	private record Door(int lot, BlockPos pos, Line line, int stop, int u, int v) {
	}

	private void doors() {
		List<Door> found = new ArrayList<>();
		for (int i = 0; i < plan.lots.size(); i++) {
			Lot l = plan.lots.get(i);
			List<Model.Spot> marks = Models.of(l).spots(Model.Mark.DOOR);
			if (marks.isEmpty()) {
				marks = List.of(new Model.Spot(Model.Mark.DOOR, l.w() / 2, 1, l.d() - 1, 0, 0, 0));
			}
			for (Model.Spot s : marks) {
				int u = l.toU(s.x(), s.z());
				int v = l.toV(s.x(), s.z());
				Line best = null;
				int stop = 0;
				double far = Double.MAX_VALUE;
				boolean frontAlongX = (l.facing() & 1) == 0;
				int out = l.facing() == 0 || l.facing() == 3 ? 1 : -1;
				for (Line o : lines) {
					int a = Math.max(o.a0, Math.min(o.a1, o.x ? u : v));
					int ahead = ((o.x ? o.c - v : o.c - u)) * out;
					// the street in front of the building first; any other only if there is none
					double d = Math.hypot(a - (o.x ? u : v), o.c - (o.x ? v : u)) + (o.x == frontAlongX && ahead >= 0 ? 0 : 60);
					if (d < far) {
						far = d;
						best = o;
						stop = a;
					}
				}
				if (best != null) {
					best.stops.add(stop);
					found.add(new Door(i, new BlockPos(plan.cx + u, l.level() + s.y(), plan.cz + v), best, stop, u, v));
				}
			}
		}
		joinLines();
		for (Door d : found) {
			int door = node(d.pos, d.lot);
			link(door, node(d.line.x ? street(d.stop, d.line.c) : street(d.line.c, d.stop), -1), Kind.DOOR);
		}
	}

	private void below() {
		// the sewers: a line under each avenue, up through the manholes
		Map<Road, java.util.TreeMap<Integer, Integer>> tunnels = new HashMap<>();
		for (Road r : plan.roads) {
			if (r.kind() == Road.Kind.AVENUE) {
				java.util.TreeMap<Integer, Integer> stops = new java.util.TreeMap<>();
				for (Road o : plan.roads) {
					if (o.kind() == Road.Kind.AVENUE && o.alongX() != r.alongX()) {
						int u = r.alongX() ? o.c() + 2 : r.c() + 2;
						int v = r.alongX() ? r.c() + 2 : o.c() + 2;
						stops.put(r.alongX() ? u : v, node(new BlockPos(plan.cx + u, Underground.sewerFloor(plan, u, v) + 1, plan.cz + v), -1));
					}
				}
				tunnels.put(r, stops);
			}
		}
		for (Underground.Spot s : Underground.manholes(plan)) {
			int f = Underground.sewerFloor(plan, s.u(0), s.v(0)) + 1;
			int low = node(new BlockPos(plan.cx + s.u(3), f, plan.cz + s.v(3)), -1);
			tunnels.get(s.road()).put(s.along(), low);
			int high = nearest(street(s.u(6), s.v(6)));
			if (high >= 0) {
				link(low, high, Kind.STAIRS);
			}
		}
		for (java.util.TreeMap<Integer, Integer> stops : tunnels.values()) {
			int last = -1;
			for (int n : stops.values()) {
				if (last >= 0) {
					link(last, n, Kind.SEWER);
				}
				last = n;
			}
		}
		// the metro: from each pavilion down to its platform, and from stop to stop
		Map<String, java.util.TreeMap<Integer, Integer>> rides = new HashMap<>();
		for (Underground.Shaft s : Underground.ways(plan)) {
			int side = (s.alongX() ? s.v() : s.u()) > s.mid() ? 1 : -1;
			int across = s.mid() + side * 5;
			BlockPos p = s.alongX() ? new BlockPos(plan.cx + s.stop(), s.floor() + 1, plan.cz + across) : new BlockPos(plan.cx + across, s.floor() + 1, plan.cz + s.stop());
			int platform = node(p, -1);
			int up = nearest(new BlockPos(plan.cx + s.u(), s.level() + 1, plan.cz + s.v()));
			if (up >= 0) {
				link(platform, up, Kind.STAIRS);
			}
			rides.computeIfAbsent(s.alongX() + "/" + s.mid(), k -> new java.util.TreeMap<>()).put(s.stop(), platform);
		}
		for (java.util.TreeMap<Integer, Integer> stops : rides.values()) {
			int last = -1;
			for (int n : stops.values()) {
				if (last >= 0) {
					link(last, n, Kind.METRO);
				}
				last = n;
			}
		}
	}
}
