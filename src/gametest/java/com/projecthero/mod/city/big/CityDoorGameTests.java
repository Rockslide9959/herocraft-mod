package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.city.CityDoorFixes;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.11: every door of every City building can be walked through, from the street to the rooms ({@link DoorCheck}). */
public class CityDoorGameTests implements FabricGameTest {
	private static final String[] OLD = {"train_station", "warehouse_docks", "market_square", "construction_site", "city_bank", "hospital", "daily_bulletin", "office_skyscraper", "clock_tower",
			"police_precinct", "fire_station", "maintenance_depot", "apartment_tower", "brownstone_walkup", "townhouse_row_3", "townhouse_row_4", "townhouse_row_5", "central_park", "pocket_park",
			"garden_plot", "kiosk_plaza"};

	private static CityPlan plan(long seed) {
		return CityPlanner.create(1000, -3000, seed, 600, Terrain.sample((x, z) -> 80 + 14 * Math.sin(x / 170.0) + 9 * Math.cos(z / 120.0), 1000, -3000, CityPlanner.terrainReach(600)));
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void oldBuildingsDoorsAreFree(GameTestHelper helper) {
		List<String> bad = new ArrayList<>();
		for (String t : OLD) {
			DoorCheck.alone(Templates.load(t), false).forEach(p -> bad.add(t + ": " + p));
		}
		helper.assertTrue(bad.isEmpty(), "blocked doors: " + bad);
		// the check does see them: this is how the police precinct used to be
		Model before = CityLook.as(0, () -> Templates.load("police_precinct"));
		helper.assertTrue(DoorCheck.alone(before, false).stream().anyMatch(p -> p.what().startsWith("blocked")), "the old precinct's doors were blocked");
		helper.succeed();
	}

	/** What the repair of older Cities takes away is what the templates no longer have. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void doorFixesFitTheTemplates(GameTestHelper helper) {
		helper.assertTrue(CityDoorFixes.templates().size() == 4, "four templates were changed, not " + CityDoorFixes.templates());
		for (String t : CityDoorFixes.templates()) {
			Model m = Templates.load(t);
			for (CityDoorFixes.Fix f : CityDoorFixes.of(t)) {
				BlockState s = m.at(f.pos().getX(), f.pos().getY() - m.base, f.pos().getZ(), 0);
				helper.assertTrue(s == f.now(), t + " has " + s + " at " + f.pos() + ", not " + f.now());
			}
		}
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void newBuildingsDoorsAreFree1(GameTestHelper helper) {
		buildings(helper, 1);
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void newBuildingsDoorsAreFree2(GameTestHelper helper) {
		buildings(helper, 2);
	}

	/** Every type, and up to four buildings of each, where they stand in the City. */
	private static void buildings(GameTestHelper helper, long seed) {
		CityPlan p = plan(seed);
		DoorCheck.Sheets sheets = new DoorCheck.Sheets(p);
		Map<String, Integer> seen = new HashMap<>();
		List<String> bad = new ArrayList<>();
		int doors = 0;
		for (int i = 0; i < p.lots().size(); i++) {
			Lot l = p.lots().get(i);
			if (seen.merge(l.type(), 1, Integer::sum) > 4) {
				continue;
			}
			DoorCheck.building(p, i, sheets, false).forEach(q -> bad.add(l + ": " + q));
			Model m = Models.of(l);
			for (int y = m.lowest(); y <= m.highest(); y++) {
				for (int z = 0; z < m.d; z++) {
					for (int x = 0; x < m.w; x++) {
						BlockState s = m.at(x, y, z, 0);
						doors += s != null && s.getBlock() instanceof DoorBlock ? 1 : 0;
					}
				}
			}
		}
		helper.assertTrue(bad.isEmpty(), bad.size() + " blocked: " + bad.subList(0, Math.min(8, bad.size())));
		helper.assertTrue(seen.size() > 40 && doors > 600, "looked at " + seen.size() + " types with " + doors / 2 + " doors");
		helper.succeed();
	}

	/** Cities that stand already: the repair only takes away or moves doors, it never puts new furniture in. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void olderCitiesOnlyLoseWhatIsInTheWay(GameTestHelper helper) {
		CityPlan p = plan(1);
		int changed = 0;
		for (int cx = (p.cx - 160) >> 4; cx < (p.cx + 160) >> 4; cx++) {
			for (int cz = (p.cz - 160) >> 4; cz < (p.cz + 160) >> 4; cz++) {
				for (CityRenewal.Change c : CityRenewal.changes(p, new net.minecraft.world.level.ChunkPos(cx, cz), null, 0, CityLook.DOORS).cells()) {
					changed++;
					helper.assertTrue(c.now() == null || c.now().isAir() || c.now().getBlock() instanceof DoorBlock || c.was() != null && c.was().getBlock() instanceof DoorBlock,
							"puts " + c.now() + " where " + c.was() + " was");
				}
			}
		}
		helper.assertTrue(changed > 20 && changed < 4000, changed + " blocks change");
		helper.succeed();
	}
}
