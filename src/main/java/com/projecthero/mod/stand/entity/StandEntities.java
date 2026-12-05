package com.projecthero.mod.stand.entity;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** v0.17.3: the Stands' entities -- the flicked ball bearing; v0.18.2: DIO's knives, Tusk's nails and holes. */
public final class StandEntities {
	public static final EntityType<BallBearingEntity> BALL_BEARING = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			ProjectHeroMod.id("ball_bearing"),
			EntityType.Builder.<BallBearingEntity>of(BallBearingEntity::new, MobCategory.MISC)
					.sized(0.15f, 0.15f)
					.clientTrackingRange(8)
					.updateInterval(1)
					.noSave()
					.noSummon()
					.build("ball_bearing"));
	public static final EntityType<ThrowingKnifeEntity> THROWING_KNIFE = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			ProjectHeroMod.id("throwing_knife"),
			EntityType.Builder.<ThrowingKnifeEntity>of(ThrowingKnifeEntity::new, MobCategory.MISC)
					.sized(0.25f, 0.25f)
					.clientTrackingRange(8)
					.updateInterval(1)
					.noSave()
					.noSummon()
					.build("throwing_knife"));
	public static final EntityType<TuskNailEntity> TUSK_NAIL = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			ProjectHeroMod.id("tusk_nail"),
			EntityType.Builder.<TuskNailEntity>of(TuskNailEntity::new, MobCategory.MISC)
					.sized(0.15f, 0.15f)
					.clientTrackingRange(8)
					.updateInterval(1)
					.noSave()
					.noSummon()
					.build("tusk_nail"));
	public static final EntityType<SpinHoleEntity> SPIN_HOLE = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			ProjectHeroMod.id("spin_hole"),
			EntityType.Builder.<SpinHoleEntity>of(SpinHoleEntity::new, MobCategory.MISC)
					.sized(0.6f, 0.2f)
					.clientTrackingRange(8)
					.updateInterval(1)
					.noSave()
					.noSummon()
					.build("spin_hole"));

	private StandEntities() {
	}

	/** Class-load hook (registration happens in the static initialiser). */
	public static void initialize() {
	}
}
