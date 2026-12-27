package com.projecthero.mod.city.lair;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/** City v2 part 6: the maps to the hidden bases. */
public final class LairItems {
	/** One clue. */
	public static final Item TORN_BASE_MAP = make("torn_base_map", new LairMapItem(false, new Item.Properties().stacksTo(16)));
	/** The way there. */
	public static final Item BASE_MAP = make("base_map", new LairMapItem(true, new Item.Properties().stacksTo(1)));

	private LairItems() {
	}

	public static void initialize() {
	}

	private static Item make(String id, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(id)), item);
	}
}
