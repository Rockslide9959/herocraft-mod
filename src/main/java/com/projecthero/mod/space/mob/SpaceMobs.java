package com.projecthero.mod.space.mob;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceGravity;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.ares.AresColossusEntity;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;

/**
 * v0.17.7 space travel, phase 3: the space mobs (SPACE_DESIGN section 7) and the Ares Colossus (section 8).
 *
 * <ul>
 *   <li><b>Lunar Drone Sentinel</b> -- Moon; a hovering humanoid robot that fires cyan energy bolts.</li>
 *   <li><b>Lost Astronaut</b>, <b>Dust Lurker</b>, <b>Hollow</b> (v0.18.2) -- the Moon's Highlands, Silver Dunes and Shadow Craters.</li>
 *   <li><b>Martian Raider</b> -- Mars; melee packs that ambush during dust storms.</li>
 *   <li><b>Cryo Stalker</b> -- icy moon; ice-armoured, freeze hits, invisible-ish while still on ice.</li>
 *   <li><b>Space Pirate</b> -- the asteroid belt; jetpack flier in zero g ({@link SpaceGravity#exempt}), strafing blaster.</li>
 *   <li><b>Ares Colossus</b> -- the Mars boss ({@code space.ares}).</li>
 * </ul>
 * All the mobs are player-model humanoids with their own skins ({@code scratchpad/space_v0177_phase3_assets.js}). None spawns
 * in the overworld: their only natural spawns are {@link SpaceMobSpawns}' rules in the space dimensions.
 */
public final class SpaceMobs {
	public static final EntityType<LunarSentinelEntity> LUNAR_SENTINEL = register("lunar_sentinel",
			EntityType.Builder.<LunarSentinelEntity>of(LunarSentinelEntity::new, MobCategory.MONSTER)
					.sized(0.6f, 1.9f).eyeHeight(1.7f).clientTrackingRange(10).build("lunar_sentinel"));

	public static final EntityType<MartianRaiderEntity> MARTIAN_RAIDER = register("martian_raider",
			EntityType.Builder.<MartianRaiderEntity>of(MartianRaiderEntity::new, MobCategory.MONSTER)
					.sized(0.6f, 1.9f).eyeHeight(1.7f).clientTrackingRange(10).build("martian_raider"));

