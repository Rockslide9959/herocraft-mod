package com.projecthero.mod.city.big;

/** Draws every new building of the big City: hands each lot to the class that knows its kind. */
final class Architect {
	private Architect() {
	}

	static Model build(Lot l) {
		return switch (l.type()) {
			case "skyscraper" -> Towers.skyscraper(l);
			case "midrise" -> Towers.midrise(l);
			case "grand_hotel" -> Towers.hotel(l);
			case "lab_tower" -> Towers.labTower(l);
			case "lab" -> Towers.lab(l);
			case "shop" -> Homes.shop(l);
			case "oldhouse" -> Homes.oldhouse(l);
			case "rowhouse" -> Homes.rowhouse(l);
			case "house", "farmhouse" -> Homes.house(l);
			case "villa" -> Homes.villa(l);
			case "city_hall" -> Civic.cityHall(l);
			case "police_hq" -> Civic.policeHq(l);
			case "courthouse" -> Civic.courthouse(l);
			case "university" -> Civic.university(l);
			case "library" -> Civic.library(l);
			case "museum" -> Civic.museum(l);
			case "church" -> Civic.church(l);
			case "town_inn" -> Civic.townInn(l);
			case "theatre" -> Civic.theatre(l);
			case "supermarket" -> Civic.supermarket(l);
			case "school" -> Civic.school(l);
			case "observatory" -> Civic.observatory(l);
			case "power_plant" -> Works.powerPlant(l);
			case "depot_west", "depot_east" -> Works.depot(l);
			case "warehouse" -> Works.warehouse(l);
			case "factory" -> Works.factory(l);
			case "container_yard" -> Works.containerYard(l);
			case "parking_garage" -> Works.parking(l);
			case "gas_station" -> Works.gasStation(l);
			case "gym" -> Works.gym(l);
			case "diner" -> Works.diner(l);
			case "plaza" -> Greens.plaza(l);
			case "stalls" -> Greens.stalls(l);
			case "playground" -> Greens.playground(l);
			case "garden" -> Greens.garden(l);
			case "park_pond" -> Greens.parkPond(l);
			case "park_sports" -> Greens.parkSports(l);
			case "park_gardens" -> Greens.parkGardens(l);
			case "park_stage" -> Greens.parkStage(l);
			case "park_woods" -> Greens.parkWoods(l);
			case "crops" -> Greens.crops(l);
			case "orchard" -> Greens.orchard(l);
			case "pasture" -> Greens.pasture(l);
			case "barn" -> Greens.barn(l);
			case "windmill" -> Greens.windmill(l);
			case "metro_station" -> Greens.metro(l);
			default -> Greens.yard(l);
		};
	}
}
