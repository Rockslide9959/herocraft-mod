package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;

/**
 * One villager's day in a big City: places to be at and the ways between them, with times in ticks of the day (0 is
 * sunrise). Pure data, so that the game can say where somebody is without that part of the City being loaded.
 */
public final class DayPlan {
	public enum Doing {
		HOME, WORK, LUNCH, SHOP, PARK, SCHOOL, WALK, ARRIVE
	}

	/** From {@code from} until the next part begins. A walk has a route; everything else a spot. */
	public record Part(Doing doing, int from, int lot, BlockPos spot, List<BlockPos> route, float[] far) {
		public boolean walk() {
			return doing == Doing.WALK;
		}
	}

	/** Blocks a tick on the way, corners and doors included. */
	public static final double PACE = 0.15;
	static final int DAY = 24000;

	public final long day;
	private final List<Part> parts = new ArrayList<>();

	private DayPlan(long day) {
		this.day = day;
	}

	public List<Part> parts() {
		return parts;
	}

	public int indexAt(int time) {
		int i = 0;
		while (i + 1 < parts.size() && parts.get(i + 1).from <= time) {
			i++;
		}
		return i;
	}

	public Part at(int time) {
		return parts.get(indexAt(time));
	}

	/** Where they are at this time of day, or null if they aren't in the City yet. */
	public BlockPos whereAt(int time) {
		Part p = at(time);
		if (p.doing == Doing.ARRIVE && time < p.from) {
			return null;
		}
		if (!p.walk()) {
			return p.spot;
		}
		float gone = (float) ((time - p.from) * PACE);
		int i = 0;
		while (i + 1 < p.far.length && p.far[i + 1] <= gone) {
			i++;
		}
		return p.route.get(i);
	}

	// ---------------------------------------------------------------- making one

	private static BlockPos doorOf(CityPlaces c, int lot) {
		List<Integer> d = c.net.doors(lot);
		return d.isEmpty() ? null : c.net.nodes().get(d.get(0)).pos();
	}

	/** The way from a spot in one building to a spot in another: out of the door, along the streets, in at the door. */
	static List<BlockPos> way(CityPlaces c, int lotA, BlockPos a, int lotB, BlockPos b) {
		List<BlockPos> out = new ArrayList<>();
		out.add(a);
		if (lotA != lotB || lotA < 0) {
			StreetNet net = c.net;
			int n = lotA >= 0 && !net.doors(lotA).isEmpty() ? net.doors(lotA).get(0) : net.nearest(a);
			int m = lotB >= 0 && !net.doors(lotB).isEmpty() ? net.doors(lotB).get(0) : net.nearest(b);
			out.addAll(net.route(n, m));
		}
		out.add(b);
		return out;
	}

	private int lot;
	private BlockPos here;

	private int walk(CityPlaces c, int from, int toLot, BlockPos to) {
		List<BlockPos> way = way(c, lot, here, toLot, to);
		float[] far = new float[way.size()];
		for (int i = 1; i < far.length; i++) {
			far[i] = far[i - 1] + (float) Math.sqrt(way.get(i).distSqr(way.get(i - 1)));
		}
		parts.add(new Part(Doing.WALK, from, toLot, to, way, far));
		lot = toLot;
		here = to;
		return from + (int) Math.ceil(far[far.length - 1] / PACE);
	}

	private void stay(Doing doing, int from) {
		parts.add(new Part(doing, from, lot, here, null, null));
	}

	private static int length(CityPlaces c, int lotA, BlockPos a, int lotB, BlockPos b) {
		return (int) (1.35 * (Math.abs(a.getX() - b.getX()) + Math.abs(a.getZ() - b.getZ())) / PACE);
	}

	/** One of the places nearest to where they are now, a different one from day to day; friends from one workplace choose alike. */
	private static CityPlaces.Spot choose(CityPlaces c, CityPlaces.Outing o, BlockPos from, long pick, long seat, int among) {
		List<CityPlaces.Spot> all = c.outings.get(o);
		if (all.isEmpty()) {
			return null;
		}
		java.util.Map<Integer, Double> near = new java.util.HashMap<>();
		for (CityPlaces.Spot s : all) {
			near.merge(s.lot(), s.pos().distSqr(from), Math::min);
		}
		List<Integer> lots = new ArrayList<>(near.keySet());
		lots.sort(java.util.Comparator.<Integer>comparingDouble(near::get).thenComparingInt(i -> i));
		int chosen = lots.get((int) Math.floorMod(pick, Math.min(among, lots.size())));
		List<CityPlaces.Spot> here = all.stream().filter(s -> s.lot() == chosen).toList();
		return here.get((int) Math.floorMod(seat, here.size()));
	}

