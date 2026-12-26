package com.projecthero.mod.viltrumite.gear;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.loot.HeroRarity;
import com.projecthero.mod.space.viltrum.ViltrumItems;
import com.projecthero.mod.viltrumite.ViltrumKind;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * v0.18.11: what Viltrumite Plating is for (user: "Make it so that you can craft armour and weapons from viltrumite plating") and what
 * the named Viltrumites leave behind. See {@code docs/VILTRUMITE_GEAR_REFERENCE.md}.
 *
 * <ul>
 * <li><b>Crafted:</b> Viltrumite Battle Armour (four pieces, {@link ViltrumiteSet}), the War Blade, the Gauntlet and the Spear.</li>
 * <li><b>Won:</b> Thula's Braid Blade, Conquest's Gauntlet, the Regent's Cuirass (Thragg), and a trophy bust of every named one.</li>
 * </ul>
 * Everything is repaired with Viltrumite Plating. The weapons and trophies are for everyone; the armour, the Regent's Cuirass included, is for
 * players without powers ({@code PowerlessArmour}, the same rule as the other craftable sets).
 */
public final class ViltrumGear {
	/** Better than netherite (3/8/6/3, toughness 3, 0.1), a step under Celestial (toughness 4, x45). */
	public static final Holder<ArmorMaterial> MATERIAL = material("viltrumite", 8, 3.5f);
	/** The Regent's Cuirass: one more armour point and the Celestial's toughness. */
	public static final Holder<ArmorMaterial> REGENT_MATERIAL = material("viltrumite_regent", 9, 4.0f);
	public static final int DURABILITY = 42, REGENT_DURABILITY = 55;
	public static final double REGENT_HEALTH = 4.0;
	public static final Tier TIER = new Tier() {
		@Override
		public int getUses() {
			return 2400;
		}

		@Override
		public float getSpeed() {
			return 9.5f;
		}

		@Override
		public float getAttackDamageBonus() {
			return 4.0f;
		}

		@Override
		public TagKey<Block> getIncorrectBlocksForDrops() {
			return BlockTags.INCORRECT_FOR_NETHERITE_TOOL;
		}

		@Override
		public int getEnchantmentValue() {
			return 16;
		}

		@Override
		public Ingredient getRepairIngredient() {
			return Ingredient.of(ViltrumItems.VILTRUMITE_PLATING);
		}
	};

	public static Item HELMET, CHESTPLATE, LEGGINGS, BOOTS, REGENT_CUIRASS;
	public static Item WAR_BLADE, GAUNTLET, SPEAR, BRAID_BLADE, CONQUESTS_GAUNTLET;
	/** The busts, one per named Viltrumite (the scout too). */
	public static final Map<ViltrumKind, Block> TROPHIES = new EnumMap<>(ViltrumKind.class);

	private ViltrumGear() {
	}

	public static void initialize() {
		HELMET = armor("viltrumite_helmet", ArmorItem.Type.HELMET);
		CHESTPLATE = armor("viltrumite_chestplate", ArmorItem.Type.CHESTPLATE);
		LEGGINGS = armor("viltrumite_leggings", ArmorItem.Type.LEGGINGS);
		BOOTS = armor("viltrumite_boots", ArmorItem.Type.BOOTS);
		REGENT_CUIRASS = item("regent_cuirass", new ViltrumiteArmorItem(REGENT_MATERIAL, ArmorItem.Type.CHESTPLATE, true,
				HeroRarity.props(HeroRarity.LEGENDARY).fireResistant().durability(ArmorItem.Type.CHESTPLATE.getDurability(REGENT_DURABILITY))));

		WAR_BLADE = weapon("viltrumite_war_blade", ViltrumiteWeaponItem.Special.CLEAVE, HeroRarity.EPIC, 4, -2.4f, 0);
		GAUNTLET = weapon("viltrumite_gauntlet", ViltrumiteWeaponItem.Special.HAYMAKER, HeroRarity.EPIC, 2, -1.8f, 0);
		SPEAR = weapon("viltrumite_spear", ViltrumiteWeaponItem.Special.THRUST, HeroRarity.EPIC, 4, -2.7f, 1.0);
		BRAID_BLADE = weapon("thulas_braid_blade", ViltrumiteWeaponItem.Special.LASH, HeroRarity.LEGENDARY, 3, -2.2f, 1.0);
		CONQUESTS_GAUNTLET = weapon("conquests_gauntlet", ViltrumiteWeaponItem.Special.WAR_HAYMAKER, HeroRarity.LEGENDARY, 4, -2.0f, 0);

		for (ViltrumKind k : ViltrumKind.values()) {
			if (k.boss()) {
				String path = (k == ViltrumKind.SCOUT ? "scout" : k.id) + "_trophy";
				Block b = Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id(path)),
						new ViltrumTrophyBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5f, 1200f).sound(SoundType.NETHERITE_BLOCK).noOcclusion()));
				item(path, new BlockItem(b, HeroRarity.props(k == ViltrumKind.THRAGG ? HeroRarity.LEGENDARY : HeroRarity.RARE).fireResistant()));
				TROPHIES.put(k, b);
			}
		}
		ViltrumiteSet.initialize();
	}

	public static List<Item> armour() {
		return List.of(HELMET, CHESTPLATE, LEGGINGS, BOOTS, REGENT_CUIRASS);
	}

	public static List<Item> weapons() {
		return List.of(WAR_BLADE, GAUNTLET, SPEAR, BRAID_BLADE, CONQUESTS_GAUNTLET);
	}

	/** In creative-tab order (the Space tab, after the plating; also {@code ReleaseGate}'s list). */
	public static void addToCreativeTab(Consumer<ItemLike> out) {
		armour().forEach(out);
		weapons().forEach(out);
		TROPHIES.values().forEach(out);
	}

	private static Item armor(String path, ArmorItem.Type type) {
		return item(path, new ViltrumiteArmorItem(MATERIAL, type, false, HeroRarity.props(HeroRarity.EPIC).fireResistant().durability(type.getDurability(DURABILITY))));
	}

	private static Item weapon(String path, ViltrumiteWeaponItem.Special special, HeroRarity rarity, int damage, float speed, double reach) {
		ItemAttributeModifiers mods = SwordItem.createAttributes(TIER, damage, speed);
		if (reach > 0) {
			mods = mods.withModifierAdded(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(ProjectHeroMod.id("viltrumite_reach"), reach,
					AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
		}
		return item(path, new ViltrumiteWeaponItem(special, HeroRarity.props(rarity).fireResistant().attributes(mods)));
	}

	private static Item item(String path, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)), item);
	}

	private static Holder<ArmorMaterial> material(String name, int chest, float toughness) {
		return Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL, ResourceKey.create(Registries.ARMOR_MATERIAL, ProjectHeroMod.id(name)),
				new ArmorMaterial(Map.of(ArmorItem.Type.HELMET, 3, ArmorItem.Type.CHESTPLATE, chest, ArmorItem.Type.LEGGINGS, 6, ArmorItem.Type.BOOTS, 3,
						ArmorItem.Type.BODY, chest), 16, SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.of(ViltrumItems.VILTRUMITE_PLATING),
						List.of(new ArmorMaterial.Layer(ProjectHeroMod.id(name))), toughness, 0.15f));
	}
}
