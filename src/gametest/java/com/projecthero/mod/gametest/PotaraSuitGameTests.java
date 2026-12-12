package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.SaiyanTestKit.saiyan;

import com.projecthero.mod.armor.TransformArmourLock;
import com.projecthero.mod.saiyan.potara.Potara;
import com.projecthero.mod.saiyan.potara.PotaraConfig;
import com.projecthero.mod.saiyan.potara.PotaraEarringItem;
import com.projecthero.mod.saiyan.potara.PotaraSuit;
import com.projecthero.mod.saiyan.potara.PotaraSuitItem;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 Potara: the fusion lasts 5 minutes, and the fused body wears the Vegito suit (diamond protection, can't come off) while the
 * controller's own armour is kept and comes back exactly as it was, however the fusion ends, without ever existing twice.
 */
public class PotaraSuitGameTests implements FabricGameTest {
	private static final EquipmentSlot[] BODY = { EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	private static ServerPlayer wearer(GameTestHelper helper, double x) {
		ServerPlayer p = saiyan(helper);
		Vec3 at = helper.absoluteVec(new Vec3(x, 2.0, 3.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(PotaraEarringItem.EARRING));
		return p;
	}

	/** An enchanted, damaged, renamed diamond chestplate: anything that doesn't come back identical shows. */
	private static ItemStack fancyChest(GameTestHelper helper) {
		ItemStack chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
		chest.enchant(helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.PROTECTION), 4);
		chest.setDamageValue(123);
		chest.set(DataComponents.CUSTOM_NAME, Component.literal("Lucky Chest"));
		return chest;
	}

	/** How many of this item the player has anywhere (slots, inventory, cursor). */
	private static int count(ServerPlayer p, Item item) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) { // includes the armour and offhand slots
			if (p.getInventory().getItem(i).is(item)) {
				n += p.getInventory().getItem(i).getCount();
			}
		}
		if (p.containerMenu.getCarried().is(item)) {
			n += p.containerMenu.getCarried().getCount();
		}
		return n;
	}

	private static int suitPieces(ServerPlayer p) {
		return count(p, PotaraSuitItem.CHEST) + count(p, PotaraSuitItem.LEGS) + count(p, PotaraSuitItem.FEET);
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void fusionLastsFiveMinutesAndEndsOnTheClock(GameTestHelper helper) {
		helper.assertTrue(PotaraConfig.TICKS == 6000 && PotaraConfig.SECONDS == 300, "5 minutes: " + PotaraConfig.TICKS + " ticks");
		ServerPlayer a = wearer(helper, 2.5), b = wearer(helper, 4.5);
		Potara.Fusion f = Potara.fuse(a, b);
		helper.assertTrue(f.end() - f.start() == 6000L, "the fusion runs 6000 ticks: " + (f.end() - f.start()));
		Potara.tick(helper.getLevel().getServer());
		helper.assertTrue(Potara.controlling(a) != null, "still fused before the clock runs out");
		Potara.endAt(a.getUUID(), a.level().getGameTime()); // the clock reaches the end
		Potara.tick(helper.getLevel().getServer());
		helper.assertTrue(Potara.controlling(a) == null && Potara.ridingIn(b) == null, "the fusion ends when the clock reaches its end");
		helper.assertTrue(suitPieces(a) == 0, "the suit is gone after the fusion");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void suitIsDiamondArmour(GameTestHelper helper) {
		ServerPlayer a = wearer(helper, 2.5), b = wearer(helper, 4.5);
		Potara.Fusion f = Potara.fuse(a, b);
		helper.assertTrue(PotaraEarringItem.worn(a), "the earring stays in the head slot");
		ArmorItem[] diamond = { (ArmorItem) Items.DIAMOND_CHESTPLATE, (ArmorItem) Items.DIAMOND_LEGGINGS, (ArmorItem) Items.DIAMOND_BOOTS };
		double armour = 0, toughness = 0;
		for (int i = 0; i < BODY.length; i++) {
			ItemStack worn = a.getItemBySlot(BODY[i]);
			helper.assertTrue(PotaraSuitItem.wornIn(a, BODY[i]), "the suit is worn: " + BODY[i]);
			ArmorItem piece = (ArmorItem) worn.getItem();
			helper.assertTrue(piece.getDefense() == diamond[i].getDefense() && piece.getToughness() == diamond[i].getToughness(),
					BODY[i] + " is diamond: " + piece.getDefense() + "/" + piece.getToughness());
			double[] sum = new double[2];
			worn.forEachModifier(BODY[i], (attr, mod) -> {
				if (attr.equals(Attributes.ARMOR)) {
					sum[0] += mod.amount();
				} else if (attr.equals(Attributes.ARMOR_TOUGHNESS)) {
					sum[1] += mod.amount();
				}
			});
			armour += sum[0];
			toughness += sum[1];
		}
		// the head slot holds the earring: the fused body gets the diamond helmet's share as a modifier
		var armourAttr = a.getAttribute(Attributes.ARMOR);
		var toughAttr = a.getAttribute(Attributes.ARMOR_TOUGHNESS);
		for (var m : armourAttr.getModifiers()) {
			if (m.id().getPath().equals("potara_suit_head_armour")) {
				armour += m.amount();
			}
		}
		for (var m : toughAttr.getModifiers()) {
			if (m.id().getPath().equals("potara_suit_head_toughness")) {
				toughness += m.amount();
			}
		}
		helper.assertTrue(armour == 20.0 && toughness == 8.0, "a full diamond set: " + armour + " armour, " + toughness + " toughness");
		Potara.split(helper.getLevel().getServer(), f, false);
		for (var m : a.getAttribute(Attributes.ARMOR).getModifiers()) {
			helper.assertFalse(m.id().getPath().startsWith("potara_suit"), "the head bonus ends with the fusion");
		}
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void suitCantBeRemoved(GameTestHelper helper) {
		ServerPlayer a = wearer(helper, 2.5), b = wearer(helper, 4.5);
		Potara.Fusion f = Potara.fuse(a, b);
		var server = helper.getLevel().getServer();
		for (EquipmentSlot slot : BODY) {
			ItemStack worn = a.getItemBySlot(slot);
			helper.assertTrue(EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE), slot + ": bound, can't be clicked out");
			helper.assertTrue(EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP), slot + ": vanishes, never drops");
			helper.assertTrue(worn.has(DataComponents.UNBREAKABLE), slot + ": unbreakable");
			helper.assertFalse(TransformArmourLock.lockable(worn), slot + ": no transformation takes it off");
		}
		// /clear, or Creative: the slots are emptied -> the suit is back on the next tick, and nothing extra exists
		for (EquipmentSlot slot : BODY) {
			a.setItemSlot(slot, ItemStack.EMPTY);
		}
		Potara.tick(server);
		helper.assertTrue(PotaraSuit.fullyWorn(a), "the suit comes back after a clear");
		// a copy that ends up in the inventory or on the cursor is deleted
		a.getInventory().add(new ItemStack(PotaraSuitItem.CHEST));
		a.containerMenu.setCarried(new ItemStack(PotaraSuitItem.LEGS));
		Potara.tick(server);
		helper.assertTrue(suitPieces(a) == 3, "only the three worn pieces exist: " + suitPieces(a));
		// other armour can't go on the fused body
		helper.assertTrue(TransformArmourLock.refuses(a, new ItemStack(Items.NETHERITE_HELMET)), "other armour is refused while fused");
		// a non-fused player who somehow has a piece loses it
		b.getInventory().add(new ItemStack(PotaraSuitItem.FEET));
		Potara.tick(server);
		helper.assertTrue(suitPieces(b) == 0, "nobody else keeps a suit piece");
		Potara.split(server, f, false);
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void armourComesBackIntactAfterTheFusion(GameTestHelper helper) {
		ServerPlayer a = wearer(helper, 2.5), b = wearer(helper, 4.5);
		ItemStack chest = fancyChest(helper), legs = new ItemStack(Items.IRON_LEGGINGS);
		legs.setDamageValue(40);
		ItemStack bChest = new ItemStack(Items.GOLDEN_CHESTPLATE);
		a.setItemSlot(EquipmentSlot.CHEST, chest.copy());
		a.setItemSlot(EquipmentSlot.LEGS, legs.copy());
		b.setItemSlot(EquipmentSlot.CHEST, bChest.copy());
		Potara.Fusion f = Potara.fuse(a, b);
		helper.assertTrue(PotaraSuit.fullyWorn(a), "the fused body wears the suit");
		helper.assertTrue(count(a, Items.DIAMOND_CHESTPLATE) == 0 && count(a, Items.IRON_LEGGINGS) == 0, "kept away, not in the inventory");
		helper.assertTrue(PotaraSuit.hasStash(a), "the controller's armour is kept");
		helper.assertTrue(ItemStack.matches(b.getItemBySlot(EquipmentSlot.CHEST), bChest), "the partner's armour is untouched");
		Potara.split(helper.getLevel().getServer(), f, false);
		helper.assertTrue(ItemStack.matches(a.getItemBySlot(EquipmentSlot.CHEST), chest), "the chestplate is back, identical: " + a.getItemBySlot(EquipmentSlot.CHEST));
		helper.assertTrue(ItemStack.matches(a.getItemBySlot(EquipmentSlot.LEGS), legs), "the leggings are back, identical");
		helper.assertTrue(a.getItemBySlot(EquipmentSlot.FEET).isEmpty(), "no boots before, none after");
		helper.assertTrue(count(a, Items.DIAMOND_CHESTPLATE) == 1 && count(a, Items.IRON_LEGGINGS) == 1, "exactly one of each");
		helper.assertFalse(PotaraSuit.hasStash(a), "nothing left in the stash");
		helper.assertTrue(suitPieces(a) == 0 && suitPieces(b) == 0, "the suit is gone");
		helper.assertTrue(ItemStack.matches(b.getItemBySlot(EquipmentSlot.CHEST), bChest) && count(b, Items.GOLDEN_CHESTPLATE) == 1, "the partner keeps theirs");
		Potara.tick(helper.getLevel().getServer());
		helper.assertTrue(count(a, Items.DIAMOND_CHESTPLATE) == 1, "a later audit duplicates nothing");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void armourComesBackAfterTheFusedBodyIsBeaten(GameTestHelper helper) {
		ServerPlayer a = wearer(helper, 2.5), b = wearer(helper, 4.5);
		ItemStack chest = fancyChest(helper), boots = new ItemStack(Items.DIAMOND_BOOTS);
		a.setItemSlot(EquipmentSlot.CHEST, chest.copy());
		a.setItemSlot(EquipmentSlot.FEET, boots.copy());
		Potara.fuse(a, b);
		a.invulnerableTime = 0;
		a.hurt(a.damageSources().generic(), 5000f);
		helper.assertTrue(a.isAlive() && Potara.controlling(a) == null, "the fused body splits instead of dying");
		helper.assertTrue(ItemStack.matches(a.getItemBySlot(EquipmentSlot.CHEST), chest), "the chestplate is back, identical");
		helper.assertTrue(ItemStack.matches(a.getItemBySlot(EquipmentSlot.FEET), boots), "the boots are back");
		helper.assertTrue(count(a, Items.DIAMOND_CHESTPLATE) == 1 && count(a, Items.DIAMOND_BOOTS) == 1, "exactly one of each");
		helper.assertTrue(suitPieces(a) == 0 && !PotaraSuit.hasStash(a), "no suit, nothing left kept");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void deadBodyKeepsTheArmourForTheRespawn(GameTestHelper helper) {
		ServerPlayer a = wearer(helper, 2.5), b = wearer(helper, 4.5);
		ItemStack chest = fancyChest(helper);
		a.setItemSlot(EquipmentSlot.CHEST, chest.copy());
		Potara.Fusion f = Potara.fuse(a, b);
		a.setHealth(0f); // a death the split couldn't stop
		Potara.split(helper.getLevel().getServer(), f, false);
		helper.assertTrue(count(a, Items.DIAMOND_CHESTPLATE) == 0, "nothing handed to a dead body (it would be lost)");
		helper.assertTrue(suitPieces(a) == 0, "the suit is gone");
		helper.assertTrue(PotaraSuit.hasStash(a), "the armour is still kept");
		a.setHealth(20f); // respawned (the stash is copyOnDeath)
		Potara.tick(helper.getLevel().getServer());
		helper.assertTrue(ItemStack.matches(a.getItemBySlot(EquipmentSlot.CHEST), chest), "back on after the respawn, identical");
		helper.assertTrue(count(a, Items.DIAMOND_CHESTPLATE) == 1 && !PotaraSuit.hasStash(a), "exactly one, nothing left kept");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void crashMidFusionGivesTheArmourBackOnce(GameTestHelper helper) {
		ServerPlayer a = saiyan(helper); // no earring: this player must not fuse
		ItemStack chest = fancyChest(helper), legs = new ItemStack(Items.NETHERITE_LEGGINGS);
		a.setItemSlot(EquipmentSlot.CHEST, chest.copy());
		a.setItemSlot(EquipmentSlot.LEGS, legs.copy());
		// what a player file holds after a crash mid-fusion: the suit on, the armour kept, and no fusion running any more
		PotaraSuit.suitUp(a);
		helper.assertTrue(PotaraSuit.fullyWorn(a) && PotaraSuit.hasStash(a) && Potara.controlling(a) == null, "the crashed state");
		Potara.tick(helper.getLevel().getServer());
		helper.assertTrue(suitPieces(a) == 0, "the suit comes off");
		helper.assertTrue(ItemStack.matches(a.getItemBySlot(EquipmentSlot.CHEST), chest) && ItemStack.matches(a.getItemBySlot(EquipmentSlot.LEGS), legs),
				"the armour goes back on, identical");
		Potara.tick(helper.getLevel().getServer());
		helper.assertTrue(count(a, Items.DIAMOND_CHESTPLATE) == 1 && count(a, Items.NETHERITE_LEGGINGS) == 1 && !PotaraSuit.hasStash(a),
				"exactly once");
		helper.succeed();
	}
}
