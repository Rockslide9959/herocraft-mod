package com.projecthero.mod.incursion.machines;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** v0.18.11: what part 6 of The Incursion registers. */
public final class MachineItems {
	public static final EntityType<MachineEntity> MACHINE = Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id("incursion_machine")),
			EntityType.Builder.<MachineEntity>of(MachineEntity::new, MobCategory.MISC).sized(0.95f, 1.9f).fireImmune().noSave().clientTrackingRange(16).updateInterval(20).build("incursion_machine"));
	public static Item SIGNAL;

	private MachineItems() {
	}

	static void initialize() {
		SIGNAL = Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id("superior_signal")), new SuperiorSignalItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
	}
}
