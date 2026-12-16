package com.projecthero.mod.leviathan;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.leviathan.entity.BoneLeviathanBoss;
import com.projecthero.mod.leviathan.entity.BoneSpearEntity;
import com.projecthero.mod.leviathan.entity.DrownedCultist;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * v0.18.7: Leviathan's Graveyard's creatures. The drowned cultists are player-model humans in detailed skins (three
 * looks); the boss, the Bone Leviathan, has its own GeckoLib body; its bone spears are thrown items. None spawns
 * naturally.
 */
public final class LeviathanEntityTypes {
	public static final EntityType<DrownedCultist> CULTIST = register("drowned_cultist",
			EntityType.Builder.<DrownedCultist>of(DrownedCultist::new, MobCategory.MONSTER)
					.sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10).build("drowned_cultist"));

	/** The Bone Leviathan: the box is the neck's base in its heart pool; the model rises about 9 blocks over it. */
	public static final EntityType<BoneLeviathanBoss> BONE_LEVIATHAN = register("bone_leviathan",
			EntityType.Builder.<BoneLeviathanBoss>of(BoneLeviathanBoss::new, MobCategory.MONSTER)
					.sized(3.0f, 8.0f).eyeHeight(7.2f).fireImmune().clientTrackingRange(14).build("bone_leviathan"));

	public static final EntityType<BoneSpearEntity> BONE_SPEAR = register("bone_spear",
			EntityType.Builder.<BoneSpearEntity>of(BoneSpearEntity::new, MobCategory.MISC)
					.sized(0.4f, 0.4f).clientTrackingRange(8).updateInterval(2).build("bone_spear"));

	private LeviathanEntityTypes() {
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(CULTIST, DrownedCultist.createAttributes());
		FabricDefaultAttributeRegistry.register(BONE_LEVIATHAN, BoneLeviathanBoss.createAttributes());
	}

	private static <T extends Entity> EntityType<T> register(String path, EntityType<T> type) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path)), type);
	}
}
