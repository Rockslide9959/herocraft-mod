package com.projecthero.mod.prison;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.prison.boss.IronjawBoss;
import com.projecthero.mod.prison.boss.LivewireBoss;
import com.projecthero.mod.prison.boss.MesmeraBoss;
import com.projecthero.mod.prison.boss.SubjectZeroBoss;
import com.projecthero.mod.prison.mob.PrisonMob;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;

/** v0.18.7 Supervillain Prison: convicts, rogue guards, the three escaped villains and Subject Zero (all player models). */
public final class PrisonEntities {
	public static final EntityType<PrisonMob> INMATE = register("escaped_convict",
			EntityType.Builder.<PrisonMob>of(PrisonMob::new, MobCategory.MONSTER).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(8)
					.build("escaped_convict"));
	public static final EntityType<PrisonMob> GUARD = register("rogue_guard",
			EntityType.Builder.<PrisonMob>of(PrisonMob::new, MobCategory.MONSTER).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(8)
					.build("rogue_guard"));
	/** Player-sized; x1.5 by his SCALE attribute. */
	public static final EntityType<IronjawBoss> IRONJAW = register("ironjaw",
			EntityType.Builder.<IronjawBoss>of(IronjawBoss::new, MobCategory.MONSTER).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10)
					.build("ironjaw"));
	public static final EntityType<LivewireBoss> LIVEWIRE = register("livewire",
			EntityType.Builder.<LivewireBoss>of(LivewireBoss::new, MobCategory.MONSTER).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10)
					.build("livewire"));
	public static final EntityType<MesmeraBoss> MESMERA = register("mesmera",
			EntityType.Builder.<MesmeraBoss>of(MesmeraBoss::new, MobCategory.MONSTER).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10)
					.build("mesmera"));
	/** Player-sized; x2 by his SCALE attribute. */
	public static final EntityType<SubjectZeroBoss> SUBJECT_ZERO = register("subject_zero",
			EntityType.Builder.<SubjectZeroBoss>of(SubjectZeroBoss::new, MobCategory.MONSTER).sized(0.6f, 1.8f).eyeHeight(1.62f)
					.clientTrackingRange(10).build("subject_zero"));

	private PrisonEntities() {
	}

	/** The four bosses (tests, the guide). */
	public static java.util.List<EntityType<? extends com.projecthero.mod.prison.boss.PrisonBoss>> bosses() {
		return java.util.List.of(IRONJAW, LIVEWIRE, MESMERA, SUBJECT_ZERO);
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(INMATE, PrisonMob.createAttributes());
		FabricDefaultAttributeRegistry.register(GUARD, PrisonMob.createAttributes());
		FabricDefaultAttributeRegistry.register(IRONJAW, IronjawBoss.createAttributes());
		FabricDefaultAttributeRegistry.register(LIVEWIRE, LivewireBoss.createAttributes());
		FabricDefaultAttributeRegistry.register(MESMERA, MesmeraBoss.createAttributes());
		FabricDefaultAttributeRegistry.register(SUBJECT_ZERO, SubjectZeroBoss.createAttributes());
	}

	private static <T extends Entity> EntityType<T> register(String path, EntityType<T> type) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path)), type);
	}
}
