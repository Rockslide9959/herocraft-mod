package com.projecthero.mod.space.gear;

import java.util.List;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.oxygen.SpaceLifeSupport;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;

/**
 * v0.17.7 space phase 3: the space materials' real uses (SPACE_DESIGN section 5 leftovers). Kept modest; the numbers are in
 * {@code docs/SPACE_REFERENCE.md}.
 *
 * <ul>
 *   <li><b>Star Alloy gear</b>: a tool and armour tier between diamond and Vibranium (tools 1900 uses, speed 8.5, +3 damage like
 *       diamond; armour 3/8/6/3, toughness 2.5, knockback resistance 0.05, durability x36). Its own reward: a full set is a sealed
 *       space suit -- life support, no oxygen needed ({@link #wearingFullStarAlloy}). The chestplate's recipe takes an Ares
 *       Crystal Core (the Colossus's heart seals the suit).</li>
 *   <li><b>Ares Charm</b> (4 Ares Crystal + a gold ingot): in the off hand, +2 attack damage and +10% attack speed.</li>
 *   <li><b>Ares Crystal Core</b> (the Colossus drop): right-click for Ares' Fury, 15 s of Strength II, Speed I and Resistance I, on
 *       a 2-minute cooldown (not used up); and the Star Alloy Chestplate's centre piece.</li>
 *   <li><b>Helium-3 Reactor Cell</b> (Iron Man): +{@link Helium3Boost#PER_CELL} energy capacity, permanently, for the suit you wear
 *       when you use it, at most {@link Helium3Boost#MAX_CELLS} per suit ({@link Helium3Boost}).</li>
 * </ul>
 */
public final class SpaceGear {
	public static final Tier STAR_ALLOY_TIER = new Tier() {
		@Override
		public int getUses() {
			return 1900;
		}

		@Override
		public float getSpeed() {
			return 8.5f;
		}

		@Override
		public float getAttackDamageBonus() {
			return 3.0f;
		}

		@Override
		public TagKey<Block> getIncorrectBlocksForDrops() {
			return BlockTags.INCORRECT_FOR_DIAMOND_TOOL;
		}

		@Override
		public int getEnchantmentValue() {
			return 16;
		}

		@Override
		public Ingredient getRepairIngredient() {
			return Ingredient.of(SpaceItems.STAR_ALLOY_INGOT);
		}
	};

	public static final int STAR_ALLOY_DURABILITY = 36;

	public static final Holder<ArmorMaterial> STAR_ALLOY = Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL,
			ResourceKey.create(Registries.ARMOR_MATERIAL, ProjectHeroMod.id("star_alloy")),
			new ArmorMaterial(Map.of(ArmorItem.Type.HELMET, 3, ArmorItem.Type.CHESTPLATE, 8, ArmorItem.Type.LEGGINGS, 6, ArmorItem.Type.BOOTS, 3,
					ArmorItem.Type.BODY, 8), 16, SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.of(SpaceItems.STAR_ALLOY_INGOT),
					List.of(new ArmorMaterial.Layer(ProjectHeroMod.id("star_alloy"))), 2.5f, 0.05f));

	public static Item STAR_ALLOY_SWORD, STAR_ALLOY_PICKAXE, STAR_ALLOY_AXE, STAR_ALLOY_SHOVEL, STAR_ALLOY_HOE;
	public static Item STAR_ALLOY_HELMET, STAR_ALLOY_CHESTPLATE, STAR_ALLOY_LEGGINGS, STAR_ALLOY_BOOTS;
	public static Item ARES_CHARM, ARES_CRYSTAL_CORE, HELIUM3_REACTOR_CELL;

	private SpaceGear() {
	}

	private static Item.Properties props() {
		return new Item.Properties().rarity(Rarity.RARE).fireResistant();
	}

	public static void initialize() {
		Helium3Boost.initialize();
		Tier t = STAR_ALLOY_TIER;
		STAR_ALLOY_SWORD = register("star_alloy_sword", new SwordItem(t, props().attributes(SwordItem.createAttributes(t, 3, -2.4f))));
		STAR_ALLOY_PICKAXE = register("star_alloy_pickaxe", new PickaxeItem(t, props().attributes(DiggerItem.createAttributes(t, 1.0f, -2.8f))));
		STAR_ALLOY_AXE = register("star_alloy_axe", new AxeItem(t, props().attributes(DiggerItem.createAttributes(t, 5.0f, -3.0f))));
		STAR_ALLOY_SHOVEL = register("star_alloy_shovel", new ShovelItem(t, props().attributes(DiggerItem.createAttributes(t, 1.5f, -3.0f))));
		STAR_ALLOY_HOE = register("star_alloy_hoe", new HoeItem(t, props().attributes(DiggerItem.createAttributes(t, -3.0f, 0.0f))));
		STAR_ALLOY_HELMET = register("star_alloy_helmet", armor(ArmorItem.Type.HELMET));
		STAR_ALLOY_CHESTPLATE = register("star_alloy_chestplate", armor(ArmorItem.Type.CHESTPLATE));
		STAR_ALLOY_LEGGINGS = register("star_alloy_leggings", armor(ArmorItem.Type.LEGGINGS));
		STAR_ALLOY_BOOTS = register("star_alloy_boots", armor(ArmorItem.Type.BOOTS));

		ARES_CHARM = register("ares_charm", new SpaceCharmItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)
				.attributes(ItemAttributeModifiers.builder()
						.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(ProjectHeroMod.id("ares_charm_damage"), 2.0, AttributeModifier.Operation.ADD_VALUE),
								EquipmentSlotGroup.OFFHAND)
						.add(Attributes.ATTACK_SPEED, new AttributeModifier(ProjectHeroMod.id("ares_charm_speed"), 0.10,
								AttributeModifier.Operation.ADD_MULTIPLIED_BASE), EquipmentSlotGroup.OFFHAND)
						.build()), "ares_charm"));
		ARES_CRYSTAL_CORE = register("ares_crystal_core", new AresCrystalCoreItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant()));
		HELIUM3_REACTOR_CELL = register("helium3_reactor_cell", new Helium3ReactorCellItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));

		// a full Star Alloy set is a sealed space suit
		SpaceLifeSupport.register(SpaceGear::wearingFullStarAlloy);
	}

	private static Item armor(ArmorItem.Type type) {
		return new ArmorItem(STAR_ALLOY, type, props().durability(type.getDurability(STAR_ALLOY_DURABILITY)));
	}

	/** All four Star Alloy armour pieces worn. */
	public static boolean wearingFullStarAlloy(Player p) {
		return is(p.getItemBySlot(EquipmentSlot.HEAD), STAR_ALLOY_HELMET) && is(p.getItemBySlot(EquipmentSlot.CHEST), STAR_ALLOY_CHESTPLATE)
				&& is(p.getItemBySlot(EquipmentSlot.LEGS), STAR_ALLOY_LEGGINGS) && is(p.getItemBySlot(EquipmentSlot.FEET), STAR_ALLOY_BOOTS);
	}

	private static boolean is(ItemStack s, Item i) {
		return i != null && s.is(i);
	}

	private static Item register(String path, Item item) {
		Item i = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(path), item);
		SpaceItems.ALL.add(i);
		return i;
	}
}
