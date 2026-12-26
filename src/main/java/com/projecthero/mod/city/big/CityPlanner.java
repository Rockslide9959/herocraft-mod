package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Lays a big City out: districts, their levels, streets, and a building for every bit of street front. Works from the seed
 * and the land's estimated height alone, so it can run before any chunk exists, and always gives the same City.
 */
public final class CityPlanner {
	/** A stretch of street front still to be built on, in plan coordinates. */
	private static final class Strip {
		int u, v, sizeU, sizeV, facing, district;

		Strip(int u, int v, int sizeU, int sizeV, int facing, int district) {
			this.u = u;
			this.v = v;
			this.sizeU = sizeU;
			this.sizeV = sizeV;
			this.facing = facing;
			this.district = district;
		}

		int length() {
			return (facing & 1) == 0 ? sizeU : sizeV;
		}

		int depth() {
			return (facing & 1) == 0 ? sizeV : sizeU;
		}

		/** Takes {@code w} blocks of front off the start (or end) of this strip, {@code d} deep, touching the street. */
		int[] take(int w, int d, boolean fromEnd) {
			boolean along = (facing & 1) == 0;
			int start = (along ? u : v) + (fromEnd ? length() - w : 0);
			int lu;
			int lv;
			switch (facing) {
				case 0 -> {
					lu = start;
					lv = v + sizeV - d;
				}
				case 1 -> {
					lu = u;
					lv = start;
				}
				case 2 -> {
					lu = start;
					lv = v;
				}
				default -> {
					lu = u + sizeU - d;
					lv = start;
				}
			}
			if (along) {
				sizeU -= w;
				u += fromEnd ? 0 : w;
			} else {
				sizeV -= w;
				v += fromEnd ? 0 : w;
			}
			return new int[] {lu, lv};
		}
	}

	private final CityPlan plan;
	private final List<Strip> strips = new ArrayList<>();
	private final java.util.Map<String, Integer> used = new java.util.HashMap<>();

	private CityPlanner(CityPlan plan) {
		this.plan = plan;
	}

	/** How far out the land has to be sampled for a City of {@code size}. */
	public static int terrainReach(int size) {
		return size / 2 + 16;
	}

	public static CityPlan create(int cx, int cz, long worldSeed, int size, Terrain terrain) {
		long seed = Rng.mix(worldSeed ^ cx * 341873128712L ^ cz * 132897987541L);
		int core = size / 2 - CityPlan.RING;
		int n = Math.max(1, Math.round(core * 2 / 171f));
		Rng rng = Rng.of(seed, 1, 0);
		int[] cutU = cuts(core, n, rng);
		int[] cutV = cuts(core, n, rng);
		CityPlan p = new CityPlan(cx, cz, seed, size, cutU, cutV, new int[n], new int[n], terrain);
		for (int i = 0; i < n; i++) {
			p.laneU[i] = (p.from(cutU, i) + p.to(cutU, i)) / 2 + rng.range(-7, 7);
			p.laneV[i] = (p.from(cutV, i) + p.to(cutV, i)) / 2 + rng.range(-7, 7);
		}
		CityPlanner l = new CityPlanner(p);
		l.levels();
		l.types();
		l.mainRoads();
		p.finish(); // the water map, for the lots
		for (int j = 0; j < n; j++) {
			for (int i = 0; i < n; i++) {
				l.quarters(i, j);
			}
		}
		l.splitAtWater();
		l.metroStations();
		l.landmarks();
		l.halveDeepStrips();
		l.fields();
		l.fillStrips();
		p.finish();
		return p;
	}

	private static int[] cuts(int core, int n, Rng rng) {
		int[] c = new int[n - 1];
		for (int i = 0; i < c.length; i++) {
			c[i] = -core + 2 * core * (i + 1) / n + rng.range(-11, 11);
		}
		return c;
	}

	// ---------------------------------------------------------------- the land