	/**
	 * @param arriving the tick of this day a newcomer steps off the train, or -1
	 */
	static DayPlan make(CityPlaces c, Citizen who, boolean child, long day, int arriving) {
		DayPlan d = new DayPlan(day);
		long r = Rng.mix(who.id * 7919L + day * 104729L);
		int late = (int) (Rng.mix(who.id) & 511); // the same people are always early or late
		int t = 0;
		BlockPos home = who.homeStand != null ? who.homeStand : c.net.nodes().get(Math.floorMod(who.id * 31, c.net.nodes().size())).pos();
		d.lot = who.homeStand != null ? who.homeLot : -1;
		d.here = home;
		if (arriving >= 0) {
			List<CityPlaces.Spot> st = c.outings.get(CityPlaces.Outing.STATION);
			if (!st.isEmpty()) {
				CityPlaces.Spot s = st.get((int) Math.floorMod(r, st.size()));
				d.lot = s.lot();
				d.here = s.pos();
				d.parts.add(new Part(Doing.ARRIVE, arriving, d.lot, d.here, null, null));
				t = d.walk(c, arriving + 100, who.homeLot, home);
				d.stay(Doing.HOME, t);
				if (t > 7000) {
					return d;
				}
				t += 600;
			}
		} else {
			d.stay(Doing.HOME, 0);
		}
		boolean works = !child && who.jobStand != null;
		if (works) {
			int start = 1700 + late;
			t = Math.max(Math.max(t, 100 + late / 2), start - length(c, d.lot, d.here, who.jobLot, who.jobStand));
			t = d.walk(c, t, who.jobLot, who.jobStand);
			d.stay(Doing.WORK, t);
			int lunch = 5200 + (int) (Rng.mix(who.jobLot + day) & 511);
			CityPlaces.Spot l = choose(c, CityPlaces.Outing.LUNCH, d.here, Rng.mix(who.jobLot * 31L + day), r >> 8, 3);
			if (l != null && t < lunch - 400 && length(c, d.lot, d.here, l.lot(), l.pos()) < 1500) {
				t = d.walk(c, lunch, l.lot(), l.pos());
				d.stay(Doing.LUNCH, t);
				t = d.walk(c, t + 700 + late / 2, who.jobLot, who.jobStand);
				d.stay(Doing.WORK, t);
			}
			t = Math.max(t + 300, 8700 + late);
		} else if (child) {
			CityPlaces.Spot s = choose(c, CityPlaces.Outing.SCHOOL, d.here, 0, who.id, 1);
			t = Math.max(t, 1000 + late);
			if (s != null) {
				t = d.walk(c, t, s.lot(), s.pos());
				d.stay(Doing.SCHOOL, t);
				t = Math.max(t + 300, 7000 + late);
			}
		} else {
			t = Math.max(t, 1500 + 2 * late);
		}
		// the free part of the day: the shops, the park, or both
		int bed = 12500 + late;
		CityPlaces.Outing[] want = (r & 3) == 0 ? new CityPlaces.Outing[] {CityPlaces.Outing.PARK} : (r & 3) == 1 ? new CityPlaces.Outing[] {CityPlaces.Outing.SHOP}
				: new CityPlaces.Outing[] {CityPlaces.Outing.SHOP, CityPlaces.Outing.PARK};
		for (int k = 0; k < want.length * (works || child ? 1 : 3); k++) {
			CityPlaces.Outing o = want[k % want.length];
			// two in three go into town, where the others are; the rest stay in their own streets
			boolean town = !c.busy.isEmpty() && Math.floorMod(Rng.mix(r + 77 + k), 3) != 0;
			CityPlaces.Spot s = choose(c, o, town ? c.busy.get((int) Math.floorMod(r >> 40, c.busy.size())) : d.here, r >> 16 + k, r >> 24 + k, town ? 5 : 4);
			if (town && s != null && t + length(c, d.lot, d.here, s.lot(), s.pos()) + 500 + length(c, s.lot(), s.pos(), who.homeLot, home) > bed) {
				s = choose(c, o, d.here, r >> 16 + k, r >> 24 + k, 4); // too far for today
			}
			if (s == null || t + length(c, d.lot, d.here, s.lot(), s.pos()) + 500 + length(c, s.lot(), s.pos(), who.homeLot, home) > bed) {
				continue;
			}
			t = d.walk(c, t, s.lot(), s.pos());
			d.stay(o == CityPlaces.Outing.SHOP ? Doing.SHOP : Doing.PARK, t);
			t += 700 + (int) (Rng.mix(r + k) & 1023);
		}
		// home, so that they are in bed around nightfall even from the other end of the City
		if (d.lot != who.homeLot || !d.here.equals(home)) {
			t = Math.max(Math.min(t, DAY - 1), Math.min(bed - length(c, d.lot, d.here, who.homeLot, home), Math.max(t, 11200 + late)));
			t = d.walk(c, t, who.homeLot, home);
			d.stay(Doing.HOME, t);
		}
		return d;
	}
}
