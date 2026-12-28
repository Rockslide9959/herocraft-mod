package com.projecthero.mod.incursion.other;

import java.util.List;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** v0.18.11: what the other Earth brings: the Superior Spider-Man, his webs and Spider-Bots, his suit and his four arms, and the lift to his laboratory. */
public final class OtherItems {
	public static final EntityType<SuperiorEntity> SUPERIOR = entity("superior_spider_man", EntityType.Builder.<SuperiorEntity>of(SuperiorEntity::new, MobCategory.MONSTER)
			.sized(0.6f, 1.8f).eyeHeight(1.62f).fireImmune().noSave().clientTrackingRange(12).updateInterval(1).build("superior_spider_man"));
	public static final EntityType<SuperiorWebEntity> WEB = entity("superior_web", EntityType.Builder.<SuperiorWebEntity>of(SuperiorWebEntity::new, MobCategory.MISC)
			.sized(0.4f, 0.4f).fireImmune().noSave().clientTrackingRange(8).updateInterval(1).build("superior_web"));
	public static final EntityType<SpiderBotEntity> BOT = entity("spider_bot", EntityType.Builder.<SpiderBotEntity>of(SpiderBotEntity::new, MobCategory.MISC)
			.sized(0.5f, 0.35f).fireImmune().noSave().clientTrackingRange(8).updateInterval(2).build("spider_bot"));

	/** Between netherite and the Viltrumites' armour. */
	public static final Holder<ArmorMaterial> MATERIAL = Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL, ProjectHeroMod.id("superior_suit"),
			new ArmorMaterial(Map.of(ArmorItem.Type.BOOTS, 3, ArmorItem.Type.LEGGINGS, 6, ArmorItem.Type.CHESTPLATE, 8, ArmorItem.Type.HELMET, 4, ArmorItem.Type.BODY, 11), 15,
					SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(Items.NETHERITE_SCRAP), List.of(new ArmorMaterial.Layer(ProjectHeroMod.id("superior_suit"))), 3.0f, 0.1f));
	public static final int DURABILITY = 40;

	public static Block LIFT;
	public static Item MASK, TOP, LEGS, BOOTS, ARMS, EGG;

	private OtherItems() {
	}

	static void initialize() {
		LIFT = Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id("superior_lift")),
				new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(-1, 3600000).noLootTable().sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 13)));
		MASK = suit("superior_mask", ArmorItem.Type.HELMET);
		TOP = suit("superior_top", ArmorItem.Type.CHESTPLATE);
		LEGS = suit("superior_legs", ArmorItem.Type.LEGGINGS);
		BOOTS = suit("superior_boots", ArmorItem.Type.BOOTS);
		ARMS = item("superior_arms", new SuperiorArmsItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
		EGG = item("superior_spider_man_spawn_egg", new SpawnEggItem(SUPERIOR, 0x9C0A10, 0x15161A, new Item.Properties()));
		FabricDefaultAttributeRegistry.register(SUPERIOR, SuperiorEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(BOT, SpiderBotEntity.createAttributes());
	}

	public static List<Item> suit() {
		return List.of(MASK, TOP, LEGS, BOOTS);
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		suit().forEach(output::accept);
		output.accept(ARMS);
		output.accept(com.projecthero.mod.incursion.machines.MachineItems.SIGNAL);
		output.accept(EGG);
	}

	private static Item suit(String path, ArmorItem.Type type) {
		return item(path, new SuperiorSuitItem(MATERIAL, type, new Item.Properties().rarity(Rarity.EPIC).fireResistant().durability(type.getDurability(DURABILITY))));
	}

	private static Item item(String path, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)), item);
	}

	private static <T extends Entity> EntityType<T> entity(String path, EntityType<T> type) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path)), type);
	}
}
