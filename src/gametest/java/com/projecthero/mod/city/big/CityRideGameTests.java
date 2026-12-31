package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.city.cars.CarKind;
import com.projecthero.mod.city.cars.CarPark;
import com.projecthero.mod.city.cars.CityCarEntity;
import com.projecthero.mod.city.cars.CityCars;
import com.projecthero.mod.city.metro.Metro;
import com.projecthero.mod.city.metro.MetroSchedule;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.kryptonian.Kryptonian;
import com.projecthero.mod.kryptonian.KryptonianAbilities;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: the metro's trains and the City's cars. */
public class CityRideGameTests implements FabricGameTest {
	private static CityPlan plan(long seed) {
		return CityPlanner.create(1000, -3000, seed, 600, Terrain.sample((x, z) -> 80 + 14 * Math.sin(x / 170.0) + 9 * Math.cos(z / 120.0), 1000, -3000, CityPlanner.terrainReach(600)));
	}

	// ---------------------------------------------------------------- trains

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void trainsRunSmoothlyAndCallEverywhere(GameTestHelper helper) {
		for (MetroStations.Line l : MetroStations.lines(plan(1))) {
			MetroSchedule s = new MetroSchedule(l.stops());
			boolean[] called = new boolean[l.stops().length];
			double before = s.at(0).along();
			for (int t = 1; t <= s.cycle(); t++) {
				MetroSchedule.At a = s.at(t);
				helper.assertTrue(Math.abs(a.along() - before) < 1.1, "jumps " + (a.along() - before) + " at " + t);
				before = a.along();
				if (a.docked()) {
					called[a.stop()] = true;
					helper.assertTrue(a.along() == l.stops()[a.stop()], "stands beside its stop");
				} else {
					helper.assertTrue(a.doors() == 0, "doors open on the way");
				}
			}
			for (int i = 0; i < called.length; i++) {
				helper.assertTrue(called[i], "never calls at stop " + i);
				MetroSchedule.At a = s.at(40 + s.until(40, i));
				helper.assertTrue(a.docked() && a.stop() == i, "the board says " + i + " but it is " + a);
			}
		}
		helper.succeed();
	}

