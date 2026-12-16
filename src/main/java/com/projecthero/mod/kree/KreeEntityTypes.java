package com.projecthero.mod.kree;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.kree.entity.KreeCommanderBoss;
import com.projecthero.mod.kree.entity.KreeSoldier;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * v0.18.7: the Kree Warship's people. The soldiers are player-model aliens in detailed skins; the commander, the boss, has
 * his own GeckoLib body. None spawns naturally. Their bolts are the space mobs' {@code SpaceBoltEntity} in the ship's colour.
 */
public final class KreeEntityTypes {
	public static final EntityType<KreeSoldier> SOLDIER = register("kree_soldier",
			EntityType.Builder.<KreeSoldier>of(KreeSoldier::new, MobCategory.MONSTER)
					.sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10).build("kree_soldier"));

	/** Commander Kal-Vorr: 2.9 blocks (the geo model is authored at that size). */
	public static final EntityType<KreeCommanderBoss> COMMANDER = register("kree_commander",
			EntityType.Builder.<KreeCommanderBoss>of(KreeCommanderBoss::new, MobCategory.MONSTER)
					.sized(1.0f, 2.9f).eyeHeight(2.5f).fireImmune().clientTrackingRange(12).build("kree_commander"));

	private KreeEntityTypes() {
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(SOLDIER, KreeSoldier.createAttributes());
		FabricDefaultAttributeRegistry.register(COMMANDER, KreeCommanderBoss.createAttributes());
	}

	private static <T extends Entity> EntityType<T> register(String path, EntityType<T> type) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path)), type);
	}
}