	private void levels() {
		int n = plan.n;
		for (int j = 0; j < n; j++) {
			for (int i = 0; i < n; i++) {
				List<Double> h = new ArrayList<>();
				for (int v = plan.from(plan.cutV, j); v <= plan.to(plan.cutV, j); v += 12) {
					for (int u = plan.from(plan.cutU, i); u <= plan.to(plan.cutU, i); u += 12) {
						double t = plan.terrain.at(u, v);
						if (t >= Terrain.SEA - 1) {
							h.add(t);
						}
					}
				}
				h.sort(null);
				double mid = h.isEmpty() ? Terrain.SEA + 2 : h.get(h.size() / 2);
				plan.level[j * n + i] = Math.max(Terrain.SEA + 2, (int) Math.round(mid));
			}
		}
		// neighbours may differ by at most what a street can climb over the green step between them
		for (int pass = 0; pass < 200 && settle(); pass++) {
			// settle() moves one block at a time
		}
	}

	private static final int MAX_STEP = 6;

	private boolean settle() {
		int n = plan.n;
		boolean moved = false;
		for (int a = 0; a < n * n; a++) {
			for (int b : new int[] {a % n < n - 1 ? a + 1 : -1, a / n < n - 1 ? a + n : -1}) {
				if (b < 0) {
					continue;
				}
				int d = plan.level[a] - plan.level[b];
				if (Math.abs(d) > MAX_STEP) {
					int hi = d > 0 ? a : b;
					int lo = d > 0 ? b : a;
					plan.level[hi]--;
					if (Math.abs(d) > MAX_STEP + 1) {
						plan.level[lo]++;
					}
					moved = true;
				}
			}
		}
		return moved;
	}

	private void types() {
		int n = plan.n;
		Rng rng = Rng.of(plan.seed, 2, 0);
		int mid = n / 2 * n + n / 2;
		plan.type[mid] = District.DOWNTOWN;
		// docks go where the water is, villas to the highest corner of the town
		int docks = -1;
		int most = -1;
		int hill = -1;
		int high = Integer.MIN_VALUE;
		int[] wet = new int[n * n];
		for (int d = 0; d < n * n; d++) {
			for (int v = plan.from(plan.cutV, d / n); v <= plan.to(plan.cutV, d / n); v += 8) {
				for (int u = plan.from(plan.cutU, d % n); u <= plan.to(plan.cutU, d % n); u += 8) {
					wet[d] += plan.water(u, v) ? 1 : 0;
				}
			}
			int score = Math.min(wet[d], 100) * 4 + rng.below(4);
			if (d != mid && score > most) {
				most = score;
				docks = d;
			}
		}
		for (int d = 0; d < n * n; d++) {
			int score = plan.level[d] * 8 - wet[d] / 4 + rng.below(8);
			if (d != mid && d != docks && score > high) {
				high = score;
				hill = d;
			}
		}
		if (docks >= 0) {
			plan.type[docks] = District.INDUSTRIAL;
		}
		if (hill >= 0) {
			plan.type[hill] = District.HILL;
			int top = plan.level[hill] + 3;
			for (int o : new int[] {hill % n > 0 ? hill - 1 : -1, hill % n < n - 1 ? hill + 1 : -1, hill / n > 0 ? hill - n : -1, hill / n < n - 1 ? hill + n : -1}) {
				if (o >= 0) {
					top = Math.min(top, plan.level[o] + MAX_STEP);
				}
			}
			plan.level[hill] = Math.max(plan.level[hill], top);
		}
		// the ones that belong next to downtown first, then the rest
		List<Integer> near = new ArrayList<>();
		List<Integer> far = new ArrayList<>();
		for (int d = 0; d < n * n; d++) {
			if (plan.type[d] == null) {
				int away = Math.abs(d % n - n / 2) + Math.abs(d / n - n / 2);
				(away <= 1 ? near : far).add(d);
			}
		}
		rng.shuffle(near);
		rng.shuffle(far);
		near.addAll(far);
		District[] wanted = {District.MARKET, District.PARK, District.OLD_TOWN, District.CAMPUS, District.HOUSING, District.HOUSING};
		District[] more = {District.HOUSING, District.OLD_TOWN, District.DOWNTOWN, District.HOUSING, District.MARKET, District.PARK, District.HOUSING,
				District.INDUSTRIAL, District.CAMPUS};
		for (int i = 0; i < near.size(); i++) {
			plan.type[near.get(i)] = i < wanted.length ? wanted[i] : more[(i - wanted.length) % more.length];
		}
	}

