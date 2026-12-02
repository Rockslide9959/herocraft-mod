package com.projecthero.mod.cyborg.entity;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** v0.17.7 Cyborg revamp: the crude Mother Box entity (the origin sequence). Registered from {@code CyborgMod.initialize}. */
public final class CyborgEntities {
	public static final EntityType<CrudeMotherBoxEntity> CRUDE_MOTHER_BOX = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id("crude_mother_box")),
			EntityType.Builder.<CrudeMotherBoxEntity>of(CrudeMotherBoxEntity::new, MobCategory.MISC)
					.sized(0.5f, 0.5f)
					.fireImmune()
					.noSave()
					.clientTrackingRange(10)
					.updateInterval(1)
					.build("crude_mother_box"));

	private CyborgEntities() {
	}

	public static void initialize() {
		// class load registers the type
	}
}
