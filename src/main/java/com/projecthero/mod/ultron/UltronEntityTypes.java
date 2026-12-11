package com.projecthero.mod.ultron;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ultron.entity.UltronDroneEntity;
import com.projecthero.mod.ultron.entity.UltronFistRocketEntity;
import com.projecthero.mod.ultron.entity.UltronHijackerEntity;
import com.projecthero.mod.ultron.entity.UltronLancerEntity;
import com.projecthero.mod.ultron.entity.UltronLaserBoltEntity;
import com.projecthero.mod.ultron.entity.UltronHeavyEntity;
import com.projecthero.mod.ultron.entity.UltronPrimeEntity;
import com.projecthero.mod.ultron.entity.UltronPylonEntity;
import com.projecthero.mod.ultron.entity.UltronSentinelDroneEntity;
import com.projecthero.mod.ultron.entity.UltronSentryEntity;
import com.projecthero.mod.ultron.entity.UltronSniperEntity;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * v0.15.12: the Ultron Uprising's entities. Each robot's base size is set here and its player model is drawn to the same
 * height ({@code UltronRobotRenderer}); the SCALE attribute grows the hit-box and the model together, so the constructors
 * call {@code refreshDimensions()}. v0.18.5 sizes: Drone 1.45 tall, Sentinel Drone 1.6 (stocky), Heavy 2.5 (x1.389, bulky),
 * Sniper Frame and Hijacker 1.9 (lanky / thin), Lancer 1.95, Prime and Sentry 3 (x1.667).
 */
public final class UltronEntityTypes {
	public static final EntityType<UltronDroneEntity> DRONE = register("ultron_drone",
			EntityType.Builder.<UltronDroneEntity>of(UltronDroneEntity::new, MobCategory.MONSTER)
					.sized(0.48f, 1.45f).eyeHeight(1.3f).clientTrackingRange(10).build("ultron_drone"));

	public static final EntityType<UltronSentinelDroneEntity> SENTINEL_DRONE = register("ultron_sentinel_drone",
			EntityType.Builder.<UltronSentinelDroneEntity>of(UltronSentinelDroneEntity::new, MobCategory.MONSTER)
					.sized(0.68f, 1.6f).eyeHeight(1.44f).clientTrackingRange(10).build("ultron_sentinel_drone"));

	public static final EntityType<UltronHeavyEntity> HEAVY = register("ultron_heavy",
			EntityType.Builder.<UltronHeavyEntity>of(UltronHeavyEntity::new, MobCategory.MONSTER)
					.sized(0.78f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10).build("ultron_heavy"));

	public static final EntityType<UltronSniperEntity> SNIPER = register("ultron_sniper",
			EntityType.Builder.<UltronSniperEntity>of(UltronSniperEntity::new, MobCategory.MONSTER)
					.sized(0.56f, 1.9f).eyeHeight(1.72f).clientTrackingRange(12).build("ultron_sniper"));

	public static final EntityType<UltronPrimeEntity> PRIME = register("ultron_prime",
			EntityType.Builder.<UltronPrimeEntity>of(UltronPrimeEntity::new, MobCategory.MONSTER)
					.sized(0.6f, 1.8f).eyeHeight(1.62f).fireImmune().clientTrackingRange(16).updateInterval(2).build("ultron_prime"));

	public static final EntityType<UltronSentryEntity> SENTRY = register("ultron_sentry",
			EntityType.Builder.<UltronSentryEntity>of(UltronSentryEntity::new, MobCategory.MONSTER)
					.sized(0.6f, 1.8f).eyeHeight(1.62f).fireImmune().clientTrackingRange(16).updateInterval(2).build("ultron_sentry"));

	public static final EntityType<UltronPylonEntity> PYLON = register("ultron_pylon",
			EntityType.Builder.<UltronPylonEntity>of(UltronPylonEntity::new, MobCategory.MONSTER)
					.sized(1.4f, 4.2f).eyeHeight(3.75f).fireImmune().clientTrackingRange(16).build("ultron_pylon"));

	/** v0.16.1: the shield wall. */
	public static final EntityType<UltronLancerEntity> LANCER = register("ultron_lancer",
			EntityType.Builder.<UltronLancerEntity>of(UltronLancerEntity::new, MobCategory.MONSTER)
					.sized(0.7f, 1.95f).eyeHeight(1.75f).clientTrackingRange(10).build("ultron_lancer"));

	/** v0.16.1: the cloaked saboteur. */
	public static final EntityType<UltronHijackerEntity> HIJACKER = register("ultron_hijacker",
			EntityType.Builder.<UltronHijackerEntity>of(UltronHijackerEntity::new, MobCategory.MONSTER)
					.sized(0.54f, 1.9f).eyeHeight(1.72f).clientTrackingRange(10).build("ultron_hijacker"));

	/** v0.16.1: the Sentry's Fist Rocket (shootable). */
	public static final EntityType<UltronFistRocketEntity> FIST_ROCKET = register("ultron_fist_rocket",
			EntityType.Builder.<UltronFistRocketEntity>of(UltronFistRocketEntity::new, MobCategory.MISC)
					.sized(0.5f, 0.5f).eyeHeight(0.25f).fireImmune().clientTrackingRange(12).updateInterval(1).build("ultron_fist_rocket"));

	/** v0.18.5: the Drone's and Sniper Frame's laser bolt (a dodgeable projectile, aimed like a skeleton's arrow). */
	public static final EntityType<UltronLaserBoltEntity> LASER_BOLT = register("ultron_laser_bolt",
			EntityType.Builder.<UltronLaserBoltEntity>of(UltronLaserBoltEntity::new, MobCategory.MISC)
					.sized(0.3f, 0.3f).clientTrackingRange(8).updateInterval(2).build("ultron_laser_bolt"));

	private UltronEntityTypes() {
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(DRONE, UltronDroneEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(SENTINEL_DRONE, UltronSentinelDroneEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(HEAVY, UltronHeavyEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(SNIPER, UltronSniperEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(PRIME, UltronPrimeEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(SENTRY, UltronSentryEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(PYLON, UltronPylonEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(LANCER, UltronLancerEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(HIJACKER, UltronHijackerEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(FIST_ROCKET, UltronFistRocketEntity.createAttributes());
	}

	private static <T extends Entity> EntityType<T> register(String path, EntityType<T> type) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
	}
}