	// ---------------------------------------------------------------- streets

	private void mainRoads() {
		int c = plan.core;
		for (int i = 0; i < plan.n; i++) {
			plan.roads.add(new Road(Road.Kind.AVENUE, false, plan.laneU[i], -c, c - 1));
			plan.roads.add(new Road(Road.Kind.AVENUE, true, plan.laneV[i], -c, c - 1));
		}
		for (int i = 0; i < plan.n; i++) {
			for (boolean x : new boolean[] {false, true}) {
				int lane = x ? plan.laneV[i] : plan.laneU[i];
				plan.roads.add(new Road(Road.Kind.COUNTRY, x, lane, -plan.half, -c - 1));
				plan.roads.add(new Road(Road.Kind.COUNTRY, x, lane, c, plan.half - 1));
			}
		}
		for (int j = 0; j < plan.n; j++) {
			for (int i = 0; i < plan.n; i++) {
				int u0 = plan.from(plan.cutU, i);
				int u1 = plan.to(plan.cutU, i);
				int v0 = plan.from(plan.cutV, j);
				int v1 = plan.to(plan.cutV, j);
				plan.roads.add(new Road(Road.Kind.WALK, true, v0 + 2, u0, u1));
				plan.roads.add(new Road(Road.Kind.WALK, true, v1 - 2, u0, u1));
				plan.roads.add(new Road(Road.Kind.WALK, false, u0 + 2, v0, v1));
				plan.roads.add(new Road(Road.Kind.WALK, false, u1 - 2, v0, v1));
			}
		}
	}

	/** The four quarters a district's two avenues leave. */
	private void quarters(int i, int j) {
		int d = j * plan.n + i;
		int a = Road.Kind.AVENUE.half;
		int w = 5;
		int[][] us = {{plan.from(plan.cutU, i) + w, plan.laneU[i] - a - 1}, {plan.laneU[i] + a + 1, plan.to(plan.cutU, i) - w}};
		int[][] vs = {{plan.from(plan.cutV, j) + w, plan.laneV[j] - a - 1}, {plan.laneV[j] + a + 1, plan.to(plan.cutV, j) - w}};
		Rng rng = Rng.of(plan.seed, 3, d);
		// one quarter of these stays in one piece, for the train station and the docks
		int whole = plan.type[d] == District.MARKET || plan.type[d] == District.INDUSTRIAL ? rng.below(4) : -1;
		for (int q = 0; q < 4; q++) {
			int[] u = us[q & 1];
			int[] v = vs[q >> 1];
			if (q == whole) {
				boolean along = rng.chance(0.5);
				strips.add(new Strip(u[0], v[0], u[1] - u[0] + 1, v[1] - v[0] + 1, along ? (q >> 1) == 0 ? 0 : 2 : (q & 1) == 0 ? 3 : 1, d));
				continue;
			}
			block(d, rng, u[0], v[0], u[1], v[1], (q & 1) == 0 ? 3 : 1, (q >> 1) == 0 ? 0 : 2);
		}
	}

	/** The longest side a block of this district may have before a street cuts through it. */
	private static int longest(District t) {
		return switch (t) {
			case DOWNTOWN, MARKET -> 46;
			case OLD_TOWN -> 42;
			case CAMPUS -> 50;
			default -> 90;
		};
	}

