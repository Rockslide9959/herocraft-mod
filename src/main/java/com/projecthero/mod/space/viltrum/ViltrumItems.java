package com.projecthero.mod.space.viltrum;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.item.SpaceMaterialItem;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/**
 * v0.18.7 Planet Viltrum (docs/VILTRUM_PLANET_REFERENCE.md): the three items of the way to Viltrum.
 *
 * <ul>
 *   <li>{@code viltrumite_plating}: dropped by every Viltrumite (the invasion's loot tables).</li>
 *   <li>{@code coordinate_fragment}: one from each named Viltrumite boss.</li>
 *   <li>{@code viltrum_star_chart}: 4 fragments + 4 plating + a recovery compass. Use it: Viltrum unlocks in the rocket for you and
 *       your squad ({@link ViltrumUnlock}). Never used up.</li>
 * </ul>
 * They sit in the Space creative tab.
 */
public final class ViltrumItems {
	public static Item VILTRUMITE_PLATING, COORDINATE_FRAGMENT, VILTRUM_STAR_CHART;

	private ViltrumItems() {
	}

	public static void initialize() {
		VILTRUMITE_PLATING = register("viltrumite_plating", new SpaceMaterialItem(new Item.Properties().rarity(Rarity.UNCOMMON), "viltrumite_plating"));
		COORDINATE_FRAGMENT = register("coordinate_fragment", new SpaceMaterialItem(new Item.Properties().rarity(Rarity.RARE).fireResistant(), "coordinate_fragment"));
		VILTRUM_STAR_CHART = register("viltrum_star_chart", new ViltrumStarChartItem(new Item.Properties().rarity(Rarity.EPIC).stacksTo(1).fireResistant()));
		ItemGroupEvents.modifyEntriesEvent(com.projecthero.mod.space.SpaceItems.TAB_KEY).register(e -> {
			e.accept(VILTRUMITE_PLATING);
			e.accept(COORDINATE_FRAGMENT);
			e.accept(VILTRUM_STAR_CHART);
		});
	}

	private static <T extends Item> T register(String path, T item) {
		return Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(path), item);
	}
}
