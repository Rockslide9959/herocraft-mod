package com.projecthero.mod.gametest;

import java.util.List;
import java.util.Objects;

import com.projecthero.mod.backpack.BackpackItem;
import com.projecthero.mod.backpack.BackpackMenu;
import com.projecthero.mod.backpack.BackpackMod;

import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.3 (user: "they shouldn't automatically go onto your back..."): Equip on back moves the backpack from the hand onto the
 * back with its contents, Open Backpack opens only a worn one, Take off puts it back (or at your feet when the inventory is full),
 * the bed slot takes one bed and keeps it, Lay out bedroll sleeps you without moving your spawn, death drops the worn one unless
 * keepInventory, and an existing world's carried backpack is moved onto the back once.
 */
public class BackpackEquipGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.setAttached(BackpackMod.MIGRATED, true);
		Vec3 at = helper.absoluteVec(new Vec3(3.5, 2.0, 3.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		return p;
	}

	private static BackpackMenu open(ServerPlayer p, int invSlot) {
		ItemStack bp = p.getInventory().getItem(invSlot);
		BackpackMenu m = new BackpackMenu(1, p.getInventory(), invSlot, BackpackItem.tierOf(bp), bp);
		p.containerMenu = m;
		return m;
	}

	private static int count(List<ItemStack> items, net.minecraft.world.item.Item item) {
		return items.stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
	}

	private static ItemStack packWithDiamonds(int n) {
		ItemStack bp = new ItemStack(BackpackMod.IRON);
		BackpackItem.writeContents(bp, List.of(new ItemStack(Items.DIAMOND, n)));
		return bp;
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void equipThenBThenTakeOff(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		p.getInventory().selected = 0;
		p.getInventory().setItem(0, packWithDiamonds(12));
		BackpackMod.updateWorn(p);
		helper.assertFalse(BackpackMod.wearing(p), "holding a backpack never wears it");

		// B with nothing on the back opens nothing
		BackpackMod.openKey(p);
		helper.assertFalse(p.containerMenu instanceof BackpackMenu, "B does nothing without a worn backpack");

		BackpackMenu fromHand = open(p, 0);
		helper.assertFalse(fromHand.fromBack(), "opened from the hand");
		fromHand.clickMenuButton(p, BackpackMenu.BUTTON_TAKE_OFF);
		helper.assertTrue(p.getInventory().getItem(0).is(BackpackMod.IRON), "Take off does nothing on a held backpack");
		helper.assertTrue(fromHand.clickMenuButton(p, BackpackMenu.BUTTON_EQUIP), "Equip on back");
		helper.assertTrue(p.getInventory().getItem(0).isEmpty(), "the hand is empty");
		helper.assertTrue(BackpackMod.wearing(p) && count(BackpackItem.readContents(BackpackMod.back(p)), Items.DIAMOND) == 12,
				"it is on the back with its 12 diamonds");
		helper.assertTrue(p.getAttached(BackpackMod.WORN) != null && p.getAttached(BackpackMod.WORN).is(BackpackMod.IRON), "and drawn there");
		helper.assertFalse(fromHand.stillValid(p), "the hand menu is dead");
		p.closeContainer();

		// B opens the worn one, and its menu writes to the stack on the back
		BackpackMod.openKey(p);
		helper.assertTrue(p.containerMenu instanceof BackpackMenu bm && bm.fromBack() && bm.stillValid(p), "B opens the worn backpack");
		BackpackMenu worn = (BackpackMenu) p.containerMenu;
		worn.getSlot(1).set(new ItemStack(Items.EMERALD, 5));
		worn.broadcastChanges();
		helper.assertTrue(count(BackpackItem.readContents(BackpackMod.back(p)), Items.EMERALD) == 5, "the worn menu saves to the worn stack");

		// Take off: into the empty hand, contents kept, reopened there
		helper.assertTrue(worn.clickMenuButton(p, BackpackMenu.BUTTON_TAKE_OFF), "Take off");
		helper.assertFalse(BackpackMod.wearing(p), "nothing on the back");
		ItemStack inHand = p.getInventory().getItem(0);
		helper.assertTrue(inHand.is(BackpackMod.IRON) && count(BackpackItem.readContents(inHand), Items.DIAMOND) == 12
				&& count(BackpackItem.readContents(inHand), Items.EMERALD) == 5, "back in the hand with everything");
		BackpackMod.updateWorn(p);
		helper.assertTrue(p.getAttached(BackpackMod.WORN) == null, "no longer drawn on the back");
		p.closeContainer();
		BackpackMod.openKey(p);
		helper.assertFalse(p.containerMenu instanceof BackpackMenu, "B does nothing again");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void equipSwapsAndTakeOffDropsWhenFull(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		p.getInventory().selected = 0;
		p.getInventory().setItem(0, packWithDiamonds(3));
		BackpackMod.equip(p, 0);
		p.getInventory().setItem(0, new ItemStack(BackpackMod.GOLD));
		BackpackMod.equip(p, 0);
		helper.assertTrue(BackpackMod.back(p).is(BackpackMod.GOLD) && p.getInventory().getItem(0).is(BackpackMod.IRON),
				"equipping a second backpack swaps the first into the hand");
		for (int i = 0; i < 36; i++) {
			p.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
		}
		helper.assertTrue(BackpackMod.takeOff(p) == -1, "full inventory: dropped");
		long dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(p.blockPosition()).inflate(4), e -> e.getItem().is(BackpackMod.GOLD)).size();
		helper.assertTrue(dropped == 1 && !BackpackMod.wearing(p), "the Golden Backpack lies at the player's feet");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bedSlotTakesOneBedAndKeepsIt(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		p.getInventory().selected = 0;
		p.getInventory().setItem(0, new ItemStack(BackpackMod.LEATHER));
		p.getInventory().setItem(9, new ItemStack(Items.BLUE_BED, 1));
		p.getInventory().setItem(10, new ItemStack(Items.DIRT, 10));
		BackpackMenu m = open(p, 0);
		var bedSlot = m.getSlot(m.bedSlotIndex());
		helper.assertFalse(bedSlot.mayPlace(new ItemStack(Items.DIRT)), "only beds go in the bed slot");
		helper.assertTrue(bedSlot.mayPlace(new ItemStack(Items.RED_BED)), "any bed does");
		helper.assertTrue(bedSlot.getMaxStackSize() == 1, "one bed");
		int invIndexOfBed = m.bedSlotIndex() - 36; // inventory slot 9: the first of the 27 main slots, right after the storage
		helper.assertTrue(m.getSlot(invIndexOfBed).getItem().is(Items.BLUE_BED), "found the bed's menu slot");
		m.quickMoveStack(p, invIndexOfBed);
		helper.assertTrue(m.bed().is(Items.BLUE_BED), "shift-click puts a bed in the bed slot");
		helper.assertTrue(BackpackMod.bed(p.getInventory().getItem(0)).is(Items.BLUE_BED), "saved on the backpack");
		helper.assertTrue(BackpackItem.usedSlots(p.getInventory().getItem(0)) == 0, "not in the storage");
		BackpackMod.equip(p, 0);
		helper.assertTrue(BackpackMod.bed(BackpackMod.back(p)).is(Items.BLUE_BED), "the bed goes onto the back with it");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 40)
	public void bedrollSleepsAndNeverSetsSpawn(GameTestHelper helper) {
		for (int x = 0; x <= 7; x++) {
			for (int z = 0; z <= 7; z++) {
				helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState(), 3);
			}
		}
		ServerPlayer p = mock(helper);
		p.setOnGround(true);
		p.setGameMode(GameType.CREATIVE); // (no monster check: another test's mobs may stand close)
		long time = helper.getLevel().getDayTime();
		ItemStack bp = new ItemStack(BackpackMod.LEATHER);
		BackpackMod.setBed(bp, new ItemStack(Items.LIME_BED));
		p.getInventory().selected = 0;
		p.getInventory().setItem(0, bp);
		BackpackMod.equip(p, 0);
		var spawn = p.getRespawnPosition();

		helper.getLevel().setDayTime(6000L);
		helper.getLevel().updateSkyBrightness();
		helper.assertTrue("block.minecraft.bed.no_sleep".equals(BackpackMod.layOutBedroll(p, BackpackMod.bed(BackpackMod.back(p)))), "not by day");
		helper.assertTrue("message.projecthero.backpack.no_bed".equals(BackpackMod.layOutBedroll(p, ItemStack.EMPTY)), "not without a bed");

		helper.getLevel().setDayTime(18000L);
		helper.getLevel().updateSkyBrightness();
		BackpackItem.openBack(p);
		helper.assertTrue(p.containerMenu instanceof BackpackMenu, "worn screen open");
		helper.assertTrue(p.containerMenu.clickMenuButton(p, BackpackMenu.BUTTON_BEDROLL), "Lay out bedroll");
		helper.assertTrue(p.isSleeping() && BackpackMod.onBedroll(p), "asleep on the bedroll");
		helper.assertTrue(Objects.equals(p.getAttached(BackpackMod.BEDROLL), net.minecraft.world.item.DyeColor.LIME.getId()), "a lime bedroll");
		helper.assertTrue(Objects.equals(spawn, p.getRespawnPosition()), "the spawn point never moved");
		helper.assertTrue(BackpackMod.bed(BackpackMod.back(p)).is(Items.LIME_BED), "the bed is not used up");
		var air = helper.getLevel().getBlockState(p.blockPosition());
		helper.assertTrue(EntitySleepEvents.ALLOW_BED.invoker().allowBed(p, p.blockPosition(), air, false) == InteractionResult.SUCCESS,
				"the bedroll counts as a bed while slept on");
		p.stopSleeping();
		helper.assertTrue(!p.isSleeping() && !p.hasAttached(BackpackMod.BEDROLL), "waking rolls the bedroll up");
		helper.assertTrue(Objects.equals(spawn, p.getRespawnPosition()), "still no spawn change after waking");
		helper.getLevel().setDayTime(time);
		helper.getLevel().updateSkyBrightness();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void migrationKeepsTheOldWornBackpackOnTheBack(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		p.removeAttached(BackpackMod.MIGRATED);
		p.getInventory().selected = 0;
		p.getInventory().setItem(0, new ItemStack(BackpackMod.DIAMOND)); // held: was never drawn on the back
		p.getInventory().setItem(12, new ItemStack(BackpackMod.LEATHER));
		p.getInventory().setItem(20, packWithDiamonds(4));
		helper.assertTrue(BackpackMod.migrate(p), "migrated");
		helper.assertTrue(BackpackMod.back(p).is(BackpackMod.IRON) && count(BackpackItem.readContents(BackpackMod.back(p)), Items.DIAMOND) == 4,
				"the best carried, unheld backpack is on the back, contents kept");
		helper.assertTrue(p.getInventory().getItem(20).isEmpty() && p.getInventory().getItem(0).is(BackpackMod.DIAMOND)
				&& p.getInventory().getItem(12).is(BackpackMod.LEATHER), "the others stay put");
		p.getInventory().setItem(12, ItemStack.EMPTY);
		BackpackMod.takeOff(p);
		helper.assertFalse(BackpackMod.migrate(p), "only once");
		helper.assertFalse(BackpackMod.wearing(p), "never re-worn after taking it off");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void deathDropsTheWornBackpackUnlessKeepInventory(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		var rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
		boolean was = rule.get();
		rule.set(true, helper.getLevel().getServer());
		p.getInventory().setItem(0, packWithDiamonds(6));
		BackpackMod.equip(p, 0);
		p.kill();
		helper.assertTrue(BackpackMod.wearing(p), "keepInventory: still on the back (copied over on respawn)");
		ServerPlayer q = mock(helper);
		rule.set(false, helper.getLevel().getServer());
		q.getInventory().setItem(0, packWithDiamonds(6));
		BackpackMod.equip(q, 0);
		q.kill();
		rule.set(was, helper.getLevel().getServer());
		helper.assertFalse(BackpackMod.wearing(q), "without keepInventory it leaves the back");
		var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(q.blockPosition()).inflate(4), e -> e.getItem().is(BackpackMod.IRON));
		helper.assertTrue(drops.stream().anyMatch(e -> count(BackpackItem.readContents(e.getItem()), Items.DIAMOND) == 6),
				"and drops with its 6 diamonds");
		helper.succeed();
	}
}
