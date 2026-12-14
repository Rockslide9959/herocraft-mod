package com.projecthero.mod.dinocharge;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.dinocharge.entity.VivixEntity;
import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity;
import com.projecthero.mod.dinocharge.zord.MegazordEntity;
import com.projecthero.mod.dinocharge.zord.ZordEntity;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** v0.18.2: the Zord Strike (never saved) and the Vivix foot soldiers of the Energem Trial. */
public final class DinoChargeEntities {
	public static final EntityType<ZordStrikeEntity> ZORD_STRIKE = register("zord_strike",
			EntityType.Builder.<ZordStrikeEntity>of(ZordStrikeEntity::new, MobCategory.MISC)
					.sized(2.0f, 2.5f).noSave().noSummon().clientTrackingRange(10).updateInterval(1)
					.build("zord_strike"));

	public static final EntityType<VivixEntity> VIVIX = register("vivix",
			EntityType.Builder.<VivixEntity>of(VivixEntity::new, MobCategory.MONSTER)
					.sized(0.6f, 1.95f).clientTrackingRange(8)
					.build("vivix"));

	/** v0.18.7: a Ranger's rideable Zord (one type; the kind is synced and sets the size). Never saved. */
	public static final EntityType<ZordEntity> ZORD = register("zord",
			EntityType.Builder.<ZordEntity>of(ZordEntity::new, MobCategory.MISC)
					.sized(4.25f, 6.0f).noSave().noSummon().fireImmune().clientTrackingRange(12).updateInterval(1)
					.build("zord"));

	/** v0.18.7: the Dino Charge Megazord. Never saved. */
	public static final EntityType<MegazordEntity> MEGAZORD = register("dino_megazord",
			EntityType.Builder.<MegazordEntity>of(MegazordEntity::new, MobCategory.MISC)
					.sized(5.5f, 19.5f).noSave().noSummon().fireImmune().clientTrackingRange(16).updateInterval(1)
					.build("dino_megazord"));

	private DinoChargeEntities() {
	}

	static void initialize() {
		FabricDefaultAttributeRegistry.register(VIVIX, VivixEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ZORD, ZordEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(MEGAZORD, MegazordEntity.createAttributes());
	}

	private static <T extends Entity> EntityType<T> register(String path, EntityType<T> type) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
	}
}
