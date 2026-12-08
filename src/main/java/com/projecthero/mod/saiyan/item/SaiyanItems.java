package com.projecthero.mod.saiyan.item;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** v0.17.3: the Saiyan's items, both crafted -- Saiyan Blood, and (v0.18.2) the Divine Ki Core. */
public final class SaiyanItems {
	public static Item SAIYAN_BLOOD;
	public static Item DIVINE_KI_CORE;

	private SaiyanItems() {
	}

	public static void initialize() {
		SAIYAN_BLOOD = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("saiyan_blood"),
				new SaiyanBloodItem(new Item.Properties().rarity(Rarity.EPIC)));
		DIVINE_KI_CORE = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("divine_ki_core"),
				new DivineKiCoreItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(SAIYAN_BLOOD);
		output.accept(DIVINE_KI_CORE);
	}
}
