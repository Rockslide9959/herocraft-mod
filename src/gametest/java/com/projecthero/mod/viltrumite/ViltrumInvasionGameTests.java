package com.projecthero.mod.viltrumite;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;

/**
 * v0.18.7: the Viltrumite invasion. The world-wide state ({@link ViltrumState}) is shared by the whole test server, so every test
 * that touches it runs in its own batch and puts it back ({@link ViltrumInvasion#end} / {@link ViltrumScout#reset}). Nothing waits
 * for the real day timers: each test drives one rule and checks its step size.
 * Lives in the feature's package so it can drive the package-private scout and duel steps.
 */
public class ViltrumInvasionGameTests implements FabricGameTest {

	private static void clean(ServerLevel level) {
		ViltrumInvasion.end(level);
		ViltrumScout.reset(level);
		ViltrumState st = ViltrumState.get(level);
		st.outposts.removeIf(o -> o.placed.isEmpty());
	}

	// ---------------------------------------------------------------- the trigger

	@GameTest(template = EMPTY_STRUCTURE, batch = "viltrum_trigger")
	public void secondDistinctPlanetInformsViltrum(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		UUID u = UUID.randomUUID();
		ViltrumState st = ViltrumState.get(level);
		try {
			ViltrumClears.record(level.getServer(), u, ViltrumClears.Planet.MOON);
			helper.assertTrue(ViltrumClears.count(level.getServer(), u) == 1 && !ViltrumClears.informed(level.getServer(), u), "one planet: silent");
			Set<UUID> again = ViltrumClears.record(level.getServer(), u, ViltrumClears.Planet.MOON);
			helper.assertTrue(again.isEmpty() && ViltrumClears.count(level.getServer(), u) == 1, "the same planet twice is still one");
			Set<UUID> told = ViltrumClears.record(level.getServer(), u, ViltrumClears.Planet.MARS);
			helper.assertTrue(told.contains(u) && ViltrumClears.informed(level.getServer(), u), "the second planet informs Viltrum");
			helper.assertTrue(st.scout == ViltrumState.Scout.NONE && !st.stage.running(), "informed is silent: nothing happens yet");
			Set<UUID> third = ViltrumClears.record(level.getServer(), u, ViltrumClears.Planet.BELT);
			helper.assertTrue(third.isEmpty(), "a third planet does not inform again");
		} finally {
			st.planets.remove(u);
			st.informed.remove(u);
			st.setDirty();
		}
		helper.succeed();
	}

	// ---------------------------------------------------------------- the scout

