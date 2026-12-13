package com.projecthero.mod.space.viltrum;

import java.util.Optional;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceSpawnRules;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.7 Viltrum's native Viltrumites: small groups in and round the ruined cities. The mob is the invasion's
 * {@code projecthero:viltrumite}, looked up by id when it spawns, so this works with or without that branch (nothing spawns while the
 * type isn't registered).
 *
 * <p>Every 40 ticks per survival player on Viltrum within {@link #NEAR_CITY} of a city's centre: a {@link #CHANCE} roll, under a cap of
 * {@link #CAP} Viltrumites within 64 blocks, a group of 1-3 on the city's ground 24-56 blocks from the player. Never during an arena duel
 * near the arena, never on Peaceful or with doMobSpawning off.
 */
public final class ViltrumSpawns {
	public static final ResourceLocation VILTRUMITE = ProjectHeroMod.id("viltrumite");
	public static final int NEAR_CITY = 140, CAP = 4, MIN_DIST = 24, MAX_DIST = 56;
	public static final float CHANCE = 0.12f;
	public static final String NATIVE_TAG = "projecthero.viltrum_native";

	private ViltrumSpawns() {
	}

	static void initialize() {
		SpaceSpawnRules.register(SpaceDimensions.VILTRUM, ViltrumSpawns::tick);
	}

	/** The Viltrumite type, if the invasion branch has registered it. */
	public static Optional<EntityType<?>> type() {
		return BuiltInRegistries.ENTITY_TYPE.getOptional(VILTRUMITE);
	}

	static void tick(ServerLevel level, ServerPlayer p) {
		if (level.getDifficulty() == Difficulty.PEACEFUL || p.isCreative() || p.isSpectator() || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) {
			return;
		}
		Optional<EntityType<?>> type = type();
		if (type.isEmpty() || level.random.nextFloat() >= CHANCE) {
			return;
		}
		ViltrumTerrain t = ViltrumChunkGenerator.of(level);
		if (t == null) {
			return;
		}
		ViltrumTerrain.City city = t.nearestCity(p.getBlockX(), p.getBlockZ(), NEAR_CITY);
		if (city == null || ViltrumArena.active() && ViltrumPlan.arenaDistance(p.getX(), p.getZ()) < 200) {
			return;
		}
		EntityType<?> et = type.get();
		int near = level.getEntities(et, new AABB(p.blockPosition()).inflate(64), Entity::isAlive).size();
		if (near >= CAP) {
			return;
		}
		int group = 1 + level.random.nextInt(3);
		for (int tries = 0; tries < 8 && group > 0; tries++) {
			double a = level.random.nextDouble() * Math.PI * 2, r = MIN_DIST + level.random.nextDouble() * (MAX_DIST - MIN_DIST);
			int x = p.getBlockX() + (int) Math.round(Math.cos(a) * r), z = p.getBlockZ() + (int) Math.round(Math.sin(a) * r);
			if (Math.hypot(x - city.x(), z - city.z()) > ViltrumCityBuilder.WALL_OUT + 10 || !level.hasChunkAt(new BlockPos(x, 0, z))) {
				continue;
			}
			BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
			if (!level.getBlockState(at).isAir() || !level.getBlockState(at.above()).isAir()) {
				continue;
			}
			Entity e = et.spawn(level, at, MobSpawnType.NATURAL);
			if (e != null) {
				group--;
				e.addTag(NATIVE_TAG); // the invasion branch can tell natives from invaders
			}
		}
	}
}