	public static final EntityType<CryoStalkerEntity> CRYO_STALKER = register("cryo_stalker",
			EntityType.Builder.<CryoStalkerEntity>of(CryoStalkerEntity::new, MobCategory.MONSTER)
					.sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10).build("cryo_stalker"));

	public static final EntityType<SpacePirateEntity> SPACE_PIRATE = register("space_pirate",
			EntityType.Builder.<SpacePirateEntity>of(SpacePirateEntity::new, MobCategory.MONSTER)
					.sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10).build("space_pirate"));

	// v0.18.2 Moon update: Highlands, Silver Dunes, Shadow Craters
	public static final EntityType<LostAstronautEntity> LOST_ASTRONAUT = register("lost_astronaut",
			EntityType.Builder.<LostAstronautEntity>of(LostAstronautEntity::new, MobCategory.MONSTER)
					.sized(0.6f, 1.9f).eyeHeight(1.7f).clientTrackingRange(10).build("lost_astronaut"));

	public static final EntityType<DustLurkerEntity> DUST_LURKER = register("dust_lurker",
			EntityType.Builder.<DustLurkerEntity>of(DustLurkerEntity::new, MobCategory.MONSTER)
					.sized(0.6f, 1.9f).eyeHeight(1.6f).clientTrackingRange(10).build("dust_lurker"));

	public static final EntityType<HollowEntity> HOLLOW = register("hollow",
			EntityType.Builder.<HollowEntity>of(HollowEntity::new, MobCategory.MONSTER)
					.sized(0.65f, 2.3f).eyeHeight(2.1f).clientTrackingRange(10).build("hollow"));

	/** The Sentinels' and Pirates' energy bolt. */
	public static final EntityType<SpaceBoltEntity> SPACE_BOLT = register("space_bolt",
			EntityType.Builder.<SpaceBoltEntity>of(SpaceBoltEntity::new, MobCategory.MISC)
					.sized(0.25f, 0.25f).clientTrackingRange(6).updateInterval(10).noSave().build("space_bolt"));

	public static final EntityType<AresColossusEntity> ARES_COLOSSUS = register("ares_colossus",
			EntityType.Builder.<AresColossusEntity>of(AresColossusEntity::new, MobCategory.MONSTER)
					.sized(AresColossusEntity.WIDTH, AresColossusEntity.HEIGHT).eyeHeight(AresColossusEntity.HEIGHT * 0.86f)
					.fireImmune().clientTrackingRange(16).updateInterval(2).build("ares_colossus"));

	public static Item LUNAR_SENTINEL_EGG, MARTIAN_RAIDER_EGG, CRYO_STALKER_EGG, SPACE_PIRATE_EGG, ARES_COLOSSUS_EGG, LOST_ASTRONAUT_EGG, DUST_LURKER_EGG, HOLLOW_EGG;

	private SpaceMobs() {
	}

	/** Called from {@code SpaceMod.initialize} after {@code SpaceItems} (the eggs join the Space tab). */
	public static void initialize() {
		FabricDefaultAttributeRegistry.register(LUNAR_SENTINEL, LunarSentinelEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(MARTIAN_RAIDER, MartianRaiderEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(CRYO_STALKER, CryoStalkerEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(SPACE_PIRATE, SpacePirateEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ARES_COLOSSUS, AresColossusEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(LOST_ASTRONAUT, LostAstronautEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(DUST_LURKER, DustLurkerEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(HOLLOW, HollowEntity.createAttributes());
		HollowEntity.initialize();
		SpaceMobSounds.initialize();
		DustGrip.initialize(); // v0.18.2: class-loads the effect too

		LUNAR_SENTINEL_EGG = egg("lunar_sentinel_spawn_egg", new SpawnEggItem(LUNAR_SENTINEL, 0xC9D2DC, 0x37E6FF, new Item.Properties()));
		MARTIAN_RAIDER_EGG = egg("martian_raider_spawn_egg", new SpawnEggItem(MARTIAN_RAIDER, 0x8E3B24, 0xE9B04A, new Item.Properties()));
		CRYO_STALKER_EGG = egg("cryo_stalker_spawn_egg", new SpawnEggItem(CRYO_STALKER, 0xCFEFFF, 0x3E7FBF, new Item.Properties()));
		SPACE_PIRATE_EGG = egg("space_pirate_spawn_egg", new SpawnEggItem(SPACE_PIRATE, 0x3A3F4A, 0xE0402A, new Item.Properties()));
		ARES_COLOSSUS_EGG = egg("ares_colossus_spawn_egg", new SpawnEggItem(ARES_COLOSSUS, 0x6E2A1C, 0xFF3A3A, new Item.Properties()));
		LOST_ASTRONAUT_EGG = egg("lost_astronaut_spawn_egg", new SpawnEggItem(LOST_ASTRONAUT, 0xCFCCC2, 0xC8632A, new Item.Properties()));
		DUST_LURKER_EGG = egg("dust_lurker_spawn_egg", new SpawnEggItem(DUST_LURKER, 0xD9D8D0, 0x57534D, new Item.Properties()));
		HOLLOW_EGG = egg("hollow_spawn_egg", new SpawnEggItem(HOLLOW, 0x262A3A, 0x58C4FF, new Item.Properties()));

		// jetpacks: the Pirates fly on their own in space instead of drifting
		SpaceGravity.exempt(e -> e instanceof SpacePirateEntity || e instanceof LunarSentinelEntity);
		SpaceMobSpawns.initialize();
	}

	private static Item egg(String path, Item item) {
		Item i = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(path), item);
		SpaceItems.ALL.add(i);
		return i;
	}

	private static <T extends Entity> EntityType<T> register(String path, EntityType<T> type) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path)), type);
	}
}