	@GameTest(template = EMPTY_STRUCTURE, batch = "viltrum_scout_escape", timeoutTicks = 200)
	public void scoutOutOfTimeStartsTheInvasion(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		clean(level);
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(4, 2, 4)));
		ViltrumScout.sendNow(p);
		ViltrumState st = ViltrumState.get(level);
		helper.assertTrue(st.scout == ViltrumState.Scout.INCOMING, "sendNow queues a scout");
		ViltrumScout.arrive(level, st, List.of(p));
		helper.assertTrue(st.scout == ViltrumState.Scout.FIGHT && st.scoutId != null, "the scout arrived and the fight is on");
		long deadline = st.scoutAt - level.getGameTime();
		helper.assertTrue(deadline == ViltrumScenes.END + ViltrumScout.FIGHT_TICKS, "3:00 after the cutscene, got " + deadline);
		st.scoutAt = level.getGameTime() - 1; // skip to the end of the timer
		helper.succeedWhen(() -> {
			helper.assertTrue(st.stage == ViltrumState.Stage.ACTIVE, "out of time: the invasion has begun");
			helper.assertTrue(st.scout == ViltrumState.Scout.NONE, "the scout fight is over");
			helper.assertTrue(Math.abs(st.pressure - ViltrumInvasion.START_PRESSURE) < 0.5, "starts at the start pressure, got " + st.pressure);
			clean(level);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "viltrum_scout_beaten")
	public void beatingTheScoutDelaysTheNextOneAWeek(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		clean(level);
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		ViltrumScout.sendNow(p);
		ViltrumState st = ViltrumState.get(level);
		ViltrumScout.arrive(level, st, List.of(p));
		Entity e = level.getEntity(st.scoutId);
		helper.assertTrue(e instanceof ViltrumiteBossEntity, "the scout is a boss entity");
		int beaten = st.scoutsBeaten;
		long now = level.getGameTime();
		ViltrumScout.onScoutDied(level, (ViltrumiteBossEntity) e);
		helper.assertTrue(st.scout == ViltrumState.Scout.NONE && !st.stage.running(), "no invasion when he dies");
		helper.assertTrue(st.scoutsBeaten - beaten == 1, "one more scout beaten");
		helper.assertTrue(st.nextScoutAt - now == ViltrumScout.NEXT_SCOUT_TICKS, "the next scout is 7 days away");
		e.discard();
		clean(level);
		helper.succeed();
	}

	// ---------------------------------------------------------------- outposts

	@GameTest(template = EMPTY_STRUCTURE)
	public void outpostsNeverReplacePlayerBlocks(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ViltrumState.Outpost o = new ViltrumState.Outpost();
		o.id = UUID.randomUUID();
		o.core = helper.absolutePos(new BlockPos(4, 2, 4));
		o.fortified = false;
		List<ViltrumOutposts.Planned> plan = ViltrumOutposts.plan(o.core, false);
		List<BlockPos> mine = new ArrayList<>();
		for (ViltrumOutposts.Planned pl : plan) {
			if (!pl.pos().equals(o.core) && mine.size() < 3 && Math.abs(pl.pos().getX() - o.core.getX()) <= 2
					&& Math.abs(pl.pos().getZ() - o.core.getZ()) <= 2) {
				mine.add(pl.pos());
			}
		}
		level.setBlockAndUpdate(mine.get(0), Blocks.STONE_BRICKS.defaultBlockState());
		level.setBlockAndUpdate(mine.get(1), Blocks.OAK_PLANKS.defaultBlockState());
		level.setBlockAndUpdate(mine.get(2), Blocks.CHEST.defaultBlockState());
		for (int i = 0; i < 20 && !ViltrumOutposts.built(o); i++) {
			ViltrumOutposts.buildSome(level, o, 1000);
		}
		helper.assertTrue(ViltrumOutposts.built(o), "the whole plan was walked");
		helper.assertTrue(level.getBlockState(o.core).is(ViltrumiteMod.CORE), "the core went down");
		helper.assertTrue(level.getBlockState(mine.get(0)).is(Blocks.STONE_BRICKS) && level.getBlockState(mine.get(1)).is(Blocks.OAK_PLANKS)
				&& level.getBlockState(mine.get(2)).is(Blocks.CHEST), "player blocks are kept while it builds");
		for (BlockPos m : mine) {
			helper.assertTrue(!o.placed.contains(m.asLong()), "a player block is never recorded as its own");
		}
		for (int i = 0; i < 20 && !ViltrumOutposts.collapseSome(level, o, 1000); i++) {
		}
		helper.assertTrue(level.getBlockState(o.core).isAir(), "it takes its own blocks down");
		helper.assertTrue(level.getBlockState(mine.get(0)).is(Blocks.STONE_BRICKS) && level.getBlockState(mine.get(2)).is(Blocks.CHEST),
				"and leaves the player's");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void territoryGrowsEachDay(GameTestHelper helper) {
		ViltrumState.Outpost o = new ViltrumState.Outpost();
		o.landedDay = 3;
		helper.assertTrue(ViltrumOutposts.radius(o, 3) == ViltrumOutposts.BASE_RADIUS, "starts at the base radius");
		for (int d = 3; d < 9; d++) {
			int step = ViltrumOutposts.radius(o, d + 1) - ViltrumOutposts.radius(o, d);
			helper.assertTrue(step == ViltrumOutposts.GROW_PER_DAY, "grows " + ViltrumOutposts.GROW_PER_DAY + " a day, got " + step);
		}
		helper.assertTrue(ViltrumOutposts.radius(o, 3.9) == ViltrumOutposts.radius(o, 3), "whole days only");
		helper.assertTrue(ViltrumOutposts.radius(o, 400) == ViltrumOutposts.MAX_RADIUS, "capped");
		o.boss = ViltrumKind.ANISSA.id;
		helper.assertTrue(ViltrumOutposts.radius(o, 3) == ViltrumOutposts.BOSS_RADIUS, "boss outposts start bigger");
		helper.assertTrue(ViltrumInvasion.pressurePerDay(100) > ViltrumInvasion.pressurePerDay(0), "more territory, more pressure");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "viltrum_core")
	public void destroyingACoreLowersPressure(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ViltrumState st = ViltrumState.get(level);
		double was = st.pressure;
		try {
			ViltrumState.Outpost o = new ViltrumState.Outpost();
			o.id = UUID.randomUUID();
			o.core = helper.absolutePos(new BlockPos(4, 2, 4));
			st.pressure = 50;
			ViltrumInvasion.onCoreGone(level, st, o);
			helper.assertTrue(Math.abs(50 - st.pressure - ViltrumInvasion.CORE_PRESSURE) < 1e-6, "a core is worth " + ViltrumInvasion.CORE_PRESSURE);
			helper.assertTrue(o.collapsing, "and the outpost collapses");
			st.pressure = 3;
			ViltrumState.Outpost o2 = new ViltrumState.Outpost();
			o2.id = UUID.randomUUID();
			o2.core = o.core;
			ViltrumInvasion.onCoreGone(level, st, o2);
			helper.assertTrue(st.pressure == 0, "never below zero");
			helper.assertTrue(ViltrumInvasion.dayRate(0) < ViltrumInvasion.dayRate(50), "lower pressure slows the countdown");
		} finally {
			st.pressure = was;
			st.setDirty();
		}
		helper.succeed();
	}

	// ---------------------------------------------------------------- the bosses

	@GameTest(template = EMPTY_STRUCTURE)
	public void bossesLandOnTheirDays(GameTestHelper helper) {
		helper.assertTrue(ViltrumInvasion.bossesDue(4.9, 0).isEmpty(), "nobody before day 5");
		helper.assertTrue(ViltrumInvasion.bossesDue(5, 0).equals(List.of(ViltrumKind.ANISSA)), "Anissa on day 5");
		int landed = ViltrumInvasion.bit(ViltrumKind.ANISSA);
		helper.assertTrue(ViltrumInvasion.bossesDue(9.9, landed).isEmpty(), "nobody between");
		helper.assertTrue(ViltrumInvasion.bossesDue(10, landed).equals(List.of(ViltrumKind.LUCAN)), "Lucan (with Vidor) on day 10");
		landed |= ViltrumInvasion.bit(ViltrumKind.LUCAN);
		helper.assertTrue(ViltrumInvasion.bossesDue(15, landed).equals(List.of(ViltrumKind.KREGG)), "Kregg on day 15");
		landed |= ViltrumInvasion.bit(ViltrumKind.KREGG);
		helper.assertTrue(ViltrumInvasion.bossesDue(18, landed).equals(List.of(ViltrumKind.THULA)), "Thula on day 18");
		landed |= ViltrumInvasion.bit(ViltrumKind.THULA);
		helper.assertTrue(ViltrumInvasion.bossesDue(22, landed).equals(List.of(ViltrumKind.CONQUEST)), "Conquest on day 22");
		landed |= ViltrumInvasion.bit(ViltrumKind.CONQUEST);
		helper.assertTrue(ViltrumInvasion.bossesDue(29, landed).isEmpty(), "all landed");
		helper.assertTrue(ViltrumInvasion.bossesDue(22, 0).size() == 5, "a late start owes all five");
		for (int d = 0; d < 25; d += 5) {
			helper.assertTrue(ViltrumInvasion.loneCap(d + 5) - ViltrumInvasion.loneCap(d) == 1, "one more lone Viltrumite allowed every 5 days");
		}
		helper.assertTrue(ViltrumInvasion.loneInterval(20) < ViltrumInvasion.loneInterval(0), "they come more often later");
		helper.succeed();
	}

	// ---------------------------------------------------------------- Thragg

	@GameTest(template = EMPTY_STRUCTURE, batch = "viltrum_thragg")
	public void thraggArenaStarterScalesAndReportsTheWin(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		clean(level);
		helper.assertTrue(com.projecthero.mod.space.viltrum.ViltrumArena.duelStarter() != null, "the arena has a duel starter: Thragg");
		ServerPlayer a = helper.makeMockServerPlayerInLevel(), b = helper.makeMockServerPlayerInLevel();
		BlockPos centre = helper.absolutePos(new BlockPos(4, 2, 4));
		ViltrumiteBossEntity t = ThraggDuel.start(level, centre, List.of(a, b));
		helper.assertTrue(t != null && t.isAlive(), "the starter spawns Thragg");
		helper.assertTrue(centre.equals(t.arena()), "Thragg knows his arena");
		double ratio = t.getMaxHealth() / ViltrumiteBossEntity.healthFor(ViltrumKind.THRAGG, 1);
		helper.assertTrue(Math.abs(t.getMaxHealth() - 3900) < 1 && Math.abs(ratio - 1.5) < 0.01, "two fighters: +50% health, 3900, got x" + ratio);
		helper.assertTrue(Math.abs(t.getHealth() - t.getMaxHealth()) < 1, "at full health");
		ThraggDuel.Ended was = ThraggDuel.ended;
		boolean[] won = { false };
		BlockPos[] at = { null };
		try {
			ThraggDuel.ended = (l, c, w) -> {
				won[0] = w;
				at[0] = c;
			};
			ThraggDuel.died(level, t);
		} finally {
			ThraggDuel.ended = was;
		}
		helper.assertTrue(won[0] && centre.equals(at[0]), "his death tells the arena the players won");
		t.discard();
		clean(level);
		helper.succeed();
	}
}
