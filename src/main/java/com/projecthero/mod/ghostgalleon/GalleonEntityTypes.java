package com.projecthero.mod.ghostgalleon;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ghostgalleon.entity.GhostCaptainBoss;
import com.projecthero.mod.ghostgalleon.entity.GhostPirate;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** v0.18.7 Ghost Galleon: the Ghost Pirates and their captain (the drowned sailors are vanilla Drowned). */
public final class GalleonEntityTypes {
	public static EntityType<GhostPirate> GHOST_PIRATE;
	public static EntityType<GhostCaptainBoss> GHOST_CAPTAIN;

	private GalleonEntityTypes() {
	}

	public static void initialize() {
		GHOST_PIRATE = Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id("ghost_pirate"),
				EntityType.Builder.of(GhostPirate::new, MobCategory.MONSTER).sized(0.6f, 1.9f).clientTrackingRange(8).build("ghost_pirate"));
		FabricDefaultAttributeRegistry.register(GHOST_PIRATE, GhostPirate.createAttributes());
		GHOST_CAPTAIN = Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id("ghost_captain"),
				EntityType.Builder.of(GhostCaptainBoss::new, MobCategory.MONSTER).sized(0.75f, 2.3f).clientTrackingRange(10).build("ghost_captain"));
		FabricDefaultAttributeRegistry.register(GHOST_CAPTAIN, GhostCaptainBoss.createAttributes());
	}
}
