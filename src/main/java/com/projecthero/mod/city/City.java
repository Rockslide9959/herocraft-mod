package com.projecthero.mod.city;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameRules;

/**
 * v0.16.2 City part B: the City's systems -- the self-repairing City (Repair Workers), City Cops, Doctors,
 * Firefighters, the bank's Safe Deposit and The Daily Bulletin. The one entry point ({@link #initialize}, called from
 * {@code ProjectHeroMod} after the config is loaded). See {@code docs/CITY_REFERENCE.md} (part B).
 *
 * <p>City part A (the worldgen) builds the {@code projecthero:city} structure; everything here finds Cities through
 * {@link CityLocator}, so it works on any City made of jigsaw pieces (or a test City registered by hand).
 */
public final class City {
	public static final String REPAIR_RULE_NAME = "projectheroCityRepair";
	public static GameRules.Key<GameRules.BooleanValue> REPAIR_RULE;

	private static long lastTickNanos;

	private City() {
	}

	/** How long damage tracking and repairs took in the last server tick. */
	public static long lastTickNanos() {
		return lastTickNanos;
	}

	public static void initialize() {
		CityBlocks.initialize();
		CityTrades.initialize();
		CityLocator.initialize();
		CityDoorFixes.initialize();
		com.projecthero.mod.city.metro.Metro.initialize(); // v0.18.11: the trains
		com.projecthero.mod.city.cars.CityCars.initialize(); // and cars
		PayloadTypeRegistry.playS2C().register(CityBuilderMarkPayload.TYPE, CityBuilderMarkPayload.CODEC);
		REPAIR_RULE = GameRuleRegistry.register(REPAIR_RULE_NAME, GameRules.Category.UPDATES, GameRuleFactory.createBooleanRule(true));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			long start = System.nanoTime();
			CityDamageTracker.tick(server);
			CityRepair.tick(server);
			lastTickNanos = System.nanoTime() - start;
		});
		// a blast still being worked through is written down before the world is saved
		ServerLifecycleEvents.SERVER_STOPPING.register(CityDamageTracker::flushAll);
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof Villager v) {
				CityRepair.onVillagerLoad(v, level);
			}
		});
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (!world.isClientSide() && entity instanceof Villager v) {
				return CityServices.onUseVillager(player, v, hand);
			}
			return InteractionResult.PASS;
		});
		// a cop that dies stops being "on a call"
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof Villager v && CityCops.isCop(v)) {
				CityCops.forget(v);
			} else if (entity instanceof Villager v && v.level() instanceof ServerLevel level) {
				CityRepair.onVillagerDeath(v, level);
			}
		});
		com.projecthero.mod.crime.Crimes.addListener(CityCops::onCrimeBegin);
	}

	/** Repairs on: the config switch and the {@code projectheroCityRepair} gamerule. */
	public static boolean repairActive(ServerLevel level) {
		return CityConfig.repair().enabled && (REPAIR_RULE == null || level.getGameRules().getBoolean(REPAIR_RULE));
	}

	/** Every static City cache ({@code ServerStateReset}). */
	public static void clearSessionState() {
		com.projecthero.mod.city.crime.CityCrimes.clearSessionState();
		com.projecthero.mod.city.lair.Lairs.clearSessionState();
		com.projecthero.mod.city.attack.CityAttacks.clearSessionState();
		CityLocator.clearSessionState();
		CityDoorFixes.clearSessionState();
		com.projecthero.mod.city.metro.Metro.clearSessionState();
		CityBlueprint.clearSessionState();
		CityDamageTracker.clearSessionState();
		CityRepair.clearSessionState();
		CityCops.clearSessionState();
		CityServices.clearSessionState();
	}
}
