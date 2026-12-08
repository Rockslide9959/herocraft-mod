package com.projecthero.mod.space.mars.city;

import static com.projecthero.mod.space.mars.city.CityPlan.*;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import com.projecthero.mod.space.mars.city.CityFolk.Job;
import com.projecthero.mod.space.mars.city.CityFolk.Place;
import com.projecthero.mod.space.mars.city.CityFolk.Resident;
import com.projecthero.mod.space.mars.city.CityFolk.Use;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.minecraft.core.BlockPos;

/** v0.18.2: puts everything in its place in a new {@link CityPlan}: landmarks first, then the ways in, the buildings, the lamps and the people. */
final class CityLayout {
	final CityPlan p;
	private final PlanetTerrain terrain;
	private final SplittableRandom r;
	private final District[] districts = new District[8];

	CityLayout(CityPlan plan, PlanetTerrain terrain) {
		this.p = plan;
		this.terrain = terrain;
		this.r = plan.random;
		District[] d = { District.MARKET, District.CRAFTS, District.HOMES, District.FARMS, District.HOMES, District.GARDENS, District.FARMS, District.HOMES };
		int off = r.nextInt(8);
		boolean flip = r.nextBoolean();
		for (int i = 0; i < 8; i++) {
			districts[i] = d[Math.floorMod(flip ? off - i : off + i, 8)];
		}
	}

	District district(int x, int z) {
		int u = p.u(x, z), v = p.v(x, z);
		if (p.style == Style.RIFT) {
			return districts[Math.floorMod(Math.floorDiv(u, 60) * 3 + (v > 0 ? 4 : 0) + (p.rank(u, v) > 84 ? 1 : 0), 8)];
		}
		return districts[(int) Math.floor((Math.atan2(v, u) / (2 * Math.PI) + 1) * 8) & 7];
	}

	void build() {
		landmarks();
		CityWays.add(this, terrain);
		farms();
		cliffs();
		buildings();
		lamps();
		roof();
		walks();
		seats();
	}

	// ------------------------------------------------------------------ people

	/** Which way somebody at local yaw (0 = towards the front) looks in a frame turned by {@code turns}. */
	static float yaw(float local, int turns) {
		return local + 90f * (turns & 3);
	}

	Place place(Canvas.Frame f, int x, int y, int z, float yaw, Use use) {
		return new Place(new BlockPos(f.x(x, z), f.oy + y, f.z(x, z)), yaw(yaw, f.rot.ordinal()), use);
	}

	void live(Job job, Place main, Place bed) {
		int age = job == Job.FOLK ? r.nextInt(9) < 2 ? 1 : r.nextInt(5) == 0 ? 2 : 0 : job == Job.SCHOLAR ? 2 : 0;
		live(job, r.nextBoolean(), age, main, bed);
	}

	void live(Job job, boolean female, int age, Place main, Place bed) {
		p.people.add(new Resident(p.people.size(), job, female, age, r.nextInt(8), main, bed));
	}

	// ------------------------------------------------------------------ landmarks

	/** Puts a w x d landmark on the plan centred at (u, v), its front turned towards the city's centre (or {@code front}). */
	private void mark(int u, int v, int w, int d, int y, int front, Landmark m) {
		int turns = front + p.turn & 3, x = p.wx(u, v), z = p.wz(u, v);
		int sx = (turns & 1) == 0 ? w : d, sz = (turns & 1) == 0 ? d : w;
		int ax = x - sx / 2, az = z - sz / 2;
		p.level(ax - 2, az - 2, ax + sx + 1, az + sz + 1, y, PLAZA);
		p.take(ax - 2, az - 2, ax + sx + 1, az + sz + 1);
		Canvas.Frame f = frame(null, ax, az, w, d, y, turns);
		long s = r.nextLong();
		p.add(ax - 1, az - 1, ax + sx, az + sz, c -> m.draw(this, frame(c, ax, az, w, d, y, turns), w, d, new SplittableRandom(s)));
		m.people(this, f, w, d);
	}

