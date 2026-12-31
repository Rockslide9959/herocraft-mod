package com.projecthero.mod.city.big;

import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;

/** What the streets of a big City are called, always the same for the same City, and which address a position has. */
public final class StreetNames {
	private static final String[] AVENUES = {"Main Street", "Kings Avenue", "Grand Avenue", "Station Road", "Liberty Avenue", "Park Avenue", "Victory Road", "Museum Mile", "Union Avenue"};
	private static final String[] FRONT = ("Oak Elm Ash Mill Bell Church Baker Copper Maple Rose Fox Linden Hazel Amber Willow Garden Tower Bridge Lantern Quarry Cooper Mason Weaver "
			+ "River Hill Well Orchard Meadow Falcon Raven Cedar Silver Anchor Harbour Cherry Birch Market Tanner Abbey Castle").split(" ");
	private static final String[] BACK = {"Street", "Lane", "Road", "Row"};
	/** Buildings people know by name ({@code city.projecthero.building.*}). */
	private static final Set<String> KNOWN = Set.of("city_hall", "police_hq", "courthouse", "university", "library", "museum", "church", "theatre", "supermarket", "school", "observatory",
			"power_plant", "grand_hotel", "gas_station", "gym", "diner", "town_inn", "hospital", "city_bank", "fire_station", "train_station", "market_square", "police_precinct", "daily_bulletin",
			"playground", "park_pond", "park_sports", "park_gardens", "park_stage", "windmill");
	private static final Map<CityPlan, String[]> NAMES = new WeakHashMap<>();

	/** {@code building} is the last part of a lang key, or empty; then there is a street, and a house number unless it is 0. */
	public record Address(String building, String street, int number) {
	}

	private StreetNames() {
	}

	private static synchronized String[] names(CityPlan p) {
		return NAMES.computeIfAbsent(p, k -> {
			String[] out = new String[p.roads.size()];
			int avenue = 0;
			int street = 0;
			int start = (int) Math.floorMod(Rng.mix(p.seed ^ 0x57A3), FRONT.length);
			Road main = null; // through the middle
			for (Road r : p.roads) {
				if (r.kind() == Road.Kind.AVENUE && r.alongX() && (main == null || Math.abs(r.c()) < Math.abs(main.c()))) {
					main = r;
				}
			}
			for (int i = 0; i < out.length; i++) {
				Road r = p.roads.get(i);
				if (r.kind() == Road.Kind.AVENUE) {
					String same = null; // (an avenue may be in pieces, with the river in between)
					for (int j = 0; j < i; j++) {
						Road o = p.roads.get(j);
						same = o.kind() == r.kind() && o.alongX() == r.alongX() && o.c() == r.c() ? out[j] : same;
					}
					out[i] = same != null ? same : main != null && r.alongX() && r.c() == main.c() ? AVENUES[0] : AVENUES[1 + avenue++ % (AVENUES.length - 1)];
				} else if (r.kind() == Road.Kind.STREET) {
					out[i] = FRONT[(start + street * 7) % FRONT.length] + " " + BACK[(street / FRONT.length + street) % BACK.length];
					street++;
				}
			}
			return out;
		});
	}

	/** The name of the avenue in this direction whose middle is at {@code c}, or null. */
	static String avenue(CityPlan p, boolean alongX, int c) {
		String[] names = names(p);
		for (int i = 0; i < names.length; i++) {
			Road r = p.roads.get(i);
			if (r.kind() == Road.Kind.AVENUE && r.alongX() == alongX && r.c() == c) {
				return names[i];
			}
		}
		return null;
	}

	public static Address at(CityPlan p, BlockPos pos) {
		int u = pos.getX() - p.cx;
		int v = pos.getZ() - p.cz;
		Lot l = p.lotAt(u, v);
		if (l != null) {
			String t = l.type().replace("old/", "");
			if (KNOWN.contains(t)) {
				return new Address(t, "", 0);
			}
		}
		String[] names = names(p);
		int best = -1;
		double least = Double.MAX_VALUE;
		int number = 0;
		for (int i = 0; i < names.length; i++) {
			if (names[i] == null) {
				continue;
			}
			Road r = p.roads.get(i);
			int along = r.alongX() ? u : v;
			int across = (r.alongX() ? v : u) - r.c();
			double d = Math.hypot(Math.max(0, Math.max(r.a0() - along, along - r.a1())), Math.abs(across));
			if (d < least) {
				least = d;
				best = i;
				number = Math.max(0, Math.clamp(along, r.a0(), r.a1()) - r.a0()) / 8 * 2 + (across > 0 ? 2 : 1);
			}
		}
		return best < 0 ? new Address("", "", 0) : new Address("", names[best], number);
	}
}
