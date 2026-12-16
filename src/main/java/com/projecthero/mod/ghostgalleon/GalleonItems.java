package com.projecthero.mod.ghostgalleon;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ghostgalleon.item.CaptainsLogPageItem;
import com.projecthero.mod.ghostgalleon.item.CursedDoubloonItem;
import com.projecthero.mod.loot.HeroRarity;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;

/** v0.18.7 Ghost Galleon: the puzzle page and the captain's Cursed Doubloon. */
public final class GalleonItems {
	public static Item LOG_PAGE;
	public static Item CURSED_DOUBLOON;

	private GalleonItems() {
	}

	public static void initialize() {
		LOG_PAGE = item("captains_log_page", new CaptainsLogPageItem(new Item.Properties().stacksTo(16)));
		CURSED_DOUBLOON = item("cursed_doubloon", new CursedDoubloonItem(HeroRarity.props(HeroRarity.EPIC).stacksTo(1)));
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(CURSED_DOUBLOON);
		output.accept(LOG_PAGE);
		for (Item i : GalleonBlocks.items()) {
			output.accept(i);
		}
	}

	private static Item item(String path, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)), item);
	}
}
