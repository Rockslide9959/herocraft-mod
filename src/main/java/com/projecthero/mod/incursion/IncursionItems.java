package com.projecthero.mod.incursion;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;
import com.projecthero.mod.incursion.entity.DamnedSoulEntity;
import com.projecthero.mod.incursion.entity.DoombotCaptainEntity;
import com.projecthero.mod.incursion.entity.HeliodorBoltEntity;
import com.projecthero.mod.incursion.entity.HexEntity;
import com.projecthero.mod.incursion.entity.IncursionDoomEntity;
import com.projecthero.mod.incursion.latveria.FormBlock;
import com.projecthero.mod.incursion.latveria.ThroneBlock;
import com.projecthero.mod.incursion.entity.HeliodorEntity;
import com.projecthero.mod.incursion.entity.HaazarethEntity;
import com.projecthero.mod.incursion.entity.EmeraldEntity;
import com.projecthero.mod.incursion.entity.AmethystEntity;
import com.projecthero.mod.incursion.entity.WitchHexEntity;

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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** v0.18.11: The Incursion's machine, items and entities. */
public final class IncursionItems {
	public static MultiverseGateBlock GATE;
	/** v0.18.11, Latveria: Doom's green cloth and green-painted steel. */
	public static Block CLOTH, PLATE, TROPHY, THRONE, FORM;
	public static net.minecraft.world.level.block.entity.BlockEntityType<ThroneBlock.Entity> THRONE_ENTITY;
	public static Item CLOTH_ITEM, PLATE_ITEM, TROPHY_ITEM;
	public static Item GATE_ITEM, SHARD, HELIODOR_EGG, EMERALD_EGG, AMETHYST_EGG;

	public static final EntityType<HeliodorEntity> HELIODOR = entity("heliodor", EntityType.Builder.<HeliodorEntity>of(HeliodorEntity::new, MobCategory.MONSTER)
			.sized(0.6f, 1.9f).eyeHeight(1.65f).fireImmune().noSave().clientTrackingRange(10).updateInterval(1).build("heliodor"));
	public static final EntityType<HeliodorBoltEntity> BOLT = entity("heliodor_bolt", EntityType.Builder.<HeliodorBoltEntity>of(HeliodorBoltEntity::new, MobCategory.MISC)
			.sized(0.4f, 0.4f).noSave().clientTrackingRange(8).updateInterval(1).build("heliodor_bolt"));

	public static final EntityType<HexEntity> HEX = entity("doom_hex", EntityType.Builder.<HexEntity>of(HexEntity::new, MobCategory.MISC)
			.sized(0.4f, 0.4f).fireImmune().noSave().clientTrackingRange(10).updateInterval(20).build("doom_hex"));
	public static final EntityType<IncursionDoomEntity> DOOM = entity("incursion_doom", EntityType.Builder.<IncursionDoomEntity>of(IncursionDoomEntity::new, MobCategory.MONSTER)
			.sized(0.75f, 2.2f).eyeHeight(1.95f).fireImmune().noSave().clientTrackingRange(12).updateInterval(1).build("incursion_doom"));
	public static final EntityType<DamnedSoulEntity> SOUL = entity("latverian_soul", EntityType.Builder.<DamnedSoulEntity>of(DamnedSoulEntity::new, MobCategory.MONSTER)
			.sized(0.6f, 1.8f).fireImmune().noSave().clientTrackingRange(8).build("latverian_soul"));
	public static final EntityType<DoombotCaptainEntity> CAPTAIN = entity("doombot_captain", EntityType.Builder.<DoombotCaptainEntity>of(DoombotCaptainEntity::new, MobCategory.MONSTER)
			.sized(0.85f, 2.4f).eyeHeight(2.15f).fireImmune().noSave().clientTrackingRange(10).build("doombot_captain"));

