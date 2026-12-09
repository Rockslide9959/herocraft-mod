package com.projecthero.mod.space.mars.trials;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.mars.api.MarsTrials;
import com.projecthero.mod.space.mars.api.MarsUnderground;
import com.projecthero.mod.space.mars.api.TrialMatches;
import com.projecthero.mod.space.mars.city.MarsCities;
import com.projecthero.mod.space.mars.city.MarsDeep;
import com.projecthero.mod.space.mars.trials.place.MarsTrialsBlocks;
import com.projecthero.mod.space.mars.trials.place.TrialsChunkGenerator;
import com.projecthero.mod.space.mars.trials.place.TrialsPlan;
import com.projecthero.mod.space.oxygen.SpaceOxygen;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.core.Registry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;

/** v0.18.2 Mars: the kidnapping, the prison, the arena and the rules of the Trials. Owned by the mars-trials session; called once from {@code MarsMod}. */
public final class MarsTrialsMod {
	/** The master switch; a server turns it off with the {@value #RULE_NAME} gamerule. */
	public static final boolean KIDNAPPING = true;
	public static final String RULE_NAME = "projectheroMarsKidnapping";
	/**
	 * Big caverns this deep (not the tunnels miners dig) belong to the Martians (the planet's own caves end at Y -64); the drums start a little higher. The cities' wells
	 * and halls go deeper, but there you may walk up to the Great Seal first.
	 */
	private static final int DEEP = -40, DRUMS = -28;
	/**
	 * The ground over a city belongs to it too: within {@value #CITY_R} blocks of its middle (the city below is about 470 across), the drums
	 * {@value #CITY_WARN} blocks further out. Only near the ground: up to {@value #CITY_HIGH} blocks over it, so flying high over it is fine.
	 */
	public static final int CITY_R = 235, CITY_WARN = 50, CITY_HIGH = 40;

	private static GameRules.Key<GameRules.BooleanValue> rule;

	private MarsTrialsMod() {
	}

	public static void initialize() {
		MarsTrialsBlocks.initialize();
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, ProjectHeroMod.id("trials"), TrialsChunkGenerator.CODEC);
		rule = GameRuleRegistry.register(RULE_NAME, GameRules.Category.PLAYER, GameRuleFactory.createBooleanRule(true));
		TrialsNet.initialize();
		TrialsGuard.initialize();
		TrialsStaff.initialize();
		TrialsCommand.initialize();
		MarsTrials.backend(new Trials.Backend());
		MarsUnderground.register("city_surface", (level, pos) -> overCity(level, pos, CITY_R), (level, pos) -> overCity(level, pos, CITY_R + CITY_WARN));
		MarsUnderground.register("deep_caverns", (level, pos) -> cavern(level, pos, DEEP), (level, pos) -> cavern(level, pos, DRUMS));
		SpaceOxygen.registerCabin(Trials::hasAir);
		ServerTickEvents.END_SERVER_TICK.register(Trials::tick);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> Trials.joined(handler.player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> Trials.left(handler.player));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (source.getEntity() instanceof ServerPlayer) {
				hit(entity, taken, false);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (source.getEntity() instanceof ServerPlayer) {
				hit(entity, 0, true);
			}
		});
	}

	private static boolean overCity(ServerLevel level, BlockPos pos, int r) {
		PlanetTerrain t = pos.getY() > MarsDeep.TOP ? MarsCities.terrain(level) : null;
		return t != null && overCity(t, pos.getX(), pos.getY(), pos.getZ(), r);
	}

	/** On (or just over) the surface within {@code r} of a city's middle. Plain maths of the position: the terrain's own height, no block reads. */
	public static boolean overCity(PlanetTerrain t, int x, int y, int z, int r) {
		long i = Math.floorDiv(x, MarsCities.CELL), j = Math.floorDiv(z, MarsCities.CELL);
		for (long a = i - 1; a <= i + 1; a++) {
			for (long b = j - 1; b <= j + 1; b++) {
				int[] c = MarsCities.centre(t, a, b);
				long dx = c[0] - x, dz = c[1] - z;
				if (dx * dx + dz * dz <= (long) r * r) {
					return y >= t.surfaceHeight(x, z) - 6 && y <= t.surfaceHeight(x, z) + CITY_HIGH;
				}
			}
		}
		return false;
	}

	/** Below {@code top}, with a high roof and room on two sides: a cavern, not a mine. */
	private static boolean cavern(ServerLevel level, BlockPos pos, int top) {
		if (pos.getY() >= top || !open(level, pos.above(5)) || MarsCities.approach(level, pos)) {
			return false;
		}
		int sides = 0;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			sides += open(level, pos.above(2).relative(d, 4)) ? 1 : 0;
		}
		return sides >= 2;
	}

	private static boolean open(ServerLevel level, BlockPos pos) {
		return level.isLoaded(pos) && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
	}

	private static void hit(LivingEntity e, float amount, boolean killed) {
		if (e.level().dimension() == TrialsPlan.TRIALS && !(e instanceof ServerPlayer) && e.level().getServer() != null) {
			TrialTeam t = Trials.teamInSlot(e.level().getServer(), TrialsPlan.slotOf(e.getX()));
			if (t != null && t.run != null) {
				t.run.hit(e, amount, killed);
			}
		}
	}

	/** Do the Martians take people on this server? */
	public static boolean kidnapping(MinecraftServer server) {
		return KIDNAPPING && server.getGameRules().getBoolean(rule) && TrialMatches.complete() && server.getWorldData().getDifficulty() != Difficulty.PEACEFUL;
	}

	/** Called by {@code ServerStateReset} when the server stops: clear anything holding worlds, entities or block states. */
	public static void clearSessionState() {
		Trials.clearSessionState();
		TrialsGuard.clearSessionState();
		TrialsStaff.clearSessionState();
		TrialsWorld.clearSessionState();
	}
}
