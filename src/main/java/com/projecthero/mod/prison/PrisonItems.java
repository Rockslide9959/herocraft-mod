package com.projecthero.mod.prison;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.loot.HeroRarity;
import com.projecthero.mod.prison.block.SecurityGateBlock;
import com.projecthero.mod.prison.item.PrisonKeycardItem;
import com.projecthero.mod.prison.item.RiotBatonItem;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;

/** v0.18.7 Supervillain Prison: the two keycards, the Shock Baton and the spawn eggs. */
public final class PrisonItems {
	public static Item SECURITY_KEYCARD;
	public static Item WARDEN_KEYCARD;
	public static Item SHOCK_BATON;
	public static Item INMATE_EGG;
	public static Item GUARD_EGG;
	public static Item IRONJAW_EGG;
	public static Item LIVEWIRE_EGG;
	public static Item MESMERA_EGG;
	public static Item SUBJECT_ZERO_EGG;

	private PrisonItems() {
	}

	public static void initialize() {
		SECURITY_KEYCARD = item("security_keycard", new PrisonKeycardItem(SecurityGateBlock.Lock.SECURITY,
				new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
		WARDEN_KEYCARD = item("warden_keycard", new PrisonKeycardItem(SecurityGateBlock.Lock.WARDEN,
				new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
		SHOCK_BATON = item("shock_baton", new RiotBatonItem(HeroRarity.props(HeroRarity.EPIC)));
		INMATE_EGG = item("escaped_convict_spawn_egg", new SpawnEggItem(PrisonEntities.INMATE, 0xE8761E, 0x3A3A3A, new Item.Properties()));
		GUARD_EGG = item("rogue_guard_spawn_egg", new SpawnEggItem(PrisonEntities.GUARD, 0x23324F, 0xC9B24A, new Item.Properties()));
		IRONJAW_EGG = item("ironjaw_spawn_egg", new SpawnEggItem(PrisonEntities.IRONJAW, 0xE8761E, 0x8E949C, new Item.Properties()));
		LIVEWIRE_EGG = item("livewire_spawn_egg", new SpawnEggItem(PrisonEntities.LIVEWIRE, 0x1C1C20, 0xFFE14A, new Item.Properties()));
		MESMERA_EGG = item("mesmera_spawn_egg", new SpawnEggItem(PrisonEntities.MESMERA, 0x4A1E6E, 0xD58CFF, new Item.Properties()));
		SUBJECT_ZERO_EGG = item("subject_zero_spawn_egg", new SpawnEggItem(PrisonEntities.SUBJECT_ZERO, 0xD9DDE2, 0x111114, new Item.Properties()));
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		for (Item i : new Item[] { SHOCK_BATON, SECURITY_KEYCARD, WARDEN_KEYCARD, INMATE_EGG, GUARD_EGG, IRONJAW_EGG, LIVEWIRE_EGG, MESMERA_EGG,
				SUBJECT_ZERO_EGG }) {
			output.accept(i);
		}
		output.accept(PrisonBlocks.SHOCK_FLOOR_ITEM);
		output.accept(PrisonBlocks.RUSTED_GRATE_ITEM);
		output.accept(PrisonBlocks.GATE_ITEM);
		output.accept(PrisonBlocks.BREAKER_ITEM);
		output.accept(PrisonBlocks.RELAY_ITEM);
	}

	private static Item item(String path, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)), item);
	}
}