	/** Both tracks have rails from the first station to the last, with nothing standing on them. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void tunnelsJoinTheStations(GameTestHelper helper) {
		for (long seed = 1; seed <= 2; seed++) {
			CityPlan p = plan(seed);
			java.util.Map<Long, ChunkCanvas> drawn = new java.util.HashMap<>();
			helper.assertTrue(MetroStations.of(p).stream().filter(MetroStations.Station::hasEntrance).count() >= 4, "stations with a way in: " + MetroStations.of(p));
			for (MetroStations.Line l : MetroStations.lines(p)) {
				for (int a = l.stops()[0]; a <= l.stops()[l.stops().length - 1]; a++) {
					int rails = 0;
					for (int s = -2; s <= 2; s++) {
						for (int y = l.walk() - 2; y <= l.walk(); y++) {
							BlockPos at = l.at(a, y, s);
							if (block(p, drawn, at) != null && block(p, drawn, at).getBlock() instanceof BaseRailBlock) {
								rails++;
								for (int up = 1; up <= 2; up++) {
									BlockState b = block(p, drawn, at.above(up));
									helper.assertTrue(b == null || b.isAir(), b + " on the rails of line " + l.index() + " at " + at.above(up));
								}
							}
						}
					}
					helper.assertTrue(rails == 2, rails + " rails at " + a + " of line " + l.index());
				}
			}
		}
		helper.succeed();
	}

	private static BlockState block(CityPlan p, java.util.Map<Long, ChunkCanvas> drawn, BlockPos at) {
		ChunkCanvas c = drawn.computeIfAbsent(ChunkPos.asLong(at), k -> CityPainter.paint(p, at.getX() >> 4, at.getZ() >> 4, null));
		return c.cells[((at.getY() - c.minY) << 8) | ((at.getZ() & 15) << 4) | (at.getX() & 15)];
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ticketsCostEmeralds(GameTestHelper helper) {
		helper.assertTrue(Metro.price(1) == 1 && Metro.price(5) == 4, "one for 1, five for 4");
		helper.succeed();
	}

	// ---------------------------------------------------------------- cars

	private static void ground(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(x, 1, z, Blocks.STONE);
			}
		}
	}

	private static CityCarEntity car(GameTestHelper helper, CarKind kind, double x, double y, double z) {
		CityCarEntity c = new CityCarEntity(CityCars.CAR, helper.getLevel());
		c.look(kind, 2);
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		c.moveTo(at.x, at.y, at.z, 0, 0);
		helper.getLevel().addFreshEntity(c);
		return c;
	}

	/** Every power's rules for what it can lift let a car through, and Superman really carries and throws one. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void carsCanBeLiftedAndThrown(GameTestHelper helper) {
		ground(helper);
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(4, 2, 1));
		p.moveTo(at.x, at.y, at.z, 0, 20);
		CityCarEntity c = car(helper, CarKind.SEDAN, 4, 2, 4);
		helper.assertTrue(AbilityHelpers.isValidGrabTarget(c, p), "telekinesis and the like");
		helper.assertTrue(c.getBbWidth() <= 2.5f && c.getBbHeight() <= 3.5f, "the Hulk's hands");
		Kryptonian.grant(p);
		KryptonianAbilities.pickUp(p);
		helper.assertTrue(KryptonianAbilities.isCarried(c), "Superman has it");
		KryptonianAbilities.throwHeld(p);
		helper.assertTrue(c.getDeltaMovement().length() > 1, "and it flies: " + c.getDeltaMovement());
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aThrownCarHitsAndIsAWreck(GameTestHelper helper) {
		ground(helper);
		for (int x = 0; x < 8; x++) {
			for (int y = 2; y < 6; y++) {
				helper.setBlock(x, y, 7, Blocks.STONE);
			}
		}
		Husk h = helper.spawn(EntityType.HUSK, new BlockPos(4, 2, 5));
		h.setNoAi(true);
		float health = h.getHealth();
		CityCarEntity c = car(helper, CarKind.VAN, 4.5, 2.3, 2);
		c.setDeltaMovement(0, 0.1, 1.6);
		helper.succeedWhen(() -> {
			helper.assertTrue(h.getHealth() < health || !h.isAlive(), "the husk was hit");
			helper.assertTrue(c.wreck(), "the car is a wreck: " + c.wear());
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void gettingInAndOut(GameTestHelper helper) {
		ground(helper);
		CityCarEntity c = car(helper, CarKind.SPORTS, 4, 2, 4);
		List<ServerPlayer> ps = new ArrayList<>();
		for (int i = 0; i < 3; i++) {
			ServerPlayer p = helper.makeMockServerPlayerInLevel();
			p.setGameMode(GameType.SURVIVAL);
			p.moveTo(c.position().add(2, 0, i - 1));
			c.interact(p, InteractionHand.MAIN_HAND);
			ps.add(p);
		}
		helper.assertTrue(c.getPassengers().size() == 2, "a sports car has two seats, not " + c.getPassengers().size());
		helper.assertTrue(c.getControllingPassenger() == ps.get(0), "the first one drives");
		helper.assertTrue(ps.get(0).getX() > c.getX() && ps.get(1).getX() < c.getX(), "the driver sits on the left (east, looking south)");
		ps.get(0).stopRiding();
		helper.assertTrue(ps.get(0).distanceTo(c) < 4, "gets out beside it");
		c.hurt(helper.getLevel().damageSources().generic(), CityCarEntity.STRENGTH + 1);
		helper.assertTrue(c.wreck() && c.getPassengers().isEmpty(), "nobody sits in a wreck");
		c.interact(ps.get(0), InteractionHand.MAIN_HAND);
		helper.assertTrue(c.getPassengers().isEmpty(), "or gets into one");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void carsAreSaved(GameTestHelper helper) {
		CityCarEntity a = new CityCarEntity(CityCars.CAR, helper.getLevel());
		a.look(CarKind.TAXI, 5);
		a.parkedAt(new BlockPos(1, 2, 3), 90);
		CityCarEntity b = new CityCarEntity(CityCars.CAR, helper.getLevel());
		b.load(a.saveWithoutId(new CompoundTag()));
		helper.assertTrue(b.kind() == CarKind.TAXI && b.paint() == 5 && new BlockPos(1, 2, 3).equals(b.home()), b.kind() + " " + b.paint() + " " + b.home());
		helper.succeed();
	}

	/** A parking place gets its car, only one at a time, and is empty again when that is gone. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
	public void parkedCarsComeAndSleep(GameTestHelper helper) {
		ground(helper);
		BlockPos at = helper.absolutePos(new BlockPos(4, 2, 4));
		CarPark park = CarPark.get(helper.getLevel());
		park.expect(at, 90, CarKind.POLICE);
		helper.runAfterDelay(100, () -> {
			List<CityCarEntity> l = helper.getLevel().getEntitiesOfClass(CityCarEntity.class, new net.minecraft.world.phys.AABB(at).inflate(3));
			helper.assertTrue(l.size() == 1 && l.get(0).kind() == CarKind.POLICE, l.size() + " cars came");
			helper.assertTrue(l.get(0).asleep(), "it rests");
			int empty = park.count()[1];
			l.get(0).discard();
			helper.assertTrue(park.count()[1] == empty + 1, "its place is empty");
			helper.succeed();
		});
	}

	/** Cities that stand already: nothing but the cars of blocks goes, and each has a real one to take its place. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void onlyBlockCarsGoFromOlderCities(GameTestHelper helper) {
		helper.assertTrue(TemplateCars.of("police_precinct").size() == 2, "two cruisers at the old precinct, not " + TemplateCars.of("police_precinct").size());
		for (String t : List.of("hospital", "fire_station", "maintenance_depot")) {
			helper.assertTrue(TemplateCars.of(t).size() == 1, "one vehicle at " + t + ", not " + TemplateCars.of(t).size());
		}
		CityPlan p = plan(1);
		int gone = 0;
		int cars = 0;
		for (int cx = (p.cx - 160) >> 4; cx < (p.cx + 160) >> 4; cx++) {
			for (int cz = (p.cz - 160) >> 4; cz < (p.cz + 160) >> 4; cz++) {
				CityRenewal.Changes ch = CityRenewal.changes(p, new ChunkPos(cx, cz), null, CityLook.TRAINS, CityLook.CARS);
				cars += ch.cars().size();
				for (CityRenewal.Change c : ch.cells()) {
					gone++;
					helper.assertTrue(ch.cars().stream().anyMatch(a -> a.covers(c.x(), c.y(), c.z())) , "changes " + c + ", which is no car");
				}
			}
		}
		helper.assertTrue(cars > 20 && gone > 200, cars + " cars, " + gone + " blocks");
		helper.succeed();
	}
}
