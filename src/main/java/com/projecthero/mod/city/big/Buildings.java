package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Every kind of building a big City can have: where it belongs, how big it may be, and what it is for. */
public final class Buildings {
	/**
	 * @param home   the district a landmark belongs to (null for ordinary buildings)
	 * @param weight how often it is picked, against the others of its list
	 * @param most   at most this many in one City
	 * @param row    likes to stand in a row of its own kind
	 */
	public record Spec(String id, int minW, int maxW, int minD, int maxD, int minFloors, int maxFloors, int weight, int most, boolean row, District home) {
	}

	private static final Map<String, Spec> ALL = new LinkedHashMap<>();
	private static final Map<District, List<Spec>> BY_DISTRICT = new EnumMap<>(District.class);
	private static final List<Spec> LANDMARKS = new ArrayList<>();
	private static final List<Spec> FIELDS = new ArrayList<>();

	private Buildings() {
	}

	public static Spec get(String id) {
		return ALL.get(id);
	}

	public static List<Spec> all() {
		return List.copyOf(ALL.values());
	}

	static List<Spec> of(District d) {
		return BY_DISTRICT.getOrDefault(d, List.of());
	}

	static List<Spec> landmarks() {
		return LANDMARKS;
	}

	static List<Spec> fields() {
		return FIELDS;
	}

	private static Spec landmark(District home, String id, int minW, int maxW, int minD, int maxD, int f0, int f1) {
		Spec s = new Spec(id, minW, maxW, minD, maxD, f0, f1, 0, 1, false, home);
		ALL.put(id, s);
		LANDMARKS.add(s);
		return s;
	}

	/** A building of v0.16.2's City, straight from its template. */
	private static void template(District home, String id, int w, int d) {
		landmark(home, "old/" + id, w, w, d, d, 1, 1);
	}

	private static void add(String id, int minW, int maxW, int minD, int maxD, int f0, int f1, int most, boolean row, Object... districtWeights) {
		Spec base = new Spec(id, minW, maxW, minD, maxD, f0, f1, 1, most, row, null);
		ALL.put(id, base);
		for (int i = 0; i < districtWeights.length; i += 2) {
			BY_DISTRICT.computeIfAbsent((District) districtWeights[i], k -> new ArrayList<>())
					.add(new Spec(id, minW, maxW, minD, maxD, f0, f1, (Integer) districtWeights[i + 1], most, row, null));
		}
	}

	private static void field(String id, int minW, int maxW, int minD, int most, int weight) {
		Spec s = new Spec(id, minW, maxW, minD, 64, 1, 1, weight, most, false, null);
		ALL.put(id, s);
		FIELDS.add(s);
	}

