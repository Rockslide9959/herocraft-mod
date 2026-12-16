package com.projecthero.mod.atlantis.item;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.atlantis.block.AtlantisBlocks;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** v0.18.7: the Sunken City's item -- the Crown of the Deep (Charybdis's guaranteed drop). */
public final class AtlantisItems {
	public static CrownOfTheDeepItem CROWN_OF_THE_DEEP;

	private AtlantisItems() {
	}

	public static void initialize() {
		CROWN_OF_THE_DEEP = Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id("crown_of_the_deep")),
				new CrownOfTheDeepItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(CROWN_OF_THE_DEEP);
		AtlantisBlocks.addToCreativeTab(output);
	}
}
