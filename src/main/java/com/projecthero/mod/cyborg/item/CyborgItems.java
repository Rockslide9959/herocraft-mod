package com.projecthero.mod.cyborg.item;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** v0.17.7 Cyborg revamp: the craftable Crude Mother Box (recipe {@code data/projecthero/recipe/crude_mother_box.json}). */
public final class CyborgItems {
	public static Item CRUDE_MOTHER_BOX;

	private CyborgItems() {
	}

	public static void initialize() {
		CRUDE_MOTHER_BOX = Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id("crude_mother_box")),
				new CrudeMotherBoxItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(CRUDE_MOTHER_BOX);
	}
}
