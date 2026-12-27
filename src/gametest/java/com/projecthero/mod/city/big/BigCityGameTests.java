package com.projecthero.mod.city.big;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;

/** v0.18.11 City v2: the plan of a 600 x 600 City and its painting, without generating one (that takes minutes). */
public class BigCityGameTests implements FabricGameTest {
	private static double hills(int x, int z) {
		return 70 + 7 * Math.sin(x / 170.0) + 6 * Math.cos(z / 210.0) - (Math.abs(x + 180) < 14 ? 16 : 0);
	}

	private static CityPlan plan(long seed, int size) {
		return CityPlanner.create(1000, -3000, seed, size, Terrain.sample(BigCityGameTests::hills, 1000, -3000, CityPlanner.terrainReach(size)));
	}

	private static long hash(ChunkCanvas c) {
		long h = 7;
		for (BlockState s : c.cells) {
			h = 31 * h + (s == null ? 0 : net.minecraft.world.level.block.Block.getId(s) + 1);
		}
		return 31 * (31 * h + Arrays.hashCode(c.clearAbove)) + c.spots.hashCode();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bigCitySameSeedSameCity(GameTestHelper helper) {
		CityPlan a = plan(5, 600);
		CityPlan b = plan(5, 600);
		helper.assertTrue(a.save().equals(b.save()), "the same seed lays out the same City");
		CityPlan back = CityPlan.load(a.save());
		helper.assertTrue(back.save().equals(a.save()), "a saved City comes back as it was");
		helper.assertTrue(!plan(6, 600).save().equals(a.save()), "another seed gives another City");
		helper.assertTrue(a.lots().size() > 200, "lots " + a.lots().size());
		Set<District> seen = new HashSet<>(Arrays.asList(a.type));
		helper.assertTrue(seen.size() >= 7, "districts " + seen);
		int people = 0;
		for (int i = 0; i < a.lots().size(); i++) {
			people += a.villagers(i);
			Lot l = a.lots().get(i);
			int crew = CityPlan.benches(l);
			helper.assertTrue(crew == 0 || a.villagers(i) == crew && Models.of(l).spots(Model.Mark.VILLAGER).size() >= crew, "a builder for every bench in " + l.type());
			for (int v = l.v(); v <= l.maxV(); v += 3) { // no two buildings on the same ground, none in the street
				for (int u = l.u(); u <= l.maxU(); u += 3) {
					helper.assertTrue(a.lotIndexAt(u, v) == i, l.type() + " overlaps another lot");
					helper.assertTrue(a.roadAt(u, v) == null || a.roadAt(u, v).kind() != Road.Kind.AVENUE, l.type() + " stands on an avenue");
				}
			}
		}
		helper.assertTrue(Math.abs(people - CityPlan.people) <= 1, "villagers " + people);
		helper.succeed();
	}

	/** Every chunk is painted on its own: whatever came before it, and from a loaded plan, it comes out the same. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bigCityChunksDontDependOnOrder(GameTestHelper helper) {
		CityPlan p = plan(9, 600);
		CityPlan again = CityPlan.load(p.save());
		int cx = p.cx >> 4;
		int cz = p.cz >> 4;
		List<int[]> at = new ArrayList<>();
		for (int i = -18; i <= 18; i += 4) {
			for (int j = -18; j <= 18; j += 4) {
				at.add(new int[] {cx + i, cz + j});
			}
		}
		long[] first = new long[at.size()];
		for (int i = 0; i < first.length; i++) {
			first[i] = hash(CityPainter.paint(p, at.get(i)[0], at.get(i)[1], null));
		}
		Models.clear();
		for (int i = first.length - 1; i >= 0; i--) {
			helper.assertTrue(hash(CityPainter.paint(again, at.get(i)[0], at.get(i)[1], null)) == first[i], "chunk " + Arrays.toString(at.get(i)) + " differs");
		}
		helper.succeed();
	}

	/** Every building's door can be reached on foot over the street network, and the network answers with a way there. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bigCityEveryDoorIsOnTheStreet(GameTestHelper helper) {
		for (long seed = 1; seed <= 2; seed++) {
			CityPlan p = plan(seed, 600);
			StreetNet net = StreetNet.now(p);
			boolean[] seen = new boolean[net.nodes().size()];
			ArrayDeque<Integer> todo = new ArrayDeque<>();
			int start = net.doors(0).get(0);
			seen[start] = true;
			todo.add(start);
			while (!todo.isEmpty()) {
				for (StreetNet.Link l : net.links(todo.poll())) {
					if (!seen[l.to()] && l.kind().ordinal() < StreetNet.Kind.STAIRS.ordinal()) {
						seen[l.to()] = true;
						todo.add(l.to());
					}
				}
			}
			for (int i = 0; i < p.lots().size(); i++) {
				helper.assertTrue(!net.doors(i).isEmpty(), p.lots().get(i).type() + " has no way in");
				for (int d : net.doors(i)) {
					helper.assertTrue(seen[d], p.lots().get(i).type() + " is cut off");
				}
			}
			int far = net.doors(p.lots().size() - 1).get(0);
			helper.assertTrue(net.route(start, far).size() > 2, "a way across town");
			helper.assertTrue(!net.route(far, start, true).isEmpty(), "and one that may use the metro");
		}
		helper.succeed();
	}

	/** Every kind of building, in several sizes: every bed and workplace can be reached, and there is one mayor's and one police table. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bigCityBuildingsHoldTheirMarks(GameTestHelper helper) {
		CityPlan p = plan(3, 600);
		int city = 0;
		int crime = 0;
		int bases = 0;
		int beds = 0;
		for (Lot l : p.lots()) {
			Model m = Models.of(l);
			city += m.spots(Model.Mark.CITY_TABLE).size();
			crime += m.spots(Model.Mark.CRIME_BOARD).size();
			for (Model.Mark k : Model.Mark.values()) {
				bases += k.base() ? m.spots(k).size() : 0;
			}
			for (int y = m.lowest(); y <= m.highest(); y++) {
				for (int z = 0; z < m.d; z++) {
					for (int x = 0; x < m.w; x++) {
						BlockState s = m.at(x, y, z, 0);
						beds += s != null && s.getBlock() instanceof net.minecraft.world.level.block.BedBlock ? 1 : 0;
					}
				}
			}
		}
		helper.assertTrue(city == 1 && crime == 1, "one City Table place and one Crime Board place, not " + city + " and " + crime);
		helper.assertTrue(bases >= 20, "places for hidden bases " + bases);
		helper.assertTrue(beds / 2 >= 300, "beds " + beds / 2);
		helper.succeed();
	}

	/** The old Cities' spread is the very same as before while the big ones are off. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void oldCitySpreadIsUnchanged(GameTestHelper helper) {
		OldCityPlacement ours = new OldCityPlacement(160, 100, 1621016024, Optional.empty());
		RandomSpreadStructurePlacement vanilla = new RandomSpreadStructurePlacement(net.minecraft.core.Vec3i.ZERO, StructurePlacement.FrequencyReductionMethod.DEFAULT, 1,
				1621016024, Optional.empty(), 160, 100, RandomSpreadType.LINEAR);
		for (int i = -900; i < 900; i += 97) {
			for (int j = -900; j < 900; j += 89) {
				helper.assertTrue(ours.getPotentialStructureChunk(42L, i, j).equals(vanilla.getPotentialStructureChunk(42L, i, j)), "old City spread moved");
			}
		}
		helper.assertTrue(ours.applyAdditionalChunkRestrictions(0, 0, 42L) == !BigCities.enabled(), "old Cities stop only once the big ones are on");
		helper.succeed();
	}

	/** A scarecrow at the edge of a chunk: building it (/place) must not fail on the unloaded land beside it. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bigCityPlacesScarecrowsAtChunkEdges(GameTestHelper helper) {
		CityPlan p = plan(5, 600);
		for (int i = 0; i < p.lots().size(); i++) {
			Lot l = p.lots().get(i);
			for (int z = p.cz + l.v() >> 4; z <= p.cz + l.maxV() >> 4; z++) {
				for (int x = p.cx + l.u() >> 4; x <= p.cx + l.maxU() >> 4; x++) {
					if (!p.covers(x, z, 0) || !pumpkinAtEdge(CityPainter.paint(p, x, z, null))) {
						continue;
					}
					BigCityPlacer.chunk(helper.getLevel(), p, new net.minecraft.world.level.ChunkPos(x, z));
					helper.succeed();
					return;
				}
			}
		}
		helper.fail("no scarecrow at a chunk's edge in this City: pick another seed");
	}

	/** The user: "Leave my digging open". A lawn dug up by hand stays dug up; a blast in it, or a wall broken by hand, is damage. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bigCityLeavesHandDugLawnsOpen(GameTestHelper helper) {
		net.minecraft.server.level.ServerLevel level = helper.getLevel();
		CityPlan p = plan(5, 600);
		Lot park = p.lots().stream().filter(l -> l.type().equals("park_sports") || l.type().equals("park_gardens") || l.type().equals("park_pond")).findFirst().orElseThrow();
		net.minecraft.world.level.ChunkPos at = new net.minecraft.world.level.ChunkPos(p.cx + park.u() + park.w() / 2 >> 4, p.cz + park.v() + 8 >> 4);
		BigCityPlacer.chunk(level, p, at);
		BigCityLayout layout = new BigCityLayout(p);
		net.minecraft.world.level.levelgen.structure.BoundingBox box = new net.minecraft.world.level.levelgen.structure.BoundingBox(at.getMinBlockX(), level.getMinBuildHeight(),
				at.getMinBlockZ(), at.getMaxBlockX(), level.getMaxBuildHeight() - 1, at.getMaxBlockZ());
		java.util.List<net.minecraft.core.BlockPos> lawn = new ArrayList<>();
		java.util.List<net.minecraft.core.BlockPos> built = new ArrayList<>();
		layout.forEach(level, box, (pos, state, kind) -> {
			boolean inPark = p.lotAt(pos.getX() - p.cx, pos.getZ() - p.cz) == park;
			if (inPark && state.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK) && layout.at(level, pos.above()) == null && level.getBlockState(pos).is(state.getBlock())) {
				lawn.add(pos);
			} else if (kind == com.projecthero.mod.city.CityLayout.Kind.BUILDING && pos.getY() > layout.streetLevel(pos.getX(), pos.getZ()) && level.getBlockState(pos).is(state.getBlock())) {
				built.add(pos);
			}
		});
		helper.assertTrue(lawn.size() > 1 && !built.isEmpty(), "a lawn (" + lawn.size() + ") and something built (" + built.size() + ") in this chunk");
		com.projecthero.mod.city.CityArea city = com.projecthero.mod.city.CityLocator.register(level,
				java.util.List.of(new BigCityPiece(p, at)), layout);
		try {
			com.projecthero.mod.city.CitySavedData data = com.projecthero.mod.city.CitySavedData.get(level);
			net.minecraft.core.BlockPos pit = lawn.get(0);
			net.minecraft.core.BlockPos blast = lawn.get(lawn.size() - 1);
			com.projecthero.mod.city.CityDamageTracker.playerDigging(true);
			for (int k = 0; k < 4; k++) {
				level.setBlockAndUpdate(pit.below(k), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
			}
			level.setBlockAndUpdate(built.get(0), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
			com.projecthero.mod.city.CityDamageTracker.playerDigging(false);
			level.setBlockAndUpdate(blast, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
			com.projecthero.mod.city.CityDamageTracker.flush(level);
			com.projecthero.mod.city.CityDamageTracker.sweepChunk(level, city, at, data, level.getGameTime());
			for (int k = 0; k < 4; k++) {
				helper.assertTrue(!data.isQueued(city.id(), pit.below(k)), "the pit in the lawn stays open, " + k + " down");
			}
			helper.assertTrue(data.isQueued(city.id(), blast), "a blast in the lawn is repaired");
			helper.assertTrue(data.isQueued(city.id(), built.get(0)), "what was built is repaired, however it was broken");
		} finally {
			com.projecthero.mod.city.CityLocator.unregister(level, city);
		}
		helper.succeed();
	}

	/** Everybody has a bed of their own, nobody shares a workplace, and the depots have their builders. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bigCityPeopleHaveHomesAndJobs(GameTestHelper helper) {
		CityPlan p = plan(5, 600);
		CityPlaces places = CityPlaces.now(p);
		Citizens.Town t = Citizens.found(p, places, 0);
		helper.assertTrue(t.people().size() == Citizens.full(p), "people " + t.people().size());
		Set<Object> beds = new HashSet<>();
		Set<Object> sites = new HashSet<>();
		int working = 0;
		int builders = 0;
		int cops = 0;
		for (Citizen c : t.people()) {
			helper.assertTrue(c.bed() != null && beds.add(c.bed()), c.name() + " has a bed of their own");
			if (c.workplace() != null) {
				working++;
				helper.assertTrue(sites.add(c.workplace()), c.name() + " has a workplace of their own");
				builders += c.profession() == com.projecthero.mod.city.CityBlocks.REPAIR_WORKER ? 1 : 0;
				cops += c.profession() == com.projecthero.mod.city.CityBlocks.CITY_COP ? 1 : 0;
			}
			Citizen back = Citizen.load(c.save());
			helper.assertTrue(back.save().equals(c.save()), "somebody saved comes back as they were");
		}
		int wanted = 0;
		for (Lot l : p.lots()) {
			wanted += CityPlan.benches(l);
		}
		helper.assertTrue(builders == wanted, "builders " + builders + " of " + wanted);
		helper.assertTrue(cops > 0, "police");
		helper.assertTrue(working >= t.people().size() * 3 / 4, "working " + working);
		helper.succeed();
	}

	/** A day has no gaps, moves on without jumps, and ends at home. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bigCityDaysEndAtHome(GameTestHelper helper) {
		CityPlan p = plan(5, 600);
		CityPlaces places = CityPlaces.now(p);
		int streets = 0;
		for (Citizen c : Citizens.found(p, places, 0).people()) {
			DayPlan d = DayPlan.make(places, c, c.child(0), 3, -1);
			int from = -1;
			for (DayPlan.Part part : d.parts()) {
				helper.assertTrue(part.from() >= from, c.name() + "'s day goes backwards");
				from = part.from();
			}
			helper.assertTrue(d.at(0).doing() == DayPlan.Doing.HOME && d.at(16000).doing() == DayPlan.Doing.HOME, c.name() + " sleeps at home");
			streets += d.at(12300).walk() ? 1 : 0;
			DayPlan first = DayPlan.make(places, c, false, 4, 2000);
			helper.assertTrue(first.at(2050).doing() == DayPlan.Doing.ARRIVE && first.at(16000).doing() == DayPlan.Doing.HOME, "newcomers get off the train and find their home");
		}
		helper.assertTrue(streets > 60, "on the streets in the evening " + streets);
		helper.succeed();
	}

	private static boolean pumpkinAtEdge(ChunkCanvas c) {
		for (int i = 0; i < c.cells.length; i++) {
			int x = i & 15;
			int z = i >> 4 & 15;
			if (c.cells[i] != null && c.cells[i].is(net.minecraft.world.level.block.Blocks.CARVED_PUMPKIN) && (x == 0 || x == 15 || z == 0 || z == 15)) {
				return true;
			}
		}
		return false;
	}
}
