package com.projecthero.mod.ironman.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 round 2 (user: "replace his eel abilities with an underwater missle that destroys blocks") the Mk IV Hydro's
 * <b>Underwater Missile</b> (G): a torpedo drawn like the suit missiles ({@code IronManMissileRenderer}). Its own entity type so its
 * rules stay apart from the shared missile:
 * <ul>
 *   <li>in water it runs straight at {@link EraOneMk4Moves#MISSILE_WATER_SPEED} with a bubble trail; in the air it is slower
 *       ({@link EraOneMk4Moves#MISSILE_AIR_SPEED} at launch) and falls {@link EraOneMk4Moves#MISSILE_AIR_GRAVITY} a tick;</li>
 *   <li>on a creature ({@code HeroTargets} rules: never the shooter, squadmates, pets) or a block it goes off: the creature takes
 *       the direct damage, everything else whose centre is within the splash radius exactly the splash damage, shoved away
 *       (harder underwater), and a block-breaking blast of {@code blockPower} that hurts nobody ({@link #BLAST}: the water
 *       around it does not smother it, the water itself is left alone, blown-out holes underwater fill back with water);</li>
 *   <li>the blocks only break with the {@code mobGriefing} game rule and the mod's terrain-damage config on.</li>
 * </ul>
 * Not saved (a reload drops it).
 */
public class HydroTorpedoEntity extends IronManMissileEntity {
	private float direct = EraOneMk4Moves.MISSILE_DAMAGE;
	private float splash = EraOneMk4Moves.MISSILE_SPLASH_DAMAGE;
	private double splashRadius = EraOneMk4Moves.MISSILE_SPLASH_RADIUS;
	private float blockPower = EraOneMk4Moves.MISSILE_BLOCK_POWER;
	private int age;
	private boolean spent;
	private LivingEntity struck;
	/** v0.18.11 (Mk XIII): what it turns after; null = a straight run. */
	private LivingEntity chase;

	public HydroTorpedoEntity(EntityType<? extends HydroTorpedoEntity> type, Level level) {
		super(type, level);
	}

	/** A torpedo from {@code from} along {@code dir} (unit), owned by {@code owner}, not yet added to the level. */
	public static HydroTorpedoEntity fire(LivingEntity owner, Vec3 from, Vec3 dir, float direct, float splash, double splashRadius,
			float blockPower) {
		HydroTorpedoEntity t = new HydroTorpedoEntity(IronManEntityTypes.HYDRO_TORPEDO, owner.level());
		t.setOwner(owner);
		t.direct = direct;
		t.splash = splash;
		t.splashRadius = splashRadius;
		t.blockPower = blockPower;
		t.withDamage(direct, splash).withTorpedo();
		t.accelerationPower = 0.0; // no built-in speed-up: the speeds are ours
		t.moveTo(from.x, from.y, from.z, 0f, 0f);
		boolean wet = owner.level().getFluidState(BlockPos.containing(from)).is(FluidTags.WATER);
		t.setDeltaMovement(dir.scale(wet ? EraOneMk4Moves.MISSILE_WATER_SPEED : EraOneMk4Moves.MISSILE_AIR_SPEED));
		t.face(dir);
		return t;
	}

	/** v0.18.11 (Mk XIII): turns after {@code t}; it then holds its speed in the air too. */
	public HydroTorpedoEntity homing(LivingEntity t) {
		chase = t;
		return this;
	}

	private void face(Vec3 dir) {
		setYRot((float) (Mth.atan2(dir.x, dir.z) * Mth.RAD_TO_DEG));
		setXRot((float) (Mth.atan2(dir.y, dir.horizontalDistance()) * Mth.RAD_TO_DEG));
		yRotO = getYRot();
		xRotO = getXRot();
	}

	public float directDamageForTests() {
		return direct;
	}

	/** Gametests: go off right here, right now (the same blast an impact sets off). */
	public void detonateForTests(Vec3 at) {
		blast(at);
	}

	@Override
	public void tick() {
		Vec3 before = position();
		super.tick();
		if (level().isClientSide() || !isAlive() || spent) {
			return;
		}
		age++;
		Vec3 v = getDeltaMovement();
		boolean wet = isInWater() || level().getFluidState(blockPosition()).is(FluidTags.WATER);
		if (chase != null && chase.isAlive() && v.lengthSqr() > 1.0e-6) {
			Vec3 to = chase.position().add(0, chase.getBbHeight() * 0.5, 0).subtract(position());
			Vec3 dir = to.lengthSqr() < 1.0e-4 ? v.normalize() : v.normalize().lerp(to.normalize(), 0.22).normalize();
			setDeltaMovement(dir.scale(wet ? EraOneMk4Moves.MISSILE_WATER_SPEED : EraOneMk4Moves.MISSILE_AIR_SPEED));
			face(dir);
			hurtMarked = true;
		} else if (v.lengthSqr() > 1.0e-6) {
			if (wet) {
				setDeltaMovement(v.normalize().scale(EraOneMk4Moves.MISSILE_WATER_SPEED)); // a straight run, no drag
			} else {
				setDeltaMovement(v.add(0, -EraOneMk4Moves.MISSILE_AIR_GRAVITY, 0)); // a lob
			}
			hurtMarked = true;
		}
		ServerLevel level = (ServerLevel) level();
		if (wet) {
			Vec3 d = position().subtract(before);
			int n = Math.max(2, (int) (d.length() * 3));
			for (int i = 0; i < n; i++) {
				Vec3 at = before.add(d.scale(i / (double) n));
				level.sendParticles(ParticleTypes.BUBBLE, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0.02);
			}
			if (age % 3 == 0) {
				level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX(), getY(), getZ(), 2, 0.05, 0.05, 0.05, 0.05);
			}
		}
		if (age >= EraOneMk4Moves.MISSILE_MAX_TICKS) {
			blast(position());
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		if (level().isClientSide() || spent) {
			return;
		}
		Vec3 at = position();
		if (hit.getEntity() instanceof LivingEntity le && HeroTargets.canHarm(getOwner(), le)) {
			struck = le;
			AABB b = le.getBoundingBox();
			at = new Vec3(Mth.clamp(getX(), b.minX, b.maxX), Mth.clamp(getY(), b.minY, b.maxY), Mth.clamp(getZ(), b.minZ, b.maxZ));
			le.hurt(damageSources().mobProjectile(this, getOwner() instanceof LivingEntity o ? o : null), direct);
		}
		blast(at);
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		if (level().isClientSide() || spent) {
			return;
		}
		Vec3 v = getDeltaMovement();
		Vec3 back = v.lengthSqr() > 1.0e-6 ? v.normalize().scale(-0.25) : Vec3.ZERO;
		blast(hit.getLocation().add(back));
	}

	/** Is this blast allowed to break blocks? The {@code mobGriefing} rule and the mod's terrain-damage config. */
	public static boolean breaksBlocks(ServerLevel level) {
		return com.projecthero.mod.hero.power.AbilityHelpers.canGrief() && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
	}

	private void blast(Vec3 at) {
		if (spent) {
			return;
		}
		spent = true;
		ServerLevel level = (ServerLevel) level();
		setPos(at.x, at.y, at.z);
		boolean wet = level.getFluidState(BlockPos.containing(at)).is(FluidTags.WATER);
		LivingEntity owner = getOwner() instanceof LivingEntity o ? o : null;
		// the splash: exactly `splash` to everything else within the radius (never the shooter / squad / pets), shoved away
		double shove = wet ? EraOneMk4Moves.MISSILE_WATER_SHOVE : EraOneMk4Moves.MISSILE_SHOVE;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(splashRadius + 1.5),
				e -> e != struck && e != owner && HeroTargets.canHarm(getOwner(), e))) {
			Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
			if (c.distanceTo(at) > splashRadius) {
				continue;
			}
			int inv = e.invulnerableTime;
			e.invulnerableTime = 0;
			if (!e.hurt(damageSources().explosion(this, owner), splash)) {
				e.invulnerableTime = inv;
			}
			Vec3 away = c.subtract(at);
			away = away.lengthSqr() < 1.0e-4 ? new Vec3(0, 1, 0) : away.normalize();
			double resist = 1.0 - Math.min(0.9, e.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
			e.setDeltaMovement(e.getDeltaMovement().add(away.scale(shove * resist)).add(0, 0.2 * resist, 0));
			e.hurtMarked = true;
		}
		// the blocks
		if (blockPower > 0f && breaksBlocks(level)) {
			Explosion ex = level.explode(this, null, BLAST, at.x, at.y, at.z, blockPower, false, Level.ExplosionInteraction.MOB,
					ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER, SoundEvents.GENERIC_EXPLODE);
			if (wet) {
				refill(level, ex.getToBlow());
			}
		} else {
			level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
			level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.0f, 1.0f);
		}
		// the look: underwater a burst of bubbles thrown out and up, in the air spray and smoke
		if (wet) {
			level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, at.x, at.y, at.z, 80, 1.2, 1.0, 1.2, 0.4);
			level.sendParticles(ParticleTypes.BUBBLE, at.x, at.y, at.z, 60, 1.6, 1.2, 1.6, 0.3);
			level.playSound(null, at.x, at.y, at.z, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, SoundSource.PLAYERS, 1.5f, 0.6f);
			level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.2f, 0.5f);
		} else {
			level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 16, 0.8, 0.5, 0.8, 0.03);
			level.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 30, 1.0, 0.5, 1.0, 0.3);
		}
		com.projecthero.mod.ironman.IronManSounds.playAt(level, at.x, at.y, at.z, com.projecthero.mod.ironman.IronManSounds.MISSILE_IMPACT, 1.0f, 0.8f);
		discard();
	}

	/** Underwater the holes the blast leaves fill back with water (top down, so each fill feeds the one under it). */
	private static void refill(ServerLevel level, List<BlockPos> blown) {
		List<BlockPos> holes = new ArrayList<>(blown);
		holes.sort((a, b) -> Integer.compare(b.getY(), a.getY()));
		for (BlockPos pos : holes) {
			if (!level.getBlockState(pos).isAir()) {
				continue;
			}
			boolean water = false;
			for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
				// water above or beside it (at the same height, so never above the surface)
				water |= d != net.minecraft.core.Direction.DOWN && level.getFluidState(pos.relative(d)).is(FluidTags.WATER);
			}
			if (water) {
				level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
			}
		}
	}

	/**
	 * The block blast: it never hurts or shoves anything (the splash above does that, exactly), the water round a torpedo does
	 * not soak it up (vanilla explosions break nothing underwater), and the water / lava blocks themselves are left alone.
	 */
	static final ExplosionDamageCalculator BLAST = new ExplosionDamageCalculator() {
		@Override
		public Optional<Float> getBlockExplosionResistance(Explosion explosion, BlockGetter reader, BlockPos pos, BlockState state,
				FluidState fluid) {
			if (state.isAir() || state.getBlock() instanceof LiquidBlock) {
				return Optional.empty();
			}
			return Optional.of(state.getBlock().getExplosionResistance());
		}

		@Override
		public boolean shouldBlockExplode(Explosion explosion, BlockGetter reader, BlockPos pos, BlockState state, float power) {
			return !(state.getBlock() instanceof LiquidBlock);
		}

		@Override
		public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
			return false;
		}

		@Override
		public float getKnockbackMultiplier(Entity entity) {
			return 0f;
		}
	};
}
