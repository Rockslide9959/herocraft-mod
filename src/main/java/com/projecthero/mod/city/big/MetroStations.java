package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;

/**
 * The metro of a big City, worked out from its plan: which lines there are, and every station with its name, its entrance on the
 * street and its platform. For maps, guidance and the trains ({@code city.metro}).
 */
public final class MetroStations {
	/**
	 * One stop of one line. The station in the middle is on both lines, so it is in the list twice (same name, same entrance).
	 *
	 * @param entrance in front of the pavilion on the street, or above the platform if the City had no room for a pavilion
	 * @param platform a place to stand on the platform
	 */
	public record Station(String name, int line, int stop, BlockPos entrance, BlockPos platform, boolean hasEntrance) {
	}

	/**
	 * A line, in world coordinates: {@code mid} is the block column in the middle between its tracks, {@code floor} the gravel,
	 * {@code stops} where along the line the middle of each station is.
	 */
	public record Line(int index, boolean alongX, int mid, int floor, int[] stops, List<Station> stations) {
		/** The height platforms and train floors are walked on. */
		public int walk() {
			return floor + 2;
		}

		public BlockPos at(int along, int y, int across) {
			return alongX ? new BlockPos(along, y, mid + across) : new BlockPos(mid + across, y, along);
		}
	}

	private static final Map<CityPlan, List<Line>> LINES = new WeakHashMap<>();

	private MetroStations() {
	}

	/** Every station of the City, line by line. */
	public static List<Station> of(CityPlan p) {
		List<Station> out = new ArrayList<>();
		for (Line l : lines(p)) {
			out.addAll(l.stations);
		}
		return out;
	}

	public static synchronized List<Line> lines(CityPlan p) {
		return LINES.computeIfAbsent(p, k -> List.of(line(k, true), line(k, false)));
	}

	private static Line line(CityPlan p, boolean x) {
		int m = p.n / 2;
		int mid = x ? p.laneV[m] : p.laneU[m];
		int[] stops = (x ? p.laneU : p.laneV).clone();
		int floor = Underground.metroFloor(p, x);
		List<Station> stations = new ArrayList<>();
		for (int i = 0; i < stops.length; i++) {
			int u = x ? stops[i] : mid;
			int v = x ? mid : stops[i];
			String name = i == m ? "City Centre" : StreetNames.avenue(p, !x, stops[i]);
			BlockPos door = null;
			int[] at = i == m ? new int[] {m, m} : x ? new int[] {i, m} : new int[] {m, i};
			for (Lot l : p.lots) {
				if (l.type().equals("metro_station") && p.districtIndex(l.u(), l.v()) == at[1] * p.n + at[0]) {
					door = new BlockPos(p.cx + l.toU(l.w() / 2, l.d() - 2), l.level() + 1, p.cz + l.toV(l.w() / 2, l.d() - 2));
				}
			}
			BlockPos platform = new BlockPos(p.cx + (x ? u : u + 7), floor + 2, p.cz + (x ? v + 7 : v));
			stations.add(new Station(name == null ? "Stop " + (i + 1) : name, x ? 0 : 1, i,
					door != null ? door : new BlockPos(p.cx + u, (int) Math.floor(p.groundAt(u, v)) + 1, p.cz + v), platform, door != null));
		}
		for (int i = 0; i < stops.length; i++) {
			stops[i] += x ? p.cx : p.cz;
		}
		return new Line(x ? 0 : 1, x, mid + (x ? p.cz : p.cx), floor, stops, List.copyOf(stations));
	}
}