	/**
	 * Fills one block with street fronts, or cuts it in two. {@code avenueU} / {@code avenueV}: the facing of its sides
	 * on an avenue (-1 for none).
	 */
	private void block(int d, Rng rng, int u0, int v0, int u1, int v1, int avenueU, int avenueV) {
		int su = u1 - u0 + 1;
		int sv = v1 - v0 + 1;
		District t = plan.type[d];
		if (su < 8 || sv < 8) {
			return;
		}
		if (t == District.PARK) {
			strips.add(new Strip(u0, v0, su, sv, avenueV >= 0 ? avenueV : 0, d));
			return;
		}
		int max = longest(t);
		if (Math.max(su, sv) > max && Math.max(su, sv) >= 36) {
			boolean cutAlongX = sv > su || sv == su && rng.chance(0.5); // the street runs along x and cuts v
			Road.Kind kind = t == District.OLD_TOWN && rng.chance(0.4) ? Road.Kind.WALK : Road.Kind.STREET;
			int h = kind.half;
			if (cutAlongX) {
				int c = (v0 + v1) / 2 + rng.range(-3, 3);
				plan.roads.add(new Road(kind, true, c, u0 - (avenueU == 1 ? 4 : 3), u1 + (avenueU == 3 ? 4 : 3)));
				block(d, rng, u0, v0, u1, c - h - 1, avenueU, avenueV == 2 ? 2 : -1);
				block(d, rng, u0, c + h + 1, u1, v1, avenueU, avenueV == 0 ? 0 : -1);
			} else {
				int c = (u0 + u1) / 2 + rng.range(-3, 3);
				plan.roads.add(new Road(kind, false, c, v0 - (avenueV == 2 ? 4 : 3), v1 + (avenueV == 0 ? 4 : 3)));
				block(d, rng, u0, v0, c - h - 1, v1, avenueU == 1 ? 1 : -1, avenueV);
				block(d, rng, c + h + 1, v0, u1, v1, avenueU == 3 ? 3 : -1, avenueV);
			}
			return;
		}
		boolean rowsAlongX = su > sv + 6 || (sv <= su + 6 && (avenueV >= 0 && avenueU < 0 || (avenueV >= 0) == (avenueU >= 0) && rng.chance(0.5)));
		int depth = rowsAlongX ? sv : su;
		if (depth >= 44) {
			// back to back, with a passage between the yards
			int half = (depth - 3) / 2;
			if (rowsAlongX) {
				strips.add(new Strip(u0, v0, su, half, 2, d));
				strips.add(new Strip(u0, v0 + half + 3, su, depth - half - 3, 0, d));
				plan.roads.add(new Road(Road.Kind.ALLEY, true, v0 + half + 1, u0 - 3, u1 + 3));
			} else {
				strips.add(new Strip(u0, v0, half, sv, 1, d));
				strips.add(new Strip(u0 + half + 3, v0, depth - half - 3, sv, 3, d));
				plan.roads.add(new Road(Road.Kind.ALLEY, false, u0 + half + 1, v0 - 3, v1 + 3));
			}
		} else {
			int facing = rowsAlongX ? avenueV >= 0 ? avenueV : rng.chance(0.5) ? 0 : 2 : avenueU >= 0 ? avenueU : rng.chance(0.5) ? 1 : 3;
			strips.add(new Strip(u0, v0, su, sv, facing, d));
		}
	}

	/** Cuts the wet parts out of every strip. */
	private void splitAtWater() {
		List<Strip> dry = new ArrayList<>();
		for (Strip s : strips) {
			boolean along = (s.facing & 1) == 0;
			int start = -1;
			for (int a = 0; a <= s.length(); a++) {
				boolean ok = a < s.length();
				for (int b = 0; ok && b < s.depth(); b++) {
					int u = along ? s.u + a : s.u + b;
					int v = along ? s.v + b : s.v + a;
					ok = !plan.water(u, v) && !plan.water(u - 2, v) && !plan.water(u + 2, v) && !plan.water(u, v - 2) && !plan.water(u, v + 2);
				}
				if (ok && start < 0) {
					start = a;
				} else if (!ok && start >= 0) {
					if (a - start >= 6) {
						dry.add(along ? new Strip(s.u + start, s.v, a - start, s.sizeV, s.facing, s.district)
								: new Strip(s.u, s.v + start, s.sizeU, a - start, s.facing, s.district));
					}
					start = -1;
				}
			}
		}
		strips.clear();
		strips.addAll(dry);
	}

	// ---------------------------------------------------------------- buildings

	private Lot place(Strip s, Buildings.Spec spec, int w, int d, boolean fromEnd) {
		boolean first = !fromEnd;
		boolean last = fromEnd || s.length() == w;
		int[] at = s.take(w, d, fromEnd);
		Rng rng = Rng.of(plan.seed, 5 + at[0] * 4099L, at[1]);
		Lot l = new Lot(spec.id(), at[0], at[1], w, d, s.facing, rng.range(spec.minFloors(), spec.maxFloors()), plan.level[s.district], rng.next(),
				(first ? 1 : 0) | (last ? 2 : 0));
		plan.lots.add(l);
		used.merge(spec.id(), 1, Integer::sum);
		return l;
	}

