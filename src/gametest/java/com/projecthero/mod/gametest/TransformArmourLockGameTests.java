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

	/** User: "Yes, re-equip". Changing back puts the very same pieces back in the same slots, enchantments and damage intact, no copies. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void changingBackPutsTheSamePiecesBackOn(GameTestHelper helper) {
		ServerPlayer p = nova(helper);
		ItemStack helmet = new ItemStack(Items.DIAMOND_HELMET);
		helmet.enchant(p.level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
				.getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.PROTECTION), 3);
		helmet.setDamageValue(57);
		ItemStack boots = new ItemStack(Items.IRON_BOOTS);
		boots.setDamageValue(12);
		p.setItemSlot(EquipmentSlot.HEAD, helmet.copy());
		p.setItemSlot(EquipmentSlot.FEET, boots.copy());
		p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.GOLDEN_LEGGINGS));
		TransformArmourLock.tick(p);
		Nova.suitUp(p);
		helper.assertTrue(TransformArmourLock.tick(p) == 3, "three pieces come off");
		helper.assertTrue(count(p, Items.DIAMOND_HELMET) == 1 && count(p, Items.IRON_BOOTS) == 1, "into the inventory");
		// while suited, the leggings leave the inventory (put in a chest, traded): they are skipped
		for (int i = 0; i < p.getInventory().items.size(); i++) {
			if (p.getInventory().items.get(i).is(Items.GOLDEN_LEGGINGS)) {
				p.getInventory().items.set(i, ItemStack.EMPTY);
			}
		}
		Nova.suitDown(p);
		TransformArmourLock.tick(p);
		ItemStack h = p.getItemBySlot(EquipmentSlot.HEAD);
		ItemStack f = p.getItemBySlot(EquipmentSlot.FEET);
		helper.assertTrue(h.is(Items.DIAMOND_HELMET) && h.getDamageValue() == 57, "the helmet is back with its damage: " + h);
		helper.assertTrue(h.getEnchantments().equals(helmet.getEnchantments()), "and its enchantments");
		helper.assertTrue(f.is(Items.IRON_BOOTS) && f.getDamageValue() == 12, "the boots are back with their damage");
		helper.assertTrue(p.getItemBySlot(EquipmentSlot.LEGS).isEmpty(), "the leggings were taken away: skipped, not conjured");
		helper.assertTrue(count(p, Items.DIAMOND_HELMET) == 0 && count(p, Items.IRON_BOOTS) == 0, "no copies left in the inventory");
		helper.assertFalse(h.has(TransformArmourLock.STOWED_FROM) || f.has(TransformArmourLock.STOWED_FROM), "the marker is gone");
		helper.assertTrue(ItemStack.isSameItemSameComponents(h, helmet) && ItemStack.isSameItemSameComponents(f, boots), "the same stacks, clean");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aTakenSlotLeavesThePieceInTheInventory(GameTestHelper helper) {
		ServerPlayer p = nova(helper);
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
		Nova.suitUp(p);
		TransformArmourLock.tick(p);
		Nova.suitDown(p);
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA)); // put on something else first
		for (int i = 0; i < TransformArmourLock.RESTORE_WINDOW_TICKS + 2; i++) {
			TransformArmourLock.tick(p);
		}
		helper.assertTrue(p.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA), "the elytra stays on");
		helper.assertTrue(count(p, Items.IRON_CHESTPLATE) == 1, "the chestplate waits in the inventory");
		boolean clean = p.getInventory().items.stream().noneMatch(s -> s.has(TransformArmourLock.STOWED_FROM));
		helper.assertTrue(clean, "and its marker is cleared");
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
