package com.projecthero.mod.gambit.entity;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** v0.18.2 Gambit: his cards, a charged item in flight and the glow on a charged block. None are saved. */
public final class GambitEntities {
	public static final EntityType<GambitCardEntity> CARD = register("gambit_card", GambitCardEntity::new, 0.35f, 0.25f);
	public static final EntityType<ChargedItemEntity> ITEM = register("gambit_charged_item", ChargedItemEntity::new, 0.35f, 0.35f);
	public static final EntityType<ChargedBlockEntity> BLOCK = register("gambit_charged_block", ChargedBlockEntity::new, 1.0f, 1.0f);

	private GambitEntities() {
	}

	private static <T extends Entity> EntityType<T> register(String id, EntityType.EntityFactory<T> factory, float w, float h) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id(id),
				EntityType.Builder.of(factory, MobCategory.MISC).sized(w, h).clientTrackingRange(6).updateInterval(2).noSave().noSummon().build(id));
	}

	public static void initialize() {
		// loading the class registers them
	}
}
