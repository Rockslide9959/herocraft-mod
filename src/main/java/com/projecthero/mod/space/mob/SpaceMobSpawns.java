package com.projecthero.mod.space.mob;

import java.util.List;
import java.util.function.BiPredicate;

import com.projecthero.mod.space.SpaceBodies;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceSpawnRules;
import com.projecthero.mod.space.village.MoonVillages;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 space phase 3: the space mobs' natural spawns, through phase 1's {@link SpaceSpawnRules} (called every 40 ticks per
 * player in a space dimension; the biomes themselves spawn nothing, and these rules only exist for the space dimensions, so none
 * of these mobs ever spawns in the overworld).
 *
 * <p>Every rule: no spawns on Peaceful, for spectators or creative players, or when the cap of that mob within
 * {@link #CAP_RADIUS} of the player is reached; a spawn spot is 24-44 blocks away on the surface (in space: open air), never in
 * block light 8 or more (a lit base is safe), never in a Moon village's air and never in sight-line range closer than 24.
 *
 * <table>
 *   <tr><th>Mob</th><th>Where</th><th>Cap</th><th>Chance / check</th><th>Group</th></tr>
 *   <tr><td>Lunar Drone Sentinel</td><td>Moon: Dark Plains, and any region near a Lunar Base</td><td>4 (6 near the base)</td><td>25% (40%)</td><td>1-2</td></tr>
 *   <tr><td>Lost Astronaut</td><td>Moon: Highlands</td><td>5</td><td>20%</td><td>1-3</td></tr>
 *   <tr><td>Dust Lurker</td><td>Moon: Silver Dunes, on powder</td><td>4</td><td>22%</td><td>1 (buried)</td></tr>
 *   <tr><td>Hollow</td><td>Moon: Shadow Craters</td><td>4 (6 near the Maw)</td><td>15%</td><td>1-2</td></tr>
 *   <tr><td>Martian Raider</td><td>Mars surface</td><td>8</td><td>12% (storm: 30%, an ambush from behind at 12-18)</td><td>3-5</td></tr>
 *   <tr><td>Cryo Stalker</td><td>icy moon, on ice</td><td>4</td><td>20%</td><td>1 (spawns camouflaged)</td></tr>
 *   <tr><td>Space Pirate</td><td>space, inside the asteroid belt</td><td>5 (8 near the Pirate Outpost)</td><td>15% (35%)</td><td>2-3</td></tr>
 * </table>
 *
 * <p>Phase 2 hooks, wired to phase 2's code: {@link #MARS_STORM} ({@code MarsDustStorm.active}), {@link #NEAR_LUNAR_BASE} and
 * {@link #NEAR_PIRATE_OUTPOST} (inside a piece of the {@code SpaceStructures} Lunar Base / Pirate Outpost).
 */
public final class SpaceMobSpawns {
	public static final double CAP_RADIUS = 64.0;
	public static final int MIN_DIST = 24, MAX_DIST = 44;

	/** Is a Martian dust storm blowing at this spot? (phase 2; also true inside an Ares Colossus's storm). */
	public static volatile BiPredicate<ServerLevel, BlockPos> MARS_STORM = (l, p) -> com.projecthero.mod.space.weather.MarsDustStorm.active(l);
	/** Is this spot near an Abandoned Lunar Base? (phase 2) */
	public static volatile BiPredicate<ServerLevel, BlockPos> NEAR_LUNAR_BASE = (l, p) -> inStructure(l, p, com.projecthero.mod.space.structure.SpaceStructures.LUNAR_BASE);
	/** Is this spot near the Pirate Outpost? (phase 2) */
	public static volatile BiPredicate<ServerLevel, BlockPos> NEAR_PIRATE_OUTPOST = (l, p) -> inStructure(l, p, com.projecthero.mod.space.structure.SpaceStructures.PIRATE_OUTPOST);

	/** Is {@code pos} inside a piece of that structure (phase 2's {@code SpaceStructures})? */
	static boolean inStructure(ServerLevel level, BlockPos pos, net.minecraft.resources.ResourceKey<net.minecraft.world.level.levelgen.structure.Structure> key) {
		try {
			var s = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(key);
			return s != null && level.structureManager().getStructureWithPieceAt(pos, s).isValid();
		} catch (RuntimeException e) {
			return false;
		}
	}

	private SpaceMobSpawns() {
	}

	static void initialize() {
		SpaceSpawnRules.register(SpaceDimensions.MOON, SpaceMobSpawns::moon);
		SpaceSpawnRules.register(SpaceDimensions.MARS, SpaceMobSpawns::mars);
		SpaceSpawnRules.register(SpaceDimensions.ICY_MOON, SpaceMobSpawns::icyMoon);
		SpaceSpawnRules.register(SpaceDimensions.SPACE, SpaceMobSpawns::belt);
	}

	/** True when a dust storm blows at {@code pos} (phase 2's storm, or an Ares Colossus's). */
	public static boolean stormAt(ServerLevel level, BlockPos pos) {
		try {
			return MARS_STORM.test(level, pos) || com.projecthero.mod.space.ares.AresStorm.active(level, pos);
		} catch (RuntimeException e) {
			return false;
		}
	}

	/** Pure: may another of this mob spawn with {@code nearby} already within the cap radius? */
	public static boolean underCap(int nearby, int cap) {
		return nearby < cap;
	}

	public static int sentinelCap(boolean nearBase) {
		return nearBase ? 6 : 4;
	}

	public static float sentinelChance(boolean nearBase) {
		return nearBase ? 0.40f : 0.25f;
	}

	public static final int RAIDER_CAP = 8;

	public static float raiderChance(boolean storm) {
		return storm ? 0.30f : 0.12f;
	}

	public static final int STALKER_CAP = 4;
	public static final float STALKER_CHANCE = 0.20f;

	public static int pirateCap(boolean nearOutpost) {
		return nearOutpost ? 8 : 5;
	}

	public static float pirateChance(boolean nearOutpost) {
		return nearOutpost ? 0.35f : 0.15f;
	}

	/** Players these rules never spawn for. */
	static boolean skip(ServerLevel level, ServerPlayer p) {
		return level.getDifficulty() == Difficulty.PEACEFUL || p.isSpectator() || p.isCreative()
				|| !level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING);
	}

	static int count(ServerLevel level, ServerPlayer p, Class<? extends Mob> type) {
		AABB box = p.getBoundingBox().inflate(CAP_RADIUS);
		return level.getEntitiesOfClass(type, box, e -> e.isAlive()).size();
	}

	// ------------------------------------------------------------------ the rules

	public static final int ASTRONAUT_CAP = 5, LURKER_CAP = 4;
	public static final float ASTRONAUT_CHANCE = 0.20f, LURKER_CHANCE = 0.22f, HOLLOW_CHANCE = 0.15f;

	public static int hollowCap(boolean nearMaw) {
		return nearMaw ? 6 : 4;
	}

	/** The mob of a Moon region (v0.18.2); a Lunar Base is guarded by Sentinels wherever it stands. */
	public static EntityType<? extends Mob> moonMob(String biome, boolean nearBase) {
		if (nearBase) {
			return SpaceMobs.LUNAR_SENTINEL;
		}
		return switch (biome) {
			case "moon_dunes" -> SpaceMobs.DUST_LURKER;
			case "moon_shadow" -> SpaceMobs.HOLLOW;
			case "moon_maria" -> SpaceMobs.LUNAR_SENTINEL;
			default -> SpaceMobs.LOST_ASTRONAUT;
		};
	}

	static void moon(ServerLevel level, ServerPlayer p) {
		float roll = level.random.nextFloat();
		if (skip(level, p) || roll >= 0.40f) {
			return;
		}
		BlockPos at = surfaceSpot(level, p, MIN_DIST, MAX_DIST, null);
		if (at == null) {
			return;
		}
		boolean base = NEAR_LUNAR_BASE.test(level, p.blockPosition());
		EntityType<? extends Mob> type = moonMob(level.getBiome(at).unwrapKey().map(k -> k.location().getPath()).orElse("moon"), base);
		if (type == SpaceMobs.LUNAR_SENTINEL) {
			if (roll < sentinelChance(base) && underCap(count(level, p, LunarSentinelEntity.class), sentinelCap(base))) {
				int n = 1 + level.random.nextInt(2);
				for (int i = 0; i < n; i++) {
					spawn(level, SpaceMobs.LUNAR_SENTINEL, at.offset(i * 2, 3, 0));
				}
			}
		} else if (type == SpaceMobs.LOST_ASTRONAUT) {
			int near = count(level, p, LostAstronautEntity.class);
			if (roll < ASTRONAUT_CHANCE && underCap(near, ASTRONAUT_CAP)) {
				group(level, type, at, Math.min(ASTRONAUT_CAP - near, 1 + level.random.nextInt(3)));
			}
		} else if (type == SpaceMobs.DUST_LURKER) {
			if (roll < LURKER_CHANCE && underCap(count(level, p, DustLurkerEntity.class), LURKER_CAP) && DustLurkerEntity.diggable(level.getBlockState(at.below()))) {
				DustLurkerEntity l = spawn(level, SpaceMobs.DUST_LURKER, at);
				if (l != null) {
					l.bury();
				}
			}
		} else {
			int near = count(level, p, HollowEntity.class);
			int cap = hollowCap(inStructure(level, p.blockPosition(), com.projecthero.mod.space.structure.SpaceStructures.MOON_MAW));
			if (roll < HOLLOW_CHANCE && underCap(near, cap)) {
				group(level, type, at, Math.min(cap - near, 1 + level.random.nextInt(2)));
			}
		}
	}

	/** {@code n} of them round {@code at}, each on its own column's surface. */
	private static void group(ServerLevel level, EntityType<? extends Mob> type, BlockPos at, int n) {
		for (int i = 0; i < n; i++) {
			BlockPos q = i == 0 ? at
					: level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.offset(level.random.nextInt(7) - 3, 0, level.random.nextInt(7) - 3));
			if (Math.abs(q.getY() - at.getY()) <= 6) {
				spawn(level, type, q);
			}
		}
	}

	static void mars(ServerLevel level, ServerPlayer p) {
		if (skip(level, p)) {
			return;
		}
		boolean storm = stormAt(level, p.blockPosition());
		int nearby = count(level, p, MartianRaiderEntity.class);
		if (!underCap(nearby, RAIDER_CAP) || level.random.nextFloat() >= raiderChance(storm)) {
			return;
		}
		// in a storm the pack comes from behind, out of the dust
		BlockPos at = storm ? surfaceSpot(level, p, 12, 18, p.getLookAngle().scale(-1)) : surfaceSpot(level, p, MIN_DIST, MAX_DIST, null);
		if (at == null) {
			return;
		}
		int pack = Math.min(RAIDER_CAP - nearby, 3 + level.random.nextInt(3));
		MartianRaiderEntity first = null;
		for (int i = 0; i < pack; i++) {
			MartianRaiderEntity r = spawn(level, SpaceMobs.MARTIAN_RAIDER, at.offset(level.random.nextInt(5) - 2, 0, level.random.nextInt(5) - 2));
			if (r != null && storm) {
				r.setTarget(p);
				if (first == null) {
					first = r;
				}
			}
		}
		if (first != null) {
			first.warCry(level, p);
		}
	}

	static void icyMoon(ServerLevel level, ServerPlayer p) {
		if (skip(level, p)) {
			return;
		}
		if (!underCap(count(level, p, CryoStalkerEntity.class), STALKER_CAP) || level.random.nextFloat() >= STALKER_CHANCE) {
			return;
		}
		BlockPos at = surfaceSpot(level, p, MIN_DIST, MAX_DIST, null);
		if (at != null && CryoStalkerEntity.isIce(level.getBlockState(at.below()))) {
			CryoStalkerEntity s = spawn(level, SpaceMobs.CRYO_STALKER, at);
			if (s != null) {
				s.setCamouflaged(true);
			}
		}
	}

	static void belt(ServerLevel level, ServerPlayer p) {
		if (skip(level, p) || !SpaceBodies.inBelt(p.getX(), p.getY(), p.getZ())) {
			return;
		}
		boolean outpost = NEAR_PIRATE_OUTPOST.test(level, p.blockPosition());
		int nearby = count(level, p, SpacePirateEntity.class);
		if (!underCap(nearby, pirateCap(outpost)) || level.random.nextFloat() >= pirateChance(outpost)) {
			return;
		}
		BlockPos at = airSpot(level, p, 28, 46);
		if (at == null) {
			return;
		}
		int crew = Math.min(pirateCap(outpost) - nearby, 2 + level.random.nextInt(2));
		for (int i = 0; i < crew; i++) {
			spawn(level, SpaceMobs.SPACE_PIRATE, at.offset(i * 2, i, 0));
		}
	}

	// ------------------------------------------------------------------ spots

	/**
	 * A surface spot {@code min..max} blocks from the player (around {@code toward} when given): the top block's air above, not
	 * lit (block light below 8), with room for a 2-tall mob. Null after a few failed tries.
	 */
	static BlockPos surfaceSpot(ServerLevel level, ServerPlayer p, int min, int max, Vec3 toward) {
		for (int tries = 0; tries < 6; tries++) {
			double ang = toward != null ? Math.atan2(toward.z, toward.x) + (level.random.nextDouble() - 0.5) * 1.2 : level.random.nextDouble() * Math.PI * 2;
			double r = min + level.random.nextDouble() * (max - min);
			int x = Mth.floor(p.getX() + Math.cos(ang) * r), z = Mth.floor(p.getZ() + Math.sin(ang) * r);
			if (!level.hasChunkAt(new BlockPos(x, 0, z))) {
				continue;
			}
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			if (y <= level.getMinBuildHeight() + 1) {
				continue;
			}
			BlockPos at = new BlockPos(x, y, z);
			if (!level.getBlockState(at).isAir() || !level.getBlockState(at.above()).isAir() || level.getBrightness(LightLayer.BLOCK, at) >= 8
					|| inVillage(level, at)) {
				continue;
			}
			return at;
		}
		return null;
	}

	/** An open-air spot in space {@code min..max} blocks from the player (a 3x3x3 of air, in the belt). */
	static BlockPos airSpot(ServerLevel level, ServerPlayer p, int min, int max) {
		for (int tries = 0; tries < 6; tries++) {
			Vec3 d = new Vec3(level.random.nextGaussian(), level.random.nextGaussian() * 0.4, level.random.nextGaussian());
			if (d.lengthSqr() < 1.0e-4) {
				continue;
			}
			Vec3 at = p.position().add(d.normalize().scale(min + level.random.nextDouble() * (max - min)));
			BlockPos b = BlockPos.containing(at);
			if (!level.hasChunkAt(b) || !SpaceBodies.inBelt(at.x, at.y, at.z)) {
				continue;
			}
			boolean clear = true;
			for (BlockPos q : BlockPos.betweenClosed(b.offset(-1, -1, -1), b.offset(1, 1, 1))) {
				if (!level.getBlockState(q).isAir()) {
					clear = false;
					break;
				}
			}
			if (clear) {
				return b;
			}
		}
		return null;
	}

	/** In a Moon village's air, such as the floor of its open crack: nothing hostile spawns there. */
	private static boolean inVillage(ServerLevel level, BlockPos at) {
		return MoonVillages.hasAir(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5)
				|| com.projecthero.mod.space.mars.city.MarsCities.hasAir(level, at.getX(), at.getY(), at.getZ());
	}

	static <T extends Mob> T spawn(ServerLevel level, EntityType<T> type, BlockPos at) {
		if (inVillage(level, at)) {
			return null;
		}
		T mob = type.create(level);
		if (mob == null) {
			return null;
		}
		mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360f, 0f);
		if (!level.noCollision(mob)) {
			return null;
		}
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.NATURAL, null);
		level.addFreshEntityWithPassengers(mob);
		return mob;
	}

	/** Every space mob type (tests). */
	public static List<EntityType<? extends Mob>> types() {
		return List.of(SpaceMobs.LUNAR_SENTINEL, SpaceMobs.MARTIAN_RAIDER, SpaceMobs.CRYO_STALKER, SpaceMobs.SPACE_PIRATE,
				SpaceMobs.LOST_ASTRONAUT, SpaceMobs.DUST_LURKER, SpaceMobs.HOLLOW);
	}
}
