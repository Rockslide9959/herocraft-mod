package com.projecthero.mod.city.big;

import java.util.List;

import com.projecthero.mod.city.CityArea;
import com.projecthero.mod.city.CityLocator;
import com.projecthero.mod.crime.CrimeVillages;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;

/** City v2 part 5: places in a City for the players' jobs. Works in the 600-block City (from its plan) and in v0.16.2's (from what is loaded). */
public final class CityStreets {
	private CityStreets() {
	}

	/** The City here (old or new), or 0. */
	public static long cityOf(ServerLevel level, BlockPos pos) {
		return CityOffice.cityAt(level, pos);
	}

	/** "Main Street 14", "City Hall", or the coordinates where streets have no names. */
	public static Component address(ServerLevel level, BlockPos pos) {
		CityPlan p = BigCities.at(level, pos);
		StreetNames.Address a = p == null ? null : StreetNames.at(p, pos);
		if (a != null && !a.building().isEmpty()) {
			return Component.translatable("city.projecthero.building." + a.building());
		}
		if (a != null && !a.street().isEmpty()) {
			return Component.literal(a.street() + (a.number() > 0 ? " " + a.number() : ""));
		}
		return Component.literal(pos.getX() + ", " + pos.getZ());
	}

	/**
	 * A spot on a pavement {@code min} to {@code max} blocks away, or null. In the big City it may lie in land that isn't loaded;
	 * then its height is the plan's.
	 */
	public static BlockPos pavement(ServerLevel level, BlockPos around, double min, double max) {
		RandomSource r = level.random;
		CityPlan p = BigCities.at(level, around);
		CityArea area = p == null ? CityLocator.cityAround(level, around) : null;
		if (p == null && area == null) {
			return null;
		}
		for (int i = 0; i < 80; i++) {
			double angle = r.nextDouble() * Math.PI * 2;
			double far = min + r.nextDouble() * (max - min);
			int x = around.getX() + (int) Math.round(Math.cos(angle) * far);
			int z = around.getZ() + (int) Math.round(Math.sin(angle) * far);
			if (p == null) {
				BlockPos at = area.reaches(x, z) ? CrimeVillages.groundAt(level, x, z, around.getY(), 6) : null;
				if (at != null && level.canSeeSky(at)) {
					return at;
				}
				continue;
			}
			int u = x - p.cx;
			int v = z - p.cz;
			if (Math.max(Math.abs(u), Math.abs(v)) >= p.half - 40 || p.surfaceAt(u, v) != CityPlan.PAVEMENT || p.water(u, v)) {
				continue; // (nobody is sent out to the fields)
			}
			int y = (int) Math.floor(p.groundAt(u, v) + 0.26) + 1;
			BlockPos at = new BlockPos(x, y, z);
			if (level.isLoaded(at)) {
				at = CrimeVillages.groundAt(level, x, z, y, 2);
			}
			if (at != null) {
				return at;
			}
		}
		return null;
	}

	/** Somebody's front door. */
	public record Door(BlockPos pos, String who) {
	}

	/** The door of somebody who lives or works {@code min} to {@code max} blocks away, or null (also in an older City). */
	public static Door door(ServerLevel level, BlockPos from, double min, double max) {
		CityPlan p = BigCities.at(level, from);
		CityPlaces places = p == null ? null : CityPlaces.of(p);
		Citizens.Town town = places == null || !Citizens.active() ? null : Citizens.get(level).town(p.id());
		if (town == null || town.people().isEmpty()) {
			return null;
		}
		List<Citizen> all = town.people();
		for (int i = 0; i < 200; i++) {
			Citizen c = all.get(level.random.nextInt(all.size()));
			int lot = c.jobLot >= 0 && level.random.nextInt(3) == 0 ? c.jobLot : c.homeLot;
			if (lot < 0 || c.officer) {
				continue;
			}
			List<Integer> doors = places.net.doors(lot);
			BlockPos at = doors.isEmpty() ? null : places.net.nodes().get(doors.get(0)).pos();
			double far = at == null ? 0 : Math.hypot(at.getX() - from.getX(), at.getZ() - from.getZ());
			if (far >= min && far <= max) {
				return new Door(at, c.name());
			}
		}
		return null;
	}
}