	interface Landmark {
		void draw(CityLayout l, Canvas.Frame f, int w, int d, SplittableRandom r);

		void people(CityLayout l, Canvas.Frame f, int w, int d);
	}

	/** The frame of a w x d building whose lowest world corner is (ax, az). */
	static Canvas.Frame frame(Canvas c, int ax, int az, int w, int d, int y, int turns) {
		return switch (turns & 3) {
			case 0 -> new Canvas.Frame(c, ax, y, az, 0);
			case 1 -> new Canvas.Frame(c, ax + d - 1, y, az, 1);
			case 2 -> new Canvas.Frame(c, ax + w - 1, y, az + d - 1, 2);
			default -> new Canvas.Frame(c, ax, y, az + w - 1, 3);
		};
	}

	/** The quarter turn that faces the centre from (u, v). */
	private static int inward(int u, int v) {
		return Math.abs(u) > Math.abs(v) ? u > 0 ? 1 : 3 : v > 0 ? 2 : 0;
	}

	private void landmarks() {
		Landmark[] big = { CityLandmarks.TEMPLE, CityLandmarks.HALL, CityLandmarks.FORGE, CityLandmarks.BARRACKS, CityLandmarks.MARKET, CityLandmarks.MARKET };
		int[][] size = { { 41, 48 }, { 29, 47 }, { 31, 31 }, { 35, 35 }, { 37, 37 }, { 37, 37 } };
		for (int i = big.length - 1; i > 0; i--) {
			int k = r.nextInt(i + 1);
			Landmark t = big[i];
			big[i] = big[k];
			big[k] = t;
			int[] s = size[i];
			size[i] = size[k];
			size[k] = s;
		}
		if (p.style == Style.RIFT && big[5] != CityLandmarks.MARKET) { // it has room for five: one market goes, never anything else
			int k = List.of(big).indexOf(CityLandmarks.MARKET);
			big[k] = big[5];
			size[k] = size[5];
		}
		switch (p.style) {
			case BOWL -> {
				CityLandmarks.colosseum(this, 0, 0, 40, 72, -246, -226);
				int[] at = { 1, 2, 4, 5, 6, 7 };
				for (int i = 0; i < 6; i++) {
					double a = (at[i] + 0.5) * Math.PI / 4;
					int d = size[i][1] > 41 ? 158 : 152, u = (int) (d * Math.cos(a)), v = (int) (d * Math.sin(a));
					mark(u, v, size[i][0], size[i][1], -216, inward(u, v), big[i]);
				}
			}
			case RIFT -> {
				int[][] at = { { -90, 57 }, { 90, 57 }, { -90, -57 }, { 30, -116 }, { -30, -116 } };
				for (int i = 0; i < 5; i++) {
					boolean near = Math.abs(at[i][1]) < 80;
					mark(at[i][0], at[i][1], size[i][0], size[i][1], near ? -214 : -207, at[i][1] > 0 ? 2 : 0, big[i]);
				}
				CityLandmarks.colosseum(this, 90, -68, 17, 36, -217, -214);
				for (int u : new int[] { -120, -60, 0, 60, 120 }) {
					CityLandmarks.bridge(this, u, -214, u == 0 ? AVENUE : 3);
				}
				CityLandmarks.lavaFalls(this);
			}
			case SPIRE -> {
				CityLandmarks.spire(this);
				for (int q = 0; q < 4; q++) {
					CityLandmarks.causeway(this, q);
				}
				int[] at = { 0, 2, 3, 4, 6, 7 };
				int arena = List.of(big).indexOf(CityLandmarks.MARKET); // one of its markets is an arena
				for (int i = 0; i < 6; i++) {
					double a = (at[i] + 0.5) * Math.PI / 4;
					int u = (int) (140 * Math.cos(a)), v = (int) (140 * Math.sin(a));
					if (i == arena) {
						CityLandmarks.colosseum(this, u, v, 17, 36, -221, -218);
					} else {
						mark(u, v, size[i][0], size[i][1], -211, inward(u, v), big[i]);
					}
				}
			}
		}
		// the champions along the avenue
		double gate = p.radius(0, 1);
		for (int v = (int) gate - 16; v > (p.style == Style.BOWL ? 104 : p.style == Style.RIFT ? 36 : 100); v -= 26) {
			for (int side = -1; side <= 1; side += 2) {
				CityStatues.champion(this, side * (AVENUE + 6), v, 15 + r.nextInt(4), side < 0 ? 3 : 1, r.nextInt(4));
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			CityStatues.champion(this, side * 22, (int) gate + 13, 34, 2, side < 0 ? 0 : 1);
		}
	}

	// ------------------------------------------------------------------ farms

	private void farms() {
		for (int x = p.cx - HALF; x < p.cx + HALF; x++) {
			for (int z = p.cz - HALF; z < p.cz + HALF; z++) {
				int i = p.index(x, z);
				if (p.kind[i] == LOT && !p.taken(x, z) && district(x, z) == District.FARMS && p.rank(p.u(x, z), p.v(x, z)) > 100) {
					p.kind[i] = FARM;
				}
			}
		}
		for (int t = 0; t < 900; t++) {
			int x = p.cx - 220 + r.nextInt(440), z = p.cz - 220 + r.nextInt(440), i = p.index(x, z);
			if (p.kind[i] == FARM && CityPainter.farmRow(x, z) == 2) {
				live(t % 3 == 0 ? Job.FARMER : Job.FOLK, r.nextBoolean(), 0, new Place(new BlockPos(x, p.top(x, z) + 1, z), r.nextInt(4) * 90, Use.WORK), null);
				t += 12;
			}
		}
	}

	// ------------------------------------------------------------------ homes in the cliffs

	private void cliffs() {
		for (int t = 0; t <= TIERS; t++) {
			double step = 10.5 / (RADIUS + t * LEDGE);
			for (double a = r.nextDouble() * 0.1; a < 2 * Math.PI; a += step) {
				double cu = Math.cos(a), cv = Math.sin(a), rad = p.radius(cu * 99, cv * 99) + t * LEDGE;
				int u = (int) Math.round(cu * (rad - 1)), v = (int) Math.round(cv * (rad - 1));
				int x = p.wx(u, v), z = p.wz(u, v);
				int y = t == 0 ? p.last : p.last + TIER * t;
				if (r.nextInt(6) == 0 || p.top(x, z) != y || v > 0 && Math.abs(u) < 34 || Math.min(Math.abs(u), Math.abs(v)) < 12) {
					continue;
				}
				// face the city along whichever axis looks at it more squarely
				int front = inward(u, v) + p.turn & 3, w = 7 + 2 * r.nextInt(2), d = 9;
				int sx = (front & 1) == 0 ? w : d, sz = (front & 1) == 0 ? d : w;
				int fx = turnX(0, 1, front), fz = turnZ(0, 1, front);
				// the facade stands two blocks out from the cliff, the rest is inside the rock
				int mx = x - fx * (d / 2 - 2), mz = z - fz * (d / 2 - 2), ax = mx - sx / 2, az = mz - sz / 2;
				if (ramps(ax, az, ax + sx - 1, az + sz - 1, y)) {
					continue;
				}
				int tall = t == TIERS && r.nextInt(3) == 0 ? 2 : 1;
				long s = r.nextLong();
				p.add(ax - 1, az - 1, ax + sx, az + sz, c -> CityHomes.cliff(p, frame(c, ax, az, w, d, y, front), w, d, tall, new SplittableRandom(s)));
				Canvas.Frame f = frame(null, ax, az, w, d, y, front);
				live(Job.FOLK, place(f, w / 2 + 1, 1, 4, 0, Use.STAND), place(f, 1, 1, 2, 0, Use.BED));
			}
		}
	}

	/** Would it block one of the ramps between the ledges (or stand on another level)? */
	private boolean ramps(int ax, int az, int bx, int bz, int y) {
		for (int x = ax; x <= bx; x++) {
			for (int z = az; z <= bz; z++) {
				int i = p.index(x, z);
				if (p.kind[i] != ROCK && ((p.ground[i] & 1) != 0 || p.ground[i] / 2 > y && p.ground[i] / 2 < y + TIER || p.kind[i] == LAVA)) {
					return true;
				}
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ streets full of houses

	private enum Type {
		TOWER(13, 13), INN(13, 11), BIG(11, 11), HOUSE(9, 9), SMALL(7, 7);

		final int w, d;

		Type(int w, int d) {
			this.w = w;
			this.d = d;
		}
	}

	private void buildings() {
		for (int pass = 0; pass < 2; pass++) {
			for (Type t : Type.values()) {
				if (pass == 1 && t.ordinal() < Type.BIG.ordinal()) {
					continue;
				}
				int tries = t == Type.TOWER ? 900 : t == Type.INN ? 3_000 : 16_000;
				for (int i = 0; i < tries; i++) {
					int x = p.cx - 215 + r.nextInt(430), z = p.cz - 215 + r.nextInt(430), turns = r.nextInt(4);
					if (p.kind(x, z) == LOT && !p.taken(x, z)) {
						place(t, x, z, turns, pass == 0);
					}
				}
			}
		}
	}

	private void place(Type t, int ax, int az, int turns, boolean street) {
		int w = t.w + (t == Type.TOWER ? 0 : r.nextInt(2)), d = t.d + (t == Type.TOWER ? 0 : r.nextInt(3) - 1);
		int sx = (turns & 1) == 0 ? w : d, sz = (turns & 1) == 0 ? d : w, bx = ax + sx - 1, bz = az + sz - 1;
		if (!p.lot(ax, az, bx, bz)) {
			return;
		}
		int y = p.top(ax, az);
		Canvas.Frame f = frame(null, ax, az, w, d, y, turns);
		int dx = f.x(w / 2, d + 1), dz = f.z(w / 2, d + 1);
		if (street ? !p.road(dx, dz, y) || !p.road(f.x(1, d + 1), f.z(1, d + 1), y) : p.kind(dx, dz) != LOT || p.taken(dx, dz) || p.top(dx, dz) != y) {
			return;
		}
		p.take(ax - 1, az - 1, bx + 1, bz + 1);
		District q = district(ax, az);
		long s = r.nextLong();
		if (t == Type.TOWER) {
			int rad = 4 + r.nextInt(3), h = 22 + r.nextInt(34);
			int mx = ax + 6, mz = az + 6;
			p.add(ax, az, bx, bz, c -> CityHomes.tower(p, c, mx, y, mz, rad, h, turns, new SplittableRandom(s)));
			live(Job.GUARD, new Place(new BlockPos(f.x(6, 12), y + 1, f.z(6, 12)), yaw(0, turns), Use.STAND), null);
			return;
		}
		CityHomes.Room room = room(t, q);
		int floors = t == Type.SMALL ? 1 + r.nextInt(2) : 1 + r.nextInt(3) + (q == District.MARKET ? 1 : 0);
		p.add(ax - 1, az - 1, bx + 1, bz + 1, c -> CityHomes.house(p, frame(c, ax, az, w, d, y, turns), w, d, floors, room, new SplittableRandom(s)));
		Place bed = floors > 1 || room == CityHomes.Room.HOME ? place(f, 1, 1 + (floors > 1 ? 5 : 0), 2, 0, Use.BED) : null;
		Place work = place(f, w / 2, 1, d / 2 - 1, 0, Use.WORK), seat = place(f, w - 3, 1, d - 4, 90, Use.SIT);
		switch (room) {
			case SMITHY -> live(Job.SMITH, work, bed);
			case WEAVER -> live(Job.WEAVER, work, bed);
			case LIBRARY -> live(Job.SCHOLAR, work, bed);
			case TAVERN -> {
				live(Job.COOK, place(f, w / 2, 1, 2, 0, Use.WORK), bed);
				live(Job.FOLK, seat, bed);
				live(Job.FOLK, place(f, 2, 1, d - 4, -90, Use.SIT), null);
			}
			case APOTHECARY -> live(Job.APOTHECARY, work, bed);
			default -> {
				live(Job.FOLK, place(f, w / 2 + 1, 1, d + 1, r.nextInt(4) * 90, Use.STAND), bed);
				if (r.nextInt(3) == 0) {
					live(Job.FOLK, seat, null);
				}
			}
		}
	}

	private CityHomes.Room room(Type t, District q) {
		if (t == Type.INN) {
			return CityHomes.Room.TAVERN;
		}
		int k = r.nextInt(12);
		return switch (q) {
			case CRAFTS -> k < 5 ? CityHomes.Room.SMITHY : k < 7 ? CityHomes.Room.WEAVER : CityHomes.Room.HOME;
			case MARKET -> k < 2 ? CityHomes.Room.TAVERN : k < 5 ? CityHomes.Room.WEAVER : k < 7 ? CityHomes.Room.APOTHECARY : CityHomes.Room.HOME;
			case GARDENS -> k < 3 ? CityHomes.Room.LIBRARY : k < 5 ? CityHomes.Room.APOTHECARY : k < 7 ? CityHomes.Room.SHRINE : CityHomes.Room.HOME;
			default -> k == 0 ? CityHomes.Room.SHRINE : k == 1 ? CityHomes.Room.SMITHY : k == 2 ? CityHomes.Room.LIBRARY : CityHomes.Room.HOME;
		};
	}

	// ------------------------------------------------------------------ lamps, trees, the roof

	private void lamps() {
		for (int gx = -HALF + 4; gx < HALF - 4; gx += 9) {
			for (int gz = -HALF + 4; gz < HALF - 4; gz += 9) {
				for (int k = 0; k < 12; k++) {
					int x = p.cx + gx + r.nextInt(9), z = p.cz + gz + r.nextInt(9), y = p.top(x, z);
					byte b = p.kind(x, z);
					if ((b == STREET || b == SHELF || b == PLAZA) && !p.taken(x, z) && (p.ground[p.index(x, z)] & 1) == 0 && edge(x, z)) {
						boolean shelf = b == SHELF;
						p.take(x, z, x, z);
						p.add(x - 1, z - 1, x + 1, z + 1, c -> CityHomes.lamp(c, x, y, z, shelf ? 2 : 4));
						break;
					}
				}
				int x = p.cx + gx + r.nextInt(6), z = p.cz + gz + r.nextInt(6);
				if (p.lot(x, z, x + 2, z + 2)) {
					int y = p.top(x, z);
					long s = r.nextLong();
					boolean tree = district(x, z) == District.GARDENS ? r.nextInt(5) != 0 : r.nextInt(3) == 0;
					p.take(x, z, x + 2, z + 2);
					p.add(x - 3, z - 3, x + 5, z + 5, c -> CityHomes.yard(p, c, x + 1, y, z + 1, tree, new SplittableRandom(s)));
				}
			}
		}
	}

	/** A street cell beside something that isn't street. */
	private boolean edge(int x, int z) {
		int n = 0;
		for (int[] d : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
			byte k = p.kind(x + d[0], z + d[1]);
			if (k != STREET && k != PLAZA && k != SHELF || Math.abs(p.top(x, z) - p.top(x + d[0], z + d[1])) > 2) {
				n++;
			}
		}
		return n == 1 || n == 2;
	}

	private void roof() {
		if (p.style != Style.SPIRE) {
			CityLandmarks.heart(this);
		}
		int[] done = new int[2];
		for (int t = 0; t < 400 && done[0] + done[1] < 34; t++) {
			double a = r.nextDouble() * Math.PI * 2, d = 46 + r.nextDouble() * 150;
			int x = p.cx + (int) (d * Math.cos(a)), z = p.cz + (int) (d * Math.sin(a)), i = p.index(x, z);
			if (p.kind[i] == ROCK || p.taken(x, z) && r.nextInt(3) != 0) {
				continue;
			}
			int y = p.roof[i];
			long s = r.nextLong();
			if (done[0] < 13) {
				done[0]++;
				int rad = 5 + r.nextInt(5), len = 22 + r.nextInt(26);
				p.add(x - rad - 2, z - rad - 2, x + rad + 2, z + rad + 2, c -> CityLandmarks.hangingTower(c, x, y, z, rad, len, (s & 1) == 0));
			} else {
				done[1]++;
				int hang = 30 + r.nextInt(30);
				p.add(x - 5, z - 5, x + 5, z + 5, c -> CityLandmarks.chandelier(c, x, y, z, Math.max(y - hang, p.top(x, z) + 34)));
			}
		}
	}

	private void walks() {
		for (int gx = -HALF; gx < HALF - 6; gx += 6) {
			for (int gz = -HALF; gz < HALF - 6; gz += 6) {
				int x = p.cx + gx + r.nextInt(6), z = p.cz + gz + r.nextInt(6);
				byte k = p.kind(x, z);
				if ((k == STREET || k == PLAZA || k == SHELF) && !p.taken(x, z)) {
					p.walks.add(new BlockPos(x, p.top(x, z) + 1, z));
				}
			}
		}
		// strollers, some of them in company, and patrols
		for (int i = 0; i < p.walks.size(); i++) {
			if (i % 4 == 3) {
				continue;
			}
			BlockPos at = p.walks.get(i);
			boolean guard = i % 40 == 0;
			float yaw = r.nextInt(4) * 90;
			byte k = p.kind(at.getX() + 1, at.getZ());
			if (!guard && r.nextInt(3) == 0 && (k == STREET || k == PLAZA || k == SHELF) && !p.taken(at.getX() + 1, at.getZ()) && p.top(at.getX() + 1, at.getZ()) + 1 == at.getY()) {
				live(Job.FOLK, new Place(at, -90, Use.STAND), null);
				live(Job.FOLK, new Place(at.east(), 90, Use.STAND), null);
			} else {
				live(guard ? Job.GUARD : Job.FOLK, new Place(at, yaw, Use.STAND), null);
			}
		}
	}

	/** The living watchers sit beside the arenas' stairs; the client draws everybody else ({@link CityCrowd}). Those left over stay home. */
	private void seats() {
		List<Place> free = new ArrayList<>();
		for (CityCrowd.Arena a : p.arenas) {
			for (int d = a.inner() + 3; d < a.outer() - 6; d += 2) {
				for (int q = 0; q < 8; q++) {
					int side = (q & 1) == 0 ? 4 : -4, dx = turnX(side, d, q >> 1), dz = turnZ(side, d, q >> 1);
					if (a.free(dx, dz) && Math.floorMod(dx * 31 + dz * 17, 5) < 3) {
						free.add(new Place(new BlockPos(a.x() + dx, a.feet(dx, dz), a.z() + dz), (float) Math.toDegrees(Math.atan2(dx, -dz)), Use.WATCH));
					}
				}
			}
		}
		List<Resident> all = new ArrayList<>();
		int n = 0;
		for (Resident w : p.people) {
			if (w.main().use() != Use.WATCH) {
				all.add(w);
			} else if (n < free.size()) {
				all.add(new Resident(w.id(), w.job(), w.female(), w.age(), w.look(), free.get(n++), w.bed()));
			}
		}
		p.people.clear();
		p.people.addAll(all);
	}
}
