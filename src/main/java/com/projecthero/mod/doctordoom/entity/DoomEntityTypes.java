package com.projecthero.mod.doctordoom.entity;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** v0.18.7: Doctor Doom, his Doombots, the rift cores (anchors, tethers, the vault lock), the rifts and his projectiles. */
public final class DoomEntityTypes {
	public static final EntityType<DoctorDoomEntity> DOCTOR_DOOM = register("doctor_doom",
			EntityType.Builder.<DoctorDoomEntity>of(DoctorDoomEntity::new, MobCategory.MONSTER)
					.sized(0.6f, 1.8f).eyeHeight(1.62f).fireImmune().clientTrackingRange(16).build("doctor_doom"));

	public static final EntityType<DoombotEntity> DOOMBOT = register("doombot",
			EntityType.Builder.<DoombotEntity>of(DoombotEntity::new, MobCategory.MONSTER)
					.sized(0.6f, 1.8f).eyeHeight(1.62f).fireImmune().clientTrackingRange(10).build("doombot"));

	public static final EntityType<DoomCoreEntity> CORE = register("doom_core",
			EntityType.Builder.<DoomCoreEntity>of(DoomCoreEntity::new, MobCategory.MISC)
					.sized(1.4f, 1.4f).fireImmune().clientTrackingRange(16).build("doom_core"));

	public static final EntityType<DoomRiftEntity> RIFT = register("doom_rift",
			EntityType.Builder.<DoomRiftEntity>of(DoomRiftEntity::new, MobCategory.MISC)
					.sized(1.0f, 3.0f).fireImmune().clientTrackingRange(16).updateInterval(10).build("doom_rift"));

	public static final EntityType<DoomProjectileEntity> PROJECTILE = register("doom_projectile",
			EntityType.Builder.<DoomProjectileEntity>of(DoomProjectileEntity::new, MobCategory.MISC)
					.sized(0.4f, 0.4f).fireImmune().clientTrackingRange(10).updateInterval(1).noSave().build("doom_projectile"));

	private DoomEntityTypes() {
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(DOCTOR_DOOM, DoctorDoomEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(DOOMBOT, DoombotEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(CORE, DoomCoreEntity.createAttributes());
	}

	private static <T extends Entity> EntityType<T> register(String path, EntityType<T> type) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path)), type);
	}
}
