package com.projecthero.mod.atlantis;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.atlantis.entity.AtlanteanSoldier;
import com.projecthero.mod.atlantis.entity.CharybdisBoss;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * v0.18.7: the Sunken City's people. Atlantean soldiers (and their Tide Captain) are player-model humans in detailed skins;
 * Charybdis, the boss, has its own GeckoLib body. Neither spawns naturally.
 */
public final class AtlantisEntityTypes {
	public static final EntityType<AtlanteanSoldier> SOLDIER = register("atlantean_soldier",
			EntityType.Builder.<AtlanteanSoldier>of(AtlanteanSoldier::new, MobCategory.MONSTER)
					.sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10).build("atlantean_soldier"));

	/** Charybdis: a 2.6-wide body; the geo model's serpent tail trails well behind it. */
	public static final EntityType<CharybdisBoss> CHARYBDIS = register("charybdis",
			EntityType.Builder.<CharybdisBoss>of(CharybdisBoss::new, MobCategory.MONSTER)
					.sized(2.6f, 2.0f).eyeHeight(1.3f).clientTrackingRange(12).build("charybdis"));

	private AtlantisEntityTypes() {
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(SOLDIER, AtlanteanSoldier.createAttributes());
		FabricDefaultAttributeRegistry.register(CHARYBDIS, CharybdisBoss.createAttributes());
	}

	private static <T extends Entity> EntityType<T> register(String path, EntityType<T> type) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path)), type);
	}
}
