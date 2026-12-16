package com.projecthero.mod.alarm;

import java.nio.file.Files;
import java.nio.file.Path;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.alarm.block.AlarmBlocks;
import com.projecthero.mod.alarm.network.SniperLaserPayload;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Guards, roles, keycards and Blast Doors (package name kept from the v0.17.7 alarm & stealth framework).
 *
 * <p>v0.18.7: the <b>alarm is removed</b> -- no zones, states, waves, sirens, suspicion meters, shouting, Runner role or
 * Ghost bonus. Guards are ordinary hostile mobs; the Captain / Medic / Shield-bearer / Sniper roles and the Captain's
 * Keycard for locked Blast Doors stay. The old alarm blocks stay registered as inert decoration so old worlds load
 * unchanged (see {@link AlarmBlocks}); the old per-dimension zone file ({@link #OLD_ZONE_FILE}) is deleted when a level
 * loads. See {@code docs/ALARM_REFERENCE.md}.
 */
public final class AlarmMod {
	/** The v0.17.7 alarm-zone SavedData file in each dimension's {@code data} folder. */
	public static final String OLD_ZONE_FILE = "projecthero_alarm_zones.dat";

	private AlarmMod() {
	}

	public static void initialize() {
		AlarmBlocks.initialize();
		AlarmKeycards.initialize();
		PayloadTypeRegistry.playS2C().register(SniperLaserPayload.TYPE, SniperLaserPayload.CODEC);
		ServerTickEvents.END_WORLD_TICK.register(AlarmRoles::tickLevel);
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof Mob m && entity.level() instanceof ServerLevel level && AlarmGuards.hasRole(m, GuardRole.CAPTAIN)) {
				AlarmKeycards.captainDied(level, m);
			}
		});
		ServerWorldEvents.LOAD.register((server, level) -> deleteOldZones(level));
	}

	/** Deletes the v0.17.7 zone file of {@code level}'s dimension, if any. Returns true if one was deleted. */
	public static boolean deleteOldZones(ServerLevel level) {
		try {
			Path root = level.getServer().getWorldPath(LevelResource.ROOT);
			Path file = DimensionType.getStorageFolder(level.dimension(), root).resolve("data").resolve(OLD_ZONE_FILE);
			if (Files.deleteIfExists(file)) {
				ProjectHeroMod.LOGGER.info("Removed the old alarm-zone data {} (the alarm system was removed in v0.18.7)", file);
				return true;
			}
		} catch (Exception e) {
			ProjectHeroMod.LOGGER.warn("Could not remove the old alarm-zone data for {}", level.dimension().location(), e);
		}
		return false;
	}
}
