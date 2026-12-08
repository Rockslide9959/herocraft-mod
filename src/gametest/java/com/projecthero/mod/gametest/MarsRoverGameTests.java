package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.mars.rover.MarsRoverEntity;
import com.projecthero.mod.space.mars.rover.RoverData;
import com.projecthero.mod.space.mars.rover.RoverWrecks;
import com.projecthero.mod.space.mars.rover.Rovers;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: the Mars Rover: repairs, seats, storage, and that there is always exactly one of it. */
public class MarsRoverGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.getInventory().clearContent();
		p.moveTo(h.absoluteVec(new Vec3(1.5, 2, 1.5)));
		return p;
	}

	private static Vec3 middle(GameTestHelper h) {
		return Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 2, 4)));
	}

	private static ItemStack part(String id) {
		return new ItemStack(BuiltInRegistries.ITEM.get(ProjectHeroMod.id(id)));
	}

	private static List<MarsRoverEntity> bodies(GameTestHelper h) {
		return h.getLevel().getEntitiesOfClass(MarsRoverEntity.class, h.getBounds().inflate(4), Entity::isAlive);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "rover_repair")
	public void roverRepairNeedsFivePartsAndGivesItToYou(GameTestHelper h) {
		ServerPlayer p = mock(h), q = mock(h);
		MarsRoverEntity r = Rovers.wreck(h.getLevel(), middle(h), 0);
		p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		r.interact(p, InteractionHand.MAIN_HAND);
		h.assertFalse(p.isPassenger() || r.drivable(), "a wreck doesn't drive");
		for (String id : List.of("rover_canopy", "rover_wheel", "rover_wheel", "rover_battery", "rover_motor")) {
			h.assertFalse(r.drivable(), "not before the " + id);
			p.setItemInHand(InteractionHand.MAIN_HAND, part(id));
			r.interact(p, InteractionHand.MAIN_HAND);
			h.assertTrue(p.getMainHandItem().isEmpty() || p.getMainHandItem().is(Rovers.BEACON), id + " is used up");
		}
		h.assertTrue(r.drivable() && p.getUUID().equals(r.rec().owner), "it runs, and it's theirs");
		h.assertTrue(p.getInventory().contains(new ItemStack(Rovers.BEACON)), "with a beacon");
		r.interact(q, InteractionHand.MAIN_HAND);
		h.assertFalse(q.isPassenger(), "a stranger can't take it");
		r.interact(p, InteractionHand.MAIN_HAND);
		h.assertTrue(p.getVehicle() == r && Rovers.cabinAir(p), "the owner gets in, and there is air");
		r.interact(q, InteractionHand.MAIN_HAND);
		h.assertTrue(q.getVehicle() == r, "and may take someone along");
		Rovers.release(p);
		h.assertTrue(!p.isPassenger() && r.isAlive() && r.position().distanceTo(middle(h)) < 1, "a kidnapped driver leaves the rover where it was");
		q.stopRiding();
		r.kill();
		p.discard();
		q.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "rover_storage")
	public void roverStorageSurvivesSavingMovingAndKill(GameTestHelper h) {
		MarsRoverEntity r = Rovers.build(h.getLevel(), middle(h), 0, null);
		RoverData.Record rec = r.rec();
		rec.items.setItem(26, new ItemStack(Items.DIAMOND, 7));
		RoverData data = RoverData.get(h.getLevel().getServer());
		RoverData copy = RoverData.load(data.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
		RoverData.Record c = copy.get(r.getUUID());
		h.assertTrue(c != null && c.items.getItem(26).is(Items.DIAMOND) && c.items.getItem(26).getCount() == 7 && c.running() && c.epoch == rec.epoch, "saved and read back");
		MarsRoverEntity n = Rovers.bring(h.getLevel(), rec, middle(h), 90);
		h.assertTrue(n.rec() == rec && rec.items.countItem(Items.DIAMOND) == 7, "the same storage after it is called");
		n.kill();
		h.assertTrue(data.get(n.getUUID()) == null, "a killed rover is forgotten");
		int dropped = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, h.getBounds().inflate(3)).stream().filter(i -> i.getItem().is(Items.DIAMOND)).mapToInt(i -> i.getItem().getCount()).sum();
		h.assertTrue(dropped == 7, "and drops exactly what was inside, got " + dropped);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "rover_one", timeoutTicks = 300)
	public void roverIsNeverLostOrDoubled(GameTestHelper h) {
		MarsRoverEntity r = Rovers.build(h.getLevel(), middle(h), 0, null);
		CompoundTag old = new CompoundTag();
		h.assertTrue(r.save(old), "it saves");
		RoverData.Record rec = r.rec();
		Rovers.bring(h.getLevel(), rec, middle(h), 0);
		// the old body comes back with its chunk (a rollback, or a chunk that was unloaded while the rover was called away)
		MarsRoverEntity stale = new MarsRoverEntity(Rovers.ROVER, h.getLevel());
		stale.load(old);
		stale.setUUID(java.util.UUID.randomUUID());
		h.getLevel().addFreshEntity(stale);
		h.runAfterDelay(10, () -> {
			h.assertTrue(bodies(h).size() == 1 && bodies(h).get(0).getUUID().equals(rec.id), "one rover, got " + bodies(h).size());
			bodies(h).get(0).discard(); // something deletes the body
			h.runAfterDelay(100, () -> {
				h.assertTrue(bodies(h).size() == 1 && bodies(h).get(0).rec() == rec, "it stands there again, got " + bodies(h).size());
				bodies(h).get(0).kill();
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void roverWreckSitesAreSpreadOut(GameTestHelper h) {
		for (int i = -4; i < 4; i++) {
			for (int k = -4; k < 4; k++) {
				BlockPos a = RoverWrecks.site(42, i, k);
				h.assertTrue(a.equals(RoverWrecks.site(42, i, k)), "always the same spot");
				h.assertTrue(Math.floorDiv(a.getX(), RoverWrecks.CELL) == i && Math.floorDiv(a.getZ(), RoverWrecks.CELL) == k, "inside its own cell");
				h.assertTrue(Math.sqrt(a.distSqr(RoverWrecks.site(42, i + 1, k))) > 115, "not next to its neighbour");
			}
		}
		h.succeed();
	}
}
