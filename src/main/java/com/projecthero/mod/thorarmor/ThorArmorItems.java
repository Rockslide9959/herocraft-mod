package com.projecthero.mod.thorarmor;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.armor.ArmorVisualDefinition;
import com.projecthero.mod.armor.SuperheroArmorVisuals;
import com.projecthero.mod.item.ModArmorMaterials;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** Items and visual registration for Thor's Armour (v0.12.32). */
public final class ThorArmorItems {
	public static ThorArmorItem CHESTPLATE;
	public static ThorArmorItem LEGGINGS;
	public static ThorArmorItem BOOTS;

	private ThorArmorItems() {
	}

	public static void initialize() {
		CHESTPLATE = register("thor_armor_chestplate", ArmorItem.Type.CHESTPLATE);
		LEGGINGS = register("thor_armor_leggings", ArmorItem.Type.LEGGINGS);
		BOOTS = register("thor_armor_boots", ArmorItem.Type.BOOTS);

		// v0.18.3: one visual per ThorSuit (the N screen's Suit section) -- the same model, a different texture each
		for (ThorSuit suit : ThorSuit.values()) {
			SuperheroArmorVisuals.register(suit.setId(), new ArmorVisualDefinition(
					ProjectHeroMod.id("geo/thor.geo.json"),
					ProjectHeroMod.id("textures/armor/" + suit.setId() + ".png"),
					SuperheroArmorVisuals.SHARED_ANIMATION));
		}
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(CHESTPLATE);
		output.accept(LEGGINGS);
		output.accept(BOOTS);
	}

	private static ThorArmorItem register(String path, ArmorItem.Type type) {
		ThorArmorItem item = new ThorArmorItem(ModArmorMaterials.THOR_ARMOUR, type, // v0.14.15: diamond level
				new Item.Properties().rarity(Rarity.EPIC).durability(type.getDurability(33)));
		return Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(path), item);
	}
}
