package com.projecthero.mod.city.crime;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.npc.Villager;

/** City v2 part 6: what the crimes of the Cities share: the getaway car and the bombs, and who is being led away on a rope. */
public final class CityCrimes {
	public static final EntityType<GetawayCarEntity> CAR = register("getaway_car", EntityType.Builder.<GetawayCarEntity>of(GetawayCarEntity::new, MobCategory.MISC)
			.sized(2.2f, 1.2f).eyeHeight(1.0f).clientTrackingRange(12).updateInterval(2).noSave().build("getaway_car"));
	public static final EntityType<TimeBombEntity> BOMB = register("time_bomb", EntityType.Builder.<TimeBombEntity>of(TimeBombEntity::new, MobCategory.MISC)
			.sized(0.75f, 0.6f).clientTrackingRange(8).updateInterval(5).noSave().fireImmune().build("time_bomb"));

	private static final Set<UUID> LED = ConcurrentHashMap.newKeySet();

	private CityCrimes() {
	}

	private static <T extends Entity> EntityType<T> register(String path, EntityType<T> type) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path)), type);
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(CAR, GetawayCarEntity.createAttributes());
		// whoever is on the rope comes to no harm
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> !(e instanceof Villager v && led(v)));
		// two gangs can go on hitting each other for as long as it takes somebody to come and stop them
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> !GangFightCrime.onlyBruises(e, source));
	}

	/** Is this one being led away? Their own will counts for nothing then. */
	public static boolean led(Villager v) {
		return !LED.isEmpty() && LED.contains(v.getUUID());
	}

	public static void lead(Villager v, boolean on) {
		if (on) {
			LED.add(v.getUUID());
		} else {
			LED.remove(v.getUUID());
		}
	}

	public static void release(UUID id) {
		LED.remove(id);
	}

	public static void clearSessionState() {
		LED.clear();
	}
}
