package com.projecthero.mod.hellgate;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.hellgate.entity.DamnedSoul;
import com.projecthero.mod.hellgate.entity.HellDemon;
import com.projecthero.mod.hellgate.entity.MephistoBoss;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * v0.18.7: the Hell Gate's people. Demons (and brutes) and the damned are player-model humans in detailed skins; Mephisto, the
 * boss, has his own GeckoLib body. All fire immune; none spawns naturally.
 */
public final class HellGateEntityTypes {
	public static final EntityType<HellDemon> DEMON = register("hell_demon",
			EntityType.Builder.<HellDemon>of(HellDemon::new, MobCategory.MONSTER)
					.sized(0.6f, 1.8f).eyeHeight(1.62f).fireImmune().clientTrackingRange(10).build("hell_demon"));

	public static final EntityType<DamnedSoul> DAMNED = register("damned_soul",
			EntityType.Builder.<DamnedSoul>of(DamnedSoul::new, MobCategory.MONSTER)
					.sized(0.6f, 1.8f).eyeHeight(1.62f).fireImmune().clientTrackingRange(10).build("damned_soul"));

	/** Mephisto: a 3.4-block demon lord (the geo model is authored at that size). */
	public static final EntityType<MephistoBoss> MEPHISTO = register("mephisto",
			EntityType.Builder.<MephistoBoss>of(MephistoBoss::new, MobCategory.MONSTER)
					.sized(1.1f, 3.4f).eyeHeight(2.9f).fireImmune().clientTrackingRange(12).build("mephisto"));

	private HellGateEntityTypes() {
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(DEMON, HellDemon.createAttributes());
		FabricDefaultAttributeRegistry.register(DAMNED, DamnedSoul.createAttributes());
		FabricDefaultAttributeRegistry.register(MEPHISTO, MephistoBoss.createAttributes());
	}

	private static <T extends Entity> EntityType<T> register(String path, EntityType<T> type) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path)), type);
	}
}
