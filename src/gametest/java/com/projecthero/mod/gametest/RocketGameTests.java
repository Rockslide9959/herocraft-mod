package com.projecthero.mod.gametest;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.rocket.LaunchPadBlock;
import com.projecthero.mod.space.rocket.RocketEntity;
import com.projecthero.mod.space.rocket.RocketMath;
import com.projecthero.mod.space.rocket.RocketMath.Phase;
import com.projecthero.mod.space.rocket.RocketMath.Place;
import com.projecthero.mod.space.rocket.Rockets;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: the rocket: fuel, the flight curves, the pad, the parts, who may board, packing up. */
public class RocketGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.getInventory().clearContent();
		p.moveTo(h.absoluteVec(new Vec3(1.5, 2, 1.5)));
		return p;
	}

	private static RocketEntity rocket(GameTestHelper h) {
		RocketEntity r = new RocketEntity(Rockets.ROCKET, h.getLevel());
		r.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 2, 4))));
		h.getLevel().addFreshEntity(r);
		return r;
	}

	private static void use(ServerPlayer p, RocketEntity r, ItemStack s) {
		p.setItemInHand(InteractionHand.MAIN_HAND, s);
		r.interact(p, InteractionHand.MAIN_HAND);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void rocketFuelAlwaysCoversTheWayHome(GameTestHelper h) {
		for (Place a : Place.values()) {
			for (Place b : Place.values()) {
				if (a != b) {
					h.assertTrue(RocketMath.leg(a, b) > 0 && RocketMath.leg(a, b) == RocketMath.leg(b, a), a + " to " + b + " costs the same both ways");
					h.assertTrue(RocketMath.needed(a, b) <= RocketMath.TANK, "a full tank does " + a + " to " + b + " and home");
					h.assertTrue(RocketMath.needed(a, b) - RocketMath.leg(a, b) >= (b == Place.EARTH ? 0 : RocketMath.leg(b, Place.EARTH)), "never stranded at " + b);
				}
			}
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void rocketFlightCurvesAreSmooth(GameTestHelper h) {
		for (Place p : Place.values()) {
			double last = 0;
			for (int t = 1; t <= RocketMath.ascentTicks(p); t++) {
				double y = RocketMath.ascent(p, t);
				h.assertTrue(y >= last, "it only climbs");
				last = y;
			}
			h.assertTrue(RocketMath.ascent(p, 10) < 2, "a slow start from " + p);
			h.assertTrue(RocketMath.ascentTicks(p) + RocketMath.cruiseTicks(p) + RocketMath.DESCENT == RocketMath.FLIGHT && RocketMath.FLIGHT == 1200,
					"liftoff to touchdown is a minute from " + p);
			h.assertTrue(RocketMath.cruiseTicks(p) > RocketMath.ascentTicks(p), "most of the minute is the cruise from " + p);
			h.assertTrue(RocketMath.descent(p, RocketMath.DESCENT) == 0 && RocketMath.descent(p, RocketMath.DESCENT - 1) < 0.05, "a soft landing on " + p);
			h.assertTrue(RocketMath.descent(p, RocketMath.SKIP_TO) > 12, "a skip still comes in from above " + p);
			for (Place q : Place.values()) {
				if (p != q) {
					for (int k = 0; k < 8; k++) {
						long time = k * 37_000L;
						Vec3[] line = RocketMath.cruiseLine(p, q, time, RocketMath.sun(k / 8f));
						h.assertTrue(line[0].distanceTo(RocketMath.centre(q, time)) > line[1].distanceTo(RocketMath.centre(q, time)), "the cruise closes in on " + q);
						h.assertTrue(Math.abs(line[0].y) < 2040 && Math.abs(line[1].y) < 2040, "a synced BlockPos can hold it: " + line[0]);
						// v0.18.7: the minute-long flight -- a long run in, at a steady step (no jumps)
						double length = line[0].distanceTo(line[1]), step = 0;
						for (int t = 1; t <= RocketMath.cruiseTicks(p); t++) {
							step = Math.max(step, (RocketMath.cruise(p, t) - RocketMath.cruise(p, t - 1)) * length);
						}
						h.assertTrue(step < 12, p + " to " + q + ": the cruise never jumps, step " + step);
						h.assertTrue(length > 700, p + " to " + q + ": the cruise starts far out, " + length);
					}
				}
			}
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void rocketPadLocksAndUnlocks(GameTestHelper h) {
		BlockPos c = h.absolutePos(new BlockPos(3, 2, 3));
		for (int i = 0; i < 25; i++) {
			h.assertFalse(LaunchPadBlock.complete(h.getLevel(), c), "not yet with " + i);
			h.getLevel().setBlockAndUpdate(c.offset(i % 5 - 2, 0, i / 5 - 2), Rockets.LAUNCH_PAD.defaultBlockState());
		}
		h.assertTrue(LaunchPadBlock.complete(h.getLevel(), c), "25 plates lock together");
		h.assertTrue(c.equals(LaunchPadBlock.centre(h.getLevel(), c.offset(2, 0, -2))), "every plate knows the middle");
		h.assertTrue(h.getLevel().getBlockState(c.offset(2, 0, 2)).getLightEmission() > 0, "lit corners");
		h.getLevel().removeBlock(c.offset(1, 0, 1), false);
		h.assertTrue(LaunchPadBlock.centre(h.getLevel(), c) == null, "breaking one unlocks the rest");
		h.getLevel().setBlockAndUpdate(c.offset(1, 0, 1), Rockets.LAUNCH_PAD.defaultBlockState());
		h.assertTrue(LaunchPadBlock.complete(h.getLevel(), c), "and it locks again");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "rocket_parts")
	public void rocketPartsGoOnInOrderAndFuelPours(GameTestHelper h) {
		ServerPlayer p = mock(h);
		RocketEntity r = rocket(h);
		h.runAfterDelay(3, () -> {
			h.assertTrue(r.rec() != null && r.stage() == RocketEntity.COMPLETE, "a summoned rocket is whole");
			r.rec().stage = 1;
			r.rec().fuel = 0;
			r.rec().owner = p.getUUID();
			use(p, r, new ItemStack(Rockets.PARTS[3]));
			h.assertTrue(r.rec().stage == 1 && !p.getMainHandItem().isEmpty(), "the cockpit doesn't fit yet");
			for (int i = 1; i < 4; i++) {
				use(p, r, new ItemStack(Rockets.PARTS[i]));
				h.assertTrue(r.rec().stage == i + 1 && r.stage() == i + 1 && p.getMainHandItem().isEmpty(), "part " + i + " fits");
			}
			use(p, r, new ItemStack(Rockets.FUEL_ITEM));
			use(p, r, new ItemStack(SpaceItems.HELIUM3_CANISTER));
			h.assertTrue(r.rec().fuel == 35 && r.fuel() == 35, "10 and 25, got " + r.fuel());
			r.kill();
			p.discard();
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "rocket_board")
	public void rocketBoardingAndPacking(GameTestHelper h) {
		ServerPlayer p = mock(h), q = mock(h);
		RocketEntity r = rocket(h);
		h.runAfterDelay(3, () -> {
			r.rec().owner = p.getUUID();
			r.rec().fuel = 60;
			use(q, r, ItemStack.EMPTY);
			h.assertFalse(q.isPassenger(), "a stranger can't take it");
			use(p, r, ItemStack.EMPTY);
			h.assertTrue(p.getVehicle() == r && Rockets.cabinAir(p), "the owner climbs in, and there is air");
			use(q, r, ItemStack.EMPTY);
			h.assertTrue(q.getVehicle() == r, "with the owner aboard a stranger may ride");
			r.act(q, 0, Place.MOON.ordinal());
			h.assertTrue(r.phase() == Phase.PARKED, "but not launch");
			q.stopRiding();
			p.stopRiding();
			q.setShiftKeyDown(true);
			use(q, r, ItemStack.EMPTY);
			use(q, r, ItemStack.EMPTY);
			h.assertFalse(r.isRemoved(), "nor pack it up");
			p.setShiftKeyDown(true);
			use(p, r, ItemStack.EMPTY);
			h.assertFalse(r.isRemoved(), "packing asks twice");
			use(p, r, ItemStack.EMPTY);
			h.assertTrue(r.isRemoved() && r.rec() == null, "packed");
			ItemStack s = p.getInventory().items.stream().filter(i -> i.is(Rockets.PACKED)).findFirst().orElse(ItemStack.EMPTY);
			h.assertTrue(s.getOrDefault(Rockets.FUEL, 0) == 60, "the fuel stays in it");
			p.discard();
			q.discard();
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void rocketRecipesExist(GameTestHelper h) {
		for (String s : new String[] { "rocket_pad", "rocket_engine", "rocket_fins", "rocket_hull", "rocket_cockpit", "rocket_fuel", "rocket_fuel_from_lava", "distress_signal", "distress_signal_from_rubble" }) {
			h.assertTrue(h.getLevel().getRecipeManager().byKey(ProjectHeroMod.id(s)).isPresent(), "recipe " + s);
		}
		h.succeed();
	}
}
