package com.projecthero.mod.gametest;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.filler.OxygenFiller;
import com.projecthero.mod.space.filler.OxygenFillerBlock;
import com.projecthero.mod.space.filler.OxygenFillerBlockEntity;
import com.projecthero.mod.space.item.OxygenTankItem;
import com.projecthero.mod.space.suit.SpaceSuit;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: the Space Suit's air and jets, and the Oxygen Filler. */
public class SpaceGearGameTests implements FabricGameTest {
	private static final int TANK = OxygenTankItem.CAPACITY;

	private static void wear(ServerPlayer p) {
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(SpaceItems.SPACE_HELMET));
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(SpaceSuit.CHESTPLATE));
		p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(SpaceSuit.LEGGINGS));
		p.setItemSlot(EquipmentSlot.FEET, new ItemStack(SpaceSuit.BOOTS));
	}

	private static ItemStack tank(int charge) {
		ItemStack s = new ItemStack(SpaceItems.OXYGEN_TANK);
		OxygenTankItem.setCharge(s, charge);
		return s;
	}

	private static OxygenFillerBlockEntity filler(GameTestHelper h) {
		BlockPos pos = new BlockPos(2, 2, 2);
		h.setBlock(pos, OxygenFiller.BLOCK);
		return h.getBlockEntity(pos);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceSuitAirLastsLongerAndEndsWithTheReserve(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		wear(p);
		h.assertTrue(SpaceSuit.full(p), "all four pieces make a full suit");
		p.getInventory().setItem(0, tank(1));
		p.getInventory().setItem(1, tank(100));
		h.assertTrue(SpaceSuit.air(p) == 101 + SpaceSuit.RESERVE, "every tank and the reserve count");
		p.tickCount = 0;
		for (int i = 1; i <= 101 * SpaceSuit.AIR_DIVISOR; i++) {
			p.tickCount = i;
			SpaceSuit.breathe(p);
		}
		h.assertTrue(SpaceSuit.air(p) == SpaceSuit.RESERVE, "the tanks empty first, a tick of air every " + SpaceSuit.AIR_DIVISOR + ": " + SpaceSuit.air(p));
		p.tickCount = SpaceSuit.AIR_DIVISOR;
		SpaceSuit.breathe(p);
		h.assertTrue(SpaceSuit.state(p).reserve() == SpaceSuit.RESERVE - 1, "then the reserve");
		h.assertTrue(SpaceSuit.seconds(TANK) == 720, "a tank lasts 12 minutes");
		p.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
		h.assertFalse(SpaceSuit.full(p), "not sealed without the boots");
		p.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceSuitJetsAreWeakAndOffOnEarth(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		wear(p);
		h.assertFalse(SpaceSuit.jetsReady(p), "no jets on Earth");
		SpaceSuit.setThrust(p, SpaceSuit.UP);
		h.assertTrue(SpaceSuit.thrust(p) == 0, "the server turns them down too");
		Vec3 v = Vec3.ZERO, dir = new Vec3(1, 0, 0);
		for (int i = 0; i < 200; i++) {
			v = SpaceSuit.steer(v, dir);
		}
		h.assertTrue(Math.abs(v.x - SpaceSuit.STEER_MAX) < 1e-6, "steering stops at its top speed: " + v.x);
		h.assertTrue(SpaceSuit.steer(new Vec3(3, 0, 0), dir).x == 3, "and never slows you down");
		for (int i = 0; i < 100; i++) {
			v = SpaceSuit.brake(v);
		}
		h.assertTrue(v.equals(Vec3.ZERO), "braking ends in a full stop");
		double up = 0, down = -1;
		for (int i = 0; i < 200; i++) {
			up = SpaceSuit.lift(up, 0.0136) - 0.0136;
			down = SpaceSuit.sink(down, 0.0136) - 0.0136;
		}
		h.assertTrue(up > 0.1 && up <= SpaceSuit.LIFT_MAX, "a slow lift: " + up);
		h.assertTrue(down < 0 && down > -0.2, "a slow fall, not a hover: " + down);
		SpaceSuit.setState(p, new SpaceSuit.State(0, 0f));
		for (int i = 0; i < 450; i++) {
			SpaceSuit.tick(p, true);
		}
		h.assertTrue(SpaceSuit.state(p).equals(SpaceSuit.State.FULL), "reserve and jets refill in air: " + SpaceSuit.state(p));
		p.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void oxygenFillerFillsTanksWhereThereIsAir(GameTestHelper h) {
		OxygenFillerBlockEntity be = filler(h);
		be.setItem(0, tank(0));
		h.assertTrue(be.signal() == 1, "an empty tank reads 1");
		be.setItem(OxygenFillerBlockEntity.FUEL, new ItemStack(Items.REDSTONE, 2));
		be.step(false);
		h.assertTrue(be.status() == OxygenFillerBlockEntity.NO_AIR && be.getItem(4).getCount() == 2, "redstone does nothing without air");
		int t = 0;
		while (OxygenTankItem.charge(be.getItem(0)) < TANK && t++ < 1000) {
			be.step(true);
		}
		h.assertTrue(t >= 400 && t <= 600, "a tank takes 20 to 30 seconds: " + t);
		h.assertTrue(be.signal() == 15, "a full tank reads 15");
		h.assertTrue(be.canTakeItemThroughFace(0, be.getItem(0), Direction.DOWN), "a hopper takes the full tank");
		h.assertFalse(be.canTakeItemThroughFace(0, tank(TANK - 1), Direction.DOWN), "but not one still filling");
		h.assertFalse(be.canTakeItemThroughFace(4, be.getItem(4), Direction.DOWN), "nor the fuel");
		h.assertFalse(be.canPlaceItem(4, new ItemStack(Items.STICK)) || be.canPlaceItem(0, new ItemStack(Items.COAL)), "only fuel and tanks go in");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void oxygenFillerRunsOnIceWithoutAir(GameTestHelper h) {
		for (ItemStack fuel : new ItemStack[] { new ItemStack(SpaceBlocks.CRYO_ICE), new ItemStack(SpaceBlocks.FROZEN_METHANE), new ItemStack(SpaceItems.HELIUM3_CANISTER) }) {
			OxygenFillerBlockEntity be = filler(h);
			be.clearContent();
			be.take(Integer.MAX_VALUE);
			be.setItem(0, tank(0));
			be.setItem(OxygenFillerBlockEntity.FUEL, fuel);
			for (int i = 0; i < 700; i++) {
				be.step(false);
			}
			h.assertTrue(OxygenTankItem.charge(be.getItem(0)) == TANK, fuel + " fills exactly a tank");
			h.assertTrue(be.store() == 0 && be.getItem(4).isEmpty(), fuel + " is used up");
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void oxygenFillerFillsTheWearer(GameTestHelper h) {
		OxygenFillerBlockEntity be = filler(h);
		be.setItem(OxygenFillerBlockEntity.FUEL, new ItemStack(Items.COAL));
		for (int i = 0; i < 2000; i++) {
			be.step(true);
		}
		h.assertTrue(be.store() == OxygenFillerBlockEntity.STORE && be.status() == OxygenFillerBlockEntity.FULL, "the store fills with no tank in it");
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.getInventory().setItem(0, tank(0));
		h.assertFalse(OxygenFillerBlock.fillWearer(p, be), "only for someone in a suit");
		wear(p);
		SpaceSuit.setState(p, new SpaceSuit.State(0, 0f));
		h.assertTrue(OxygenFillerBlock.fillWearer(p, be), "fills up");
		h.assertTrue(OxygenTankItem.charge(p.getInventory().getItem(0)) == TANK && SpaceSuit.state(p).equals(SpaceSuit.State.FULL), "tank, reserve and jets");
		h.assertTrue(be.store() == OxygenFillerBlockEntity.STORE - TANK - SpaceSuit.RESERVE, "paid from the store: " + be.store());
		h.assertFalse(OxygenFillerBlock.fillWearer(p, be), "nothing left to fill, so the screen opens");
		p.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceGearRecipesExist(GameTestHelper h) {
		for (String id : new String[] { "space_helmet", "space_suit_chestplate", "space_suit_leggings", "space_suit_boots", "oxygen_tank", "oxygen_filler" }) {
			var r = h.getLevel().getRecipeManager().byKey(ProjectHeroMod.id(id));
			h.assertTrue(r.isPresent() && !r.get().value().getResultItem(h.getLevel().registryAccess()).isEmpty(), "a recipe for " + id);
		}
		h.succeed();
	}
}
