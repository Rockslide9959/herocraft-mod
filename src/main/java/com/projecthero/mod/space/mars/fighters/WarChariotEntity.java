package com.projecthero.mod.space.mars.fighters;

import com.projecthero.mod.space.mars.rover.RoverVehicle;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * v0.18.2 Mars, match 7: a war chariot, driven by a guard with a spearman behind him. It drives like the Mars Rover. Make it run into a
 * pillar and it stalls; then (or whenever it is slow) you can pull the crew off and drive it yourself. Never saved.
 */
public class WarChariotEntity extends RoverVehicle implements GeoEntity {
	static final int STALL = 70;

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	@Nullable
	private Matches.Chariots match;
	private float health = 90;
	private int stalled, leg, bumped, beat;
	private boolean passing;
	private Vec3 goal = Vec3.ZERO;

	public WarChariotEntity(EntityType<? extends WarChariotEntity> type, Level level) {
		super(type, level);
	}

	void enlist(Matches.Chariots m, float health) {
		match = m;
		this.health = health;
		passing = true;
		goal = position().add(nose().scale(26));
	}

	void beat() {
		beat = tickCount;
	}

	/** Driven by the enemy. */
	boolean manned() {
		return getControllingPassenger() instanceof TrialMob;
	}

	@Override
	protected double topSpeed() {
		return getControllingPassenger() instanceof Player ? 0.8 : 0.62;
	}

	@Override
	protected double boostSpeed() {
		return getControllingPassenger() instanceof Player ? 1.1 : 0.85;
	}

	@Override
	protected double acceleration() {
		return 0.03;
	}

	@Override
	protected double hopPower() {
		return 0;
	}

	@Override
	public boolean drivable() {
		return stalled <= 0;
	}

	@Override
	protected Vec3 seat(int i) {
		return new Vec3(0, 1.22, i == 0 ? 0.25 : -0.65);
	}

	@Override
	protected boolean canAddPassenger(Entity e) {
		return getPassengers().size() < seats() && canBoard(e);
	}

	@Override
	public LivingEntity getControllingPassenger() {
		return getFirstPassenger() instanceof LivingEntity l ? l : null;
	}

	@Override
	public InteractionResult interact(Player p, InteractionHand hand) {
		if (p.isSecondaryUseActive() || p.getVehicle() == this) {
			return InteractionResult.PASS;
		}
		if (level().isClientSide) {
			return InteractionResult.SUCCESS;
		}
		if (manned() && stalled <= 0 && Math.abs(groundSpeed()) > 0.45) {
			p.displayClientMessage(Component.translatable("projecthero.mars_match.chariots.fast"), true);
			return InteractionResult.CONSUME;
		}
		if (manned()) {
			stalled = 0;
			if (steal(p)) {
				level().playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.5f, 0.8f);
				if (match != null) {
					match.arena().cheer(4);
					match.arena().roar();
				}
			}
			return InteractionResult.CONSUME;
		}
		return p.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (match != null && tickCount - beat > 100) {
			discard();
			return;
		}
		if (stalled > 0) {
			stalled--;
			if (tickCount % 3 == 0) {
				TrialMob.far(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, position().subtract(nose().scale(1.6)).add(0, 2.4, 0), 1, 0.3, 0.1, 0.3, 0.03);
			}
		}
		bumped--;
		if (manned() && match != null) {
			steer(level);
		}
		if (!manned() && getControllingPassenger() instanceof Player && Math.abs(groundSpeed()) > 0.35 && bumped <= 0) {
			for (WarChariotEntity o : level.getEntitiesOfClass(WarChariotEntity.class, getBoundingBox().inflate(0.9), o -> o != this && o.manned())) {
				bumped = 20;
				o.crack(level, 18 + (float) Math.abs(groundSpeed()) * 34, getControllingPassenger());
				o.stalled = STALL;
				Vec3 push = o.position().subtract(position()).multiply(1, 0, 1).normalize();
				o.toss(push.x * 0.5, 0.25, push.z * 0.5);
			}
		}
	}

	/** A run at somebody, then on past them and round for the next. */
	private void steer(ServerLevel level) {
		LivingEntity driver = getControllingPassenger();
		if (horizontalCollision && Math.abs(groundSpeed()) > 0.2 && bumped <= 0 && match.pillarAhead(this)) {
			bumped = 40;
			stalled = STALL;
			crack(level, 12, null);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2, 1.2f);
			match.arena().cheer(2);
		}
		if (stalled > 0 || driver == null) {
			drive(0, 0, false);
			return;
		}
		LivingEntity v = driver instanceof TrialMob m ? m.getTarget() : null;
		double d = goal.subtract(position()).horizontalDistance();
		if (--leg <= 0 || d < 5) {
			leg = 140;
			if (passing || v == null) {
				passing = false;
			} else {
				passing = true;
				goal = match.beyond(position(), nose());
			}
		}
		if (!passing && v != null) {
			goal = v.position();
			if (goal.subtract(position()).horizontalDistance() < 4 || goal.subtract(position()).dot(nose()) < -4 && leg < 100) {
				passing = true;
				leg = 80;
				goal = match.beyond(position(), nose());
			}
		}
		driveTo(goal, 1, !passing);
	}

	@Override
	protected void ram(LivingEntity e, double speed, Vec3 heading) {
		LivingEntity by = getControllingPassenger();
		boolean foe = by instanceof TrialMob;
		if (by == null || foe == (e instanceof TrialMob) || !foe && match != null && match.fights(e)) {
			return;
		}
		float damage = (float) (foe ? (match == null ? 10 : match.hurtFor(10)) * Math.min(1.3, 0.4 + speed) : 10 + speed * 22);
		if (e.hurt(foe ? damageSources().mobAttack(by) : damageSources().playerAttack((Player) by), damage)) {
			double k = e.getBbHeight() > 4 ? 0.2 : 1;
			e.setDeltaMovement(heading.x * speed * 1.6 * k, 0.5 * k, heading.z * speed * 1.6 * k);
			e.hurtMarked = true;
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.HOSTILE, 1.5f, 0.6f);
		}
	}

	@Override
	public boolean isInvulnerableTo(DamageSource s) {
		return isRemoved();
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (!(level() instanceof ServerLevel level) || isRemoved()) {
			return false;
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			ejectPassengers();
			discard();
			return true;
		}
		if (!(source.getEntity() instanceof Player p) || p.getVehicle() == this || !manned()) {
			return false;
		}
		crack(level, amount, p);
		return true;
	}

	/** Damage to the chariot itself; at nothing left it blows up under its crew. */
	private void crack(ServerLevel level, float amount, @Nullable LivingEntity by) {
		health -= amount;
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, SoundSource.HOSTILE, 1, 0.7f);
		TrialMob.far(level, ParticleTypes.CRIT, position().add(0, 1.6, 0), 8, 0.8, 0.5, 0.8, 0.2);
		if (health > 0) {
			return;
		}
		var crew = getPassengers();
		ejectPassengers();
		for (Entity e : crew) {
			e.hurt(by instanceof Player p ? damageSources().explosion(this, p) : damageSources().generic(), 14);
			e.setDeltaMovement(random.nextGaussian() * 0.3, 0.6, random.nextGaussian() * 0.3);
		}
		TrialMob.far(level, ParticleTypes.EXPLOSION_EMITTER, position().add(0, 1, 0), 1, 0, 0, 0, 0);
		TrialMob.far(level, ParticleTypes.LAVA, position().add(0, 1.4, 0), 30, 0.8, 0.4, 0.8, 0);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3, 0.8f);
		discard();
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}
}
