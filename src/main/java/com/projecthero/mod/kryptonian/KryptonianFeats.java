package com.projecthero.mod.kryptonian;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.event.EventManager;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.hero.power.p09.FrostStacks;
import com.projecthero.mod.kryptonian.data.KryptonianState;
import com.projecthero.mod.kryptonian.entity.KryptonianChunkEntity;
import com.projecthero.mod.kryptonian.item.KryptonianItems;
import com.projecthero.mod.server.DimensionLocks;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceMod;
import com.projecthero.mod.space.SpaceTravel;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The second half of the v0.18.11 Superman revamp ({@link KryptonianMoves} is the first):
 * <ul>
 *   <li><b>Z</b>: tap for a gust that throws enemies back, hold for the Freeze Breath, which now freezes them solid (the shared
 *       {@link FrostStacks} ice). A punch shatters the ice, once per freeze.</li>
 *   <li><b>R while Heat Vision burns</b>: the beams sweep from one side to the other.</li>
 *   <li><b>Shift+V with nobody to grab</b>: rips up a chunk of ground to throw.</li>
 *   <li><b>Sun power</b>: above {@link KryptonianConfig#SUN_POWER_SOLAR} he glows and hits a little harder; high up in daylight he
 *       fills up quickly ({@link Kryptonian#highSun}).</li>
 *   <li><b>Shift+X held</b>: Moonshot, from the Overworld to the Moon and from the Moon back to where he left.</li>
 * </ul>
 */
public final class KryptonianFeats {
	private static final class Sweep {
		final long start;
		final Set<Integer> hit = new HashSet<>();

		Sweep(long start) {
			this.start = start;
		}
	}

	private record Moon(long start, ResourceKey<Level> to) {
	}

	private static final Map<UUID, Long> BREATH_HELD = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAUNCH_HELD = new ConcurrentHashMap<>();
	private static final Map<UUID, Sweep> SWEEPS = new ConcurrentHashMap<>();
	/** Player -> the chunk of ground he carries (entity id). */
	private static final Map<UUID, Integer> CHUNKS = new ConcurrentHashMap<>();
	private static final Map<UUID, Moon> MOONS = new ConcurrentHashMap<>();

	private KryptonianFeats() {
	}

	static void clearSessionState() {
		BREATH_HELD.clear();
		LAUNCH_HELD.clear();
		SWEEPS.clear();
		CHUNKS.clear();
		MOONS.clear();
	}

	/** Death, logout, world change, kryptonite, burn-out: everything here ends. */
	static void clear(ServerPlayer p) {
		UUID id = p.getUUID();
		BREATH_HELD.remove(id);
		LAUNCH_HELD.remove(id);
		SWEEPS.remove(id);
		MOONS.remove(id);
		if (CHUNKS.remove(id) != null) { // the chunk sees nobody holds it any more and falls apart
			setChunkState(p, -1);
		}
	}

	static boolean winding(UUID id) {
		return BREATH_HELD.containsKey(id) || LAUNCH_HELD.containsKey(id);
	}

	/** His body is on its way to the Moon (or home): no other key does anything. */
	static boolean busy(ServerPlayer p) {
		return MOONS.containsKey(p.getUUID());
	}

	static boolean running(ServerPlayer p, String id) {
		return switch (id) {
			case KryptonianAbilities.HEAT_SWEEP -> SWEEPS.containsKey(p.getUUID());
			case KryptonianAbilities.GROUND_CHUNK -> CHUNKS.containsKey(p.getUUID());
			case KryptonianAbilities.MOONSHOT -> MOONS.containsKey(p.getUUID());
			default -> false;
		};
	}

	private static ServerLevel level(ServerPlayer p) {
		return (ServerLevel) p.level();
	}

	private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
	}

	// ---------------------------------------------------------------- Z: tap (gust) or hold (Freeze Breath)

	static void pressBreath(ServerPlayer p) {
		if (Kryptonian.canAct(p)) {
			BREATH_HELD.put(p.getUUID(), p.level().getGameTime());
		}
	}

	static void releaseBreath(ServerPlayer p) {
		if (BREATH_HELD.remove(p.getUUID()) != null) {
			gust(p);
		} else {
			KryptonianAbilities.stopFreezeBreath(p);
		}
	}

	/** One hard puff: everything in front is thrown back. Bosses only take the damage. */
	static void gust(ServerPlayer p) {
		if (!KryptonianAbilities.begin(p, KryptonianAbilities.GUST, KryptonianConfig.GUST_COST)) {
			return;
		}
		KryptonianAbilities.cooldown(p, KryptonianAbilities.GUST, KryptonianConfig.GUST_COOLDOWN);
		Kryptonian.setAnim(p, KryptonianState.ANIM_GUST);
		ServerLevel level = level(p);
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		for (LivingEntity e : KryptonianCombat.cone(p, eye, look, KryptonianConfig.GUST_RANGE, KryptonianConfig.GUST_CONE_DEGREES)) {
			if (KryptonianAbilities.isCarriedBy(p, e) || !p.hasLineOfSight(e)) {
				continue;
			}
			double falloff = 1.0 - 0.5 * Math.min(1.0, e.distanceTo(p) / KryptonianConfig.GUST_RANGE);
			KryptonianCombat.strike(p, e, p.position(), KryptonianConfig.GUST_DAMAGE, KryptonianConfig.GUST_KNOCKBACK * falloff,
					KryptonianConfig.GUST_LIFT, true);
			e.clearFire();
		}
		Vec3 mouth = eye.add(0, -0.15, 0);
		for (int i = 1; i <= 7; i++) {
			double d = i * KryptonianConfig.GUST_RANGE / 7.0;
			Vec3 c = mouth.add(look.scale(d));
			double r = d * Math.tan(Math.toRadians(KryptonianConfig.GUST_CONE_DEGREES * 0.5)) * 0.45;
			level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 3, r, r * 0.6, r, 0.06);
			if (i % 2 == 1) {
				level.sendParticles(ParticleTypes.SNOWFLAKE, c.x, c.y, c.z, 2, r, r * 0.6, r, 0.04);
			}
			if (i == 3 || i == 6) {
				level.sendParticles(ParticleTypes.GUST, c.x, c.y, c.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
		sound(level, p.position(), SoundEvents.BREEZE_SHOOT, 1.4f, 0.7f);
		sound(level, p.position(), SoundEvents.WIND_CHARGE_BURST.value(), 1.0f, 0.8f);
	}

	/** One hit of the breath on one creature: a layer of Frost; five and it is frozen solid. Bosses are only slowed. */
	static void frost(ServerPlayer p, LivingEntity e) {
		if (!KryptonianCombat.isBoss(e)) {
			FrostStacks.add(p, e, 1);
		}
	}

	/** After a punch lands: a creature frozen solid bursts out of its ice for extra damage, once per freeze. */
	static void shatter(ServerPlayer p, LivingEntity e) {
		if (!e.isAlive() || !FrostStacks.shatter(e)) {
			return;
		}
		KryptonianCombat.strike(p, e, p.position(), e instanceof Player ? KryptonianConfig.SHATTER_PLAYER_DAMAGE : KryptonianConfig.SHATTER_DAMAGE, 0.0, 0.0, true);
		ServerLevel level = level(p);
		Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
		double w = e.getBbWidth() * 0.6, h = e.getBbHeight() * 0.4;
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), c.x, c.y, c.z, 45, w, h, w, 0.25);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()), c.x, c.y, c.z, 20, w, h, w, 0.3);
		level.sendParticles(ParticleTypes.SNOWFLAKE, c.x, c.y, c.z, 16, w, h, w, 0.12);
		sound(level, c, SoundEvents.GLASS_BREAK, 1.6f, 0.7f);
		sound(level, c, SoundEvents.PLAYER_HURT_FREEZE, 1.0f, 1.3f);
		KryptonianCombat.shake(level, c, 0.2f, 5, 12.0);
	}

	// ---------------------------------------------------------------- R while Heat Vision burns: the sweep

	/** How far (degrees, + = to his right) the beams point off his look, {@code age} ticks into a sweep. Client-safe. */
	public static float sweepAngle(float age) {
		float half = KryptonianConfig.SWEEP_DEGREES * 0.5f;
		if (age <= 0f || age >= KryptonianConfig.SWEEP_TICKS) {
			return 0f;
		}
		if (age < 2f) {
			return Mth.lerp(age / 2f, 0f, -half);
		}
		if (age < 8f) {
			float t = (age - 2f) / 6f;
			return Mth.lerp(t * t * (3f - 2f * t), -half, half);
		}
		return Mth.lerp((age - 8f) / (KryptonianConfig.SWEEP_TICKS - 8f), half, 0f);
	}

	/** The beams' direction: his look, swung round the vertical while he sweeps. Client-safe. */
	public static Vec3 heatDirection(Player p, Vec3 look, float partial) {
		KryptonianState s = p.getAttachedOrElse(ModAttachments.KRYPTONIAN_STATE, null);
		if (s == null || s.animId != KryptonianState.ANIM_SWEEP) {
			return look;
		}
		float a = sweepAngle(p.level().getGameTime() - s.animStart + partial);
		return a == 0f ? look : look.yRot((float) -Math.toRadians(a));
	}

	static void sweep(ServerPlayer p) {
		if (SWEEPS.containsKey(p.getUUID()) || com.projecthero.mod.beamclash.BeamClash.locked(p)
				|| !KryptonianAbilities.begin(p, KryptonianAbilities.HEAT_SWEEP, KryptonianConfig.SWEEP_COST)) {
			return;
		}
		KryptonianAbilities.cooldown(p, KryptonianAbilities.HEAT_SWEEP, KryptonianConfig.SWEEP_COOLDOWN);
		Kryptonian.setAnim(p, KryptonianState.ANIM_SWEEP);
		SWEEPS.put(p.getUUID(), new Sweep(p.level().getGameTime()));
		sound(level(p), p.position(), SoundEvents.BLAZE_SHOOT, 1.2f, 0.7f);
		sound(level(p), p.position(), SoundEvents.FIRECHARGE_USE, 1.0f, 0.8f);
	}

	private static void tickSweep(ServerPlayer p, Sweep w, long now) {
		long age = now - w.start;
		if (age > KryptonianConfig.SWEEP_TICKS || !Kryptonian.heatVisionActive(p) || !Kryptonian.empowered(p)) {
			SWEEPS.remove(p.getUUID());
			if (Kryptonian.state(p).animId == KryptonianState.ANIM_SWEEP) {
				Kryptonian.setAnim(p, KryptonianState.ANIM_NONE);
			}
			return;
		}
		float from = sweepAngle(age - 1), to = sweepAngle(age);
		float lo = Math.min(from, to) - 5f, hi = Math.max(from, to) + 5f;
		ServerLevel level = level(p);
		Vec3 eye = p.getEyePosition();
		for (LivingEntity e : KryptonianCombat.targets(p, p.getBoundingBox().inflate(KryptonianConfig.SWEEP_RANGE))) {
			Vec3 at = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
			double flat = Math.hypot(at.x, at.z);
			if (w.hit.contains(e.getId()) || flat > KryptonianConfig.SWEEP_RANGE || KryptonianAbilities.isCarriedBy(p, e)) {
				continue;
			}
			float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-at.x, at.z)) - p.getYRot());
			float wide = (float) Math.toDegrees(Math.atan2(e.getBbWidth() * 0.5, Math.max(0.5, flat)));
			float pitch = (float) Math.toDegrees(-Math.atan2(at.y, flat)) - p.getXRot();
			float tall = (float) Math.toDegrees(Math.atan2(e.getBbHeight() * 0.5, Math.max(0.5, flat)));
			if (yaw + wide < lo || yaw - wide > hi || Math.abs(pitch) > tall + 10f || !p.hasLineOfSight(e)) {
				continue;
			}
			w.hit.add(e.getId());
			com.projecthero.mod.hero.power.p02.LaserCooking.run(() -> KryptonianCombat.strike(p, e, eye, KryptonianConfig.SWEEP_DAMAGE, 0.6, 0.1, true,
					AbilityHelpers.fire(p)));
			e.igniteForSeconds(KryptonianConfig.HEAT_FIRE_SECONDS);
			Vec3 c = e.position().add(0, e.getBbHeight() * 0.6, 0);
			level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 8, 0.3, 0.3, 0.3, 0.05);
			level.sendParticles(ParticleTypes.LAVA, c.x, c.y, c.z, 2, 0.2, 0.2, 0.2, 0.0);
		}
	}

	// ---------------------------------------------------------------- Shift+V with nobody to grab: a chunk of ground

	static boolean hasChunk(ServerPlayer p) {
		return CHUNKS.containsKey(p.getUUID());
	}

	/** Is this chunk still in somebody's hands? */
	public static boolean isHeld(Entity chunk) {
		return CHUNKS.containsValue(chunk.getId());
	}

	/** Where the chunk sits: over his head on his hands; in flight, out in front of him. Client-safe. */
	public static Vec3 chunkSpot(Player p) {
		Vec3 flat = Vec3.directionFromRotation(0, p.getYRot());
		if (Kryptonian.isFlying(p)) {
			Vec3 look = p.getLookAngle();
			return p.getEyePosition().add(look.scale(2.3)).add(0, -0.9, 0);
		}
		Vec3 over = p.position().add(flat.scale(0.25)).add(0, p.getBbHeight() + 0.8, 0);
		KryptonianState s = p.getAttachedOrElse(ModAttachments.KRYPTONIAN_STATE, null);
		float age = s != null && s.animId == KryptonianState.ANIM_RIP ? p.level().getGameTime() - s.animStart : 99f;
		if (age < 9f) { // on its way up out of the ground
			float t = Mth.clamp((age - 1f) / 7f, 0f, 1f);
			return p.position().add(flat.scale(RIP_AHEAD)).add(0, -1.4, 0).lerp(over, t * t * (3f - 2f * t));
		}
		return over;
	}

	private static final double RIP_AHEAD = 2.6;

	/** The ground he can tear up: the block he looks at within reach, else just in front of his feet, else under them. Null = none. */
	private static BlockPos groundFor(ServerPlayer p) {
		ServerLevel level = level(p);
		BlockHitResult hit = AbilityHelpers.raycastBlock(p, KryptonianConfig.GRAB_RANGE);
		if (hit.getType() == HitResult.Type.BLOCK && solid(level, hit.getBlockPos())) {
			return hit.getBlockPos();
		}
		BlockPos ahead = BlockPos.containing(p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(RIP_AHEAD)));
		for (int dy = 0; dy <= 2; dy++) {
			if (solid(level, ahead.below(dy))) {
				return ahead.below(dy);
			}
		}
		for (int dy = 1; dy <= 3; dy++) {
			BlockPos under = p.blockPosition().below(dy);
			if (solid(level, under)) {
				return under;
			}
		}
		return null;
	}

	/** Something that can be torn out: a full solid block that is not a container, not unbreakable and not too hard. */
	private static boolean solid(ServerLevel level, BlockPos pos) {
		BlockState st = level.getBlockState(pos);
		float h = st.getDestroySpeed(level, pos);
		return st.isCollisionShapeFullBlock(level, pos) && !st.hasBlockEntity() && h >= 0f && h <= 5f;
	}

	static void ripGround(ServerPlayer p) {
		if (hasChunk(p) || !Kryptonian.canAct(p)) {
			return;
		}
		ServerLevel level = level(p);
		BlockPos at = groundFor(p);
		if (at == null) {
			Kryptonian.say(p, "message.projecthero.kryptonian.no_ground", ChatFormatting.GRAY);
			return;
		}
		if (!KryptonianAbilities.begin(p, KryptonianAbilities.GROUND_CHUNK, KryptonianConfig.CHUNK_COST)) {
			return;
		}
		KryptonianChunkEntity chunk = new KryptonianChunkEntity(KryptonianItems.CHUNK, level);
		BlockState top = look(level, at, Blocks.DIRT.defaultBlockState());
		BlockState mid = look(level, at.below(), top);
		BlockState deep = look(level, at.below(2), mid);
		chunk.setThrower(p);
		chunk.setBlocks(top, mid, deep);
		Vec3 spot = chunkSpot(p);
		chunk.moveTo(spot.x, spot.y, spot.z, p.getYRot(), 0f);
		CHUNKS.put(p.getUUID(), chunk.getId());
		if (!level.addFreshEntity(chunk)) {
			CHUNKS.remove(p.getUUID());
			return;
		}
		setChunkState(p, chunk.getId());
		Kryptonian.setAnim(p, KryptonianState.ANIM_RIP);
		dig(p, level, at);
		Vec3 c = Vec3.atCenterOf(at).add(0, 0.6, 0);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, top), c.x, c.y, c.z, 50, 1.0, 0.3, 1.0, 0.2);
		level.sendParticles(new BlockParticleOption(ParticleTypes.DUST_PILLAR, mid), c.x, c.y, c.z, 16, 0.8, 0.0, 0.8, 0.3);
		sound(level, c, SoundEvents.ROOTED_DIRT_BREAK, 1.8f, 0.5f);
		sound(level, c, top.getSoundType().getBreakSound(), 2.0f, 0.5f);
		sound(level, c, SoundEvents.DEEPSLATE_BREAK, 1.4f, 0.6f);
		KryptonianCombat.shake(level, p.position(), 0.35f, 8, 16.0);
		p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.kryptonian.chunk_hint").withStyle(ChatFormatting.GRAY), true);
	}

	/** What the chunk is drawn from: the real ground, or {@code fallback} for anything that would look odd in a lump of rock. */
	private static BlockState look(ServerLevel level, BlockPos pos, BlockState fallback) {
		BlockState st = level.getBlockState(pos);
		return st.isAir() || st.getDestroySpeed(level, pos) < 0f || st.hasBlockEntity() || st.canBeReplaced() || !st.getFluidState().isEmpty() || st.getRenderShape() != RenderShape.MODEL
				? fallback : st;
	}

	/**
	 * The pit it came out of -- only where the server allows terrain damage, he may build, and it is plain ground: nothing with contents,
	 * nothing unbreakable, never the ground he stands on, nothing inside a structure (dungeons, villages, ruins), a guarded crater or a running event. No drops.
	 */
	private static void dig(ServerPlayer p, ServerLevel level, BlockPos at) {
		if (!AbilityHelpers.canGrief() || EventManager.at(level, at) != null) {
			return;
		}
		var feet = p.getBoundingBox().inflate(0.05, 3.0, 0.05);
		for (BlockPos b : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 0, 1))) {
			if (feet.intersects(new net.minecraft.world.phys.AABB(b))) {
				continue; // he keeps his footing
			}
			int far = Math.abs(b.getX() - at.getX()) + Math.abs(b.getZ() - at.getZ()) + (at.getY() - b.getY());
			if (far <= 2 && solid(level, b) && level.mayInteract(p, b) && !com.projecthero.mod.thoracquire.CraterGuard.isProtected(level, b)
					&& level.structureManager().getAllStructuresAt(b).isEmpty()) {
				level.destroyBlock(b, false, p);
			}
		}
	}

	private static void setChunkState(ServerPlayer p, int entityId) {
		KryptonianState n = Kryptonian.state(p).copy();
		n.heldId = entityId;
		n.heldChunk = entityId >= 0;
		n.grabEnds = 0L;
		Kryptonian.save(p, n);
	}

	private static KryptonianChunkEntity takeChunk(ServerPlayer p) {
		Integer id = CHUNKS.remove(p.getUUID());
		if (id == null) {
			return null;
		}
		setChunkState(p, -1);
		KryptonianAbilities.cooldown(p, KryptonianAbilities.GROUND_CHUNK, KryptonianConfig.CHUNK_COOLDOWN);
		return p.level().getEntity(id) instanceof KryptonianChunkEntity c && !c.isRemoved() ? c : null;
	}

	/** Shift+V again, or his hands are needed: it falls apart. */
	static void dropChunk(ServerPlayer p) {
		KryptonianChunkEntity c = takeChunk(p);
		if (c != null) {
			c.crumble();
		}
	}

	static void throwChunk(ServerPlayer p) {
		KryptonianChunkEntity c = takeChunk(p);
		if (c == null) {
			return;
		}
		Kryptonian.setAnim(p, KryptonianState.ANIM_HEAVE);
		Vec3 look = p.getLookAngle();
		// out from over his head to where he looks: aimed so that it passes his crosshair about 20 blocks out
		Vec3 goal = p.getEyePosition().add(look.scale(20.0));
		Vec3 v = goal.subtract(c.position()).normalize().scale(KryptonianConfig.CHUNK_SPEED);
		c.launch(v.add(0, com.projecthero.mod.hulk.entity.HulkBoulderEntity.GRAVITY * 10.0 / KryptonianConfig.CHUNK_SPEED, 0));
		sound(level(p), p.position(), SoundEvents.PLAYER_ATTACK_STRONG, 1.5f, 0.4f);
		sound(level(p), p.position(), SoundEvents.PHANTOM_SWOOP, 1.0f, 0.7f);
	}

	private static void tickChunk(ServerPlayer p, int id, long now) {
		if (!(p.level().getEntity(id) instanceof KryptonianChunkEntity c) || c.isRemoved() || !p.isAlive() || !Kryptonian.empowered(p)
				|| c.tickCount > KryptonianConfig.CHUNK_HOLD_TICKS) {
			dropChunk(p);
			return;
		}
		Vec3 at = chunkSpot(p);
		c.moveTo(at.x, at.y, at.z, p.getYRot(), 0f);
		c.setDeltaMovement(Vec3.ZERO);
	}

	// ---------------------------------------------------------------- Shift+X: tap (Sky Launch) or hold (Moonshot)

	static void pressLaunch(ServerPlayer p) {
		if (Kryptonian.canAct(p)) {
			LAUNCH_HELD.put(p.getUUID(), p.level().getGameTime());
		}
	}

	static void releaseLaunch(ServerPlayer p) {
		Long since = LAUNCH_HELD.remove(p.getUUID());
		if (since == null) {
			return;
		}
		if (p.level().getGameTime() - since < KryptonianConfig.MOON_HOLD_TICKS) {
			KryptonianAbilities.skyLaunch(p);
		} else {
			cancelCharge(p);
		}
	}

	private static void cancelCharge(ServerPlayer p) {
		KryptonianMoves.setCharge(p, KryptonianState.CHARGE_NONE);
		Kryptonian.say(p, "message.projecthero.kryptonian.moon_cancelled", ChatFormatting.GRAY); // nothing was spent
		sound(level(p), p.position(), SoundEvents.BEACON_DEACTIVATE, 0.8f, 1.4f);
	}

	/** Where a Moonshot from here goes, or null (with the reason) when it cannot be done. Costs nothing to ask. */
	private static ResourceKey<Level> moonTarget(ServerPlayer p) {
		ResourceKey<Level> here = p.level().dimension();
		ResourceKey<Level> to = here == Level.OVERWORLD ? SpaceDimensions.MOON : here == SpaceDimensions.MOON ? Level.OVERWORLD : null;
		String no = null;
		if (to == null || !SpaceMod.TRAVEL_OPEN) {
			no = "moon_where";
		} else if (DimensionLocks.refuse(p, SpaceDimensions.SPACE) || DimensionLocks.refuse(p, to)) {
			return null; // its own message
		} else if (EventManager.forPlayer(p) != null || !p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(64.0),
				m -> m.isAlive() && m.getTarget() == p && KryptonianCombat.isBoss(m)).isEmpty()) {
			no = "moon_fight";
		} else if (!p.level().canSeeSky(BlockPos.containing(p.getEyePosition()))) {
			no = "moon_sky";
		}
		if (no != null) {
			Kryptonian.say(p, "message.projecthero.kryptonian." + no, ChatFormatting.YELLOW);
			return null;
		}
		if (to == Level.OVERWORLD) {
			return to; // the way home is always open and costs nothing
		}
		int cd = Kryptonian.cooldownRemaining(p, KryptonianAbilities.MOONSHOT);
		if (cd > 0) {
			Kryptonian.say(p, "message.projecthero.kryptonian.cooldown", ChatFormatting.GRAY,
					net.minecraft.network.chat.Component.translatable("projecthero.kryptonian.ability.moonshot"),
					String.format(java.util.Locale.ROOT, "%.1f", cd / 20.0f));
			return null;
		}
		if (Kryptonian.solar(p) < KryptonianConfig.MOON_COST) {
			Kryptonian.say(p, "message.projecthero.kryptonian.low_solar", ChatFormatting.YELLOW, (int) KryptonianConfig.MOON_COST, (int) Math.floor(Kryptonian.solar(p)));
			return null;
		}
		return to;
	}

	private static void tickLaunchHeld(ServerPlayer p, long since, long now) {
		long held = now - since;
		if (held < KryptonianConfig.MOON_HOLD_TICKS) {
			return;
		}
		ServerLevel level = level(p);
		if (held == KryptonianConfig.MOON_HOLD_TICKS) {
			if (moonTarget(p) == null) {
				LAUNCH_HELD.remove(p.getUUID());
				return;
			}
			KryptonianMoves.setCharge(p, KryptonianState.CHARGE_MOON);
			p.displayClientMessage(net.minecraft.network.chat.Component.translatable(level.dimension() == SpaceDimensions.MOON
					? "message.projecthero.kryptonian.moon_home" : "message.projecthero.kryptonian.moon_charge").withStyle(ChatFormatting.GOLD), true);
			sound(level, p.position(), SoundEvents.BEACON_POWER_SELECT, 1.2f, 0.6f);
		}
		if (!Kryptonian.empowered(p) || !p.isAlive()) {
			LAUNCH_HELD.remove(p.getUUID());
			cancelCharge(p);
			return;
		}
		long age = held - KryptonianConfig.MOON_HOLD_TICKS;
		if (age >= KryptonianConfig.MOON_CHARGE_TICKS) {
			LAUNCH_HELD.remove(p.getUUID());
			KryptonianMoves.setCharge(p, KryptonianState.CHARGE_NONE);
			moonshot(p);
			return;
		}
		// rooted where he is, the ground shaking under him
		AbilityHelpers.launchSelf(p, new Vec3(0, Kryptonian.isFlying(p) ? 0 : Math.min(0, p.getDeltaMovement().y), 0));
		double k = age / (double) KryptonianConfig.MOON_CHARGE_TICKS;
		double r = 2.4 - 1.6 * k;
		for (int i = 0; i < 3; i++) {
			double a = now * 0.5 + i * Math.PI * 2 / 3;
			level.sendParticles(Kryptonian.SUN_GOLD, p.getX() + Math.cos(a) * r, p.getY() + 0.2 + k * 1.4, p.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
		}
		if (age % 10 == 0) {
			sound(level, p.position(), SoundEvents.BEACON_AMBIENT, 1.6f, (float) (0.6 + k));
			KryptonianCombat.ring(level, ParticleTypes.CLOUD, p.position().add(0, 0.15, 0), 1.0 + k * 1.5, 14);
			KryptonianCombat.shake(level, p.position(), (float) (0.08 + 0.25 * k), 8, 12.0);
		}
	}

	static void moonshot(ServerPlayer p) {
		ResourceKey<Level> to = moonTarget(p);
		if (to == null || !Kryptonian.canAct(p)) {
			return;
		}
		if (to != Level.OVERWORLD) {
			if (!KryptonianAbilities.begin(p, KryptonianAbilities.MOONSHOT, KryptonianConfig.MOON_COST)) {
				return;
			}
			KryptonianAbilities.cooldown(p, KryptonianAbilities.MOONSHOT, KryptonianConfig.MOON_COOLDOWN);
		}
		// he goes alone: whoever he carried is set down on the ground first
		KryptonianAbilities.setDown(p);
		dropChunk(p);
		KryptonianAbilities.stopHeatVision(p);
		KryptonianAbilities.stopFreezeBreath(p);
		KryptonianFlight.stop(p, false);
		MOONS.put(p.getUUID(), new Moon(p.level().getGameTime(), to));
		Kryptonian.setAnim(p, KryptonianState.ANIM_MOONSHOT);
		ServerLevel level = level(p);
		Vec3 at = p.position();
		KryptonianCombat.ring(level, ParticleTypes.CLOUD, at.add(0, 0.2, 0), 2.0, 28);
		KryptonianCombat.ring(level, ParticleTypes.CLOUD, at.add(0, 0.2, 0), 4.0, 32);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 0.3, at.z, 1, 0, 0, 0, 0);
		sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 2.0f, 0.6f);
		sound(level, at, SoundEvents.FIREWORK_ROCKET_LAUNCH, 2.5f, 0.4f);
		KryptonianCombat.shake(level, at, 0.8f, 18, 32.0);
		AbilityHelpers.launchSelf(p, new Vec3(0, KryptonianConfig.MOON_CLIMB_SPEED, 0));
	}

	private static void tickMoon(ServerPlayer p, Moon m, long now) {
		long age = now - m.start();
		if (!Kryptonian.empowered(p) || !p.isAlive()) {
			MOONS.remove(p.getUUID());
			Kryptonian.setAnim(p, KryptonianState.ANIM_NONE);
			return;
		}
		p.resetFallDistance();
		if (age < KryptonianConfig.MOON_CLIMB_TICKS && p.getY() < DimensionLocks.spaceCap(p.level().dimension()) - 40.0) {
			AbilityHelpers.launchSelf(p, new Vec3(0, KryptonianConfig.MOON_CLIMB_SPEED, 0));
			ServerLevel level = level(p);
			level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() - 0.5, p.getZ(), 5, 0.3, 0.6, 0.3, 0.02);
			level.sendParticles(Kryptonian.SUN_GOLD, p.getX(), p.getY(), p.getZ(), 4, 0.3, 0.8, 0.3, 0.0);
			return;
		}
		MOONS.remove(p.getUUID());
		ServerLevel to = p.server.getLevel(m.to());
		if (to == null || DimensionLocks.refuse(p, m.to())) {
			KryptonianFlight.start(p);
			return;
		}
		Vec3 spot = arrival(p, to);
		KryptonianFlight.start(p); // he comes out flying, so there is nothing to fall from
		SpaceTravel.seamless(p, to, spot, new Vec3(0, -0.8, 0), p.server.overworld().getGameTime());
		if (!Kryptonian.isFlying(p)) {
			KryptonianFlight.start(p);
		}
		p.resetFallDistance();
		KryptonianAbilities.safeLanding(p, p.level().getGameTime());
		Kryptonian.setAnim(p, KryptonianState.ANIM_NONE);
		p.displayClientMessage(net.minecraft.network.chat.Component.translatable(to.dimension() == SpaceDimensions.MOON
				? "message.projecthero.kryptonian.moon_there" : "message.projecthero.kryptonian.moon_back").withStyle(ChatFormatting.GOLD), true);
	}

	/** Well above the ground: on the Moon by where he left Earth, back on Earth where he left it (else the world spawn). */
	private static Vec3 arrival(ServerPlayer p, ServerLevel to) {
		double x, z;
		if (to.dimension() == SpaceDimensions.MOON) {
			p.setAttached(SpaceTravel.ENTRY, new SpaceTravel.Entry(p.getX(), p.getZ()));
			x = Math.floorMod(Mth.floor(p.getX()), 800) - 400 + 0.5;
			z = Math.floorMod(Mth.floor(p.getZ()), 800) - 400 + 0.5;
		} else {
			SpaceTravel.Entry e = p.getAttached(SpaceTravel.ENTRY);
			BlockPos spawn = to.getSharedSpawnPos();
			x = e == null ? spawn.getX() + 0.5 : e.x();
			z = e == null ? spawn.getZ() + 0.5 : e.z();
		}
		var border = to.getWorldBorder();
		x = Mth.clamp(x, border.getMinX() + 2, border.getMaxX() - 2);
		z = Mth.clamp(z, border.getMinZ() + 2, border.getMaxZ() - 2);
		to.getChunkSource().getChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4, ChunkStatus.FULL, true);
		int ground = to.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
		return new Vec3(x, Math.max(ground, to.getSeaLevel()) + KryptonianConfig.MOON_ARRIVAL_HEIGHT, z);
	}

	// ---------------------------------------------------------------- tick

	static void tick(ServerPlayer p, long now) {
		UUID id = p.getUUID();
		Long breath = BREATH_HELD.get(id);
		if (breath != null && now - breath >= KryptonianConfig.BREATH_TAP_TICKS) {
			BREATH_HELD.remove(id);
			KryptonianAbilities.startFreezeBreath(p);
		}
		Long launch = LAUNCH_HELD.get(id);
		if (launch != null) {
			tickLaunchHeld(p, launch, now);
		}
		Sweep w = SWEEPS.get(id);
		if (w != null) {
			tickSweep(p, w, now);
		}
		Integer chunk = CHUNKS.get(id);
		if (chunk != null) {
			tickChunk(p, chunk, now);
		}
		Moon m = MOONS.get(id);
		if (m != null) {
			tickMoon(p, m, now);
		}
	}
}
