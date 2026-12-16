package com.projecthero.mod.kree.item;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.kree.block.KreeBlocks;
import com.projecthero.mod.loot.HeroRarity;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;

/**
 * v0.18.7: the Kree Warship's items -- the {@link #POWER_CELL} that wakes the armoury's console, the soldiers' drained
 * {@link #KREE_RIFLE} (a trophy), and the ship's reward, the commander's {@link #STARFORCE_HAMMER}.
 */
public final class KreeItems {
	public static Item POWER_CELL;
	public static Item KREE_RIFLE;
	public static Item STARFORCE_HAMMER;

	private KreeItems() {
	}

	public static void initialize() {
		POWER_CELL = item("kree_power_cell", new KreeHintItem(HeroRarity.props(HeroRarity.UNCOMMON).stacksTo(4), "kree_power_cell"));
		KREE_RIFLE = item("kree_rifle", new KreeHintItem(HeroRarity.props(HeroRarity.UNCOMMON).stacksTo(1), "kree_rifle"));
		STARFORCE_HAMMER = item("starforce_hammer", new StarforceHammerItem(Tiers.NETHERITE, HeroRarity.props(HeroRarity.LEGENDARY).stacksTo(1)
				.fireResistant().durability(2400).attributes(SwordItem.createAttributes(Tiers.NETHERITE, StarforceHammerItem.DAMAGE_BONUS,
						StarforceHammerItem.SPEED))));
	}

	public static Item[] infoItems() {
		return new Item[] { POWER_CELL, KREE_RIFLE, STARFORCE_HAMMER };
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(STARFORCE_HAMMER);
		output.accept(POWER_CELL);
		output.accept(KREE_RIFLE);
		KreeBlocks.addToCreativeTab(output);
	}

	private static Item item(String path, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)), item);
	}
}
