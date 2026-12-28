package com.projecthero.mod.incursion.battleworld;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.incursion.entity.LoadEntity;
import com.projecthero.mod.incursion.entity.WarSoldierEntity;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** v0.18.11: the items of Battleworld (Doom Tokens and the three runes) and what walks and is carried there. */
public final class BattleworldItems {
	public static final EntityType<WarSoldierEntity> SOLDIER = entity("war_soldier", EntityType.Builder.<WarSoldierEntity>of(WarSoldierEntity::new, MobCategory.MONSTER)
			.sized(0.6f, 1.9f).eyeHeight(1.65f).noSave().clientTrackingRange(8).build("war_soldier"));
	public static final EntityType<LoadEntity> LOAD = entity("battleworld_load", EntityType.Builder.<LoadEntity>of(LoadEntity::new, MobCategory.MISC)
			.sized(0.5f, 0.5f).fireImmune().noSave().clientTrackingRange(10).updateInterval(1).build("battleworld_load"));

	public static Item MARK, DASH, FIRE, SHIELD;

	private BattleworldItems() {
	}

	static void initialize() {
		FabricDefaultAttributeRegistry.register(SOLDIER, WarSoldierEntity.createAttributes());
		MARK = item("doom_mark", new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
		DASH = item("rune_of_dash", new RuneItem(RuneItem.DASH, new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
		FIRE = item("rune_of_fire", new RuneItem(RuneItem.FIRE, new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
		SHIELD = item("rune_of_shield", new RuneItem(RuneItem.SHIELD, new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(MARK);
		output.accept(DASH);
		output.accept(FIRE);
		output.accept(SHIELD);
	}

	private static Item item(String path, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)), item);
	}

	private static <T extends Entity> EntityType<T> entity(String path, EntityType<T> type) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path)), type);
	}
}
