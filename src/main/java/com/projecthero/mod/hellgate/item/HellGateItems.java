package com.projecthero.mod.hellgate.item;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.hellgate.block.HellGateBlocks;
import com.projecthero.mod.loot.HeroRarity;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;

/** v0.18.7: the Hell Gate's two rewards -- the Chain of Damnation (Mephisto's drop) and the Ghost Rider's Torn Contract. */
public final class HellGateItems {
	public static Item CHAIN_OF_DAMNATION;
	public static Item TORN_CONTRACT;

	private HellGateItems() {
	}

	public static void initialize() {
		CHAIN_OF_DAMNATION = item("chain_of_damnation", new ChainOfDamnationItem(Tiers.NETHERITE,
				HeroRarity.props(HeroRarity.LEGENDARY).fireResistant().attributes(SwordItem.createAttributes(Tiers.NETHERITE, 4, -2.6f))));
		TORN_CONTRACT = item("torn_contract", new TornContractItem(HeroRarity.props(HeroRarity.LEGENDARY).stacksTo(1).fireResistant()));
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(CHAIN_OF_DAMNATION);
		output.accept(TORN_CONTRACT);
		HellGateBlocks.addToCreativeTab(output);
	}

	private static Item item(String path, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)), item);
	}
}