	static {
		District dt = District.DOWNTOWN;
		District ot = District.OLD_TOWN;
		District mk = District.MARKET;
		District in = District.INDUSTRIAL;
		District ho = District.HOUSING;
		District hi = District.HILL;
		District pk = District.PARK;
		District ca = District.CAMPUS;
		// v0.16.2's buildings
		template(mk, "train_station", 47, 46);
		template(in, "warehouse_docks", 33, 41);
		template(mk, "market_square", 35, 35);
		template(in, "construction_site", 33, 27);
		template(dt, "city_bank", 21, 23);
		template(ca, "hospital", 25, 26);
		template(dt, "daily_bulletin", 32, 19);
		template(dt, "office_skyscraper", 18, 22);
		template(dt, "clock_tower", 15, 15);
		template(ho, "police_precinct", 28, 25);
		template(ho, "fire_station", 27, 26);
		template(in, "maintenance_depot", 23, 23);
		template(mk, "apartment_tower", 20, 18);
		template(ot, "brownstone_walkup", 27, 20);
		// new ones every City has
		landmark(dt, "city_hall", 27, 34, 24, 34, 3, 3);
		landmark(dt, "police_hq", 26, 32, 24, 30, 4, 4);
		landmark(dt, "courthouse", 24, 30, 22, 30, 2, 2);
		landmark(dt, "grand_hotel", 22, 28, 22, 28, 9, 11);
		landmark(ca, "university", 27, 44, 22, 30, 3, 3);
		landmark(ca, "library", 24, 30, 20, 28, 2, 2);
		landmark(ca, "museum", 26, 32, 22, 30, 2, 2);
		landmark(ca, "lab_tower", 20, 26, 20, 28, 8, 11);
		landmark(ot, "church", 15, 19, 26, 32, 1, 1);
		landmark(ot, "town_inn", 14, 18, 16, 26, 3, 3);
		landmark(mk, "theatre", 20, 26, 22, 30, 2, 2);
		landmark(mk, "supermarket", 20, 26, 20, 28, 1, 1);
		landmark(in, "power_plant", 30, 40, 26, 34, 1, 1);
		landmark(ho, "depot_west", 20, 24, 18, 24, 1, 1);
		landmark(in, "depot_east", 20, 24, 18, 24, 1, 1);
		landmark(ho, "school", 28, 40, 24, 32, 2, 2);
		landmark(hi, "observatory", 18, 22, 20, 30, 2, 2);
		ALL.put("metro_station", new Spec("metro_station", 11, 11, 16, 24, 1, 1, 0, 99, false, null));

		add("skyscraper", 20, 30, 20, 30, 12, 28, 14, false, dt, 60, ca, 6);
		add("midrise", 13, 22, 16, 30, 5, 8, 18, false, dt, 14, mk, 14, ca, 14, ho, 10, ot, 3);
		add("shop", 8, 12, 14, 30, 2, 4, 40, false, dt, 6, mk, 40, ot, 26, ca, 8, ho, 5);
		add("diner", 12, 16, 14, 24, 1, 1, 4, false, mk, 6, in, 3, ca, 4, dt, 2);
		add("parking_garage", 20, 28, 20, 30, 3, 5, 3, false, dt, 4, mk, 4, ca, 4);
		add("lab", 16, 24, 18, 28, 3, 4, 4, false, ca, 22, in, 3);
		add("gym", 16, 22, 18, 28, 2, 2, 2, false, ca, 5, ho, 2);
		add("oldhouse", 7, 11, 12, 30, 2, 3, 40, true, ot, 40);
		add("rowhouse", 7, 9, 14, 32, 2, 3, 40, true, ho, 26, ot, 6, mk, 4);
		add("house", 13, 19, 18, 40, 2, 2, 30, false, ho, 44, hi, 4);
		add("villa", 22, 31, 24, 44, 2, 2, 12, false, hi, 60);
		add("warehouse", 18, 28, 20, 34, 1, 1, 9, false, in, 40);
		add("factory", 22, 32, 22, 34, 1, 2, 5, false, in, 26);
		add("container_yard", 12, 26, 14, 40, 1, 1, 4, false, in, 12);
		add("gas_station", 16, 22, 16, 28, 1, 1, 3, false, in, 8, ho, 4);
		add("plaza", 9, 20, 9, 44, 1, 1, 7, false, dt, 4, ot, 4, mk, 4, ca, 8);
		add("stalls", 16, 34, 14, 40, 1, 1, 4, false, mk, 22, ot, 3);
		add("playground", 12, 22, 12, 40, 1, 1, 4, false, ho, 7);
		add("garden", 6, 13, 6, 64, 1, 1, 12, false, hi, 3, ho, 2);
		add("yard", 1, 12, 1, 64, 1, 1, 99, false);
		add("park_pond", 40, 90, 40, 90, 1, 1, 1, false, pk, 30);
		add("park_sports", 40, 90, 40, 90, 1, 1, 1, false, pk, 30);
		add("park_gardens", 40, 90, 40, 90, 1, 1, 1, false, pk, 30);
		add("park_stage", 40, 90, 40, 90, 1, 1, 1, false, pk, 30);
		add("park_woods", 12, 90, 12, 90, 1, 1, 9, false, pk, 1);

		field("farmhouse", 15, 19, 20, 7, 14);
		field("barn", 14, 20, 20, 7, 12);
		field("windmill", 13, 15, 16, 4, 6);
		field("crops", 14, 30, 10, 40, 40);
		field("orchard", 14, 28, 12, 9, 12);
		field("pasture", 16, 28, 14, 9, 12);
	}
}
