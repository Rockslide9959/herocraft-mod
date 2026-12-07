package com.projecthero.mod.space.moonfolk;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** v0.18.2: the Moonfolk's one entry point (docs/MOON_VILLAGE_REFERENCE.md). */
public final class MoonfolkMod {
	public static final EntityType<MoonfolkEntity> MOONFOLK = Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id("moonfolk"),
			EntityType.Builder.<MoonfolkEntity>of(MoonfolkEntity::new, MobCategory.MISC).sized(0.6f, 2.15f).eyeHeight(1.9f).clientTrackingRange(10)
					.build("moonfolk"));

	private MoonfolkMod() {
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(MOONFOLK, MoonfolkEntity.createAttributes());
		MoonfolkItems.initialize();
		MoonfolkQuest.initialize();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			MawSearch.tick(server);
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				if ((p.tickCount & 7) == 0) {
					MoonfolkQuest.tick(p);
				}
			}
		});
	}

	public static void clearSessionState() {
		MawSearch.clear();
		MoonfolkQuest.clearSessionState();
	}
}