	/** The crossings with a metro station: the middle row and column of districts. */
	static List<int[]> metroStops(CityPlan p) {
		List<int[]> out = new ArrayList<>();
		int m = p.n / 2;
		for (int i = 0; i < p.n; i++) {
			out.add(new int[] {i, m});
		}
		for (int j = 0; j < p.n; j++) {
			if (j != m) {
				out.add(new int[] {m, j});
			}
		}
		return out;
	}

	/** An entrance building right at the crossing of each district with a metro stop. */
	private void metroStations() {
		Buildings.Spec spec = Buildings.get("metro_station");
		for (int[] stop : metroStops(plan)) {
			int cu = plan.laneU[stop[0]];
			int cv = plan.laneV[stop[1]];
			Strip best = null;
			int near = Integer.MAX_VALUE;
			boolean end = false;
			for (Strip s : strips) {
				if (s.district != stop[1] * plan.n + stop[0] || s.length() < spec.minW() || s.depth() < spec.minD()) {
					continue;
				}
				for (boolean e : new boolean[] {false, true}) {
					boolean along = (s.facing & 1) == 0;
					int u = along ? e ? s.u + s.sizeU - 1 : s.u : s.facing == 1 ? s.u : s.u + s.sizeU - 1;
					int v = along ? s.facing == 2 ? s.v : s.v + s.sizeV - 1 : e ? s.v + s.sizeV - 1 : s.v;
					int dist = Math.max(Math.abs(u - cu), Math.abs(v - cv));
					if (dist < near) {
						near = dist;
						best = s;
						end = e;
					}
				}
			}
			if (best != null && near < 24) {
				place(best, spec, spec.minW(), Math.min(best.depth(), spec.maxD()), end);
			}
		}
	}

	/** Every City has these, in the district they belong to if there is room, anywhere else if not. */
	private void landmarks() {
		List<Buildings.Spec> must = new ArrayList<>(Buildings.landmarks());
		must.sort((a, b) -> b.minW() * b.minD() - a.minW() * a.minD());
		for (Buildings.Spec spec : must) {
			Rng rng = Rng.of(plan.seed, 6, spec.id().hashCode());
			Strip best = null;
			int bestScore = Integer.MIN_VALUE;
			for (Strip s : strips) {
				if (s.length() < spec.minW() || s.depth() < spec.minD() || plan.type[s.district] == District.PARK && spec.home() != District.PARK) {
					continue;
				}
				int left = s.length() - spec.minW();
				int score = (plan.type[s.district] == spec.home() ? 1000 : 0) - (left > 0 && left < 7 ? 60 : 0) - (s.depth() - spec.minD()) * 3 + rng.below(40);
				if (score > bestScore) {
					bestScore = score;
					best = s;
				}
			}
			if (best != null) {
				int w = Math.min(spec.maxW(), best.length());
				if (best.length() - w < 7 && best.length() <= spec.maxW()) {
					w = best.length();
				}
				place(best, spec, w, Math.min(spec.maxD(), best.depth()), rng.chance(0.5));
			}
		}
	}

	/** What is left of a quarter that was kept whole becomes two rows, back to back. */
	private void halveDeepStrips() {
		for (Strip s : new ArrayList<>(strips)) {
			if (plan.type[s.district] == District.PARK || s.depth() < 44 || s.length() < 6) {
				continue;
			}
			int half = (s.depth() - 3) / 2;
			int rest = s.depth() - half - 3;
			strips.remove(s);
			if ((s.facing & 1) == 0) {
				strips.add(new Strip(s.u, s.v, s.sizeU, half, 2, s.district));
				strips.add(new Strip(s.u, s.v + half + 3, s.sizeU, rest, 0, s.district));
			} else {
				strips.add(new Strip(s.u, s.v, half, s.sizeV, 1, s.district));
				strips.add(new Strip(s.u + half + 3, s.v, rest, s.sizeV, 3, s.district));
			}
		}
	}

