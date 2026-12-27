package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.city.CityBlocks;

import net.minecraft.core.BlockPos;

/**
 * One villager's day in a big City: places to be at and the ways between them, with times in ticks of the day (0 is
 * sunrise). Pure data, so that the game can say where somebody is without that part of the City being loaded.
 */
public final class DayPlan {
	public enum Doing {
		HOME, WORK, LUNCH, SHOP, PARK, SCHOOL, WALK, ARRIVE, STROLL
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

	private static int door(StreetNet net, int lot, BlockPos at, CityPlaces.Exit exit) {
		List<Integer> doors = lot < 0 ? List.of() : net.doors(lot);
		return doors.isEmpty() ? net.nearest(at) : doors.get(exit == null ? 0 : Math.min(exit.door(), doors.size() - 1));
	}

	/** The way from a spot in one building to a spot in another: out of the door, along the streets, in at the door. */
	static List<BlockPos> way(CityPlaces c, int lotA, BlockPos a, int lotB, BlockPos b) {
		List<BlockPos> out = new ArrayList<>();
		out.add(a);
		if (lotA != lotB || lotA < 0) {
			StreetNet net = c.net;
			CityPlaces.Exit from = c.exit(a);
			CityPlaces.Exit to = c.exit(b);
			if (from != null) {
				out.addAll(from.way());
			}
			List<BlockPos> street = net.route(door(net, lotA, a, from), door(net, lotB, b, to));
			// the first and the last are doors; a closed door is no place to walk to, so they go through it to the next point
			int first = lotA >= 0 && street.size() > 1 ? 1 : 0;
			int last = street.size() - (lotB >= 0 && street.size() > first + 1 ? 1 : 0);
			out.addAll(street.subList(first, last));
			if (to != null) {
				out.addAll(to.way().reversed());
			}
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

	/** Somewhere to go in the free time, if there is time enough to be at {@code next} by {@code by} afterwards. The time it is over. */
	private int outing(CityPlaces c, int t, long r, int k, CityPlaces.Outing o, int nextLot, BlockPos next, int by) {
		// two in three go into town, where the others are; the rest stay in their own streets
		boolean stroll = o == CityPlaces.Outing.AVENUE;
		boolean town = !c.busy.isEmpty() && (stroll || Math.floorMod(Rng.mix(r + 77 + k), 3) != 0);
		long pick = Rng.mix(r + 31 * k) >>> 8;
		// three in four strolls are right in the middle of the City
		boolean middle = stroll && (r >> 38 + (k & 3) * 2 & 3) != 0;
		CityPlaces.Spot s = choose(c, o, town ? c.busy.get(middle ? 0 : (int) Math.floorMod(r >> 40, c.busy.size())) : here, pick, pick >> 20, middle ? 4 : stroll ? 12 : town ? 5 : 4);
		if (town && s != null && late(c, t, s, nextLot, next, by)) {
			s = choose(c, o, here, pick, pick >> 20, 4); // too far for today
		}
		if (s == null || late(c, t, s, nextLot, next, by)) {
			return t;
		}
		t = walk(c, t, s.lot(), s.pos());
		stay(o == CityPlaces.Outing.SHOP ? Doing.SHOP : stroll ? Doing.STROLL : Doing.PARK, t);
		return t + (stroll ? 1100 : 600) + (int) (Rng.mix(r + k) & 1023);
	}

	/** The hours off: out into town, mostly up and down the avenues, with the shops and the park in between. */
	private int free(CityPlaces c, int t, long r, int k, int nextLot, BlockPos next, int by) {
		int first = (int) (r >> 7 & 3); // two outings in three are there
		for (int i = 0; i < 12; i++) {
			boolean avenue = (first + i) % 3 != 0;
			CityPlaces.Outing o = avenue ? CityPlaces.Outing.AVENUE : (Rng.mix(r + 5 * i + k) & 1) == 0 ? CityPlaces.Outing.SHOP : CityPlaces.Outing.PARK;
			int then = outing(c, t, r + k, i, o, nextLot, next, by);
			if (then == t && !avenue) {
				break;
			}
			t = then;
		}
		return t;
	}

	private boolean late(CityPlaces c, int t, CityPlaces.Spot s, int nextLot, BlockPos next, int by) {
		return t + length(c, lot, here, s.lot(), s.pos()) + 500 + length(c, s.lot(), s.pos(), nextLot, next) > by;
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
		if (works && who.officer) { // on the beat
			t = Math.max(t, 600 + late);
			for (int i = 0; i < 12; i++) {
				int then = d.outing(c, t, r, i, CityPlaces.Outing.AVENUE, who.homeLot, home, 12000 + late);
				if (then == t) {
					break;
				}
				t = then;
			}
		} else if (works) {
			// two in five work the morning, two the late afternoon, so that at any hour of the day many are out in the streets, most of all around noon
			boolean serves = who.profession == CityBlocks.CITY_COP || who.profession == CityBlocks.REPAIR_WORKER;
			int fifth = (int) Math.floorMod(Rng.mix(who.id * 13L), 5);
			int shift = serves || fifth == 0 ? 0 : fifth < 3 ? 1 : 2;
			if (shift == 2) {
				t = d.free(c, Math.max(t, 200 + late), r, 90, who.jobLot, who.jobStand, 8300 + late);
			}
			int start = shift == 2 ? 8000 + late : 1700 + late;
			t = Math.max(Math.max(t, 100 + late / 2), start - length(c, d.lot, d.here, who.jobLot, who.jobStand));
			t = d.walk(c, t, who.jobLot, who.jobStand);
			d.stay(Doing.WORK, t);
			if (shift == 0 && (Rng.mix(r + 5) & 1) == 0) { // half of them have an errand in the morning
				int out = t + 500 + (int) (r >> 9 & 1023);
				CityPlaces.Spot e = choose(c, CityPlaces.Outing.SHOP, d.here, r >> 12, r >> 20, 6);
				if (e != null && out + 2 * length(c, d.lot, d.here, e.lot(), e.pos()) < 4900) {
					t = d.walk(c, out, e.lot(), e.pos());
					d.stay(Doing.SHOP, t);
					t = d.walk(c, t + 150 + (int) (r >> 30 & 127), who.jobLot, who.jobStand);
					d.stay(Doing.WORK, t);
				}
			}
			if (shift == 0) {
				int lunch = 5200 + (int) (Rng.mix(who.jobLot + day) & 511) + (int) (r >> 5 & 255); // much at the same time as the others there, not in step
				// lunch at a table, or something in the hand out on the avenue
				boolean out = (Rng.mix(who.jobLot * 7L + day) & 1) == 0;
				CityPlaces.Spot l = choose(c, out ? CityPlaces.Outing.AVENUE : CityPlaces.Outing.LUNCH, d.here, Rng.mix(who.jobLot * 31L + day), r >> 8, 3);
				if (l == null || length(c, d.lot, d.here, l.lot(), l.pos()) >= 1500) {
					out = false;
					l = choose(c, CityPlaces.Outing.LUNCH, d.here, Rng.mix(who.jobLot * 31L + day), r >> 8, 3);
				}
				if (l != null && t < lunch - 400 && length(c, d.lot, d.here, l.lot(), l.pos()) < 1500) {
					t = d.walk(c, lunch, l.lot(), l.pos());
					d.stay(out ? Doing.STROLL : Doing.LUNCH, t);
					t = d.walk(c, t + 900 + late, who.jobLot, who.jobStand);
					d.stay(Doing.WORK, t);
				}
			}
			t = Math.max(t + 300, shift == 2 ? 11200 + late / 2 : shift == 1 ? 4700 + late : 8700 + late);
		} else if (child) {
			CityPlaces.Spot s = choose(c, CityPlaces.Outing.SCHOOL, d.here, 0, who.id, 1);
			t = Math.max(t, 1000 + late);
			if (s != null) {
				t = d.walk(c, t, s.lot(), s.pos());
				d.stay(Doing.SCHOOL, t);
				t = Math.max(t + 300, 7000 + late);
			}
		} else {
			t = Math.max(t, 300 + 2 * late);
		}
		int bed = 12500 + late;
		t = d.free(c, t, r, 0, who.homeLot, home, bed);
		// home, so that they are in bed around nightfall even from the other end of the City
		if (d.lot != who.homeLot || !d.here.equals(home)) {
			t = Math.max(Math.min(t, DAY - 1), Math.min(bed - length(c, d.lot, d.here, who.homeLot, home), Math.max(t, 11200 + late)));
			t = d.walk(c, t, who.homeLot, home);
			d.stay(Doing.HOME, t);
		}
		return d;
	}
}
