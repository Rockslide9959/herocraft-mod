package com.projecthero.mod.space.mob;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.space.mars.city.MarsCities;
import com.projecthero.mod.space.rocket.RocketEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: Martian Raiders roam the Mars surface in patrols, like vanilla's pillager patrols. This is their only natural spawn.
 * A patrol appears far from <b>every</b> player, behind or beside them and never ahead, with no target, and walks a long route
 * ({@link MartianRaiderEntity}'s patrol goal). Its first leg passes near the player it was made for, so patrols do get met.
 *
 * <p>Called through {@link SpaceSpawnRules} every 40 ticks per player on Mars. {@link #TRACKS} holds ids and positions only and is
 * cleared in {@code ServerStateReset} through {@code MarsMod.clearSessionState}.
 */
public final class RaiderPatrols {
	/** How far from every player a patrol appears, in blocks, measured flat (a flier overhead counts as close). */
	public static final int MIN_DIST = 72, MAX_DIST = 112;
	/** Raiders in a patrol, the leader included. */
	public static final int MIN_SIZE = 3, MAX_SIZE = 5;
	/** Patrols within {@link #NEAR} blocks of a player before no more are made for them. */
	public static final int MAX_PATROLS = 2;
	public static final double NEAR = 128.0;
	/** Ticks between new patrols (3 to 5 minutes), and before the first one after arriving on Mars (2 minutes). */
	public static final int MIN_GAP = 3600, MAX_GAP = 6000, FIRST_GAP = 2400;
	/** No patrol appears this close to a parked rocket, or to where a player landed in the last {@link #LANDING_TICKS}. */
	public static final double LANDING_CLEAR = 100.0;
	public static final int LANDING_TICKS = 6000;
	/** Faster than this (blocks a tick, so 9 blocks a second) is flying or driving: no patrol is made for that player. */
	public static final double FAST = 0.45;
	/** A patrol goes away beyond this distance from every player, unless someone within {@link #SIGHT} faces it. */
	public static final double DESPAWN_DIST = 128.0;
	/** The Raiders' tracking range: no client ever has one further away than this. */
	public static final double SIGHT = 160.0;
	/** The patrol's first leg passes this far to one side of the player. */
	public static final int PASS_MIN = 28, PASS_MAX = 56;
	/** Cosine of 75 degrees: anything nearer to straight ahead than that counts as in front. */
	private static final double FRONT = 0.26;

	private static final class Track {
		Vec3 pos, vel = Vec3.ZERO, landing;
		long seen, landedAt, next;
		boolean down;
	}

	private static final Map<UUID, Track> TRACKS = new HashMap<>();

	private RaiderPatrols() {
	}

	public static void clearSessionState() {
		TRACKS.clear();
	}

	// ------------------------------------------------------------------ the rule

	static void tick(ServerLevel level, ServerPlayer p) {
		long now = level.getGameTime();
		Track t = track(level, p, now);
		if (now < t.next || SpaceMobSpawns.skip(level, p) || t.vel.length() > FAST || p.getVehicle() instanceof RocketEntity
				|| p.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getBlockX(), p.getBlockZ()) - 12) {
			return; // not yet, not for them, on the move, or underground
		}
		if (!underMobCap(level) || patrolsNear(level, p.position()) >= MAX_PATROLS) {
			return;
		}
		BlockPos at = spot(level, p, now);
		if (at == null) {
			return;
		}
		RandomSource r = level.random;
		if (!spawn(level, at, r.nextIntBetweenInclusive(MIN_SIZE, MAX_SIZE), firstLeg(at, p.position(), r)).isEmpty()) {
			for (ServerPlayer o : level.players()) { // friends travelling together share one gap
				Track ot = TRACKS.get(o.getUUID());
				if (ot != null && flat(o.position(), p.position()) < NEAR) {
					ot.next = now + r.nextIntBetweenInclusive(MIN_GAP, MAX_GAP);
				}
			}
		}
	}

	private static Track track(ServerLevel level, ServerPlayer p, long now) {
		Track t = TRACKS.get(p.getUUID());
		if (t == null || now < t.seen || now - t.seen > 100) { // just arrived on Mars
			t = new Track();
			t.next = now + FIRST_GAP;
			TRACKS.put(p.getUUID(), t);
		} else if (now > t.seen) {
			t.vel = p.position().subtract(t.pos).scale(1.0 / (now - t.seen));
		}
		t.pos = p.position();
		t.seen = now;
		if (!t.down) { // the landing spot is where they first touch the ground
			t.landing = t.pos;
			t.landedAt = now;
			t.down = p.getRootVehicle().onGround();
		}
		return t;
	}

	/** Vanilla's own hostile mob cap. */
	private static boolean underMobCap(ServerLevel level) {
		var s = level.getChunkSource().getLastSpawnState();
		return s == null || s.getMobCategoryCounts().getInt(MobCategory.MONSTER) < MobCategory.MONSTER.getMaxInstancesPerChunk() * s.getSpawnableChunkCount() / 289;
	}

	private static int patrolsNear(ServerLevel level, Vec3 at) {
		Set<UUID> ids = new HashSet<>();
		for (MartianRaiderEntity r : level.getEntitiesOfClass(MartianRaiderEntity.class, AABB.ofSize(at, NEAR * 2, 512, NEAR * 2), MartianRaiderEntity::patrolling)) {
			ids.add(r.patrol());
		}
		return ids.size();
	}

	// ------------------------------------------------------------------ where

	private static double flat(Vec3 a, Vec3 b) {
		return Math.hypot(a.x - b.x, a.z - b.z);
	}

	private static boolean ahead(Vec3 from, Vec3 dir, Vec3 at) {
		double d = flat(from, at), l = Math.hypot(dir.x, dir.z);
		return d > 1.0e-4 && l > 1.0e-4 && ((at.x - from.x) * dir.x + (at.z - from.z) * dir.z) / (d * l) > FRONT;
	}

	/** Pure: may a patrol appear at {@code at} with a player at {@code player}, facing {@code yaw}, moving {@code vel} a tick? */
	public static boolean allowed(Vec3 player, float yaw, Vec3 vel, Vec3 at) {
		return flat(player, at) >= MIN_DIST && !ahead(player, Vec3.directionFromRotation(0, yaw), at)
				&& !(vel.length() > FAST && ahead(player, vel, at));
	}

	/** No player is facing {@code at} (a patrol only goes away then). */
	static boolean unseen(ServerLevel level, Vec3 at) {
		for (ServerPlayer p : level.players()) {
			if (flat(p.position(), at) < SIGHT && ahead(p.position(), Vec3.directionFromRotation(0, p.getYRot()), at)) {
				return false;
			}
		}
		return true;
	}

	private static BlockPos spot(ServerLevel level, ServerPlayer p, long now) {
		for (int tries = 0; tries < 12; tries++) {
			double ang = level.random.nextDouble() * Math.PI * 2, d = MIN_DIST + level.random.nextDouble() * (MAX_DIST - MIN_DIST);
			BlockPos at = ground(level, Mth.floor(p.getX() + Math.cos(ang) * d), Mth.floor(p.getZ() + Math.sin(ang) * d));
			if (at != null && clear(level, at.getBottomCenter(), now)) {
				return at;
			}
		}
		return null;
	}

	private static boolean clear(ServerLevel level, Vec3 at, long now) {
		for (ServerPlayer p : level.players()) {
			Track t = TRACKS.get(p.getUUID());
			if (!allowed(p.position(), p.getYRot(), t == null ? Vec3.ZERO : t.vel, at)
					|| t != null && now - t.landedAt < LANDING_TICKS && flat(t.landing, at) < LANDING_CLEAR) {
				return false;
			}
		}
		return level.getEntitiesOfClass(RocketEntity.class, AABB.ofSize(at, LANDING_CLEAR * 2, 512, LANDING_CLEAR * 2), r -> flat(r.position(), at) < LANDING_CLEAR).isEmpty();
	}

	/** Dry, unlit, open ground in a ticking chunk at that column, or null. */
	private static BlockPos ground(ServerLevel level, int x, int z) {
		BlockPos at = new BlockPos(x, 0, z);
		if (!level.hasChunkAt(at) || !level.isPositionEntityTicking(at)) {
			return null;
		}
		at = at.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z));
		return at.getY() > level.getMinBuildHeight() + 1 && walkable(level, at) && level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir()
				&& level.getBrightness(LightLayer.BLOCK, at) < 8 && !MarsCities.hasAir(level, x, at.getY(), z) ? at : null;
	}

	/** Solid, dry ground under {@code at}. */
	static boolean walkable(ServerLevel level, BlockPos at) {
		return level.getFluidState(at).isEmpty() && level.getFluidState(at.below()).isEmpty() && level.getBlockState(at.below()).isSolid();
	}

	/** A first waypoint that takes the patrol past the player, {@link #PASS_MIN} to {@link #PASS_MAX} blocks to one side, and on. */
	static BlockPos firstLeg(BlockPos from, Vec3 player, RandomSource r) {
		double dx = player.x - from.getX(), dz = player.z - from.getZ(), l = Math.max(1, Math.hypot(dx, dz));
		double side = r.nextIntBetweenInclusive(PASS_MIN, PASS_MAX) * (r.nextBoolean() ? 1 : -1);
		return from.offset(Mth.floor((dx - dz / l * side) * 1.7), 0, Mth.floor((dz + dx / l * side) * 1.7));
	}

	// ------------------------------------------------------------------ the group

	/** A patrol round {@code at}, or nothing when there is no room for {@link #MIN_SIZE}. */
	private static List<MartianRaiderEntity> spawn(ServerLevel level, BlockPos at, int size, BlockPos waypoint) {
		List<MartianRaiderEntity> out = new ArrayList<>();
		for (int tries = 0; tries < size * 4 && out.size() < size; tries++) {
			BlockPos q = out.isEmpty() ? at : ground(level, at.getX() + level.random.nextInt(9) - 4, at.getZ() + level.random.nextInt(9) - 4);
			MartianRaiderEntity m = q == null || Math.abs(q.getY() - at.getY()) > 4 ? null : SpaceMobs.MARTIAN_RAIDER.create(level);
			if (m == null) {
				continue;
			}
			m.moveTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5, level.random.nextFloat() * 360f, 0f);
			if (level.noCollision(m)) {
				m.finalizeSpawn(level, level.getCurrentDifficultyAt(q), MobSpawnType.PATROL, null);
				out.add(m);
			}
		}
		if (out.size() < MIN_SIZE) {
			out.forEach(Entity::discard);
			return List.of();
		}
		form(out, waypoint);
		out.forEach(level::addFreshEntity);
		return out;
	}

	/** Makes these Raiders one patrol: the first leads, with the banner. */
	public static void form(List<MartianRaiderEntity> raiders, BlockPos waypoint) {
		UUID id = UUID.randomUUID();
		for (int i = 0; i < raiders.size(); i++) {
			raiders.get(i).joinPatrol(id, i == 0, waypoint);
		}
	}

	/** The leader's banner, worn on the head like a pillager captain's. */
	static ItemStack banner(HolderLookup.Provider registries) {
		HolderLookup.RegistryLookup<BannerPattern> p = registries.lookupOrThrow(Registries.BANNER_PATTERN);
		ItemStack s = new ItemStack(Items.RED_BANNER);
		s.set(DataComponents.BANNER_PATTERNS, new BannerPatternLayers.Builder()
				.add(p.getOrThrow(BannerPatterns.TRIANGLE_BOTTOM), DyeColor.BLACK)
				.add(p.getOrThrow(BannerPatterns.RHOMBUS_MIDDLE), DyeColor.ORANGE)
				.add(p.getOrThrow(BannerPatterns.BORDER), DyeColor.BLACK).build());
		return s;
	}
}
