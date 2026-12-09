package com.projecthero.mod.stand;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.stand.data.StandState;
import com.projecthero.mod.stand.entity.StandEntities;
import com.projecthero.mod.stand.entity.ThrowingKnifeEntity;
import com.projecthero.mod.stand.network.StandFxPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 <b>The World</b> (DIO's Stand), {@code docs/THE_WORLD_DESIGN.md}. A punching Stand like Star Platinum, so the shared moves
 * run on {@link StarPlatinum}'s engine (same numbers, The World's names and voice through {@link StandSounds#of}); its own are here:
 * Knife Throw (Shift+R), Road Roller Da! (Shift+G), Time Skip Step (Shift+X), Knife Ring (Shift+C), and ZA WARUDO (Shift+Z: the time
 * stop with {@link TimeStop#THE_WORLD}'s profile).
 */
public final class TheWorld {
	// ---------------------------------------------------------------- ZA WARUDO (my numbers: canon peak 9 s, paid up front)
	/** The stop lands as the user's clip finishes "ZA WARUDO" (about 1.95 s in); "toki wo tomare" then plays over the frozen world. */
	public static final int TIME_STOP_WINDUP = 39;
	/** DIO's record at the end of Part 3. */
	public static final int TIME_STOP_TICKS = 9 * 20;
	public static final float TIME_STOP_COST = 40f;
	public static final int TIME_STOP_COOLDOWN = 100 * 20;
	public static final float TIME_STOP_DAMAGE_BONUS = 1.3f;

	// ---------------------------------------------------------------- knives
	public static final float KNIFE_DAMAGE = 7f;
	public static final int KNIFE_COUNT = 5;
	public static final float KNIFE_SPREAD_DEG = 7f;
	public static final double KNIFE_SPEED = 2.2;
	public static final int KNIFE_COOLDOWN = 80;
	public static final float KNIFE_COST = 10f;
	public static final int RING_KNIVES = 8;
	public static final double RING_RADIUS = 4.0;
	/** Slow enough that in stopped time (3 free ticks) they hang just short of the target. */
	public static final double RING_SPEED = 0.9;
	public static final double RING_RANGE = 20.0;
	public static final int RING_COOLDOWN = 280;
	public static final float RING_COST = 15f;

	// ---------------------------------------------------------------- Road Roller Da!
	public static final double ROLLER_RANGE = 24.0;
	public static final int ROLLER_FALL_TICKS = 12;
	public static final float ROLLER_DAMAGE = 34f;
	public static final double ROLLER_RADIUS = 3.5;
	public static final int ROLLER_STUN = 20;
	public static final int ROLLER_COOLDOWN = 30 * 20;
	public static final float ROLLER_COST = 25f;

	// ---------------------------------------------------------------- Time Skip Step
	/** v0.18.2 (user: "increase the worlds time skip range to 70 blocks please, give it a 4 second cooldown"). */
	public static final double STEP_RANGE = 70.0;
	/** How far down from the spot looked at a floor is searched for (a skip at the sky still lands, a skip over the void does not). */
	public static final int STEP_DROP = 24;
	public static final int STEP_COOLDOWN = 80;
	public static final float STEP_COST = 12f;

	/** A road roller on its way down: where it lands and when. */
	private record Roller(ResourceKey<Level> dim, Vec3 at, long impactAt) {
	}

	private static final Map<UUID, Roller> ROLLERS = new ConcurrentHashMap<>();

	private TheWorld() {
	}

	static void clearSessionState() {
		ROLLERS.clear();
	}

	static void forget(UUID id) {
		ROLLERS.remove(id);
	}

	/** The keys (see the design doc's table). */
	static void handle(ServerPlayer p, AbilitySlot slot, boolean pressed, boolean shift) {
		switch (slot) {
			case SLOT_1 -> {
				if (!pressed) {
					StarPlatinum.rReleased(p);
				} else if (shift && Stands.state(p).grabbedEntity == -1) {
					knifeThrow(p);
				} else {
					StarPlatinum.rPressed(p, false);
				}
			}
			case SLOT_2 -> {
				if (pressed) {
					if (shift) {
						roadRoller(p);
					} else {
						StarPlatinum.oraChase(p);
					}
				}
			}
			case SLOT_3 -> {
				if (pressed) {
					if (shift) {
						timeStep(p);
					} else {
						StarPlatinum.standJump(p);
					}
				}
			}
			case SLOT_4 -> {
				if (!pressed) {
					StarPlatinum.releaseBreaker(p);
				} else if (shift) {
					StarPlatinum.theWorld(p); // ZA WARUDO -- TimeStop picks The World's profile
				} else {
					StarPlatinum.startBreaker(p);
				}
			}
			case SLOT_5 -> {
				if (!pressed) {
					StarPlatinum.stopGuard(p);
				} else if (Stands.state(p).grabbedEntity != -1) {
					if (shift) {
						StarPlatinum.putDown(p);
					} else {
						StarPlatinum.hurl(p);
					}
				} else if (shift) {
					StarPlatinum.grabKey(p);
				} else {
					StarPlatinum.startGuard(p);
				}
			}
			case SLOT_6 -> {
				if (pressed) {
					if (shift) {
						knifeRing(p);
					} else {
						StarPlatinum.uppercut(p); // Muda Kick
					}
				}
			}
			case SLOT_8 -> {
				if (pressed && !shift) {
					Stands.togglePose(p);
				}
			}
			default -> {
			}
		}
	}

	private static ServerLevel level(ServerPlayer p) {
		return (ServerLevel) p.level();
	}

	private static void sound(ServerPlayer p, net.minecraft.sounds.SoundEvent e, float vol, float pitch) {
		Stands.sound(level(p), p.position().add(0, 1.0, 0), e, vol, pitch);
	}

	private static void finish(ServerPlayer p, String moveId, int cooldown, int anim) {
		long now = p.level().getGameTime();
		StandState n = Stands.state(p).copy();
		n.abilityReadyAt.put(moveId, now + cooldown);
		n.animId = anim;
		n.animStart = now;
		Stands.save(p, n);
	}

	// ---------------------------------------------------------------- Shift+R: Knife Throw

	/** A fan of five knives along the look. In stopped time they fly 3 ticks and hang (any caster's projectile does). */
	public static void knifeThrow(ServerPlayer p) {
		if (!StarPlatinum.begin(p, StandMove.KNIFE_THROW, KNIFE_COST)) {
			return;
		}
		Vec3 look = p.getLookAngle();
		Vec3 from = p.getEyePosition().add(look.scale(0.8)).subtract(0, 0.15, 0);
		for (int i = 0; i < KNIFE_COUNT; i++) {
			float yaw = (i - (KNIFE_COUNT - 1) / 2f) * KNIFE_SPREAD_DEG;
			Vec3 dir = look.yRot(yaw * Mth.DEG_TO_RAD).normalize();
			spawnKnife(p, from, dir.scale(KNIFE_SPEED));
		}
		finish(p, StandMove.KNIFE_THROW, KNIFE_COOLDOWN, StandState.ANIM_FLICK);
		sound(p, StandSounds.TW_KNIFE_THROW, 0.7f, 1.1f);
	}

	static ThrowingKnifeEntity spawnKnife(ServerPlayer p, Vec3 at, Vec3 velocity) {
		ThrowingKnifeEntity k = new ThrowingKnifeEntity(StandEntities.THROWING_KNIFE, level(p));
		k.setOwner(p);
		k.moveTo(at.x, at.y, at.z, p.getYRot(), p.getXRot());
		k.setDeltaMovement(velocity);
		level(p).addFreshEntity(k);
		return k;
	}

	// ---------------------------------------------------------------- Shift+C: Knife Ring

	/** Eight knives in a ring round the creature you aim at, all pointing in (the "surrounded by knives" stop). */
	public static void knifeRing(ServerPlayer p) {
		LivingEntity t = StarPlatinum.aimed(p, RING_RANGE);
		if (t == null) {
			Stands.say(p, "message.projecthero.stand.no_target", net.minecraft.ChatFormatting.GRAY);
			return;
		}
		if (!StarPlatinum.begin(p, StandMove.KNIFE_RING, RING_COST)) {
			return;
		}
		Vec3 c = t.position().add(0, t.getBbHeight() * 0.55, 0);
		for (int i = 0; i < RING_KNIVES; i++) {
			double a = Math.PI * 2 * i / RING_KNIVES;
			Vec3 at = c.add(Math.cos(a) * RING_RADIUS, (i % 2 == 0 ? 0.5 : -0.3), Math.sin(a) * RING_RADIUS);
			spawnKnife(p, at, c.subtract(at).normalize().scale(RING_SPEED));
			Stands.vfx(level(p), StandFxPayload.IMPACT, at, Vec3.ZERO, 0.3f);
		}
		finish(p, StandMove.KNIFE_RING, RING_COOLDOWN, StandState.ANIM_THROW);
		sound(p, StandSounds.TW_KNIFE_THROW, 0.8f, 0.8f);
	}

	// ---------------------------------------------------------------- Shift+G: Road Roller Da!

	/** Where you aim (a creature, else the block you look at, up to 24 blocks): a road roller drops on it. */
	public static void roadRoller(ServerPlayer p) {
		Vec3 at;
		LivingEntity t = StarPlatinum.aimed(p, ROLLER_RANGE);
		if (t != null) {
			at = t.position();
		} else {
			Vec3 eye = p.getEyePosition();
			BlockHitResult bh = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(ROLLER_RANGE)), ClipContext.Block.COLLIDER,
					ClipContext.Fluid.NONE, p));
			if (bh.getType() == HitResult.Type.MISS) {
				Stands.say(p, "message.projecthero.stand.no_target", net.minecraft.ChatFormatting.GRAY);
				return;
			}
			at = bh.getLocation();
		}
		if (!StarPlatinum.begin(p, StandMove.ROAD_ROLLER, ROLLER_COST)) {
			return;
		}
		long now = p.level().getGameTime();
		ROLLERS.put(p.getUUID(), new Roller(p.level().dimension(), at, now + ROLLER_FALL_TICKS));
		finish(p, StandMove.ROAD_ROLLER, ROLLER_COOLDOWN, StandState.ANIM_BREAKER);
		Stands.vfx(level(p), StandFxPayload.ROAD_ROLLER, at, new Vec3(0, 1, 0), ROLLER_FALL_TICKS);
		sound(p, StandSounds.TW_ROAD_ROLLER, 1.0f, 1.0f);
	}

	/** Test hook / tick: the roller lands (damage, stun, dust). */
	public static void landRoller(ServerPlayer p) {
		Roller r = ROLLERS.remove(p.getUUID());
		if (r == null || p.level().dimension() != r.dim) {
			return;
		}
		ServerLevel level = level(p);
		Vec3 c = r.at;
		for (Entity e : level.getEntities(p, new AABB(c, c).inflate(ROLLER_RADIUS, 2.5, ROLLER_RADIUS))) {
			if (e instanceof LivingEntity le && StandCombat.isTarget(p, e) && le.position().distanceToSqr(c) <= (ROLLER_RADIUS + 0.5) * (ROLLER_RADIUS + 0.5)) {
				if (StandCombat.hit(p, le, ROLLER_DAMAGE, StandCombat.away(c, le, 0.5, 0.1))) {
					StandCombat.stun(le, ROLLER_STUN);
				}
			}
		}
		Stands.vfx(level, StandFxPayload.BURST, c.add(0, 0.5, 0), new Vec3(0, 1, 0), 2.6f);
		BlockPos below = BlockPos.containing(c).below();
		var ground = level.getBlockState(below);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground.isAir() ? Blocks.STONE.defaultBlockState() : ground),
				c.x, c.y + 0.2, c.z, 60, ROLLER_RADIUS * 0.5, 0.2, ROLLER_RADIUS * 0.5, 0.15);
		level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.5, c.z, 2, 0.8, 0.2, 0.8, 0.0);
		Stands.sound(level, c, StandSounds.TW_WRYYY, 1.0f, 0.7f);
	}

	// ---------------------------------------------------------------- Shift+X: Time Skip Step

	/**
	 * Behind the creature you aim at (70 blocks), facing its back; with nothing aimed at (user: "dont make it dependent on whether or
	 * not there is a target"), to where you look -- the block your look hits, up to 70 blocks -- or the furthest safe standing spot
	 * back along that line. Never into a wall, the void, lava or fire: you always land on a floor with room to stand. Mounted, the
	 * mount and everyone on it go with you.
	 */
	public static void timeStep(ServerPlayer p) {
		if (!StarPlatinum.begin(p, StandMove.TIME_STEP, STEP_COST)) {
			return;
		}
		ServerLevel level = level(p);
		Vec3 from = p.position();
		LivingEntity t = StarPlatinum.aimed(p, STEP_RANGE);
		Vec3 to = null;
		float yaw = p.getYRot();
		if (t != null) {
			Vec3 away = t.position().subtract(from);
			away = new Vec3(away.x, 0, away.z);
			if (away.lengthSqr() > 1.0e-4) {
				Vec3 behind = t.position().add(away.normalize().scale(t.getBbWidth() * 0.5 + 1.2));
				if (fits(p, behind)) {
					to = behind;
					yaw = (float) (Mth.atan2(-away.x, away.z) * Mth.RAD_TO_DEG) + 180f;
				}
			}
		}
		boolean behind = to != null;
		if (to == null) {
			to = skipSpot(p);
		}
		if (to == null) {
			to = from;
		}
		Stands.burst(p, false, 0.7f);
		float face = behind ? yaw : p.getYRot();
		Entity mount = p.isPassenger() ? p.getRootVehicle() : null;
		level.getChunkAt(BlockPos.containing(to)); // the far end is loaded before anyone arrives
		if (mount != null) {
			// the whole stack moves: the mount, you and anyone else riding it (the player teleport would leave the horse behind)
			mount.teleportTo(to.x, to.y, to.z);
			mount.setYRot(face);
			mount.fallDistance = 0f;
		} else {
			p.teleportTo(level, to.x, to.y, to.z, face, p.getXRot());
		}
		p.setYHeadRot(face);
		p.fallDistance = 0f;
		Stands.burst(p, true, 0.7f);
		finish(p, StandMove.TIME_STEP, STEP_COOLDOWN, StandState.ANIM_NONE);
		sound(p, StandSounds.TW_TIME_STEP, 0.7f, 1.0f);
	}

	private static boolean fits(ServerPlayer p, Vec3 at) {
		Entity body = p.isPassenger() ? p.getRootVehicle() : p;
		AABB box = body.getBoundingBox().move(at.subtract(body.position()));
		if (body != p) { // the rider sits on top of the mount: room for both
			box = box.expandTowards(0, Math.max(0, p.getBoundingBox().maxY - body.getY() - body.getBbHeight()), 0);
		}
		return p.level().noCollision(body, box);
	}

	/**
	 * Where a skip with no target lands: the point your look hits (or 70 blocks out), dropped onto the floor below it; failing that,
	 * the next spot back along the line that has a safe floor and room to stand. Null if there is none.
	 */
	public static Vec3 skipSpot(ServerPlayer p) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(look.scale(STEP_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		double reach = hit.getType() == HitResult.Type.MISS ? STEP_RANGE : hit.getLocation().distanceTo(eye);
		for (double d = reach - 0.35; d >= 1.5; d -= 0.5) {
			Vec3 c = eye.add(look.scale(d));
			Vec3 spot = standOn(p, c);
			if (spot != null && spot.distanceToSqr(p.position()) > 1.0) {
				return spot;
			}
		}
		return null;
	}

	/** A safe place to stand at or under {@code c}: a solid, harmless floor within {@link #STEP_DROP} blocks and room above it. */
	private static Vec3 standOn(ServerPlayer p, Vec3 c) {
		Level level = p.level();
		BlockPos at = BlockPos.containing(c);
		for (int dy = 0; dy <= STEP_DROP; dy++) {
			BlockPos feet = at.below(dy);
			if (feet.getY() <= level.getMinBuildHeight()) {
				return null; // the void
			}
			var floor = level.getBlockState(feet.below());
			var shape = floor.getCollisionShape(level, feet.below());
			if (shape.isEmpty()) {
				if (!level.getFluidState(feet).isEmpty() || !level.getFluidState(feet.below()).isEmpty()) {
					return null; // water or lava under the spot: no floor to land on
				}
				continue;
			}
			if (harmful(floor) || harmful(level.getBlockState(feet)) || !level.getFluidState(feet).isEmpty()) {
				return null;
			}
			Vec3 spot = new Vec3(c.x, feet.below().getY() + shape.max(net.minecraft.core.Direction.Axis.Y), c.z);
			return fits(p, spot) ? spot : null;
		}
		return null;
	}

	private static boolean harmful(net.minecraft.world.level.block.state.BlockState s) {
		return s.is(net.minecraft.tags.BlockTags.FIRE) || s.is(net.minecraft.tags.BlockTags.CAMPFIRES) || s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.LAVA)
				|| s.is(Blocks.CACTUS) || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.POWDER_SNOW) || s.is(Blocks.WITHER_ROSE) || s.is(Blocks.POINTED_DRIPSTONE)
				|| s.is(Blocks.COBWEB);
	}

	// ---------------------------------------------------------------- tick

	static void tick(ServerPlayer p) {
		Roller r = ROLLERS.get(p.getUUID());
		if (r != null && p.level().getGameTime() >= r.impactAt && !TimeStop.frozen(p)) {
			landRoller(p);
		}
	}
}
