package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.city.CityArea;
import com.projecthero.mod.city.CityLayout;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * City v2 part 4: the extra street lamps somebody paid for at the City Table, on both pavements of every street of the
 * district, halfway between the ones it always had. They aren't in the City's drawing, so no builder looks after them:
 * once an hour whatever is missing is put up again.
 */
final class CityLights {
	/** What stands there, from the pavement up. */
	private static final BlockState[] POST = {Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState(), Blocks.DARK_OAK_FENCE.defaultBlockState(),
			Blocks.DARK_OAK_FENCE.defaultBlockState(), Blocks.LANTERN.defaultBlockState()};

	private CityLights() {
	}

	/** The districts this City has, in the order their lights are offered. */
	static List<District> districts(CityPlan p) {
		List<District> out = new ArrayList<>();
		for (District d : new District[] {District.OLD_TOWN, District.INDUSTRIAL, District.MARKET, District.HOUSING, District.DOWNTOWN, District.PARK, District.CAMPUS, District.HILL}) {
			for (District t : p.type) {
				if (t == d) {
					out.add(d);
					break;
				}
			}
		}
		return out;
	}

	/** The pavement blocks the district's extra lamps stand on. */
	static List<BlockPos> spots(CityPlan p, District d) {
		List<BlockPos> out = new ArrayList<>();
		for (Road r : p.roads) {
			boolean avenue = r.kind() == Road.Kind.AVENUE;
			if (!avenue && r.kind() != Road.Kind.STREET) {
				continue;
			}
			for (int a = r.a0(); a <= r.a1(); a++) {
				int k = Math.floorMod(a - r.a0(), 12);
				for (int side = -1; side <= 1; side += 2) {
					if (k != (side > 0 ? avenue ? 10 : 8 : avenue ? 4 : 2)) { // (an avenue has a tree halfway)
						continue;
					}
					int c = r.c() + side * (avenue ? 5 : 3);
					int u = r.alongX() ? a : c;
					int v = r.alongX() ? c : a;
					if (p.surfaceAt(u, v) == CityPlan.PAVEMENT && p.roadAt(u, v) == r && p.districtAt(u, v) == d) {
						out.add(new BlockPos(u + p.cx, (int) Math.floor(p.groundAt(u, v) + 0.26), v + p.cz));
					}
				}
			}
		}
		return out;
	}

	/** Puts up every lamp of the lit districts that is missing where the City is loaded. How many. */
	static int light(ServerLevel level, CityPlan p, CityLedger.Book book) {
		CityArea area = BigCities.area(p);
		int n = 0;
		for (District d : districts(p)) {
			if (!book.lit(d)) {
				continue;
			}
			for (BlockPos ground : spots(p, d)) {
				if (level.isPositionEntityTicking(ground) && put(level, area, ground)) {
					n++;
				}
			}
		}
		return n;
	}

	private static boolean put(ServerLevel level, CityArea area, BlockPos ground) {
		CityLayout.Part part = area.layout().at(level, ground);
		if (part == null || part.kind() != CityLayout.Kind.ROAD || !level.getBlockState(ground).is(part.state().getBlock())
				|| !level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)) {
			return false; // a hole, or no pavement
		}
		for (int i = 1; i <= POST.length; i++) {
			if (!level.isEmptyBlock(ground.above(i)) || area.layout().at(level, ground.above(i)) != null) {
				return false;
			}
		}
		for (int i = 0; i < POST.length; i++) {
			level.setBlock(ground.above(i + 1), POST[i], Block.UPDATE_ALL);
		}
		return true;
	}
}
