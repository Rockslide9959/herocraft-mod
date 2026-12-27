package com.projecthero.mod.ironman.suit;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * v0.18.11 (user: "after the house party protocol all suits that were used should take 10 minutes to repair ... because of the heavy duty nature"):
 * the mark a suit gets when it comes to a House Party. It is written on its chestplate, so it goes wherever the suit goes, and only a full repair
 * takes it off ({@code IronManEnergy.repairSeconds} reads it).
 */
public final class PartyWear {
	private static final String KEY = "projecthero_party_worn";

	private PartyWear() {
	}

	public static boolean on(ItemStack chest) {
		CustomData data = chest == null ? null : chest.get(DataComponents.CUSTOM_DATA);
		return data != null && data.contains(KEY);
	}

	public static void mark(ItemStack chest) {
		if (!chest.isEmpty() && !on(chest)) {
			CustomData.update(DataComponents.CUSTOM_DATA, chest, tag -> tag.putBoolean(KEY, true));
		}
	}

	public static void clear(ItemStack chest) {
		if (on(chest)) {
			CustomData.update(DataComponents.CUSTOM_DATA, chest, tag -> tag.remove(KEY));
		}
	}
}
