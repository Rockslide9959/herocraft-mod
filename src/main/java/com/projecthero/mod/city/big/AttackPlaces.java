package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.city.CityArea;
import com.projecthero.mod.city.CityLocator;
import com.projecthero.mod.crime.CrimeVillages;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;

/** City v2 part 7: which part of a City a supervillain comes for. */
public final class AttackPlaces {
	/** {@code district} is a lang key; empty in an older City, which has none. */
	public record Place(BlockPos at, String district) {
	}

	private AttackPlaces() {
	}

	/**
	 * The middle of a district near {@code around}, or null if this is no City. Nothing there needs to be loaded. Where there is a
	 * bank, a power plant or the City Hall it is more likely.
	 */
	public static Place choose(ServerLevel level, BlockPos around) {
		CityPlan p = BigCities.at(level, around);
		if (p == null) {
			CityArea a = CityLocator.cityAround(level, around);
			if (a == null) {
				return null;
			}
			int x = (a.bounds().minX() + a.bounds().maxX()) / 2;
			int z = (a.bounds().minZ() + a.bounds().maxZ()) / 2;
			BlockPos at = CrimeVillages.groundAt(level, x, z, around.getY(), 12);
			for (int i = 0; at == null && i < 30; i++) {
				at = CrimeVillages.groundAt(level, x + level.random.nextInt(49) - 24, z + level.random.nextInt(49) - 24, around.getY(), 12);
			}
			return new Place(at == null ? around : at, "");
		}
		int best = -1;
		double most = -Double.MAX_VALUE;
		for (int d = 0; d < p.type.length; d++) {
			int[] q = p.crossing(d);
			double far = Math.hypot(q[0] + p.cx - around.getX(), q[1] + p.cz - around.getZ());
			double worth = level.random.nextDouble() * 2 - Math.max(0, far - 60) / 45;
			for (Lot l : p.lots) {
				if (Math.hypot(l.u() + l.sizeU() / 2 - q[0], l.v() + l.sizeV() / 2 - q[1]) < 85) {
					worth += switch (l.type()) {
						case "old/city_bank" -> 1.2;
						case "power_plant", "city_hall" -> 0.7;
						case "metro_station" -> 0.4;
						case "skyscraper", "factory", "lab_tower" -> 0.05;
						default -> 0;
					};
				}
			}
			if (worth > most) {
				most = worth;
				best = d;
			}
		}
		int[] q = p.crossing(best);
		return new Place(new BlockPos(p.cx + q[0], Mth.floor(p.groundAt(q[0], q[1]) + 0.26) + 1, p.cz + q[1]), "city.projecthero.district." + p.type[best].name().toLowerCase(java.util.Locale.ROOT));
	}

	/** Where the City's people run to from here: its metro stations, nearest first. */
	public static List<BlockPos> shelters(ServerLevel level, BlockPos around, double reach) {
		CityPlan p = BigCities.at(level, around);
		CityPlaces places = p == null ? null : CityPlaces.of(p);
		List<BlockPos> out = new ArrayList<>();
		if (places != null) {
			for (int i = 0; i < p.lots.size(); i++) {
				if (p.lots.get(i).type().equals("metro_station")) {
					for (int door : places.net.doors(i)) {
						BlockPos at = places.net.nodes().get(door).pos();
						if (at.distSqr(around) < reach * reach) {
							out.add(at);
							break;
						}
					}
				}
			}
			out.sort(java.util.Comparator.comparingDouble(b -> b.distSqr(around)));
		}
		return out;
	}
}
