package com.projecthero.mod.abyssalrig;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.abyssalrig.entity.DoctorBenthosBoss;
import com.projecthero.mod.abyssalrig.entity.RigDiver;
import com.projecthero.mod.abyssalrig.entity.RigMutant;
import com.projecthero.mod.abyssalrig.entity.RigTorpedo;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * v0.18.7: the Abyssal Research Rig's people. Divers and specimens are player-model humans in detailed skins; Doctor
 * Benthos has his own GeckoLib dive-mech. None spawns naturally.
 */
public final class RigEntityTypes {
	public static final EntityType<RigDiver> DIVER = register("rig_diver",
			EntityType.Builder.<RigDiver>of(RigDiver::new, MobCategory.MONSTER)
					.sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10).build("rig_diver"));

	public static final EntityType<RigMutant> MUTANT = register("rig_mutant",
			EntityType.Builder.<RigMutant>of(RigMutant::new, MobCategory.MONSTER)
					.sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10).build("rig_mutant"));

	/** Doctor Benthos in his dive-mech: a 3-block brass hulk (the geo model is authored at that size). */
	public static final EntityType<DoctorBenthosBoss> DOCTOR_BENTHOS = register("doctor_benthos",
			EntityType.Builder.<DoctorBenthosBoss>of(DoctorBenthosBoss::new, MobCategory.MONSTER)
					.sized(1.6f, 3.0f).eyeHeight(2.4f).fireImmune().clientTrackingRange(12).build("doctor_benthos"));

	public static final EntityType<RigTorpedo> TORPEDO = register("rig_torpedo",
			EntityType.Builder.<RigTorpedo>of(RigTorpedo::new, MobCategory.MISC)
					.sized(0.4f, 0.4f).clientTrackingRange(8).updateInterval(2).build("rig_torpedo"));

	private RigEntityTypes() {
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(DIVER, RigDiver.createAttributes());
		FabricDefaultAttributeRegistry.register(MUTANT, RigMutant.createAttributes());
		FabricDefaultAttributeRegistry.register(DOCTOR_BENTHOS, DoctorBenthosBoss.createAttributes());
	}

	private static <T extends Entity> EntityType<T> register(String path, EntityType<T> type) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path)), type);
	}
}