	public static final EntityType<EmeraldEntity> EMERALD = entity("emerald", EntityType.Builder.<EmeraldEntity>of(EmeraldEntity::new, MobCategory.MONSTER)
			.sized(0.6f, 1.9f).eyeHeight(1.65f).fireImmune().noSave().clientTrackingRange(10).updateInterval(1).build("emerald"));
	public static final EntityType<AmethystEntity> AMETHYST = entity("amethyst", EntityType.Builder.<AmethystEntity>of(AmethystEntity::new, MobCategory.MONSTER)
			.sized(0.6f, 1.9f).eyeHeight(1.65f).fireImmune().noSave().clientTrackingRange(10).updateInterval(1).build("amethyst"));
	public static final EntityType<WitchHexEntity> WITCH_HEX = entity("witch_hex", EntityType.Builder.<WitchHexEntity>of(WitchHexEntity::new, MobCategory.MISC)
			.sized(0.4f, 0.4f).fireImmune().noSave().clientTrackingRange(8).updateInterval(20).build("witch_hex"));

	private IncursionItems() {
	}

	static void initialize() {
		GATE = Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id("multiverse_gate")),
				new MultiverseGateBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 1200.0f).requiresCorrectToolForDrops()
						.sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> 9)));
		GATE_ITEM = item("multiverse_gate", new BlockItem(GATE, new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
		CLOTH = Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id("latverian_cloth")),
				new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(0.8f).sound(SoundType.WOOL)));
		PLATE = Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id("latverian_plate")),
				new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(3.0f, 6.0f).requiresCorrectToolForDrops().sound(SoundType.METAL)));
		TROPHY = Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id("doom_trophy")),
				new DoomTrophyBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 1200.0f).sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> 7)));
		BlockBehaviour.Properties castle = BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(-1, 3600000).noLootTable().noOcclusion().isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false).sound(SoundType.DEEPSLATE);
		THRONE = Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id("latverian_throne")), new ThroneBlock(castle));
		FORM = Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id("latverian_form")), new FormBlock(castle));
		THRONE_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("latverian_throne"), net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(ThroneBlock.Entity::new, THRONE).build(null));
		TROPHY_ITEM = item("doom_trophy", new BlockItem(TROPHY, new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
		CLOTH_ITEM = item("latverian_cloth", new BlockItem(CLOTH, new Item.Properties()));
		PLATE_ITEM = item("latverian_plate", new BlockItem(PLATE, new Item.Properties()));
		SHARD = item("latverian_shard", new LatverianShardItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant()));
		HELIODOR_EGG = item("heliodor_spawn_egg", new SpawnEggItem(HELIODOR, 0x2B0A10, 0xE0202C, new Item.Properties()));
		FabricDefaultAttributeRegistry.register(EMERALD, HaazarethEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(AMETHYST, HaazarethEntity.createAttributes());
		EMERALD_EGG = item("emerald_witch_spawn_egg", new SpawnEggItem(EMERALD, 0x0B2A14, 0x2FE05A, new Item.Properties()));
		AMETHYST_EGG = item("amethyst_witch_spawn_egg", new SpawnEggItem(AMETHYST, 0x0B1030, 0x3F6FFF, new Item.Properties()));
		FabricDefaultAttributeRegistry.register(DOOM, IncursionDoomEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(SOUL, DamnedSoulEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(CAPTAIN, DoombotEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(HELIODOR, HeliodorEntity.createAttributes());
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(GATE_ITEM);
		output.accept(SHARD);
		output.accept(TROPHY_ITEM);
		output.accept(CLOTH_ITEM);
		output.accept(PLATE_ITEM);
		output.accept(HELIODOR_EGG);
		output.accept(EMERALD_EGG);
		output.accept(AMETHYST_EGG);
		com.projecthero.mod.incursion.battleworld.BattleworldItems.addToCreativeTab(output);
		com.projecthero.mod.incursion.other.OtherItems.addToCreativeTab(output);
	}

	private static Item item(String path, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)), item);
	}

	private static <T extends Entity> EntityType<T> entity(String path, EntityType<T> type) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path)), type);
	}
}
