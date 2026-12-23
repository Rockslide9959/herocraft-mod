package com.projecthero.mod.antman.entity;

import java.util.EnumMap;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** v0.18.11: one entity type per {@link AntKind} ({@code projecthero:fire_ant} and the rest), all {@link AntEntity}. */
public final class AntManEntityTypes {
	private static final Map<AntKind, EntityType<AntEntity>> TYPES = new EnumMap<>(AntKind.class);

	private AntManEntityTypes() {
	}

	public static void initialize() {
		for (AntKind kind : AntKind.values()) {
			EntityType<AntEntity> type = Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(kind.id)),
					EntityType.Builder.<AntEntity>of((t, level) -> new AntEntity(t, level, kind), MobCategory.CREATURE)
							.sized(kind.scale * 0.8f, kind.height).clientTrackingRange(8).build(kind.id));
			TYPES.put(kind, type);
			FabricDefaultAttributeRegistry.register(type, AntEntity.attributes(kind));
		}
	}

	public static EntityType<AntEntity> type(AntKind kind) {
		return TYPES.get(kind);
	}
}
