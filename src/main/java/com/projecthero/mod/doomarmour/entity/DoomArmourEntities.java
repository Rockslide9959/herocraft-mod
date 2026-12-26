package com.projecthero.mod.doomarmour.entity;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Vex;

/** v0.18.11: what a player in Doom's Armour calls up. None of them is ever saved. */
public final class DoomArmourEntities {
	public static final EntityType<LegionBotEntity> LEGION_BOT = register("doom_legion_bot", EntityType.Builder.<LegionBotEntity>of(LegionBotEntity::new, MobCategory.MISC)
			.sized(0.6f, 1.8f).eyeHeight(1.62f).fireImmune().noSave().clientTrackingRange(10).build("doom_legion_bot"));
	public static final EntityType<MysticImpEntity> MYSTIC_IMP = register("doom_mystic_imp", EntityType.Builder.<MysticImpEntity>of(MysticImpEntity::new, MobCategory.MISC)
			.sized(0.4f, 0.8f).eyeHeight(0.51875f).fireImmune().noSave().clientTrackingRange(8).build("doom_mystic_imp"));
	public static final EntityType<DoomTimeCloneEntity> TIME_CLONE = register("doom_time_clone", EntityType.Builder.<DoomTimeCloneEntity>of(DoomTimeCloneEntity::new, MobCategory.MISC)
			.sized(0.6f, 1.8f).eyeHeight(1.62f).fireImmune().noSave().clientTrackingRange(10).build("doom_time_clone"));

	private DoomArmourEntities() {
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(LEGION_BOT, DoombotEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(MYSTIC_IMP, Vex.createAttributes());
		FabricDefaultAttributeRegistry.register(TIME_CLONE, DoomTimeCloneEntity.createAttributes());
	}

	private static <T extends Entity> EntityType<T> register(String path, EntityType<T> type) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path)), type);
	}
}
