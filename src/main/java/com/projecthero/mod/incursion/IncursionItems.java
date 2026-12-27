package com.projecthero.mod.incursion;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.incursion.entity.HeliodorBoltEntity;
import com.projecthero.mod.incursion.entity.HeliodorEntity;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** v0.18.11: The Incursion's machine, items and entities. */
public final class IncursionItems {
	public static MultiverseGateBlock GATE;
	public static Item GATE_ITEM, SHARD, HELIODOR_EGG;

	public static final EntityType<HeliodorEntity> HELIODOR = entity("heliodor", EntityType.Builder.<HeliodorEntity>of(HeliodorEntity::new, MobCategory.MONSTER)
			.sized(0.6f, 1.9f).eyeHeight(1.65f).fireImmune().noSave().clientTrackingRange(10).updateInterval(1).build("heliodor"));
	public static final EntityType<HeliodorBoltEntity> BOLT = entity("heliodor_bolt", EntityType.Builder.<HeliodorBoltEntity>of(HeliodorBoltEntity::new, MobCategory.MISC)
			.sized(0.4f, 0.4f).noSave().clientTrackingRange(8).updateInterval(1).build("heliodor_bolt"));

	private IncursionItems() {
	}

	static void initialize() {
		GATE = Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id("multiverse_gate")),
				new MultiverseGateBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 1200.0f).requiresCorrectToolForDrops()
						.sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> 9)));
		GATE_ITEM = item("multiverse_gate", new BlockItem(GATE, new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
		SHARD = item("latverian_shard", new LatverianShardItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant()));
		HELIODOR_EGG = item("heliodor_spawn_egg", new SpawnEggItem(HELIODOR, 0x2B0A10, 0xE0202C, new Item.Properties()));
		FabricDefaultAttributeRegistry.register(HELIODOR, HeliodorEntity.createAttributes());
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(GATE_ITEM);
		output.accept(SHARD);
		output.accept(HELIODOR_EGG);
	}

	private static Item item(String path, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)), item);
	}

	private static <T extends Entity> EntityType<T> entity(String path, EntityType<T> type) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path)), type);
	}
}
