package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.armor.PowerlessArmour;
import com.projecthero.mod.armor.TransformArmourLock;
import com.projecthero.mod.gear.GearItems;
import com.projecthero.mod.kryptonian.Kryptonian;
import com.projecthero.mod.space.gear.SpaceGear;
import com.projecthero.mod.space.mars.fighters.GladiatorGear;
import com.projecthero.mod.viltrumite.gear.ViltrumGear;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/**
 * v0.18.8 the armour made for players without powers ({@link PowerlessArmour}): Hero Alloy, Vibranium, Celestial, Star Alloy and
 * Crimsonite (v0.18.11: not the Space Suit any more, see {@link SpaceSuitPowersGameTests}). A powered player can't put any of it on (right-click, the inventory's armour slot), armour already on comes off
 * when a power is granted (into the inventory, or at their feet when it is full), a player without powers wears it as before, and hero
 * suits, Power Armour and vanilla armour are untouched.
 */
public class PowerlessArmourGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	/** Every blocked set, helmet / chest / legs / boots. */
	private static List<Item[]> sets() {
		return List.of(
				new Item[] { GearItems.HERO_ALLOY_HELMET, GearItems.HERO_ALLOY_CHESTPLATE, GearItems.HERO_ALLOY_LEGGINGS, GearItems.HERO_ALLOY_BOOTS },
				new Item[] { GearItems.VIBRANIUM_HELMET, GearItems.VIBRANIUM_CHESTPLATE, GearItems.VIBRANIUM_LEGGINGS, GearItems.VIBRANIUM_BOOTS },
				new Item[] { GearItems.CELESTIAL_HELMET, GearItems.CELESTIAL_CHESTPLATE, GearItems.CELESTIAL_LEGGINGS, GearItems.CELESTIAL_BOOTS },
				new Item[] { SpaceGear.STAR_ALLOY_HELMET, SpaceGear.STAR_ALLOY_CHESTPLATE, SpaceGear.STAR_ALLOY_LEGGINGS, SpaceGear.STAR_ALLOY_BOOTS },
				new Item[] { GladiatorGear.HELMET, GladiatorGear.CHESTPLATE, GladiatorGear.LEGGINGS, GladiatorGear.BOOTS },
				new Item[] { ViltrumGear.HELMET, ViltrumGear.CHESTPLATE, ViltrumGear.LEGGINGS, ViltrumGear.BOOTS },
				new Item[] { ViltrumGear.HELMET, ViltrumGear.REGENT_CUIRASS, ViltrumGear.LEGGINGS, ViltrumGear.BOOTS }); // Thragg's, worn with the set
	}

	private static ServerPlayer plain(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.getInventory().clearContent();
		for (EquipmentSlot s : SLOTS) {
			p.setItemSlot(s, ItemStack.EMPTY);
		}
		return p;
	}

	private static ServerPlayer powered(GameTestHelper h) {
		ServerPlayer p = plain(h);
		Kryptonian.grant(p);
		h.assertTrue(PowerlessArmour.powered(p), "precondition: the Kryptonian counts as powered");
		return p;
	}

	private static void wear(ServerPlayer p, Item[] set) {
		for (int i = 0; i < SLOTS.length; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(set[i]));
		}
	}

	private static int count(ServerPlayer p, Item item) {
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
	public void exactlyTheseSetsAreBlocked(GameTestHelper h) {
		for (Item[] set : sets()) {
			for (Item i : set) {
				h.assertTrue(PowerlessArmour.powerlessOnly(new ItemStack(i)), BuiltInRegistries.ITEM.getKey(i) + " is powerless-only");
			}
		}
		// every other armour item, the mod's hero suits included, stays wearable
		List<String> allowed = List.of("hero_alloy_", "vibranium_", "celestial_", "star_alloy_", "crimsonite_", "viltrumite_", "regent_cuirass");
		for (Item i : BuiltInRegistries.ITEM) {
			if (!(i instanceof ArmorItem) || !PowerlessArmour.powerlessOnly(new ItemStack(i))) {
				continue;
			}
			ResourceLocation id = BuiltInRegistries.ITEM.getKey(i);
			h.assertTrue(id.getNamespace().equals("projecthero") && allowed.stream().anyMatch(id.getPath()::startsWith),
					id + " is blocked but isn't one of the sets");
		}
		h.assertFalse(PowerlessArmour.powerlessOnly(new ItemStack(Items.NETHERITE_CHESTPLATE)), "vanilla armour is fine");
		h.assertFalse(PowerlessArmour.powerlessOnly(new ItemStack(Items.ELYTRA)), "the elytra is fine");
		h.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aPoweredPlayerCantPutAnySetOn(GameTestHelper h) {
		ServerPlayer p = powered(h);
		for (Item[] set : sets()) {
			for (int i = 0; i < SLOTS.length; i++) {
				ItemStack piece = new ItemStack(set[i]);
				h.assertTrue(TransformArmourLock.refuses(p, piece), set[i] + " is refused");
				h.assertFalse(armourSlot(p, SLOTS[i]).mayPlace(piece), set[i] + ": the inventory's armour slot refuses it");
				p.setItemInHand(InteractionHand.MAIN_HAND, piece);
				piece.use(p.level(), p, InteractionHand.MAIN_HAND);
				h.assertTrue(p.getItemBySlot(SLOTS[i]).isEmpty(), set[i] + ": right-click doesn't put it on");
				h.assertTrue(p.getMainHandItem().is(set[i]), set[i] + ": it stays in the hand");
			}
		}
		h.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void grantingAPowerTakesTheArmourOff(GameTestHelper h) {
		ServerPlayer p = plain(h);
		Item[] celestial = sets().get(2);
		wear(p, celestial);
		h.assertTrue(PowerlessArmour.tick(p) == 0, "without a power it stays on");
		Kryptonian.grant(p);
		h.assertTrue(PowerlessArmour.tick(p) == 4, "with a power all four pieces come off");
		for (int i = 0; i < SLOTS.length; i++) {
			h.assertTrue(p.getItemBySlot(SLOTS[i]).isEmpty(), SLOTS[i] + " is empty");
			h.assertTrue(count(p, celestial[i]) == 1, celestial[i] + " is in the inventory");
		}
		h.assertTrue(PowerlessArmour.tick(p) == 0, "nothing left to take off");
		h.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void anySetPutOnByCodeComesOff(GameTestHelper h) {
		ServerPlayer p = powered(h);
		for (Item[] set : sets()) {
			wear(p, set); // a command, another mod or a respawn putting it on behind the rules' back
			h.assertTrue(PowerlessArmour.tick(p) == 4, set[1] + ": the set comes off");
		}
		h.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aFullInventoryDropsThePieceAtTheirFeet(GameTestHelper h) {
		ServerPlayer p = plain(h);
		for (int i = 0; i < p.getInventory().items.size(); i++) {
			p.getInventory().items.set(i, new ItemStack(Items.COBBLESTONE, 64));
		}
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(GearItems.VIBRANIUM_CHESTPLATE));
		Kryptonian.grant(p);
		for (int i = 0; i < p.getInventory().items.size(); i++) { // a grant may hand out an item: keep it full
			if (!p.getInventory().items.get(i).is(Items.COBBLESTONE)) {
				p.getInventory().items.set(i, new ItemStack(Items.COBBLESTONE, 64));
			}
		}
		h.assertTrue(PowerlessArmour.tick(p) == 1, "the chestplate comes off");
		h.assertTrue(p.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "the chest slot is empty");
		List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(4),
				e -> e.getItem().is(GearItems.VIBRANIUM_CHESTPLATE));
		h.assertTrue(drops.size() == 1, "it lies at their feet: " + drops.size());
		drops.forEach(ItemEntity::discard);
		h.succeed();
	}

	/** v0.18.11: a full inventory, in survival and in creative (whose inventory deletes what doesn't fit): every piece must survive. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void noViltrumitePieceIsEverLost(GameTestHelper h) {
		for (boolean creative : new boolean[] { false, true }) {
			for (int free : new int[] { 0, 2 }) {
				ServerPlayer p = powered(h);
				p.getAbilities().instabuild = creative;
				p.getInventory().clearContent();
				for (int i = free; i < p.getInventory().items.size(); i++) {
					p.getInventory().items.set(i, new ItemStack(Items.COBBLESTONE, 64));
				}
				Item[] set = sets().get(6);
				wear(p, set);
				p.getItemBySlot(EquipmentSlot.CHEST).setDamageValue(17);
				h.assertTrue(PowerlessArmour.tick(p) == 4, "all four come off");
				List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(4), e -> java.util.Arrays.stream(set).anyMatch(e.getItem()::is)); // a grant may drop things of its own
				h.assertTrue(drops.size() == 4 - free, "creative " + creative + ", " + free + " free: " + drops.size() + " dropped");
				for (Item i : set) {
					int n = count(p, i) + (int) drops.stream().filter(e -> e.getItem().is(i)).count();
					h.assertTrue(n == 1, "creative " + creative + ", " + free + " free: exactly one " + i + ", got " + n);
				}
				h.assertTrue(java.util.stream.Stream.concat(p.getInventory().items.stream(), drops.stream().map(ItemEntity::getItem))
						.anyMatch(s -> s.is(ViltrumGear.REGENT_CUIRASS) && s.getDamageValue() == 17), "the same cuirass, wear and all");
				drops.forEach(ItemEntity::discard);
			}
		}
		h.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aPlayerWithoutPowersStillWearsThem(GameTestHelper h) {
		ServerPlayer p = plain(h);
		h.assertFalse(PowerlessArmour.powered(p), "precondition: no power");
		for (Item[] set : sets()) {
			for (int i = 0; i < SLOTS.length; i++) {
				p.setItemSlot(SLOTS[i], ItemStack.EMPTY);
				ItemStack piece = new ItemStack(set[i]);
				h.assertFalse(TransformArmourLock.refuses(p, piece), set[i] + " is allowed");
				h.assertTrue(armourSlot(p, SLOTS[i]).mayPlace(piece), set[i] + ": the armour slot takes it");
				p.setItemInHand(InteractionHand.MAIN_HAND, piece);
				piece.use(p.level(), p, InteractionHand.MAIN_HAND);
				h.assertTrue(p.getItemBySlot(SLOTS[i]).is(set[i]), set[i] + ": right-click puts it on");
			}
			h.assertTrue(PowerlessArmour.tick(p) == 0, set[1] + ": and it stays on");
		}
		h.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void otherArmourStaysOnAPoweredPlayer(GameTestHelper h) {
		ServerPlayer p = powered(h);
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
		p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.CHAINMAIL_BOOTS));
		h.assertTrue(PowerlessArmour.tick(p) == 0, "vanilla armour stays on");
		// the mod's own hero suits and armour (Iron Man, Sentry, Undead, Super Soldier, Gambit, ...) aren't
		// refused by this rule
		int checked = 0;
		for (Item i : BuiltInRegistries.ITEM) {
			ResourceLocation id = BuiltInRegistries.ITEM.getKey(i);
			if (!(i instanceof ArmorItem) || !id.getNamespace().equals("projecthero") || PowerlessArmour.powerlessOnly(new ItemStack(i))) {
				continue;
			}
			h.assertFalse(PowerlessArmour.refuses(p, new ItemStack(i)), id + " isn't refused by the powerless-only rule");
			checked++;
		}
		h.assertTrue(checked > 10, "the mod's other armour items were checked: " + checked);
		h.succeed();
	}
}
