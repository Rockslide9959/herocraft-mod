package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.rocket.RocketMath.Place;
import com.projecthero.mod.space.viltrum.ImperialArenaStructure;
import com.projecthero.mod.space.viltrum.ViltrumArena;
import com.projecthero.mod.space.viltrum.ViltrumArenaBuilder;
import com.projecthero.mod.space.viltrum.ViltrumBlocks;
import com.projecthero.mod.space.viltrum.ViltrumCityBuilder;
import com.projecthero.mod.space.viltrum.ViltrumDraw;
import com.projecthero.mod.space.viltrum.ViltrumItems;
import com.projecthero.mod.space.viltrum.ViltrumMod;
import com.projecthero.mod.space.viltrum.ViltrumPlan;
import com.projecthero.mod.space.viltrum.ViltrumTerrain;
import com.projecthero.mod.space.viltrum.ViltrumUnlock;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.7 Planet Viltrum: the locked destination, the Star Chart, gravity, the Challenge Dais contract and the code-built layouts. */
public class ViltrumGameTests implements FabricGameTest {

	private static ServerPlayer mock(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void viltrumLockedUntilUnlocked(GameTestHelper h) {
		ServerPlayer p = mock(h);
		ViltrumUnlock.lock(p);
		h.assertFalse(ViltrumUnlock.isUnlocked(p), "a new player should not know Viltrum");
		h.assertFalse(ViltrumMod.mayFlyTo(p, Place.VILTRUM), "Viltrum should be locked without the chart");
		h.assertTrue(ViltrumMod.mayFlyTo(p, Place.MOON), "other places should never be locked by Viltrum");
		ViltrumUnlock.unlock(p);
		h.assertTrue(ViltrumUnlock.isUnlocked(p), "unlock should stick");
		h.assertTrue(ViltrumUnlock.known(p), "the synced flag should say known");
		h.assertTrue(ViltrumMod.mayFlyTo(p, Place.VILTRUM), "Viltrum should open after unlocking");
		ViltrumUnlock.lock(p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void starChartUnlocksSquadAndIsKept(GameTestHelper h) {
		ServerPlayer p = mock(h);
		ServerPlayer mate = mock(h);
		ServerPlayer stranger = mock(h);
		ViltrumUnlock.lock(p);
		ViltrumUnlock.lock(mate);
		ViltrumUnlock.lock(stranger);
		SquadManager squads = SquadManager.get(h.getLevel().getServer());
		Squad squad = squads.create("vil" + p.getUUID().toString().substring(0, 8), p.getUUID());
		try {
			squads.addMember(squad, mate.getUUID());
			ItemStack chart = new ItemStack(ViltrumItems.VILTRUM_STAR_CHART);
			p.setItemInHand(InteractionHand.MAIN_HAND, chart);
			chart.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
			h.assertTrue(ViltrumUnlock.isUnlocked(p), "the chart should unlock its user");
			h.assertTrue(ViltrumUnlock.isUnlocked(mate), "the chart should unlock squadmates");
			h.assertFalse(ViltrumUnlock.isUnlocked(stranger), "the chart should not unlock players outside the squad");
			h.assertTrue(p.getMainHandItem().is(ViltrumItems.VILTRUM_STAR_CHART) && p.getMainHandItem().getCount() == 1,
					"the chart should not be used up");
		} finally {
			ViltrumUnlock.lock(p);
			ViltrumUnlock.lock(mate);
			squads.disband(squad);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void viltrumGravityAndAir(GameTestHelper h) {
		h.assertTrue(SpaceDimensions.gravityFactor(SpaceDimensions.VILTRUM) == 1.4, "Viltrum gravity should be 1.4x");
		h.assertTrue(SpaceDimensions.VILTRUM_GRAVITY == 1.4, "the constant should be 1.4");
		h.assertTrue(SpaceDimensions.airThinness(SpaceDimensions.VILTRUM, 300) == 0f, "Viltrum air should be breathable");
		h.assertTrue(SpaceDimensions.isPlanet(SpaceDimensions.VILTRUM), "Viltrum should be a planet");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void daisWithoutStarterAndReplay(GameTestHelper h) {
		ServerPlayer p = mock(h);
		BlockPos centre = h.absolutePos(new BlockPos(3, 1, 3));
		ViltrumArena.ThraggDuelStarter saved = ViltrumArena.duelStarter();
		List<Integer> calls = new ArrayList<>();
		try {
			ViltrumArena.clearSessionState();
			ViltrumArena.setDuelStarter(null);
			h.assertTrue(ViltrumArena.answer(h.getLevel(), centre, p) == ViltrumArena.Result.NO_STARTER, "no starter should say the throne is empty");
			h.assertFalse(ViltrumArena.active(), "an empty throne should not start anything");
			ViltrumArena.setDuelStarter((level, c, fighters) -> calls.add(fighters.size()));
			h.assertTrue(ViltrumArena.answer(h.getLevel(), centre, p) == ViltrumArena.Result.STARTED, "the starter should be called");
			h.assertTrue(calls.size() == 1 && calls.get(0) == 1, "the challenger should be the one fighter");
			h.assertTrue(ViltrumArena.answer(h.getLevel(), centre, p) == ViltrumArena.Result.BUSY, "a running duel should refuse a second");
			ViltrumArena.onDuelEnded(h.getLevel(), centre, true);
			h.assertFalse(ViltrumArena.active(), "the end should free the dais");
			h.assertTrue(ViltrumArena.answer(h.getLevel(), centre, p) == ViltrumArena.Result.STARTED, "the duel should be replayable");
			h.assertTrue(calls.size() == 2, "the replay should call the starter again");
		} finally {
			ViltrumArena.clearSessionState();
			ViltrumArena.setDuelStarter(saved);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void arenaAndCityLayouts(GameTestHelper h) {
		int r = ViltrumPlan.ARENA_RADIUS, ax = ViltrumPlan.ARENA_X, az = ViltrumPlan.ARENA_Z;
		Map<BlockPos, BlockState> blocks = new HashMap<>();
		int[] outside = { 0 };
		ViltrumDraw d = new ViltrumDraw(ax - r - 8, az - r - 8, ax + r + 8, az + r + 8, -64, 320, (x, y, z, s) -> {
			if (!s.isAir() && Math.hypot(x - ax, z - az) > r + 1) {
				outside[0]++;
			}
			blocks.put(new BlockPos(x, y, z), s);
		}, (x, y, z, s, loot, seed) -> blocks.put(new BlockPos(x, y, z), s));
		ViltrumArenaBuilder.build(d);
		h.assertTrue(outside[0] == 0, "the arena should stay within its radius (" + outside[0] + " blocks outside)");
		h.assertTrue(blocks.get(ViltrumArena.DAIS) != null && blocks.get(ViltrumArena.DAIS).is(ViltrumBlocks.CHALLENGE_DAIS),
				"the Challenge Dais should be at the centre");
		BlockState floor = blocks.get(new BlockPos(ax + 10, ViltrumPlan.FLOOR_Y, az));
		h.assertTrue(floor != null && !floor.isAir(), "the floor should be raised to Y " + ViltrumPlan.FLOOR_Y);
		BlockState pit = blocks.get(new BlockPos(ax + 32, ViltrumPlan.FLOOR_Y, az));
		h.assertTrue(pit == null || pit.isAir(), "the pit should sit below the raised floor");
		boolean seat = false;
		for (Map.Entry<BlockPos, BlockState> e : blocks.entrySet()) {
			if (e.getKey().getZ() == ViltrumArenaBuilder.THRONE_Z && e.getValue().getBlock() instanceof StairBlock) {
				seat = true;
				break;
			}
		}
		h.assertTrue(seat, "the throne balcony should have its seat");
		for (int dy = 1; dy <= 6; dy++) { // the east gate is open
			BlockState g = blocks.get(new BlockPos(ax + ViltrumArenaBuilder.WALL_R + 2, ViltrumPlan.GROUND_Y + dy, az));
			h.assertTrue(g == null || g.isAir(), "the east gate should be open at height " + dy);
		}
		h.assertTrue(ImperialArenaStructure.isArenaChunk(ax >> 4, az >> 4), "the arena chunk should hold the structure");
		h.assertFalse(ImperialArenaStructure.isArenaChunk(40, 40), "only one chunk holds the structure");

		ViltrumTerrain terrain = new ViltrumTerrain(12345L);
		h.assertTrue(terrain.surfaceHeight(ax, az) == ViltrumPlan.GROUND_Y, "the arena ground should be flat");
		h.assertTrue(terrain.surfaceHeight(ViltrumPlan.YARD_X, ViltrumPlan.YARD_Z) == ViltrumPlan.YARD_Y, "the landing yard should be flat");
		int cities = 0;
		for (ViltrumTerrain.City c : terrain.citiesNear(0, 0, 3000)) {
			cities++;
			h.assertTrue(ViltrumPlan.arenaDistance(c.x(), c.z()) >= ViltrumPlan.CITY_CLEAR_ARENA, "a city should keep clear of the arena");
			ViltrumCityBuilder.Layout l = ViltrumCityBuilder.layout(c);
			h.assertTrue(!l.spires().isEmpty(), "a city should have spires");
			for (ViltrumCityBuilder.Spire s : l.spires()) {
				h.assertTrue(Math.hypot(s.x() - c.x(), s.z() - c.z()) + s.half() * 1.5 < ViltrumPlan.CITY_RADIUS,
						"spires should stand inside the city wall");
			}
		}
		h.assertTrue(cities > 0, "there should be ruined cities within 3000 blocks");
		h.assertTrue(blocks.values().stream().anyMatch(s -> s.is(Blocks.SHROOMLIGHT)), "the arena should be lit");
		h.succeed();
	}
}
