package com.projecthero.mod.gametest;

import com.projecthero.mod.armor.TransformArmourLock;
import com.projecthero.mod.nova.Nova;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/**
 * v0.18.2 no armour while transformed ({@link TransformArmourLock}), checked on Nova: suiting up moves the armour into the inventory
 * (or drops it with a full inventory), right-click and the inventory's armour slot refuse armour while suited, elytra and pumpkins are
 * fine, and taking the uniform off lets armour back on.
 */
public class TransformArmourLockGameTests implements FabricGameTest {

	private static ServerPlayer nova(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.getInventory().clearContent();
		Nova.grant(p);
		return p;
	}

	private static void wearIron(ServerPlayer p) {
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
		p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
		p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
	}

	private static int count(ServerPlayer p, net.minecraft.world.item.Item item) {
		int n = 0;
		for (ItemStack s : p.getInventory().items) {
			if (s.is(item)) {
				n += s.getCount();
			}
		}
		return n;
	}

	/** The inventory screen's slot for an armour piece (InventoryMenu: 5 = head ... 8 = feet). */
	private static Slot armourSlot(ServerPlayer p, EquipmentSlot slot) {
		return p.inventoryMenu.getSlot(8 - slot.getIndex());
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void novaIsOnTheList(GameTestHelper helper) {
		helper.assertTrue(TransformArmourLock.sources().stream().anyMatch(s -> s.id().equals("nova")), "Nova feeds the rule");
		helper.assertTrue(TransformArmourLock.sources().stream().anyMatch(s -> s.id().equals("doctor_fate")), "Doctor Fate feeds the rule");
		helper.assertTrue(TransformArmourLock.sources().stream().anyMatch(s -> s.id().equals("miraculous")), "the Miraculous feed the rule");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void suitingUpMovesArmourIntoTheInventory(GameTestHelper helper) {
		ServerPlayer p = nova(helper);
		wearIron(p);
		helper.assertTrue(TransformArmourLock.tick(p) == 0, "nothing comes off before the transformation");
		Nova.suitUp(p);
		helper.assertTrue(Nova.suited(p), "suited");
		helper.assertTrue(TransformArmourLock.tick(p) == 4, "all four pieces come off");
		for (EquipmentSlot s : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
			helper.assertTrue(p.getItemBySlot(s).isEmpty() || !TransformArmourLock.lockable(p.getItemBySlot(s)), s + " has no armour");
		}
		helper.assertTrue(count(p, Items.IRON_HELMET) == 1 && count(p, Items.IRON_CHESTPLATE) == 1 && count(p, Items.IRON_LEGGINGS) == 1
				&& count(p, Items.IRON_BOOTS) == 1, "every piece is in the inventory");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aFullInventoryDropsTheArmourNothingIsLost(GameTestHelper helper) {
		ServerPlayer p = nova(helper);
		for (int i = 0; i < p.getInventory().items.size(); i++) {
			p.getInventory().items.set(i, new ItemStack(Items.COBBLESTONE, 64));
		}
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		Nova.suitUp(p);
		helper.assertTrue(TransformArmourLock.tick(p) == 1, "the chestplate comes off");
		helper.assertFalse(p.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE), "not worn");
		boolean onGround = !p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(4),
				e -> e.getItem().is(Items.DIAMOND_CHESTPLATE)).isEmpty();
		helper.assertTrue(onGround, "the chestplate is on the ground at the player's feet");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void equippingWhileTransformedFailsThenWorksAfter(GameTestHelper helper) {
		ServerPlayer p = nova(helper);
		Nova.suitUp(p);
		TransformArmourLock.tick(p);

		// right-click
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_BOOTS));
		p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(p.getItemBySlot(EquipmentSlot.FEET).isEmpty(), "right-click doesn't put boots on while suited");
		helper.assertTrue(p.getMainHandItem().is(Items.IRON_BOOTS), "the boots stay in hand");

		// the inventory screen's armour slot (drag, shift-click and hot-key swaps all ask it)
		helper.assertFalse(armourSlot(p, EquipmentSlot.FEET).mayPlace(new ItemStack(Items.IRON_BOOTS)), "the boots slot refuses boots");
		helper.assertFalse(armourSlot(p, EquipmentSlot.HEAD).mayPlace(new ItemStack(Items.TURTLE_HELMET)), "the head slot refuses a turtle shell");
		helper.assertTrue(armourSlot(p, EquipmentSlot.HEAD).mayPlace(new ItemStack(Items.CARVED_PUMPKIN)), "a pumpkin is fine");
		helper.assertTrue(armourSlot(p, EquipmentSlot.CHEST).mayPlace(new ItemStack(Items.ELYTRA)), "an elytra is fine");

		// slipped in some other way (Creative, commands): off again next tick
		p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
		helper.assertTrue(TransformArmourLock.tick(p) == 1, "the backstop takes it off");
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
		helper.assertTrue(TransformArmourLock.tick(p) == 0, "the elytra stays on");

		// detransform: armour works again
		Nova.suitDown(p);
		helper.assertFalse(Nova.suited(p), "uniform off");
		TransformArmourLock.tick(p);
		helper.assertTrue(armourSlot(p, EquipmentSlot.FEET).mayPlace(new ItemStack(Items.IRON_BOOTS)), "the boots slot takes boots again");
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_BOOTS));
		p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(p.getItemBySlot(EquipmentSlot.FEET).is(Items.GOLDEN_BOOTS), "right-click puts boots on again");
		helper.assertTrue(TransformArmourLock.tick(p) == 0, "and they stay on");
		helper.succeed();
	}
}
