package com.projecthero.mod.abyssalrig.item;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.loot.HeroRarity;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;

/**
 * v0.18.7: the Abyssal Research Rig's items -- {@link #ABYSSAL_HARPOON} (the boss's themed tech reward) and
 * {@link #TORPEDO} (only the look of Doctor Benthos's torpedoes; not in the creative tab).
 */
public final class RigItems {
	public static Item ABYSSAL_HARPOON;
	public static Item TORPEDO;

	private RigItems() {
	}

	public static void initialize() {
		ABYSSAL_HARPOON = item("abyssal_harpoon", new AbyssalHarpoonItem(HeroRarity.props(HeroRarity.LEGENDARY).stacksTo(1).fireResistant()));
		TORPEDO = item("rig_torpedo", new Item(new Item.Properties()));
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(ABYSSAL_HARPOON);
	}

	private static Item item(String path, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)), item);
	}
}
