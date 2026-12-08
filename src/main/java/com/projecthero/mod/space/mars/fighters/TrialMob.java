package com.projecthero.mod.space.mars.fighters;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.space.SpaceGravity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

/**
 * v0.18.2 Mars: anything that fights in the Trials' ring. In a match ({@link #enlist}) the match keeps it alive, picks who it goes for
 * (invisible or not) and has a say in every hit; it is never saved, and goes by itself when the match stops calling. Outside one (a
 * guard in the prison, a spawn egg) it is an ordinary mob that fights back.
 *
 * <p>Distances are to the victim's box, not its middle, so a Way Big or a Titan is fought like anyone else.
 */
public abstract class TrialMob extends Monster {
	/** Ticks without a call from its match before it goes. */
	private static final int LOST = 100;

	@Nullable
	protected FighterMatch match;

	/** In a match (not a guard or a prisoner off duty). */
	public boolean fighting() {
		return match != null;
	}
	private int beat;
	/** Where it walks when it comes out of its gate. */
	@Nullable
	private Vec3 march;
	private int marching, stuck;
	private Vec3 last = Vec3.ZERO;

	protected TrialMob(EntityType<? extends TrialMob> type, Level level) {
		super(type, level);
		xpReward = 5;
	}

	protected static AttributeSupplier.Builder stats(double health, double damage, double speed, double armor, double steady) {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.ATTACK_DAMAGE, damage).add(Attributes.MOVEMENT_SPEED, speed).add(Attributes.ARMOR, armor)
				.add(Attributes.KNOCKBACK_RESISTANCE, steady).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8) {
			@Override
			public boolean canUse() {
				return !busy() && getTarget() == null && super.canUse();
			}
		});
		targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
	}

	// ---------------------------------------------------------------- the match

	/** It belongs to this match from now on. */
	void enlist(FighterMatch m) {
		match = m;
		beat = tickCount;
		setPersistenceRequired();
	}

	/** Every tick, from the match. */
	void beat() {
		beat = tickCount;
	}

	public boolean enlisted() {
		return match != null;
	}

	/** Walks here first, whoever is about. */
	void march(Vec3 to) {
		march = to;
		marching = 90;
	}

	boolean marching() {
		return march != null;
	}

	/** One tick of the walk out of the gate. */
	protected void marchOn(Vec3 to) {
		getLookControl().setLookAt(to.x, getEyeY(), to.z);
		getMoveControl().setWantedPosition(to.x, getY(), to.z, 1);
	}

	/** In the middle of a move. */
	protected abstract boolean busy();

	/** One tick of a fight, not mid-move. */
	protected abstract void fight(ServerLevel level, LivingEntity target);

	/** One tick of the move it is in. Returns false when there is none (or it can fight on meanwhile). */
	protected abstract boolean act(ServerLevel level);

	/** One tick with nobody to fight. */
	protected void idle(ServerLevel level) {
		if (match != null) {
			halt();
		}
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return match == null && super.removeWhenFarAway(d);
	}

	@Override
	protected boolean shouldDespawnInPeaceful() {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return match == null && super.shouldBeSaved();
	}

	@Override
	public boolean canUsePortal(boolean b) {
		return match == null && super.canUsePortal(b);
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (match != null) {
			if (tickCount - beat > LOST) {
				discard();
				return;
			}
			LivingEntity t = match.targetFor(this);
			if (t != getTarget()) {
				setTarget(t);
			}
		}
		if (march != null) {
			if (--marching < 0 || flat(march) < 1.5) {
				march = null;
			} else {
				marchOn(march);
				return;
			}
		}
		if (act(level)) {
			return;
		}
		LivingEntity t = getTarget();
		if (t != null && t.isAlive()) {
			fight(level, t);
		} else {
			idle(level);
		}
	}

	// ---------------------------------------------------------------- moving and looking

	/** Blocks from its box to the victim's, flat. */
	public double gap(Entity e) {
		AABB a = getBoundingBox(), b = e.getBoundingBox();
		double x = Math.max(0, Math.max(b.minX - a.maxX, a.minX - b.maxX)), z = Math.max(0, Math.max(b.minZ - a.maxZ, a.minZ - b.maxZ));
		return Math.sqrt(x * x + z * z);
	}

	/** Blocks between the two boxes up and down: 0 = level with it. */
	public double above(Entity e) {
		AABB a = getBoundingBox(), b = e.getBoundingBox();
		return Math.max(0, Math.max(b.minY - a.maxY, a.minY - b.maxY));
	}

	protected double flat(Vec3 p) {
		return Math.sqrt((p.x - getX()) * (p.x - getX()) + (p.z - getZ()) * (p.z - getZ()));
	}

	/** Goes to a spot: straight if nothing is in the way, else by path. */
	protected void go(Vec3 to, double speed) {
		if (match != null && getTarget() != null && gap(getTarget()) > 22) {
			speed *= 1.55; // the ring is huge
		}
		Vec3 knee = position().add(0, 0.6, 0);
		stuck = last.distanceToSqr(position()) > 0.0004 ? Math.max(0, stuck - 1) : stuck + 1;
		last = position();
		if (stuck < 10 && Math.abs(to.y - getY()) < 1.2
				&& level().clip(new ClipContext(knee, new Vec3(to.x, knee.y, to.z), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) {
			getNavigation().stop();
			getMoveControl().setWantedPosition(to.x, to.y, to.z, speed);
		} else if (getNavigation().isDone() || tickCount % 12 == getId() % 12) {
			getNavigation().moveTo(to.x, to.y, to.z, speed);
			if (stuck > 40) {
				stuck = 0;
			}
		}
	}

	protected void halt() {
		getNavigation().stop();
		getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
		setZza(0);
		setXxa(0);
		setSpeed(0);
	}

	/** Turns its whole body toward something, at most {@code degrees} a tick. */
	protected void face(Vec3 at, float degrees) {
		float want = (float) (Mth.atan2(at.z - getZ(), at.x - getX()) * Mth.RAD_TO_DEG) - 90;
		setYRot(Mth.approachDegrees(getYRot(), want, degrees));
		yBodyRot = yHeadRot = getYRot();
	}

	public Vec3 facing() {
		float yaw = getYRot() * Mth.DEG_TO_RAD;
		return new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
	}

	/** A spot given in blocks to its right, up and forward. */
	public Vec3 local(double right, double up, double forward) {
		Vec3 f = facing();
		return new Vec3(getX() + f.x * forward - f.z * right, getY() + up, getZ() + f.z * forward + f.x * right);
	}

	/** 1 = straight ahead of it, -1 = right behind it. */
	protected double ahead(Vec3 p) {
		Vec3 d = p.subtract(position()).multiply(1, 0, 1);
		return d.lengthSqr() < 1e-4 ? 1 : d.normalize().dot(facing());
	}

	/** How strong the pull is here (1 = Earth). */
	protected double gravity() {
		return Math.max(0.1, SpaceGravity.factor(level(), getX(), getY(), getZ()));
	}

	/** The upward speed that gets as high here as {@code v} does on Earth. */
	protected double up(double v) {
		return v * Math.sqrt(gravity());
	}

	/** Jumps so that it comes down on {@code to} after about {@code ticks}. */
	protected void leap(Vec3 to, int ticks) {
		Vec3 d = to.subtract(position());
		double share = (1 - 0.91) / (1 - Math.pow(0.91, ticks)); // a jump's sideways speed dies away in the air
		setDeltaMovement(d.x * share, Math.min(2.2, d.y / ticks + 0.08 * gravity() * ticks * 0.55), d.z * share);
		setOnGround(false);
		hasImpulse = true;
	}

	// ---------------------------------------------------------------- hitting

	/** Everyone its moves may hit inside this box. */
	protected List<LivingEntity> victims(AABB box) {
		return BossTargets.victims(level(), this, box);
	}

	/** Hits for {@code share} of its attack damage and knocks back {@code push} blocks a tick (and {@code lift} up). */
	protected boolean strike(LivingEntity v, float share, double push, double lift) {
		return strike(v, share, push, lift, v.position().subtract(position()));
	}

	protected boolean strike(LivingEntity v, float share, double push, double lift, Vec3 way) {
		if (!v.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * share)) {
			return false;
		}
		if (push > 0 || lift > 0) {
			shove(v, way, push, lift);
		}
		return true;
	}

	/** Pushes without hurting; big or steady things less. */
	protected void shove(LivingEntity v, Vec3 way, double push, double lift) {
		double k = 1 - Math.min(1, v.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
		if (v.getBbHeight() > 4) {
			k *= 0.3;
		}
		Vec3 flat = way.multiply(1, 0, 1);
		flat = flat.lengthSqr() < 1e-4 ? facing() : flat.normalize();
		v.setDeltaMovement(flat.x * push * k, Math.max(v.getDeltaMovement().y, up(lift) * k), flat.z * push * k);
		v.hurtMarked = true;
	}

	/** Hits everyone within {@code reach} of its box and within {@code cos} of straight ahead. */
	protected List<LivingEntity> swing(double reach, double cos, float share, double push, double lift) {
		List<LivingEntity> hit = new ArrayList<>();
		for (LivingEntity v : victims(getBoundingBox().inflate(reach, 1.2, reach))) {
			double a = ahead(v.position());
			if (gap(v) <= reach && (a >= cos || gap(v) < 0.1 && a > 0) && strike(v, share, push, lift)) {
				hit.add(v);
			}
		}
		return hit;
	}

	// ---------------------------------------------------------------- being hit

	/** What its own rules (a shield, a shell) make of a hit. */
	protected float taken(DamageSource source, float amount) {
		return amount;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurt(source, amount);
		}
		if (match != null) {
			amount *= match.damageRule(this, source);
		}
		amount = taken(source, amount);
		return amount > 0.01f && super.hurt(source, amount);
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return match == null && super.causeFallDamage(distance, multiplier, source);
	}

	@Override
	public void knockback(double strength, double x, double z) {
		super.knockback(strength, x, z);
		Vec3 v = getDeltaMovement();
		if (v.y > 0) {
			setDeltaMovement(v.x, up(v.y), v.z); // a knock in low gravity shouldn't launch it
		}
	}

	@Override
	protected boolean shouldDropLoot() {
		return match == null && super.shouldDropLoot();
	}

	// ---------------------------------------------------------------- show

	protected void sound(SoundEvent s, float volume, float pitch) {
		level().playSound(null, getX(), getY(), getZ(), s, SoundSource.HOSTILE, volume, pitch);
	}

	/** Particles everyone in the arena sees. */
	static void far(ServerLevel level, ParticleOptions p, Vec3 at, int n, double dx, double dy, double dz, double speed) {
		for (var player : level.players()) {
			if (player.distanceToSqr(at) < 160 * 160) {
				level.sendParticles(player, p, true, at.x, at.y, at.z, n, dx, dy, dz, speed);
			}
		}
	}

	/** Dust of whatever is underfoot. */
	static void dust(ServerLevel level, Vec3 at, int n, double spread, double speed) {
		BlockState s = level.getBlockState(BlockPos.containing(at.x, at.y - 0.4, at.z));
		far(level, new BlockParticleOption(ParticleTypes.BLOCK, s.isAir() ? Blocks.RED_SAND.defaultBlockState() : s), at.add(0, 0.1, 0), n, spread, 0.1, spread, speed);
	}
}
