package com.projecthero.mod.space;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * v0.17.7 space travel: the phase 3 hook for mob spawns per dimension. The space dimensions spawn nothing on their own (empty
 * biome spawners, no chunk-generation mobs); a rule registered here is called every {@link #INTERVAL} ticks once per player in
 * that dimension and decides itself whether to spawn (Lunar Drone Sentinels near the base, Martian Raider packs, Cryo Stalkers,
 * Space Pirates in the belt).
 *
 * <pre>
 *   SpaceSpawnRules.register(SpaceDimensions.MARS, (level, player) -> { ... });
 * </pre>
 * The map holds dimension keys and lambdas only (no worlds or entities).
 */
public final class SpaceSpawnRules {
	public static final int INTERVAL = 40;

	@FunctionalInterface
	public interface Rule {
		void tick(ServerLevel level, ServerPlayer player);
	}

	private static final Map<ResourceKey<Level>, List<Rule>> RULES = new HashMap<>();

	private SpaceSpawnRules() {
	}

	public static synchronized void register(ResourceKey<Level> dimension, Rule rule) {
		RULES.computeIfAbsent(dimension, k -> new ArrayList<>()).add(rule);
	}

	public static synchronized List<Rule> rules(ResourceKey<Level> dimension) {
		return List.copyOf(RULES.getOrDefault(dimension, List.of()));
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(SpaceSpawnRules::tick);
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % INTERVAL != 0 || RULES.isEmpty()) {
			return;
		}
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!p.isSpectator() && SpaceDimensions.isSpaceRelated(p.level().dimension()) && p.level() instanceof ServerLevel sl) {
				for (Rule r : rules(sl.dimension())) {
					r.tick(sl, p);
				}
			}
		}
	}
}
