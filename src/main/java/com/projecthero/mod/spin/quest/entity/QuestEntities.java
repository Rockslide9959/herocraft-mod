package com.projecthero.mod.spin.quest.entity;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractHorse;

/** v0.18.2: Gyro and his horse. Never saved: a visit or a race lives only while the server runs it. */
public final class QuestEntities {
	public static final EntityType<GyroEntity> GYRO = Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id("gyro_zeppeli"),
			EntityType.Builder.<GyroEntity>of(GyroEntity::new, MobCategory.MISC).sized(0.6f, 1.8f).eyeHeight(1.62f).ridingOffset(-0.6f)
					.clientTrackingRange(12).noSave().noSummon().build("gyro_zeppeli"));
	public static final EntityType<GyroHorseEntity> GYRO_HORSE = Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id("gyro_horse"),
			EntityType.Builder.<GyroHorseEntity>of(GyroHorseEntity::new, MobCategory.MISC).sized(1.3964844f, 1.6f).eyeHeight(1.52f)
					.passengerAttachments(1.44375f).clientTrackingRange(12).updateInterval(1).noSave().noSummon().build("gyro_horse"));

	private QuestEntities() {
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(GYRO, GyroEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(GYRO_HORSE, AbstractHorse.createBaseHorseAttributes().add(Attributes.STEP_HEIGHT, 1.1));
	}
}
