package com.projecthero.mod.gametest;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import com.projecthero.mod.city.CityArea;
import com.projecthero.mod.city.CityBlocks;
import com.projecthero.mod.city.CityConfig;
import com.projecthero.mod.city.CityDamageTracker;
import com.projecthero.mod.city.CityLayout;
import com.projecthero.mod.city.CityLocator;
import com.projecthero.mod.city.CityRepair;
import com.projecthero.mod.city.CitySavedData;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 City v2: builders repair any damage, holes in the ground included. Each test builds a small City on 5 blocks of
 * earth, breaks it, and compares every block with how it was. One batch each: the City config and the job list are shared.
 */
public class CityRepairV01811GameTests implements FabricGameTest {
	/** The street's (or lawn's) surface; 1-3 is stone, 4-5 dirt. */
	private static final int TOP = 6;

	private static CityConfig config() {
		CityConfig cfg = CityConfig.fresh();
		cfg.repair.repairDelayTicks = 20;
		cfg.repair.workHoursOnly = false;
		cfg.repair.ticksPerBlock = 2;
		cfg.repair.reliefBuilders = false;
		return cfg;
	}

	private static void ground(GameTestHelper helper, Block surface) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				for (int y = 1; y <= TOP; y++) {
					helper.setBlock(new BlockPos(x, y, z), y < 4 ? Blocks.STONE : y < TOP ? Blocks.DIRT : surface);
				}
			}
		}
	}

	private static StructurePiece piece(GameTestHelper helper, String name, BlockPos corner, Vec3i size, StructureTemplatePool.Projection projection) {
		ServerLevel level = helper.getLevel();
		ResourceLocation id = ResourceLocation.fromNamespaceAndPath("projecthero", "gametest/" + name + "_" + UUID.randomUUID().toString().substring(0, 8));
		StructureTemplate template = level.getStructureManager().getOrCreate(id);
		BlockPos at = helper.absolutePos(corner);
		template.fillFromWorld(level, at, size, false, Blocks.STRUCTURE_VOID);
		SinglePoolElement element = StructurePoolElement.single(id.toString()).apply(projection);
		return new PoolElementStructurePiece(level.getStructureManager(), element, at, 0, Rotation.NONE,
				element.getBoundingBox(level.getStructureManager(), at, Rotation.NONE), LiquidSettings.IGNORE_WATERLOGGING);
	}

	private static StructurePiece street(GameTestHelper helper) {
		return piece(helper, "street/road", new BlockPos(0, TOP, 0), new Vec3i(8, 1, 8), StructureTemplatePool.Projection.RIGID);
	}

	private static Villager builder(GameTestHelper helper, BlockPos rel) {
		Villager v = EntityType.VILLAGER.create(helper.getLevel());
		v.moveTo(helper.absoluteVec(Vec3.atBottomCenterOf(rel)), 0f, 0f);
		v.setVillagerData(v.getVillagerData().setProfession(CityBlocks.REPAIR_WORKER).setLevel(1));
		v.setVillagerXp(1);
		helper.getLevel().addFreshEntity(v);
		v.refreshBrain(helper.getLevel());
		return v;
	}

	/** Everything in the plot as it is now. */
	private static Map<BlockPos, BlockState> snapshot(GameTestHelper helper) {
		Map<BlockPos, BlockState> out = new LinkedHashMap<>();
		for (BlockPos p : BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(7, 12, 7))) {
			out.put(p.immutable(), helper.getBlockState(p));
		}
		return out;
	}

	private static void hole(GameTestHelper helper, int x0, int y0, int z0, int x1, int y1, int z1, Block with) {
		for (BlockPos p : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
			helper.setBlock(p, with);
		}
	}

	/** One running test: a City, the config it replaced, and what the plot has to look like again. */
	private static final class Site {
		final GameTestHelper helper;
		final ServerLevel level;
		final CityConfig before = CityConfig.get();
		final CityArea city;
		final CitySavedData data;
		final Map<BlockPos, BlockState> whole;

		Site(GameTestHelper helper, StructurePiece... pieces) {
			this.helper = helper;
			this.level = helper.getLevel();
			CityConfig.setForTest(config());
			CityDamageTracker.flush(level);
			this.city = CityLocator.register(level, List.of(pieces));
			this.data = CitySavedData.get(level);
			this.whole = snapshot(helper);
			monsters().forEach(net.minecraft.world.entity.Entity::discard); // (left by another test: builders wait while one is near)
		}

		private List<net.minecraft.world.entity.monster.Monster> monsters() {
			return level.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, net.minecraft.world.phys.AABB.of(city.bounds()).inflate(24));
		}

		CitySavedData.CityRecord rec() {
			return data.city(city.id());
		}

		void damaged() {
			CityDamageTracker.flush(level);
			helper.assertTrue(rec().pendingBlocks() > 0, "the damage was noticed");
			// the order: no road over a hole, no wall before the road
			helper.onEachTick(() -> {
				CitySavedData.CityRecord rec = data.cityIfPresent(city.id());
				if (rec == null) {
					return;
				}
				int ground = rec.pending(CityLayout.Kind.GROUND), road = rec.pending(CityLayout.Kind.ROAD), house = rec.pending(CityLayout.Kind.BUILDING);
				helper.assertFalse(ground > 0 && road < maxRoad, "the road waits for the ground (" + ground + " ground left)");
				helper.assertFalse(ground + road > 0 && house < maxHouse, "the house waits for the ground and the road");
				maxRoad = Math.max(maxRoad, road);
				maxHouse = Math.max(maxHouse, house);
			});
		}

		int maxRoad;
		int maxHouse;
		/** Any earth or stone will do under the surface (lava and water make stone, and stone that is buried stays). */
		boolean anyEarth;

		void assertWhole() {
			for (Map.Entry<BlockPos, BlockState> e : whole.entrySet()) {
				BlockState now = helper.getBlockState(e.getKey());
				helper.assertTrue(now.is(e.getValue().getBlock()) || anyEarth && CityDamageTracker.isGround(e.getValue()) && CityDamageTracker.isGround(now), e.getKey() + " should be " + e.getValue() + " again but is " + now + " ("
						+ rec().pendingBlocks() + " queued, " + CityRepair.jobs(level, city.id()).size() + " at work, builders " + CityRepair.workers(level, city).stream().map(Villager::blockPosition).toList()
						+ ", monsters " + monsters() + ")");
			}
			helper.assertTrue(CityRepair.jobs(level, city.id()).isEmpty(), "the builders are done");
		}

		void close() {
			CityRepair.workers(level, city).forEach(Villager::discard); // (a later test nearby counts the villagers without a bed)
			CityLocator.unregister(level, city);
			data.forget(city.id());
			CityConfig.setForTest(before);
		}
	}

	private static void untilWhole(Site site, Consumer<Site> also) {
		site.helper.succeedWhen(() -> {
			site.assertWhole();
			also.accept(site);
			site.close();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, batch = "city_v2_crater", timeoutTicks = 2400)
	public void craterUnderARoadIsFilledFromTheBottom(GameTestHelper helper) {
		ground(helper, Blocks.GRAY_CONCRETE);
		Site site = new Site(helper, street(helper));
		hole(helper, 2, 1, 2, 5, TOP, 5, Blocks.AIR);
		site.damaged();
		helper.assertTrue(site.rec().pending(CityLayout.Kind.GROUND) == 80 && site.rec().pending(CityLayout.Kind.ROAD) == 16,
				"80 ground and 16 road blocks are missing");
		builder(helper, new BlockPos(0, TOP + 1, 0));
		builder(helper, new BlockPos(7, TOP + 1, 7));
		int[] last = new int[2];
		helper.onEachTick(() -> {
			if (CityRepair.jobs(site.level, site.city.id()).isEmpty()) {
				return;
			}
			for (CityRepair.Team t : CityRepair.stats(site.level, site.city).teams()) {
				last[0] = Math.max(last[0], t.percent());
				last[1] |= 1 << t.step().ordinal();
			}
		});
		untilWhole(site, s -> {
			helper.assertTrue(last[0] >= 80 && last[1] == 7, "the team went through hole, ground and street and its percentage rose (" + last[0] + "%, steps " + last[1] + ")");
			helper.assertTrue(s.rec().repairsFinished == 1 && s.rec().blocksRebuilt == 96, "one repair of 96 blocks is on the books ("
					+ s.rec().repairsFinished + ", " + s.rec().blocksRebuilt + ")");
			helper.assertTrue(CityRepair.suppressDrop(s.level, helper.absolutePos(new BlockPos(3, 2, 3))), "refilled ground drops nothing for a day");
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, batch = "city_v2_house", timeoutTicks = 3000)
	public void holeUnderAHouseIsFilledBeforeTheHouse(GameTestHelper helper) {
		ground(helper, Blocks.GRASS_BLOCK);
		for (int y = TOP + 1; y <= TOP + 4; y++) {
			for (int x = 2; x <= 6; x++) {
				for (int z = 2; z <= 6; z++) {
					if (y == TOP + 4 || x == 2 || x == 6 || z == 2 || z == 6) {
						helper.setBlock(new BlockPos(x, y, z), Blocks.BRICKS);
					}
				}
			}
		}
		hole(helper, 4, TOP + 1, 2, 4, TOP + 2, 2, Blocks.AIR); // the doorway
		Site site = new Site(helper, piece(helper, "building/house", new BlockPos(0, TOP + 1, 0), new Vec3i(8, 4, 8), StructureTemplatePool.Projection.RIGID));
		hole(helper, 1, 3, 4, 4, TOP + 4, 7, Blocks.AIR);
		site.damaged();
		builder(helper, new BlockPos(0, TOP + 1, 0));
		untilWhole(site, s -> {
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, batch = "city_v2_liquid", timeoutTicks = 3000)
	public void holeFullOfWaterAndLavaIsFilled(GameTestHelper helper) {
		ground(helper, Blocks.GRAY_CONCRETE);
		Site site = new Site(helper, street(helper));
		site.anyEarth = true;
		hole(helper, 2, 2, 2, 5, TOP, 5, Blocks.AIR);
		hole(helper, 2, 2, 2, 5, 3, 3, Blocks.WATER);
		hole(helper, 5, 5, 5, 5, 5, 5, Blocks.LAVA);
		site.damaged();
		builder(helper, new BlockPos(0, TOP + 1, 0));
		untilWhole(site, s -> {
			for (BlockPos p : s.whole.keySet()) {
				helper.assertFalse(helper.getBlockState(p).getBlock() instanceof LiquidBlock, "no liquid left at " + p);
			}
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, batch = "city_v2_hill", timeoutTicks = 2400)
	public void hillsideComesBackAsAHillside(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				int top = 2 + x * 2 / 3;
				for (int y = 1; y <= top; y++) {
					helper.setBlock(new BlockPos(x, y, z), y == top ? Blocks.GRASS_BLOCK : Blocks.DIRT);
				}
			}
		}
		hole(helper, 7, 2, 7, 7, 3, 7, Blocks.AIR); // a natural hollow in the slope
		// (the piece only says where the City is: a lamp post in the corner)
		helper.setBlock(new BlockPos(0, 3, 0), Blocks.OAK_FENCE);
		Site site = new Site(helper, piece(helper, "building/lamp", new BlockPos(0, 3, 0), new Vec3i(8, 1, 8), StructureTemplatePool.Projection.RIGID));
		hole(helper, 3, 1, 2, 6, 8, 5, Blocks.AIR);
		site.damaged();
		builder(helper, new BlockPos(1, 3, 1));
		untilWhole(site, s -> {
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, batch = "city_v2_killed", timeoutTicks = 3000)
	public void aKilledBuilderIsReplaced(GameTestHelper helper) {
		ground(helper, Blocks.GRAY_CONCRETE);
		Site site = new Site(helper, street(helper));
		hole(helper, 2, 1, 2, 5, TOP, 5, Blocks.AIR);
		site.damaged();
		Villager first = builder(helper, new BlockPos(0, TOP + 1, 0));
		boolean[] killed = {false};
		helper.onEachTick(() -> {
			CityRepair.Job job = CityRepair.job(site.level, site.city.id());
			if (!killed[0] && job != null && job.placed() >= 20) {
				killed[0] = true;
				first.kill();
				builder(helper, new BlockPos(7, TOP + 1, 7));
			}
		});
		untilWhole(site, s -> helper.assertTrue(killed[0], "the first builder died halfway"));
	}

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, batch = "city_v2_reload", timeoutTicks = 3000)
	public void aRepairGoesOnAfterARestart(GameTestHelper helper) {
		ground(helper, Blocks.GRAY_CONCRETE);
		Site site = new Site(helper, street(helper));
		hole(helper, 2, 1, 2, 5, TOP, 5, Blocks.AIR);
		site.damaged();
		Villager v = builder(helper, new BlockPos(0, TOP + 1, 0));
		boolean[] reloaded = {false};
		helper.onEachTick(() -> {
			CityRepair.Job job = CityRepair.job(site.level, site.city.id());
			if (!reloaded[0] && job != null && job.placed() >= 20) {
				reloaded[0] = true;
				int left = site.rec().pendingBlocks();
				site.data.reloadForTest(site.city.id(), site.level.registryAccess());
				CityRepair.clearSessionState(); // the running job is gone, as after a restart
				v.setNoAi(false);
				helper.assertTrue(site.rec().pendingBlocks() == left && left > 0, "all " + left + " spots were saved, found " + site.rec().pendingBlocks());
				helper.assertTrue(site.rec().blocksRebuilt >= 20, "and the counts");
			}
		});
		untilWhole(site, s -> helper.assertTrue(reloaded[0], "the restart came halfway"));
	}

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, batch = "city_v2_players", timeoutTicks = 2400)
	public void whatAPlayerDugOrBuiltIsLeftAlone(GameTestHelper helper) {
		ground(helper, Blocks.GRASS_BLOCK);
		for (int x = 0; x < 4; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(new BlockPos(x, TOP, z), Blocks.GRAY_CONCRETE);
			}
		}
		Site site = new Site(helper, piece(helper, "street/road", new BlockPos(0, TOP, 0), new Vec3i(4, 1, 8), StructureTemplatePool.Projection.RIGID),
				piece(helper, "building/marker", new BlockPos(0, TOP + 5, 0), new Vec3i(8, 1, 8), StructureTemplatePool.Projection.RIGID));
		// a pit dug by hand in the grass, from the top down
		CityDamageTracker.playerDigging(true);
		for (int y = TOP; y >= 3; y--) {
			helper.setBlock(new BlockPos(6, y, 6), Blocks.AIR);
			helper.setBlock(new BlockPos(1, y, 6), Blocks.AIR); // and one straight down through the street
		}
		CityDamageTracker.playerDigging(false);
		// a blast in the street; a player puts a small bunker in the crater
		hole(helper, 0, 4, 0, 3, TOP, 3, Blocks.AIR);
		CityDamageTracker.flush(site.level);
		CityDamageTracker.playerPlacing(true);
		for (int x = 0; x < 3; x++) {
			helper.setBlock(new BlockPos(x, 4, 0), Blocks.OAK_PLANKS);
		}
		CityDamageTracker.playerPlacing(false);
		CityDamageTracker.flush(site.level);
		helper.assertTrue(site.data.isByHand(site.city.id(), helper.absolutePos(new BlockPos(6, 4, 6))), "the pit in the grass is the player's");
		helper.assertTrue(site.data.isQueued(site.city.id(), helper.absolutePos(new BlockPos(1, 3, 6))), "a hole down through the street is damage");
		builder(helper, new BlockPos(3, TOP + 1, 5));
		helper.runAfterDelay(100, () -> helper.succeedWhen(() -> {
			for (int y = 3; y <= TOP; y++) {
				helper.assertBlockPresent(site.whole.get(new BlockPos(1, y, 6)).getBlock(), new BlockPos(1, y, 6));
				helper.assertBlockPresent(Blocks.AIR, new BlockPos(6, y, 6));
			}
			for (int x = 0; x < 3; x++) {
				helper.assertBlockPresent(Blocks.OAK_PLANKS, new BlockPos(x, 4, 0));
			}
			helper.assertTrue(site.rec().pendingBlocks() == 0, "nothing is waiting any more (" + site.rec().pendingBlocks() + ")");
			site.close();
		}));
	}

	/** User: "a stuck builder gets a mark, a teammate takes over the spot, and the stuck one is put back on the street". */
	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, batch = "city_v2_stuck", timeoutTicks = 3000)
	public void aTeammateTakesOverFromAStuckBuilder(GameTestHelper helper) {
		ground(helper, Blocks.GRAY_CONCRETE);
		Site site = new Site(helper, street(helper));
		hole(helper, 2, 1, 2, 5, TOP, 5, Blocks.AIR);
		site.damaged();
		Villager first = builder(helper, new BlockPos(0, TOP + 1, 0));
		builder(helper, new BlockPos(7, TOP + 1, 7));
		int[] at = {-1};
		long[] next = {0};
		helper.onEachTick(() -> {
			CityRepair.Job job = CityRepair.jobs(site.level, site.city.id()).stream().filter(j -> first.getUUID().equals(j.worker())).findFirst().orElse(null);
			if (at[0] < 0 && job != null && job.placed() >= 6 && job.target() != null && helper.getTick() >= next[0]) {
				BlockPos spot = job.target();
				if (!CityRepair.stuckForTest(site.level, first)) {
					next[0] = helper.getTick() + 100; // the other one is on a scaffold or stuck itself just now
					return;
				}
				helper.assertTrue(job.target() == null, "it lets go of its spot");
				at[0] = (int) helper.getTick();
				CityRepair.moveForTest(first, Vec3.atBottomCenterOf(spot)); // (as if it had fallen in)
			}
			if (at[0] >= 0 && helper.getTick() == at[0] + 70) {
				helper.assertTrue(first.blockPosition().getY() == helper.absolutePos(new BlockPos(0, TOP + 1, 0)).getY(), "it stands on the street again");
				helper.assertFalse(first.isNoAi(), "and can walk");
			}
		});
		untilWhole(site, s -> helper.assertTrue(at[0] >= 0 && helper.getTick() > at[0] + 75, "a teammate took over from a stuck builder"));
	}

	/** Scaffolding never stays: a builder killed on top of it, then a restart in the middle of the next climb. */
	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, batch = "city_v2_scaffold", timeoutTicks = 3000)
	public void noScaffoldingStaysBehind(GameTestHelper helper) {
		ground(helper, Blocks.GRAY_CONCRETE);
		for (int y = TOP + 1; y <= TOP + 9; y++) {
			helper.setBlock(new BlockPos(4, y, 6), Blocks.STONE_BRICKS);
		}
		Site site = new Site(helper, street(helper), piece(helper, "building/pillar", new BlockPos(4, TOP + 1, 6), new Vec3i(1, 9, 1), StructureTemplatePool.Projection.RIGID));
		BlockPos top = new BlockPos(4, TOP + 9, 6);
		helper.setBlock(top, Blocks.AIR);
		CityDamageTracker.flush(site.level);
		Villager[] v = {builder(helper, new BlockPos(1, TOP + 1, 1))};
		int[] step = {0};
		helper.onEachTick(() -> {
			CityRepair.Job job = CityRepair.job(site.level, site.city.id());
			if (job == null || job.scaffoldsPlaced() == 0 || job.target() == null) {
				return;
			}
			if (step[0] == 0) {
				step[0] = 1;
				v[0].kill();
				v[0] = builder(helper, new BlockPos(6, TOP + 1, 1));
			} else if (step[0] == 1 && job.worker().equals(v[0].getUUID())) {
				step[0] = 2;
				site.data.reloadForTest(site.city.id(), site.level.registryAccess());
				CityRepair.clearSessionState();
				v[0].setNoAi(false);
			}
		});
		untilWhole(site, s -> {
			helper.assertBlockPresent(Blocks.STONE_BRICKS, top);
			helper.assertTrue(step[0] == 2, "one was killed on its scaffold, one lost its job on it (" + step[0] + ")");
			helper.assertTrue(s.data.scaffolds().isEmpty(), "no scaffolding is on the books");
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, batch = "city_v2_old_hole", timeoutTicks = 2400)
	public void aHoleFromBeforeIsFoundInABentStreet(GameTestHelper helper) {
		ground(helper, Blocks.GRAY_CONCRETE);
		Site site = new Site(helper, piece(helper, "street/lane", new BlockPos(0, TOP, 0), new Vec3i(8, 1, 8), StructureTemplatePool.Projection.TERRAIN_MATCHING));
		CityDamageTracker.suppressed(() -> hole(helper, 3, 2, 3, 5, TOP, 5, Blocks.AIR)); // nobody saw this happen
		BlockPos a = helper.absolutePos(BlockPos.ZERO), b = helper.absolutePos(new BlockPos(7, 0, 7));
		int found = 0;
		for (int cx = Math.min(a.getX(), b.getX()) >> 4; cx <= Math.max(a.getX(), b.getX()) >> 4; cx++) {
			for (int cz = Math.min(a.getZ(), b.getZ()) >> 4; cz <= Math.max(a.getZ(), b.getZ()) >> 4; cz++) {
				site.level.getChunk(cx - 1, cz - 1);
				site.level.getChunk(cx + 1, cz + 1);
				site.level.getChunk(cx - 1, cz + 1);
				site.level.getChunk(cx + 1, cz - 1);
				found += CityDamageTracker.sweepChunk(site.level, site.city, new ChunkPos(cx, cz), site.data, site.level.getGameTime());
			}
		}
		helper.assertTrue(site.rec().pending(CityLayout.Kind.ROAD) == 9 && site.rec().pending(CityLayout.Kind.GROUND) == 36,
				"the sweep finds 9 road and 36 ground blocks missing (found " + found + ": " + site.rec().pending(CityLayout.Kind.ROAD) + " road, "
						+ site.rec().pending(CityLayout.Kind.GROUND) + " ground)");
		builder(helper, new BlockPos(0, TOP + 1, 0));
		helper.succeedWhen(() -> {
			for (BlockPos p : BlockPos.betweenClosed(3, 2, 3, 5, TOP, 5)) {
				helper.assertTrue(p.getY() == TOP ? helper.getBlockState(p).is(Blocks.GRAY_CONCRETE) : CityDamageTracker.isGround(helper.getBlockState(p)),
						"filled at " + p);
			}
			helper.assertTrue(CityRepair.jobs(site.level, site.city.id()).isEmpty(), "the builders are done");
			site.close();
		});
	}
}
