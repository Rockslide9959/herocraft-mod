package com.projecthero.mod.symbiote.entity;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Entity types for the Symbiote upgrade. Registered separately from every other set. */
public final class SymbioteEntityTypes {
	/** The free-floating Symbiote blob a Spider-Man bonds with. Particle-only, no mesh. */
	public static final EntityType<SymbioteEntity> SYMBIOTE = register("symbiote",
			FabricEntityTypeBuilder.<SymbioteEntity>create(MobCategory.MISC, SymbioteEntity::new)
					.dimensions(EntityDimensions.fixed(0.9f, 0.9f))
					.trackRangeBlocks(64)
					.trackedUpdateRate(3)
					.fireImmune()
					.build());

	/** v0.13.19: the Symbiote Spike projectile (G / Shift+G). Modelled, never saved. */
	public static final EntityType<SymbioteSpikeEntity> SPIKE = register("symbiote_spike",
			FabricEntityTypeBuilder.<SymbioteSpikeEntity>create(MobCategory.MISC, SymbioteSpikeEntity::new)
					.dimensions(EntityDimensions.fixed(0.3f, 0.3f))
					.trackRangeBlocks(80)
					.trackedUpdateRate(10)
					.build());

	/** v0.13.19: the living tendril drawn for every tendril move. Visual only, never saved. */
	public static final EntityType<SymbioteTendrilEntity> TENDRIL = register("symbiote_tendril",
			FabricEntityTypeBuilder.<SymbioteTendrilEntity>create(MobCategory.MISC, SymbioteTendrilEntity::new)
					.dimensions(EntityDimensions.fixed(0.2f, 0.2f))
					.trackRangeBlocks(80)
					.trackedUpdateRate(20)
					.disableSummon()
					.build());

	/** v0.18.11, the mind trial: the body left kneeling, the dark copy of the player, and the tendrils that pull. Never saved. */
	public static final EntityType<com.projecthero.mod.symbiote.trial.TrialBodyEntity> TRIAL_BODY = register("symbiote_trial_body",
			FabricEntityTypeBuilder.<com.projecthero.mod.symbiote.trial.TrialBodyEntity>create(MobCategory.MISC, com.projecthero.mod.symbiote.trial.TrialBodyEntity::new)
					.dimensions(EntityDimensions.fixed(0.6f, 1.8f)).trackRangeBlocks(160).trackedUpdateRate(2).disableSaving().disableSummon().fireImmune().build());
	public static final EntityType<com.projecthero.mod.symbiote.trial.ShadowSelfEntity> SHADOW_SELF = register("symbiote_shadow_self",
			FabricEntityTypeBuilder.<com.projecthero.mod.symbiote.trial.ShadowSelfEntity>create(MobCategory.MISC, com.projecthero.mod.symbiote.trial.ShadowSelfEntity::new)
					.dimensions(EntityDimensions.fixed(0.8f, 1.9f)).trackRangeBlocks(64).trackedUpdateRate(1).disableSaving().disableSummon().fireImmune().build());
	public static final EntityType<com.projecthero.mod.symbiote.trial.GripEntity> GRIP = register("symbiote_grip",
			FabricEntityTypeBuilder.<com.projecthero.mod.symbiote.trial.GripEntity>create(MobCategory.MISC, com.projecthero.mod.symbiote.trial.GripEntity::new)
					.dimensions(EntityDimensions.fixed(0.75f, 0.75f)).trackRangeBlocks(64).trackedUpdateRate(1).disableSaving().disableSummon().fireImmune().build());

	private SymbioteEntityTypes() {
	}

	public static void initialize() {
		// Referencing this class loads it and registers every type above.
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(TRIAL_BODY, com.projecthero.mod.symbiote.trial.TrialBodyEntity.createAttributes());
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(SHADOW_SELF, com.projecthero.mod.symbiote.trial.ShadowSelfEntity.createAttributes());
	}

	private static <T extends net.minecraft.world.entity.Entity> EntityType<T> register(String path, EntityType<T> type) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
	}
}