	private void fields() {
		int c = plan.core;
		int deep = CityPlan.LEVEL_RING;
		int far = c + deep;
		List<Strip> ring = new ArrayList<>();
		for (int i = 0; i < plan.n; i++) {
			int u0 = plan.from(plan.cutU, i);
			int u1 = plan.to(plan.cutU, i);
			int v0 = plan.from(plan.cutV, i);
			int v1 = plan.to(plan.cutV, i);
			int gap = Road.Kind.COUNTRY.half + 1;
			int top = i;
			int bottom = (plan.n - 1) * plan.n + i;
			int left = i * plan.n;
			int right = i * plan.n + plan.n - 1;
			for (int[] r : new int[][] {{u0, plan.laneU[i] - gap}, {plan.laneU[i] + gap, u1}}) {
				ring.add(new Strip(r[0], -far, r[1] - r[0] + 1, deep, 0, top));
				ring.add(new Strip(r[0], c, r[1] - r[0] + 1, deep, 2, bottom));
			}
			for (int[] r : new int[][] {{v0, plan.laneV[i] - gap}, {plan.laneV[i] + gap, v1}}) {
				ring.add(new Strip(-far, r[0], deep, r[1] - r[0] + 1, 3, left));
				ring.add(new Strip(c, r[0], deep, r[1] - r[0] + 1, 1, right));
			}
		}
		List<Strip> town = new ArrayList<>(strips);
		strips.clear();
		strips.addAll(ring);
		splitAtWater();
		fill(strips, Buildings.fields());
		strips.clear();
		strips.addAll(town);
	}

	private void fillStrips() {
		for (District t : District.values()) {
			List<Strip> mine = new ArrayList<>();
			for (Strip s : strips) {
				if (plan.type[s.district] == t) {
					mine.add(s);
				}
			}
			fill(mine, Buildings.of(t));
		}
	}

	/** Builds on what is left of each strip, from one end to the other, with no gap wider than a small garden. */
	private void fill(List<Strip> list, List<Buildings.Spec> specs) {
		for (Strip s : list) {
			Rng rng = Rng.of(plan.seed, 7 + s.u * 8191L, s.v);
			String last = "";
			while (s.length() > 0) {
				List<Buildings.Spec> fit = new ArrayList<>();
				int total = 0;
				int[] weight = new int[specs.size()];
				for (int k = 0; k < specs.size(); k++) {
					Buildings.Spec spec = specs.get(k);
					if (spec.minW() <= s.length() && spec.minD() <= s.depth() && used.getOrDefault(spec.id(), 0) < spec.most()) {
						// the same thing twice in a row, or one that is everywhere already, is picked less
						int w = Math.max(1, spec.weight() * 16 / (4 + used.getOrDefault(spec.id(), 0)) / (spec.id().equals(last) ? 5 : 1));
						if (spec.row() && spec.id().equals(last)) {
							w *= 12;
						}
						weight[fit.size()] = w;
						fit.add(spec);
						total += w;
					}
				}
				if (fit.isEmpty()) {
					Buildings.Spec spec = Buildings.get(plan.type[s.district] == District.HILL || plan.type[s.district] == District.HOUSING
							|| Math.max(Math.abs(s.u), Math.abs(s.v)) >= plan.core - 1 ? "garden" : "yard");
					place(s, spec, s.length(), s.depth(), false);
					break;
				}
				int roll = rng.below(total);
				int k = 0;
				while (roll >= weight[k]) {
					roll -= weight[k++];
				}
				Buildings.Spec spec = fit.get(k);
				int w = rng.range(spec.minW(), Math.min(spec.maxW(), s.length()));
				int left = s.length() - w;
				if (left > 0 && left < 8) {
					// stretch or shrink so that no useless sliver stays
					if (s.length() <= spec.maxW()) {
						w = s.length();
					} else if (w - (8 - left) >= spec.minW()) {
						w -= 8 - left;
					}
				}
				place(s, spec, w, Math.min(spec.maxD(), s.depth()), false);
				last = spec.id();
			}
		}
	}

	@Override
	public String toString() {
		return "CityPlanner" + Arrays.toString(plan.level);
	}
}
